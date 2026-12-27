package com.sekusarisu.nenami.ui.screen.server

import android.content.Context
import cafe.adriel.voyager.core.model.screenModelScope
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.domain.model.isNezhaPat
import com.sekusarisu.nenami.domain.model.ServerInstance
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.mvi.MviViewModel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** 实例列表 ViewModel */
class ServerListViewModel(private val repository: ServerRepository, private val context: Context) :
        MviViewModel<ServerContract.ListState, ServerContract.Event, ServerContract.Effect>(
                ServerContract.ListState()
        ) {

    init {
        observeServers()
    }

    private fun observeServers() {
        repository
                .getAllFlow()
                .onEach { servers -> setState { copy(servers = servers, isLoading = false) } }
                .launchIn(screenModelScope)
    }

    override fun onEvent(event: ServerContract.Event) {
        when (event) {
            is ServerContract.Event.SelectServer -> activateServer(event.id)
            is ServerContract.Event.DeleteServer -> deleteServer(event.id)
            else -> {
                /* 其他事件在 AddServerViewModel 处理 */
            }
        }
    }

    private fun activateServer(id: Long) {
        screenModelScope.launch {
            try {
                repository.setActive(id)
                sendEffect(
                        ServerContract.Effect.ShowToast(context.getString(R.string.server_switched))
                )
                sendEffect(ServerContract.Effect.NavigateToNodeList)
            } catch (e: Exception) {
                sendEffect(
                        ServerContract.Effect.ShowToast(
                                context.getString(R.string.server_switch_failed, e.message)
                        )
                )
            }
        }
    }

    private fun deleteServer(id: Long) {
        screenModelScope.launch {
            try {
                repository.remove(id)
                sendEffect(
                        ServerContract.Effect.ShowToast(context.getString(R.string.server_deleted))
                )
            } catch (e: Exception) {
                sendEffect(
                        ServerContract.Effect.ShowToast(
                                context.getString(R.string.server_delete_failed, e.message)
                        )
                )
            }
        }
    }
}

/** 添加/编辑实例 ViewModel */
class AddServerViewModel(
        private val editServerId: Long?,
        private val repository: ServerRepository,
        private val context: Context
) :
        MviViewModel<ServerContract.AddState, ServerContract.Event, ServerContract.Effect>(
                ServerContract.AddState()
        ) {

    private var editingServer: ServerInstance? = null

    init {
        if (editServerId != null) {
            loadEditingServer(editServerId)
        }
    }

    override fun onEvent(event: ServerContract.Event) {
        when (event) {
            is ServerContract.Event.UpdateName -> setState { copy(name = event.name) }
            is ServerContract.Event.UpdateBaseUrl -> setState { copy(baseUrl = event.url) }
            is ServerContract.Event.UpdateUsername -> setState { copy(username = event.username) }
            is ServerContract.Event.UpdatePassword -> setState { copy(password = event.password) }
            is ServerContract.Event.UpdateAuthType ->
                    setState {
                        copy(
                                authType = event.authType,
                                testResult = null,
                                testError = null
                        )
                    }
            is ServerContract.Event.UpdatePat -> setState { copy(pat = event.pat) }
            is ServerContract.Event.TestConnection -> testConnection()
            is ServerContract.Event.SaveServer -> saveServer()
            else -> {
                /* 其他事件不处理 */
            }
        }
    }

    private fun ServerContract.AddState.instance() = ServerInstance(
        name = name.trim(),
        baseUrl = baseUrl.trim().trimEnd('/'),
        username = if (authType == AuthType.PASSWORD) username.trim() else "",
        password = if (authType == AuthType.PASSWORD) password else "",
        authType = authType,
        pat = pat.trim().takeIf { authType == AuthType.PAT }
    )

    private fun ServerContract.AddState.hasCredentials() = baseUrl.isNotBlank() && when (authType) {
        AuthType.GUEST -> true
        AuthType.PAT -> pat.isNotBlank()
        AuthType.PASSWORD -> username.isNotBlank() && password.isNotBlank()
    }

    private fun testConnection() {
        val state = currentState
        if (!state.hasCredentials()) return
        setState { copy(isTesting = true, testResult = null, testError = null) }
        screenModelScope.launch {
            try {
                val version = repository.testConnection(state.instance())
                val message = if (version.isNullOrBlank()) context.getString(R.string.nezha_connected)
                    else context.getString(R.string.add_server_test_success, version)
                setState { copy(isTesting = false, testResult = message) }
            } catch (e: Exception) {
                setState {
                    copy(
                        isTesting = false,
                        testError = context.getString(R.string.add_server_test_fail, e.message)
                    )
                }
            }
        }
    }

    private fun saveServer() {
        val state = currentState
        if (state.name.isBlank() || !state.hasCredentials()) {
            sendEffect(ServerContract.Effect.ShowToast(context.getString(R.string.add_server_fill_all)))
            return
        }
        if (state.authType == AuthType.PAT && !state.pat.trim().isNezhaPat()) {
            sendEffect(ServerContract.Effect.ShowToast(context.getString(R.string.invalid_nezha_pat)))
            return
        }
        setState { copy(isSaving = true) }
        screenModelScope.launch {
            try {
                val instance = state.instance()
                val original = editingServer
                if (original != null) {
                    val updated = instance.copy(
                        id = original.id, createdAt = original.createdAt, isActive = original.isActive
                    )
                    val unchanged = original.copy(name = updated.name, sessionToken = null) == updated
                    repository.update(updated.copy(sessionToken = original.sessionToken.takeIf { unchanged }))
                    sendEffect(ServerContract.Effect.ServerUpdated)
                } else {
                    repository.setActive(repository.add(instance))
                    sendEffect(ServerContract.Effect.ServerSaved)
                }
            } catch (e: Exception) {
                sendEffect(ServerContract.Effect.ShowToast(
                    context.getString(R.string.add_server_save_failed, e.message)
                ))
            } finally {
                setState { copy(isSaving = false) }
            }
        }
    }

    private fun loadEditingServer(id: Long) {
        screenModelScope.launch {
            val server = repository.getById(id) ?: return@launch
            editingServer = server
            setState {
                copy(
                        name = server.name,
                        baseUrl = server.baseUrl,
                        username = server.username,
                        password = server.password,
                        authType = server.authType,
                        pat = server.pat ?: ""
                )
            }
        }
    }
}
