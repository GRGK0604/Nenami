package com.sekusarisu.nenami.ui.screen.client

import com.sekusarisu.nenami.domain.model.AdminPingTask
import com.sekusarisu.nenami.domain.model.AdminPingTaskDraft
import com.sekusarisu.nenami.domain.model.ManagedClient
import com.sekusarisu.nenami.domain.model.PingTaskType
import com.sekusarisu.nenami.domain.model.toDraft
import com.sekusarisu.nenami.mvi.UiEvent
import com.sekusarisu.nenami.mvi.UiState

object PingTaskManagementContract {

    data class State(
        val isLoading: Boolean = true,
        val isRefreshing: Boolean = false,
        val isSaving: Boolean = false,
        val isReordering: Boolean = false,
        val tasks: List<AdminPingTask> = emptyList(),
        val filteredTasks: List<AdminPingTask> = emptyList(),
        val directory: ClientDirectory? = null,
        val filteredClients: List<ManagedClient> = emptyList(),
        val searchQuery: String = "",
        val selectedType: PingTaskType? = null,
        val isSortMode: Boolean = false,
        val currentView: ContentView = ContentView.TASKS,
        val editor: EditorState? = null,
        val serverBindingEditor: ServerBindingEditorState? = null,
        val pendingDeleteTask: AdminPingTask? = null,
        val error: String? = null
    ) : UiState {
        val clients get() = directory?.clients.orEmpty()
    }

    enum class ContentView {
        TASKS,
        SERVERS
    }

    data class EditorState(
        val original: AdminPingTask? = null,
        val draft: AdminPingTaskDraft = original?.toDraft() ?: AdminPingTaskDraft()
    ) {
        fun toggleClient(uuid: String): EditorState {
            if (uuid in original?.groupMembers.orEmpty()) return this
            return copy(draft = draft.copy(selectedClientUuids = draft.selectedClientUuids.toggle(uuid)))
        }
    }

    data class ServerBindingEditorState(
        val client: ManagedClient,
        val selectedTaskIds: Set<String>
    ) {
        fun toggleTask(task: AdminPingTask): ServerBindingEditorState {
            if (client.uuid in task.groupMembers) return this
            return copy(selectedTaskIds = selectedTaskIds.toggle(task.id))
        }

        fun changes(tasks: List<AdminPingTask>): List<AdminPingTask> = tasks.mapNotNull { task ->
            val selected = task.id in selectedTaskIds
            if (selected == (client.uuid in task.clients)) return@mapNotNull null
            val clients = if (selected) task.clients + client.uuid else task.clients - client.uuid
            task.copy(clients = clients)
        }
    }

    sealed interface Event : UiEvent {
        data class SearchChanged(val query: String) : Event
        data class ViewChanged(val view: ContentView) : Event
        data class TypeFilterChanged(val type: PingTaskType?) : Event
        data class ToggleSortMode(val enabled: Boolean) : Event
        data object AddClicked : Event
        data class EditClicked(val id: String) : Event
        data object DismissEditor : Event
        data class EditorNameChanged(val value: String) : Event
        data class EditorTargetChanged(val value: String) : Event
        data class EditorTypeChanged(val value: PingTaskType) : Event
        data class EditorIntervalChanged(val value: String) : Event
        data class ToggleEditorClient(val uuid: String) : Event
        data object SaveEditor : Event
        data class DeleteClicked(val id: String) : Event
        data object DismissDelete : Event
        data object ConfirmDelete : Event
        data class EditServerBindingClicked(val uuid: String) : Event
        data class ToggleServerTask(val id: String) : Event
        data object DismissServerBinding : Event
        data object SaveServerBinding : Event
        data class CommitReorder(val orderedIds: List<String>) : Event
    }
}

private fun Set<String>.toggle(id: String) = if (id in this) this - id else this + id
