package com.sekusarisu.nenami.data.repository

import com.sekusarisu.nenami.data.remote.NezhaApi
import com.sekusarisu.nenami.data.remote.dto.*
import com.sekusarisu.nenami.data.remote.items
import com.sekusarisu.nenami.data.remote.nezhaJson
import com.sekusarisu.nenami.domain.model.*
import com.sekusarisu.nenami.domain.repository.NodeRepository
import com.sekusarisu.nenami.domain.repository.NodeSnapshot
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.decodeFromJsonElement

internal suspend fun NezhaApi.groupsByServer(session: DashboardSession): Map<ULong, Map<ULong, String>> {
    val rows = nezhaJson.decodeFromJsonElement<List<GroupMembership>>(get(session, "server-group").items())
    val memberships = mutableMapOf<ULong, MutableMap<ULong, String>>()
    for ((group, servers) in rows) {
        for (id in servers.orEmpty()) memberships.getOrPut(id) { mutableMapOf() }[group.id] = group.name
    }
    return memberships
}

internal fun String.countryFlag(): String {
    val code = uppercase()
    if (code.length != 2 || code == "UN" || !code.all { it in 'A'..'Z' }) return ""
    return buildString { code.forEach { appendCodePoint(0x1F1E6 + (it - 'A')) } }
}

private val coreSuffix = Regex("""\s+(\d+)\s+(?:(?:Virtual|Physical) )?Core$""")

internal fun ServerFrame.snapshot(groups: Map<ULong, Map<ULong, String>>): NodeSnapshot {
    val nodes = servers.sortedByDescending { it.displayIndex }.map { server ->
        val host = server.host
        val state = server.state
        val lastActive = server.lastActive?.let { Instant.parse(it).toEpochMilli() }
        // now is truncated to seconds on the dashboard, last_active retains nanoseconds.
        val online = lastActive != null && now - lastActive in -999L..30_000L
        Node(
            uuid = server.id.toString(),
            name = server.name,
            region = server.countryCode.countryFlag(),
            groups = groups[server.id].orEmpty().values.toList(),
            isOnline = online,
            cpuUsage = state.cpu,
            memUsed = state.memUsed,
            memTotal = host.memTotal,
            swapUsed = state.swapUsed,
            swapTotal = host.swapTotal,
            diskUsed = state.diskUsed,
            diskTotal = host.diskTotal,
            netIn = state.netInSpeed,
            netOut = state.netOutSpeed,
            netTotalUp = state.netOutTransfer,
            netTotalDown = state.netInTransfer,
            uptime = state.uptime,
            os = host.os,
            cpuName = host.cpu.joinToString { it.replace(coreSuffix, "") },
            cpuCores = host.cpu.sumOf { coreSuffix.find(it)?.groupValues?.get(1)?.toIntOrNull() ?: 0 },
            weight = server.displayIndex,
            load1 = state.load1, load5 = state.load5, load15 = state.load15,
            virtualization = host.virtualization,
            arch = host.arch,
            processes = state.processes, tcp = state.tcp, udp = state.udp
        )
    }
    return NodeSnapshot(now, nodes)
}

class NodeRepositoryImpl(private val api: NezhaApi) : NodeRepository {
    override fun observeNodes(session: DashboardSession): Flow<NodeSnapshot> = channelFlow<NodeSnapshot> {
        val snapshots = channel
        val groups = api.groupsByServer(session)
        api.socket(session, "server") {
            while (true) {
                val result = withTimeoutOrNull(15_000) { incoming.receiveCatching() }
                result?.exceptionOrNull()?.let { throw it }
                val frame = result?.getOrNull()
                    ?: throw IOException("Nezha 实时状态连接已断开")
                if (frame is Frame.Text) {
                    val snapshot = nezhaJson.decodeFromString<ServerFrame>(frame.readText())
                    snapshots.send(snapshot.snapshot(groups))
                }
            }
        }
    }.flowOn(Dispatchers.Default).retryWhen { cause, attempt ->
        if (cause !is IOException || attempt >= 3) return@retryWhen false
        delay(1000L shl attempt.toInt())
        true
    }

    override suspend fun loadHistory(
        session: DashboardSession, node: Node, now: Long, hours: Int
    ): List<LoadRecord> = coroutineScope {
        val id = node.uuid.toULong()
        val metrics = listOf("cpu", "memory", "net_in_speed", "net_out_speed", "process_count", "tcp_conn", "udp_conn")
        val series = metrics.map { metric ->
            async(Dispatchers.Default) {
                val data = api.get(session, "server/$id/metrics?metric=$metric&period=1d")
                val result = nezhaJson.decodeFromJsonElement<MetricSeries>(data)
                require(result.serverId == id && result.metric == metric)
                result
            }
        }.awaitAll()
        mergeMetrics(series, node.memTotal, now, hours)
    }

    override suspend fun pingHistory(
        session: DashboardSession, uuid: String, now: Long, hours: Int
    ): PingHistory {
        val id = uuid.toULong()
        val data = api.get(session, "server/$id/service?period=1d")
        val series = nezhaJson.decodeFromJsonElement<List<ServiceSeries>>(data.items())
        require(series.all { it.serverId == id })
        return pingRecords(series, now, hours)
    }
}

internal fun mergeMetrics(
    series: List<MetricSeries>, memTotal: Long, now: Long, hours: Int
): List<LoadRecord> {
    if (memTotal <= 0) return emptyList()
    val window = (now - hours * 3_600_000L)..now
    val values = series.associate { metric ->
        metric.metric to metric.dataPoints.orEmpty().filter { it.ts in window }.associate { it.ts to it.value }
    }
    // The existing charts share one timeline. Never pair unrelated buckets by list position.
    val timestamps = values.values.map { it.keys }.reduce { left, right -> left intersect right }
    return timestamps.sorted().map { ts ->
        fun point(name: String) = values.getValue(name).getValue(ts)
        LoadRecord(
            time = Instant.ofEpochMilli(ts).toString(),
            cpu = point("cpu"),
            ramPercent = point("memory") * 100 / memTotal,
            netIn = point("net_in_speed").toLong(),
            netOut = point("net_out_speed").toLong(),
            process = point("process_count").toInt(),
            connections = point("tcp_conn").toInt(),
            connectionsUdp = point("udp_conn").toInt()
        )
    }
}

internal fun pingRecords(series: List<ServiceSeries>, now: Long, hours: Int): PingHistory {
    val tasks = mutableListOf<PingTask>()
    val records = mutableListOf<PingRecord>()
    val window = (now - hours * 3_600_000L)..now
    for (service in series) {
        require(service.createdAt.size == service.avgDelay.size) { "Nezha 延迟数据格式无效" }
        val points = service.createdAt.zip(service.avgDelay).filter { it.first in window }.sortedBy { it.first }
        val id = service.monitorId.toString()
        val latest = points.lastOrNull()?.second ?: continue
        tasks.add(PingTask(id, service.monitorName, latest))
        for ((time, value) in points) {
            records.add(PingRecord(id, Instant.ofEpochMilli(time).toString(), value))
        }
    }
    return PingHistory(tasks, records)
}
