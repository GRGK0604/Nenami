package com.sekusarisu.nenami.ui.screen.client

import com.sekusarisu.nenami.domain.model.ManagedClient
import com.sekusarisu.nenami.mvi.UiEvent
import com.sekusarisu.nenami.mvi.UiState

// 每次成功刷新都产生一个新快照，即使服务器列表未变，监测任务也可能已变。
class ClientDirectory(val serverId: Long, val baseUrl: String, val clients: List<ManagedClient>)

internal fun ManagedClient.matchesSearch(query: String): Boolean =
    query.isBlank() || name.contains(query, ignoreCase = true) || group.contains(query, ignoreCase = true) ||
        region.contains(query, ignoreCase = true) || os.contains(query, ignoreCase = true) ||
        remark.contains(query, ignoreCase = true)

object ClientManagementContract {

    data class State(
            val isLoading: Boolean = true,
            val isRefreshing: Boolean = false,
            val isReordering: Boolean = false,
            val directory: ClientDirectory? = null,
            val filteredClients: List<ManagedClient> = emptyList(),
            val searchQuery: String = "",
            val groups: List<String> = emptyList(),
            val selectedGroup: String? = null,
            val maskIpAddress: Boolean = true,
            val isSortMode: Boolean = false,
            val showInstallGuide: Boolean = false,
            val pendingDeleteClient: ManagedClient? = null,
            val error: String? = null
    ) : UiState {
        val clients get() = directory?.clients.orEmpty()
    }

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
