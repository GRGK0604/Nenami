package com.sekusarisu.nenami.ui.screen.terminal

import com.sekusarisu.nenami.data.local.preferences.UserPreferencesRepository
import com.sekusarisu.nenami.mvi.UiEffect
import com.sekusarisu.nenami.mvi.UiEvent
import com.sekusarisu.nenami.mvi.UiState

/** SSH 终端 — MVI 契约 */
object SshTerminalContract {

    data class State(
            val isConnecting: Boolean = true,
            val isConnected: Boolean = false,
            val error: String? = null,
            val fontSize: Int = UserPreferencesRepository.DEFAULT_TERMINAL_FONT_SIZE,
            val ctrlActive: Boolean = false,
            val altActive: Boolean = false,
            val fnMode: Boolean = false
    ) : UiState

    sealed interface Event : UiEvent {
        data class FontSizeChanged(val delta: Int) : Event
        data object ToggleCtrl : Event
        data object ToggleAlt : Event
        data object ToggleFn : Event
    }

    sealed interface Effect : UiEffect {
        data class ShowToast(val message: String) : Effect
        data object NavigateBack : Effect
    }
}
