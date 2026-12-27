package com.sekusarisu.nenami.ui.screen.client

import android.content.Context
import cafe.adriel.voyager.core.model.screenModelScope
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.domain.model.ManagedClient
import com.sekusarisu.nenami.domain.model.ServerInstance
import com.sekusarisu.nenami.domain.model.DashboardSession
import com.sekusarisu.nenami.domain.repository.ClientRepository
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.mvi.MviViewModel
import com.sekusarisu.nenami.ui.screen.isSessionAuthError
import kotlinx.coroutines.launch

class ClientManagementViewModel(
        private val clientRepository: ClientRepository,
        private val serverRepository: ServerRepository,
        private val context: Context
) :
        MviViewModel<
                ClientManagementContract.State,
                ClientManagementContract.Event,
                ManagementEffect>(ClientManagementContract.State()) {

    private var hasLoadedOnce = false

    init {
        loadClients()
    }

    override fun onEvent(event: ClientManagementContract.Event) {
        when (event) {
            is ClientManagementContract.Event.Refresh -> loadClients(refresh = true)
            is ClientManagementContract.Event.Retry -> loadClients()
            is ClientManagementContract.Event.SearchChanged -> {
                setState { copy(searchQuery = event.query) }
                applyFilters()
            }
            is ClientManagementContract.Event.GroupSelected -> {
                setState { copy(selectedGroup = event.group) }
                applyFilters()
            }
            is ClientManagementContract.Event.ToggleMaskIpAddress -> {
                setState { copy(maskIpAddress = event.enabled) }
            }
            is ClientManagementContract.Event.ToggleSortMode -> toggleSortMode(event.enabled)
            is ClientManagementContract.Event.DeleteClicked -> {
                val target = currentState.clients.firstOrNull { it.uuid == event.uuid } ?: return
                setState { copy(pendingDeleteClient = target) }
            }
            is ClientManagementContract.Event.ConfirmDelete -> deletePendingClient()
            is ClientManagementContract.Event.DismissDelete -> {
                setState { copy(pendingDeleteClient = null) }
            }
            ClientManagementContract.Event.ShowInstallCommandClicked -> {
                setState { copy(showInstallGuide = true) }
            }
            ClientManagementContract.Event.DismissInstallCommand -> {
                setState { copy(showInstallGuide = false) }
            }
            is ClientManagementContract.Event.CommitReorder -> {
                commitReorder(event.orderedUuids)
            }
        }
    }

    fun refreshIfLoaded() {
        if (!hasLoadedOnce) return
        if (currentState.isLoading || currentState.isRefreshing || currentState.isReordering) return
        loadClients(refresh = true)
    }

    private fun loadClients(refresh: Boolean = false) {
        setState {
            if (refresh) copy(isRefreshing = true) else copy(isLoading = true, error = null)
        }
        screenModelScope.launch {
            withServerSession(
                onError = { e ->
                    if (refresh) {
                        setState { copy(isRefreshing = false) }
                        val message = context.getString(R.string.client_management_refresh_failed, e.message)
                        sendEffect(ManagementEffect.ShowToast(message))
                    } else {
                        val message = context.getString(R.string.client_management_load_failed, e.message)
                        setState { copy(isLoading = false, error = message) }
                    }
                }
            ) { session ->
                val clients = clientRepository.listClients(session)
                hasLoadedOnce = true
                updateClientsState(clients)
                setState {
                    if (refresh) copy(isRefreshing = false, error = null, serverBaseUrl = session.baseUrl)
                    else copy(isLoading = false, error = null, serverBaseUrl = session.baseUrl)
                }
            }
        }
    }

    private fun toggleSortMode(enabled: Boolean) {
        if (enabled &&
                        (currentState.searchQuery.isNotBlank() ||
                                currentState.selectedGroup != null)
        ) {
            sendEffect(
                    ManagementEffect.ShowToast(
                            context.getString(R.string.client_management_sort_mode_requires_all)
                    )
            )
            return
        }
        setState { copy(isSortMode = enabled) }
    }

    private fun deletePendingClient() {
        val target = currentState.pendingDeleteClient ?: return
        setState { copy(pendingDeleteClient = null) }
        screenModelScope.launch {
            withServerSession(
                    onError = { e ->
                        sendEffect(
                                ManagementEffect.ShowToast(
                                        context.getString(
                                                R.string.client_management_delete_failed,
                                                e.message
                                        )
                                )
                        )
                    }
            ) { session ->
                clientRepository.deleteClient(
                        session = session,
                        uuid = target.uuid
                )
                sendEffect(
                        ManagementEffect.ShowToast(
                                context.getString(R.string.client_management_deleted, target.name)
                        )
                )
                loadClients(refresh = true)
            }
        }
    }

    private fun commitReorder(orderedUuids: List<String>) {
        val currentClients = currentState.clients
        val currentOrder = currentClients.map { it.uuid }
        if (orderedUuids == currentOrder) return
        if (orderedUuids.size != currentClients.size) return
        if (orderedUuids.toSet() != currentOrder.toSet()) return

        val reorderedWeights =
                orderedUuids.mapIndexed { index, uuid ->
                    uuid to (orderedUuids.size - index) * 10
                }

        setState { copy(isReordering = true) }
        screenModelScope.launch {
            withServerSession(
                    onError = { e ->
                        setState { copy(isReordering = false, isSortMode = false) }
                        loadClients(refresh = true)
                        sendEffect(
                                ManagementEffect.ShowToast(
                                        context.getString(
                                                R.string.client_management_reorder_failed,
                                                e.message
                                        )
                                )
                        )
                    }
            ) { session ->
                clientRepository.reorderClients(
                        session = session,
                        weights = reorderedWeights.toMap()
                )
                setState { copy(isReordering = false) }
                loadClients(refresh = true)
            }
        }
    }

    private fun updateClientsState(clients: List<ManagedClient>) {
        val groups = clients.flatMap { it.groups.values }.filter { it.isNotBlank() }.distinct().sorted()
        setState { copy(clients = clients, groups = groups) }
        applyFilters()
    }

    private fun applyFilters() {
        val state = currentState
        val query = state.searchQuery.trim().lowercase()
        val filtered =
                state.clients.filter { client ->
                    val matchesSearch =
                            query.isBlank() ||
                                    client.name.lowercase().contains(query) ||
                                    client.group.lowercase().contains(query) ||
                                    client.region.lowercase().contains(query) ||
                                    client.os.lowercase().contains(query) ||
                                    client.cpuName.lowercase().contains(query) ||
                                    client.remark.lowercase().contains(query)
                    val matchesGroup =
                            state.selectedGroup == null || state.selectedGroup in client.groups.values
                    matchesSearch && matchesGroup
                }
        setState { copy(filteredClients = filtered) }
    }

    private suspend fun withServerSession(
        onError: (Throwable) -> Unit,
        block: suspend (DashboardSession) -> Unit
    ) {
        var server: ServerInstance? = null
        try {
            server = serverRepository.getActive()
                ?: throw Exception(context.getString(R.string.error_no_server_selected))
            if (server.authType == AuthType.GUEST) {
                throw IllegalStateException(context.getString(R.string.client_management_guest_unsupported))
            }
            block(serverRepository.ensureSession(server))
        } catch (e: Exception) {
            if (server != null && handleSessionExpired(server, e)) return
            onError(e)
        }
    }

    private fun handleSessionExpired(server: ServerInstance, error: Throwable): Boolean {
        if (!error.isSessionAuthError()) return false
        if (server.authType == AuthType.GUEST) return false
        setState { copy(isLoading = false, isRefreshing = false, isReordering = false, error = null) }
        sendEffect(
                ManagementEffect.ShowToast(
                        error.message ?: context.getString(R.string.error_no_session)
                )
        )
        if (server.authType == AuthType.PAT) {
            sendEffect(ManagementEffect.NavigateToServerEdit(server.id))
        } else {
            sendEffect(
                    ManagementEffect.NavigateToServerRelogin(
                            serverId = server.id,
                    )
            )
        }
        return true
    }
}
