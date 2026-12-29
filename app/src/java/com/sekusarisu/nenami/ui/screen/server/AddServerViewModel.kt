package com.sekusarisu.nenami.ui.screen.server

import android.content.Context
import cafe.adriel.voyager.core.model.screenModelScope
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.domain.model.isNezhaPat
import com.sekusarisu.nenami.domain.model.ServerInstance
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.mvi.MviViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** 添加/编辑实例 ViewModel */
class AddServerViewModel(
        private val editServerId: Long?,
        private val repository: ServerRepository,
        private val context: Context
) :
        MviViewModel<ServerContract.AddState, ServerContract.AddEvent, ServerContract.AddEffect>(
                ServerContract.AddState()
        ) {

    private var connectionJob: Job? = null
    private var editingServer: ServerInstance? = null

    init {
        if (editServerId != null) {
            loadEditingServer(editServerId)
        }
    }

    override fun onEvent(event: ServerContract.AddEvent) {
        when (event) {
            is ServerContract.AddEvent.UpdateName -> setState { copy(name = event.name) }
            is ServerContract.AddEvent.UpdateBaseUrl -> changeConnection { copy(baseUrl = event.url) }
            is ServerContract.AddEvent.UpdateUsername -> changeConnection { copy(username = event.username) }
            is ServerContract.AddEvent.UpdatePassword -> changeConnection { copy(password = event.password) }
            is ServerContract.AddEvent.UpdateAuthType -> changeConnection { copy(authType = event.authType) }
            is ServerContract.AddEvent.UpdatePat -> changeConnection { copy(pat = event.pat) }
            is ServerContract.AddEvent.TestConnection -> testConnection()
            is ServerContract.AddEvent.SaveServer -> saveServer()
        }
    }

    private fun changeConnection(update: ServerContract.AddState.() -> ServerContract.AddState) {
        connectionJob?.cancel()
        setState { update().copy(isTesting = false, testResult = null, testError = null) }
    }

    private fun ServerContract.AddState.instance() = ServerInstance(
        name = name.trim(),
        baseUrl = baseUrl.trim().trimEnd('/'),
        username = if (authType == AuthType.PASSWORD) username.trim() else "",
        password = if (authType == AuthType.PASSWORD) password else "",
        authType = authType,
        pat = pat.trim().takeIf { authType == AuthType.PAT }
    )

    private fun testConnection() {
        val state = currentState
        if (state.isTesting || state.isSaving || !state.hasCredentials()) return
        setState { copy(isTesting = true, testResult = null, testError = null) }
        connectionJob = screenModelScope.launch {
            try {
                val version = repository.testConnection(state.instance())
                val message = if (version.isNullOrBlank()) context.getString(R.string.nezha_connected)
                    else context.getString(R.string.add_server_test_success, version)
                setState { copy(isTesting = false, testResult = message) }
            } catch (e: CancellationException) {
                throw e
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
        if (state.isSaving || (editServerId != null && editingServer == null)) return
        if (state.name.isBlank() || !state.hasCredentials()) {
            sendEffect(ServerContract.AddEffect.ShowToast(context.getString(R.string.add_server_fill_all)))
            return
        }
        if (state.authType == AuthType.PAT && !state.pat.trim().isNezhaPat()) {
            sendEffect(ServerContract.AddEffect.ShowToast(context.getString(R.string.invalid_nezha_pat)))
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
                    sendEffect(ServerContract.AddEffect.ServerUpdated)
                } else {
                    repository.addAndActivate(instance)
                    sendEffect(ServerContract.AddEffect.ServerSaved)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                sendEffect(ServerContract.AddEffect.ShowToast(
                    context.getString(R.string.add_server_save_failed, e.message)
                ))
            } finally {
                setState { copy(isSaving = false) }
            }
        }
    }

    private fun loadEditingServer(id: Long) {
        screenModelScope.launch {
            val server = repository.getById(id)
            if (server == null) {
                sendEffect(ServerContract.AddEffect.ShowToast(context.getString(R.string.error_no_server_selected)))
                return@launch
            }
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
