package com.sekusarisu.nenami.domain.model

data class LoadRecord(
        val timeMillis: Long,
        val cpu: Double, // %
        val ramPercent: Double, // 已用/总量 百分比
        val netIn: Long, // bytes/s
        val netOut: Long, // bytes/s
        val process: Int,
        val connections: Int,
        val connectionsUdp: Int = 0
)

data class PingRecord(
        val taskId: String,
        val timeMillis: Long,
        val value: Double // ms
)

data class PingTask(
        val id: String,
        val name: String,
        val latest: Double
)

data class PingHistory(val tasks: List<PingTask>, val records: List<PingRecord>)
