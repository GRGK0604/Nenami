package com.sekusarisu.nenami.ui.screen.client

import com.sekusarisu.nenami.domain.model.ManagedClientDraft
import com.sekusarisu.nenami.mvi.UiEvent
import com.sekusarisu.nenami.mvi.UiState

object ClientEditContract {

    enum class TextField {
        NAME,
        REMARK,
        PUBLIC_REMARK,
        WEIGHT
    }

    data class State(
            val isLoading: Boolean = true,
            val isSaving: Boolean = false,
            val clientName: String = "",
            val draft: ManagedClientDraft = ManagedClientDraft(),
            val error: String? = null
    ) : UiState

    sealed interface Event : UiEvent {
        data class TextChanged(val field: TextField, val value: String) : Event
        data class HiddenChanged(val value: Boolean) : Event
        data object Save : Event
        data object Retry : Event
    }
}
