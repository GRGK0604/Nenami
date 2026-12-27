package com.sekusarisu.nenami.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ServerFrame(val now: Long, val servers: List<StreamServer> = emptyList())

@Serializable
internal data class StreamServer(
    val id: ULong,
    val name: String = "",
    @SerialName("display_index") val displayIndex: Int = 0,
    @SerialName("last_active") val lastActive: String? = null,
    @SerialName("country_code") val countryCode: String = "",
    val host: Host = Host(),
    val state: HostState = HostState()
)

@Serializable
internal data class Host(
    val platform: String = "",
    @SerialName("platform_version") val platformVersion: String = "",
    val cpu: List<String> = emptyList(),
    @SerialName("mem_total") val memTotal: Long = 0,
    @SerialName("disk_total") val diskTotal: Long = 0,
    @SerialName("swap_total") val swapTotal: Long = 0,
    val arch: String = "",
    val virtualization: String = "",
    val version: String = ""
) {
    val os get() = "$platform $platformVersion".trim()
}

@Serializable
internal data class HostState(
    val cpu: Double = 0.0,
    @SerialName("mem_used") val memUsed: Long = 0,
    @SerialName("swap_used") val swapUsed: Long = 0,
    @SerialName("disk_used") val diskUsed: Long = 0,
    @SerialName("net_in_transfer") val netInTransfer: Long = 0,
    @SerialName("net_out_transfer") val netOutTransfer: Long = 0,
    @SerialName("net_in_speed") val netInSpeed: Long = 0,
    @SerialName("net_out_speed") val netOutSpeed: Long = 0,
    val uptime: Long = 0,
    @SerialName("load_1") val load1: Double = 0.0,
    @SerialName("load_5") val load5: Double = 0.0,
    @SerialName("load_15") val load15: Double = 0.0,
    @SerialName("tcp_conn_count") val tcp: Int = 0,
    @SerialName("udp_conn_count") val udp: Int = 0,
    @SerialName("process_count") val processes: Int = 0
)

@Serializable
internal data class GroupMembership(val group: ServerGroup, val servers: List<ULong>?)

@Serializable
internal data class ServerGroup(val id: ULong, val name: String)

@Serializable
internal data class MetricSeries(
    @SerialName("server_id") val serverId: ULong,
    val metric: String,
    @SerialName("data_points") val dataPoints: List<MetricPoint>?
)

@Serializable
internal data class MetricPoint(val ts: Long, val value: Double)

@Serializable
internal data class ServiceSeries(
    @SerialName("server_id") val serverId: ULong,
    @SerialName("monitor_id") val monitorId: ULong,
    @SerialName("monitor_name") val monitorName: String,
    @SerialName("created_at") val createdAt: List<Long>,
    @SerialName("avg_delay") val avgDelay: List<Double>
)
