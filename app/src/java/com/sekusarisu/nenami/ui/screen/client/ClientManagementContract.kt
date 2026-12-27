package com.sekusarisu.nenami.ui.screen.client

import com.sekusarisu.nenami.domain.model.ManagedClient
import com.sekusarisu.nenami.mvi.UiEffect
import com.sekusarisu.nenami.mvi.UiEvent
import com.sekusarisu.nenami.mvi.UiState

object ClientManagementContract {

    data class State(
            val isLoading: Boolean = true,
            val isRefreshing: Boolean = false,
            val isReordering: Boolean = false,
            val clients: List<ManagedClient> = emptyList(),
            val filteredClients: List<ManagedClient> = emptyList(),
            val searchQuery: String = "",
            val groups: List<String> = emptyList(),
            val selectedGroup: String? = null,
            val maskIpAddress: Boolean = true,
            val isSortMode: Boolean = false,
            val showInstallGuide: Boolean = false,
            val pendingDeleteClient: ManagedClient? = null,
            val error: String? = null,
            val serverBaseUrl: String = ""
    ) : UiState

    sealed interface Event : UiEvent {
        data object Refresh : Event
        data object Retry : Event
        data class SearchChanged(val query: String) : Event
        data class GroupSelected(val group: String?) : Event
        data class ToggleMaskIpAddress(val enabled: Boolean) : Event
        data class ToggleSortMode(val enabled: Boolean) : Event
        data class DeleteClicked(val uuid: String) : Event
        data object ConfirmDelete : Event
        data object DismissDelete : Event
        data object ShowInstallCommandClicked : Event
        data object DismissInstallCommand : Event
        data class CommitReorder(val orderedUuids: List<String>) : Event
    }
}

sealed interface ManagementEffect : UiEffect {
    data class ShowToast(val message: String) : ManagementEffect
    data class NavigateToServerRelogin(val serverId: Long) : ManagementEffect
    data class NavigateToServerEdit(val serverId: Long) : ManagementEffect
}
