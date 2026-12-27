package com.sekusarisu.nenami.ui.screen.nodedetail

import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.domain.model.Node
import com.sekusarisu.nenami.domain.model.PingTask
import com.sekusarisu.nenami.mvi.UiEffect
import com.sekusarisu.nenami.mvi.UiEvent
import com.sekusarisu.nenami.mvi.UiState

/** 节点详情 — MVI 契约 */
object NodeDetailContract {

    data class LoadChartData(
            val timestamps: List<Long> = emptyList(),
            val cpuSeries: List<Double> = emptyList(),
            val ramSeries: List<Double> = emptyList(),
            val netInSeries: List<Double> = emptyList(),
            val netOutSeries: List<Double> = emptyList(),
            val tcpSeries: List<Int> = emptyList(),
            val udpSeries: List<Int> = emptyList(),
            val processSeries: List<Double> = emptyList()
    )

    data class PingChartData(
            val values: List<Double> = emptyList(),
            val timestamps: List<Long> = emptyList()
    )

    data class State(
            val isLoading: Boolean = true,
            val node: Node? = null,
            val loadChartData: LoadChartData = LoadChartData(),
            val realtimeLoadChartData: LoadChartData = LoadChartData(),
            val pingTasks: List<PingTask> = emptyList(),
            val pingChartByTaskId: Map<String, PingChartData> = emptyMap(),
            val selectedLoadHours: Int = 0,
            val selectedPingHours: Int = 1,
            val isLoadRecordsLoading: Boolean = false,
            val isPingRecordsLoading: Boolean = false,
            val error: String? = null,
            val authType: AuthType = AuthType.PASSWORD
    ) : UiState

    sealed interface Event : UiEvent {
        data object Refresh : Event
        data object Retry : Event
        data class LoadHoursChanged(val hours: Int) : Event
        data class PingHoursChanged(val hours: Int) : Event
    }

    sealed interface Effect : UiEffect {
        data class ShowToast(val message: String) : Effect
        data class NavigateToServerRelogin(val serverId: Long) : Effect
        data class NavigateToServerEdit(val serverId: Long) : Effect
    }
}
