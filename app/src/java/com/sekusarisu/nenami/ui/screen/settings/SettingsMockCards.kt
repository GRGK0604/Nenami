package com.sekusarisu.nenami.ui.screen.settings

import androidx.compose.runtime.Composable
import com.sekusarisu.nenami.domain.model.Node
import com.sekusarisu.nenami.ui.screen.nodelist.NodeCard
import com.sekusarisu.nenami.ui.screen.nodelist.NodeListContract
import com.sekusarisu.nenami.ui.screen.nodelist.OverviewCard

private const val MIB = 1024L * 1024
private const val GIB = 1024 * MIB

private val previewNode = Node(
        uuid = "settings-jp-1",
        name = "JP-Tokyo-01",
        region = "🇯🇵",
        groups = emptyList(),
        isOnline = true,
        cpuUsage = 45.0,
        memUsed = 1536 * MIB,
        memTotal = 4 * GIB,
        swapUsed = 0,
        swapTotal = 0,
        diskUsed = 42 * GIB,
        diskTotal = 128 * GIB,
        netIn = 8 * MIB,
        netOut = 4 * MIB,
        netTotalUp = 120 * GIB,
        netTotalDown = 260 * GIB,
        uptime = 5L * 24 * 3600,
        os = "",
        cpuName = "",
        cpuCores = 4,
        load1 = 0.56,
        load5 = 0.42,
        load15 = 0.33
)

@Composable
internal fun MockOverviewCard() {
    OverviewCard(
            onlineCount = 2,
            offlineCount = 1,
            totalCount = 3,
            totalNetIn = 11 * MIB,
            totalNetOut = 10 * MIB,
            totalTrafficUp = 264 * GIB,
            totalTrafficDown = 482 * GIB,
            statusFilter = NodeListContract.StatusFilter.ALL,
            onStatusFilterSelected = {}
    )
}

@Composable
internal fun MockNodeCardPreview() {
    NodeCard(node = previewNode, onClick = {}, isExpanded = true)
}
