package com.sekusarisu.nenami.data.repository

import com.sekusarisu.nenami.data.remote.NezhaApi
import com.sekusarisu.nenami.data.remote.dto.GroupMembership
import com.sekusarisu.nenami.data.remote.dto.ServerFrame
import com.sekusarisu.nenami.data.remote.items
import com.sekusarisu.nenami.data.remote.nezhaJson
import com.sekusarisu.nenami.domain.model.DashboardSession
import com.sekusarisu.nenami.domain.model.Node
import com.sekusarisu.nenami.domain.repository.NodeSnapshot
import java.time.Instant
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
            load1 = state.load1, load5 = state.load5, load15 = state.load15,
            virtualization = host.virtualization,
            arch = host.arch,
            processes = state.processes, tcp = state.tcp, udp = state.udp
        )
    }
    return NodeSnapshot(now, nodes)
}
