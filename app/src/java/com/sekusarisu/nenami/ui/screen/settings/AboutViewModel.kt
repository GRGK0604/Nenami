package com.sekusarisu.nenami.ui.screen.settings

import androidx.annotation.StringRes
import cafe.adriel.voyager.core.model.screenModelScope
import com.sekusarisu.nenami.BuildConfig
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.data.remote.UpdateCheckService
import com.sekusarisu.nenami.data.remote.dto.UpdateInfoDto
import com.sekusarisu.nenami.mvi.MviViewModel
import com.sekusarisu.nenami.mvi.UiEffect
import com.sekusarisu.nenami.mvi.UiEvent
import com.sekusarisu.nenami.mvi.UiState
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

data class AboutState(
        val isCheckingUpdate: Boolean = false,
        val updateInfo: UpdateInfoDto? = null,
        val showUpdateDialog: Boolean = false
) : UiState

sealed interface AboutEvent : UiEvent {
    data object CheckForUpdate : AboutEvent
    data object DismissUpdateDialog : AboutEvent
}

sealed interface AboutEffect : UiEffect {
    data class ShowToast(@param:StringRes val messageRes: Int) : AboutEffect
}

class AboutViewModel(
        private val updateCheckService: UpdateCheckService
) : MviViewModel<AboutState, AboutEvent, AboutEffect>(AboutState()) {

    init {
        updateCheckService.latestUpdate
                .onEach { info ->
                    if (info != null) {
                        setState { copy(updateInfo = info, showUpdateDialog = true) }
                    }
                }
                .launchIn(screenModelScope)
    }

    override fun onEvent(event: AboutEvent) {
        when (event) {
            is AboutEvent.CheckForUpdate -> checkUpdate()
            is AboutEvent.DismissUpdateDialog -> {
                setState { copy(showUpdateDialog = false) }
            }
        }
    }

    private fun checkUpdate() {
        setState { copy(isCheckingUpdate = true) }
        screenModelScope.launch {
            val info = updateCheckService.checkForUpdate()
            if (info == null) {
                setState { copy(isCheckingUpdate = false) }
                sendEffect(AboutEffect.ShowToast(R.string.update_check_failed))
            } else if (info.versionCode > BuildConfig.VERSION_CODE) {
                setState {
                    copy(
                            isCheckingUpdate = false,
                            updateInfo = info,
                            showUpdateDialog = true
                    )
                }
            } else {
                setState { copy(isCheckingUpdate = false) }
                sendEffect(AboutEffect.ShowToast(R.string.update_already_latest))
            }
        }
    }
}
