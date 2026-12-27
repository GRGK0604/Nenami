package com.sekusarisu.nenami.ui.screen.client

import android.content.Context
import cafe.adriel.voyager.core.model.screenModelScope
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.repository.ClientRepository
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.mvi.MviViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ClientManagementViewModel(
        private val clientRepository: ClientRepository,
        serverRepository: ServerRepository,
        private val context: Context
) :
        MviViewModel<
                ClientManagementContract.State,
                ClientManagementContract.Event,
                ManagementEffect>(ClientManagementContract.State()) {

    private val management = ManagementSession(
        serverRepository, context, R.string.client_management_guest_unsupported, ::sendEffect
    ) {
        setState { copy(isLoading = false, isRefreshing = false, isReordering = false, error = null) }
    }

    private var loadJob: Job? = null

    init {
        loadClients()
    }

    override fun onEvent(event: ClientManagementContract.Event) {
        when (event) {
            is ClientManagementContract.Event.Refresh -> refreshIfLoaded()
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
        if (currentState.directory == null) return
        if (currentState.isLoading || currentState.isRefreshing || currentState.isReordering) return
        loadClients(refresh = true)
    }

    private fun loadClients(refresh: Boolean = false) {
        loadJob?.cancel()
        setState {
            if (refresh) copy(isRefreshing = true) else copy(isLoading = true, error = null)
        }
        loadJob = screenModelScope.launch {
            management.run(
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
            ) { session, serverId ->
                val clients = clientRepository.listClients(session)
                val groups = clients.flatMap { it.groups.values }.filter { it.isNotBlank() }.distinct().sorted()
                setState {
                    copy(
                        directory = ClientDirectory(serverId, session.baseUrl, clients),
                        groups = groups,
                        isLoading = false,
                        isRefreshing = false,
                        error = null
                    )
                }
                applyFilters()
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
            management.run(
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
            ) { session, _ ->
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
        val weights = reorderWeights(currentState.clients.map { it.uuid }, orderedUuids) ?: return
        setState { copy(isReordering = true) }
        screenModelScope.launch {
            management.run(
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
            ) { session, _ ->
                clientRepository.reorderClients(
                        session = session,
                        weights = weights
                )
                setState { copy(isReordering = false) }
                loadClients(refresh = true)
            }
        }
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
}
