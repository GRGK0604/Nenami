package com.sekusarisu.nenami.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class Node(
        val uuid: String,
        val name: String,
        val region: String, // emoji 旗帜
        val groups: List<String>,
        val isOnline: Boolean,
        val cpuUsage: Double, // %
        val memUsed: Long, // bytes
        val memTotal: Long,
        val swapUsed: Long,
        val swapTotal: Long,
        val diskUsed: Long,
        val diskTotal: Long,
        val netIn: Long, // bytes/s
        val netOut: Long,
        val netTotalUp: Long, // total bytes
        val netTotalDown: Long,
        val uptime: Long, // seconds
        val os: String,
        val cpuName: String,
        val cpuCores: Int,
        val load1: Double,
        val load5: Double,
        val load15: Double,
        val processes: Int = 0,
        val tcp: Int = 0,
        val udp: Int = 0,
        val virtualization: String = "",
        val arch: String = ""
)
