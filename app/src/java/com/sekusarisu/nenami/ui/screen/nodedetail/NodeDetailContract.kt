package com.sekusarisu.nenami.ui.screen.nodedetail

import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.domain.model.LoadRecord
import com.sekusarisu.nenami.domain.model.Node
import com.sekusarisu.nenami.domain.model.PingTask
import com.sekusarisu.nenami.mvi.UiEffect
import com.sekusarisu.nenami.ui.screen.SessionRecovery
import com.sekusarisu.nenami.mvi.UiEvent
import com.sekusarisu.nenami.mvi.UiState

/** 节点详情 — MVI 契约 */
object NodeDetailContract {

    data class State(
            val isLoading: Boolean = true,
            val isRefreshing: Boolean = false,
            val node: Node? = null,
            val loadRecords: List<LoadRecord> = emptyList(),
            val pingTasks: List<PingTask> = emptyList(),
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
        data class RecoverSession(val recovery: SessionRecovery) : Effect
    }
}
