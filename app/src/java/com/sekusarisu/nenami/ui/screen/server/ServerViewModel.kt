package com.sekusarisu.nenami.ui.screen.server

import android.content.Context
import cafe.adriel.voyager.core.model.screenModelScope
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.mvi.MviViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** 实例列表 ViewModel */
class ServerListViewModel(private val repository: ServerRepository, private val context: Context) :
        MviViewModel<ServerContract.ListState, ServerContract.ListEvent, ServerContract.ListEffect>(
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

    override fun onEvent(event: ServerContract.ListEvent) {
        when (event) {
            is ServerContract.ListEvent.SelectServer -> activateServer(event.id)
            is ServerContract.ListEvent.DeleteServer -> deleteServer(event.id)
        }
    }

    private fun activateServer(id: Long) {
        screenModelScope.launch {
            try {
                repository.setActive(id)
                sendEffect(
                        ServerContract.ListEffect.ShowToast(context.getString(R.string.server_switched))
                )
                sendEffect(ServerContract.ListEffect.NavigateToNodeList)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                sendEffect(
                        ServerContract.ListEffect.ShowToast(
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
                        ServerContract.ListEffect.ShowToast(context.getString(R.string.server_deleted))
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                sendEffect(
                        ServerContract.ListEffect.ShowToast(
                                context.getString(R.string.server_delete_failed, e.message)
                        )
                )
            }
        }
    }
}
