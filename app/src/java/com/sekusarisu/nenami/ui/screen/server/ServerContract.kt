package com.sekusarisu.nenami.ui.screen.server

import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.domain.model.ServerInstance
import com.sekusarisu.nenami.domain.model.dashboardUri
import com.sekusarisu.nenami.mvi.UiEffect
import com.sekusarisu.nenami.mvi.UiEvent
import com.sekusarisu.nenami.mvi.UiState

/** 服务端实例管理 — MVI 契约 */
object ServerContract {

    // ─── 实例列表 State ───
    data class ListState(
            val servers: List<ServerInstance> = emptyList(),
            val isLoading: Boolean = true
    ) : UiState

    // ─── 添加实例 State ───
    data class AddState(
            val name: String = "",
            val baseUrl: String = "https://",
            val username: String = "",
            val password: String = "",
            val isTesting: Boolean = false,
            val isSaving: Boolean = false,
            val testResult: String? = null,
            val testError: String? = null,
            val authType: AuthType = AuthType.PASSWORD,
            val pat: String = ""
    ) : UiState {
        val validAddress: Boolean
            get() = try {
                dashboardUri(baseUrl)
                true
            } catch (_: IllegalArgumentException) {
                false
            }

        fun hasCredentials() = validAddress && when (authType) {
            AuthType.GUEST -> true
            AuthType.PAT -> pat.isNotBlank()
            AuthType.PASSWORD -> username.isNotBlank() && password.isNotBlank()
        }
    }

    // ─── 事件 ───
    sealed interface ListEvent : UiEvent {
        data class SelectServer(val id: Long) : ListEvent
        data class DeleteServer(val id: Long) : ListEvent
    }

    sealed interface AddEvent : UiEvent {
        data class UpdateName(val name: String) : AddEvent
        data class UpdateBaseUrl(val url: String) : AddEvent
        data class UpdateUsername(val username: String) : AddEvent
        data class UpdatePassword(val password: String) : AddEvent
        data class UpdateAuthType(val authType: AuthType) : AddEvent
        data class UpdatePat(val pat: String) : AddEvent
        data object TestConnection : AddEvent
        data object SaveServer : AddEvent
    }

    // ─── 副作用 ───
    sealed interface ListEffect : UiEffect {
        data class ShowToast(val message: String) : ListEffect
        data object NavigateToNodeList : ListEffect
    }

    sealed interface AddEffect : UiEffect {
        data class ShowToast(val message: String) : AddEffect
        data object ServerSaved : AddEffect
        data object ServerUpdated : AddEffect
    }
}
