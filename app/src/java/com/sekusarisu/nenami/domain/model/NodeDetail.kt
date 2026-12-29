package com.sekusarisu.nenami.domain.model

// 各项指标可能独立缺失，null 表示该时间点没有上报，不能当作 0。
data class LoadRecord(
    val timeMillis: Long,
    val cpu: Double?,
    val ramPercent: Double?,
    val netIn: Double?,
    val netOut: Double?,
    val process: Double?,
    val connections: Double?,
    val connectionsUdp: Double?
)

data class PingRecord(val timeMillis: Long, val value: Double)

data class PingTask(val id: String, val name: String, val points: List<PingRecord>)
