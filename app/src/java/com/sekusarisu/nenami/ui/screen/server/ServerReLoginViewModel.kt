package com.sekusarisu.nenami.ui.screen.server

import android.content.Context
import cafe.adriel.voyager.core.model.screenModelScope
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.ServerInstance
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.mvi.MviViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 失效会话重登录 ViewModel */
class ServerReLoginViewModel(
        private val serverId: Long,
        private val repository: ServerRepository,
        private val context: Context
) :
        MviViewModel<
                ServerReLoginContract.State,
                ServerReLoginContract.Event,
                ServerReLoginContract.Effect
                >(ServerReLoginContract.State()) {

    private var server: ServerInstance? = null

    init {
        loadServer()
    }

    override fun onEvent(event: ServerReLoginContract.Event) {
        when (event) {
            is ServerReLoginContract.Event.UsernameChanged ->
                    setState { copy(username = event.username) }
            is ServerReLoginContract.Event.PasswordChanged ->
                    setState { copy(password = event.password) }
            is ServerReLoginContract.Event.Submit -> submit()
        }
    }

    private fun loadServer() {
        screenModelScope.launch {
            val target = repository.getById(serverId)
            if (target == null) {
                setState {
                    copy(
                            isLoading = false,
                            error = context.getString(R.string.error_no_server_selected)
                    )
                }
                return@launch
            }

            server = target
            setState {
                copy(
                        isLoading = false,
                        serverName = target.name,
                        baseUrl = target.baseUrl,
                        username = target.username,
                        password = target.password
                )
            }
        }
    }

    private fun submit() {
        val currentServer = server
        val state = currentState
        if (currentServer == null) {
            sendEffect(
                    ServerReLoginContract.Effect.ShowToast(
                            context.getString(R.string.error_no_server_selected)
                    )
            )
            return
        }

        val username = state.username.trim()
        val password = state.password

        if (username.isBlank() || password.isBlank()) {
            sendEffect(
                    ServerReLoginContract.Effect.ShowToast(
                            context.getString(R.string.add_server_fill_required)
                    )
            )
            return
        }
        setState { copy(isSubmitting = true, error = null) }
        screenModelScope.launch {
            try {
                val target = currentServer.copy(username = username, password = password, sessionToken = null)
                repository.relogin(target)
                setState { copy(isSubmitting = false) }
                sendEffect(
                        ServerReLoginContract.Effect.ShowToast(
                                context.getString(R.string.server_relogin_success)
                        )
                )
                sendEffect(ServerReLoginContract.Effect.NavigateToNodeList)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setState {
                    copy(
                            isSubmitting = false,
                            error = context.getString(R.string.server_relogin_failed, e.message)
                    )
                }
            }
        }
    }
}
