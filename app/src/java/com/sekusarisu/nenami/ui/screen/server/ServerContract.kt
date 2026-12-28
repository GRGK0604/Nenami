package com.sekusarisu.nenami.ui.screen.server

import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.domain.model.ServerInstance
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
        fun hasCredentials() = baseUrl.isNotBlank() && when (authType) {
            AuthType.GUEST -> true
            AuthType.PAT -> pat.isNotBlank()
            AuthType.PASSWORD -> username.isNotBlank() && password.isNotBlank()
        }
    }

    // ─── 事件 ───
    sealed interface Event : UiEvent {
        // 列表事件
        data class SelectServer(val id: Long) : Event
        data class DeleteServer(val id: Long) : Event

        // 添加实例事件
        data class UpdateName(val name: String) : Event
        data class UpdateBaseUrl(val url: String) : Event
        data class UpdateUsername(val username: String) : Event
        data class UpdatePassword(val password: String) : Event
        data class UpdateAuthType(val authType: AuthType) : Event
        data class UpdatePat(val pat: String) : Event
        data object TestConnection : Event
        data object SaveServer : Event
    }

    // ─── 副作用 ───
    sealed interface Effect : UiEffect {
        data class ShowToast(val message: String) : Effect
        data object ServerSaved : Effect
        data object ServerUpdated : Effect
        data object NavigateToNodeList : Effect
    }
}
