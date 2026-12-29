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
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.decodeFromJsonElement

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
        session: DashboardSession, node: Node
    ): List<LoadRecord> = withContext(Dispatchers.Default) {
        val id = node.uuid.toULong()
        val metrics = listOf("cpu", "memory", "net_in_speed", "net_out_speed", "process_count", "tcp_conn", "udp_conn")
        val series = metrics.map { metric ->
            async {
                val data = api.get(session, "server/$id/metrics?metric=$metric&period=1d")
                val result = nezhaJson.decodeFromJsonElement<MetricSeries>(data)
                require(result.serverId == id && result.metric == metric)
                result
            }
        }.awaitAll()
        mergeMetrics(series, node.memTotal)
    }

    override suspend fun pingHistory(
        session: DashboardSession, uuid: String
    ): List<PingTask> = withContext(Dispatchers.Default) {
        val id = uuid.toULong()
        val data = api.get(session, "server/$id/service?period=1d")
        val series = nezhaJson.decodeFromJsonElement<List<ServiceSeries>>(data.items())
        require(series.all { it.serverId == id })
        series.map { service ->
            require(service.createdAt.size == service.avgDelay.size) { "Nezha 延迟数据格式无效" }
            val points = service.createdAt.zip(service.avgDelay, ::PingRecord).sortedBy { it.timeMillis }
            PingTask(service.monitorId.toString(), service.monitorName, points)
        }
    }
}

internal fun mergeMetrics(series: List<MetricSeries>, memTotal: Long): List<LoadRecord> {
    val values = series.associate { metric ->
        metric.metric to metric.dataPoints.orEmpty().associate { it.ts to it.value }
    }
    val timestamps = sortedSetOf<Long>()
    for ((name, points) in values) {
        if (name != "memory" || memTotal > 0) timestamps.addAll(points.keys)
    }
    return timestamps.map { ts ->
        fun point(name: String) = values[name]?.get(ts)
        LoadRecord(
            timeMillis = ts,
            cpu = point("cpu"),
            ramPercent = if (memTotal > 0) point("memory")?.let { it * 100 / memTotal } else null,
            netIn = point("net_in_speed"),
            netOut = point("net_out_speed"),
            process = point("process_count"),
            connections = point("tcp_conn"),
            connectionsUdp = point("udp_conn")
        )
    }
}
