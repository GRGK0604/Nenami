package com.sekusarisu.nenami.ui.traffic

import com.sekusarisu.nenami.domain.model.TrafficLimitUsage
import com.sekusarisu.nenami.ui.screen.nodelist.formatBytes

fun formatTrafficLimitTypeLabel(type: String): String = when (type) {
    "sum" -> "合计"
    "max" -> "较大值"
    "min" -> "较小值"
    "up" -> "上传"
    "down" -> "下载"
    else -> type
}

fun formatTrafficLimitPercent(percent: Double): String = String.format("%.0f%%", percent)

fun formatTrafficLimitDetail(usage: TrafficLimitUsage): String {
        return "${formatBytes(usage.currentUsage)} / ${formatBytes(usage.limit)} (${formatTrafficLimitPercent(usage.usagePercent)})"
}
