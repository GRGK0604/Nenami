package com.sekusarisu.nenami.ui.screen.nodelist

import android.content.Context
import cafe.adriel.voyager.core.model.screenModelScope
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.domain.model.Node
import com.sekusarisu.nenami.domain.repository.NodeRepository
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.mvi.MviViewModel
import com.sekusarisu.nenami.ui.screen.isSessionAuthError
import com.sekusarisu.nenami.domain.model.ServerInstance
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class NodeListViewModel(
    private val nodeRepository: NodeRepository,
    private val serverRepository: ServerRepository,
    private val context: Context
) : MviViewModel<NodeListContract.State, NodeListContract.Event, NodeListContract.Effect>(
    NodeListContract.State()
) {
    private var stream: Job? = null

    fun onScreenStarted() {
        if (stream == null) loadNodes()
    }

    fun onScreenStopped() {
        stream?.cancel()
        stream = null
    }

    override fun onEvent(event: NodeListContract.Event) {
        when (event) {
            is NodeListContract.Event.SearchQueryChanged -> {
                setState { copy(searchQuery = event.query) }
            }
            is NodeListContract.Event.GroupSelected -> {
                setState { copy(selectedGroup = event.group) }
            }
            is NodeListContract.Event.StatusFilterSelected -> {
                setState { copy(statusFilter = event.filter) }
            }
            is NodeListContract.Event.Refresh -> loadNodes(refresh = true)
            is NodeListContract.Event.Retry -> loadNodes()
            is NodeListContract.Event.NodeClicked -> {
                sendEffect(NodeListContract.Effect.NavigateToNodeDetail(event.uuid))
            }
            is NodeListContract.Event.ManageClientsClicked -> {
                sendEffect(NodeListContract.Effect.NavigateToClientManagement)
            }
        }
    }

    private fun loadNodes(refresh: Boolean = false) {
        stream?.cancel()
        setState { copy(isLoading = !refresh && nodes.isEmpty(), isRefreshing = refresh, error = null) }
        stream = screenModelScope.launch {
            var server: ServerInstance? = null
            try {
                server = serverRepository.getActive()
                    ?: error(context.getString(R.string.error_no_server_selected))
                setState { copy(serverName = server.name) }
                val session = serverRepository.ensureSession(server)
                nodeRepository.observeNodes(session).collect { updateNodesState(it.nodes) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (currentState.isRefreshing && !e.isSessionAuthError()) {
                    setState { copy(isRefreshing = false) }
                    val failure = context.getString(R.string.node_refresh_failed, e.message)
                    sendEffect(NodeListContract.Effect.ShowToast(failure))
                    return@launch
                }
                val message = context.getString(R.string.node_load_failed, e.message)
                setState { copy(isLoading = false, isRefreshing = false, error = message) }
                if (server != null && e.isSessionAuthError()) {
                    when (server.authType) {
                        AuthType.PAT -> sendEffect(NodeListContract.Effect.NavigateToServerEdit(server.id))
                        AuthType.PASSWORD -> sendEffect(NodeListContract.Effect.NavigateToServerRelogin(server.id))
                        AuthType.GUEST -> return@launch
                    }
                    sendEffect(NodeListContract.Effect.ShowToast(message))
                }
            }
        }
    }

    private fun updateNodesState(nodes: List<Node>) {
        val groups = nodes.flatMap { it.groups }.filter { it.isNotBlank() }.distinct().sorted()
        val onlineNodes = nodes.filter { it.isOnline }
        val onlineCount = onlineNodes.size
        val offlineCount = nodes.size - onlineCount

        setState {
            copy(
                    isLoading = false,
                    isRefreshing = false,
                    error = null,
                    selectedGroup = selectedGroup?.takeIf { it in groups },
                    nodes = nodes,
                    groups = groups,
                    onlineCount = onlineCount,
                    offlineCount = offlineCount,
                    totalCount = nodes.size,
                    totalNetIn = onlineNodes.sumOf { it.netIn },
                    totalNetOut = onlineNodes.sumOf { it.netOut },
                    totalTrafficUp = onlineNodes.sumOf { it.netTotalUp },
                    totalTrafficDown = onlineNodes.sumOf { it.netTotalDown }
            )
        }
    }
}
