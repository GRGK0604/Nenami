package com.sekusarisu.nenami.ui.screen.client

import com.sekusarisu.nenami.domain.model.AdminPingTask
import com.sekusarisu.nenami.domain.model.AdminPingTaskDraft
import com.sekusarisu.nenami.domain.model.ManagedClient
import com.sekusarisu.nenami.domain.model.PingTaskType
import com.sekusarisu.nenami.mvi.UiEvent
import com.sekusarisu.nenami.mvi.UiState

object PingTaskManagementContract {

    data class State(
        val isLoading: Boolean = false,
        val isRefreshing: Boolean = false,
        val isSaving: Boolean = false,
        val isReordering: Boolean = false,
        val tasks: List<AdminPingTask> = emptyList(),
        val filteredTasks: List<AdminPingTask> = emptyList(),
        val clients: List<ManagedClient> = emptyList(),
        val filteredClients: List<ManagedClient> = emptyList(),
        val searchQuery: String = "",
        val selectedType: PingTaskType? = null,
        val isSortMode: Boolean = false,
        val currentView: ContentView = ContentView.TASKS,
        val editor: EditorState? = null,
        val serverBindingEditor: ServerBindingEditorState? = null,
        val pendingDeleteTask: AdminPingTask? = null,
        val error: String? = null
    ) : UiState

    enum class ContentView {
        TASKS,
        SERVERS
    }

    data class EditorState(
        val mode: EditorMode,
        val taskId: String? = null,
        val draft: AdminPingTaskDraft = AdminPingTaskDraft()
    )

    data class ServerBindingEditorState(
        val client: ManagedClient,
        val selectedTaskIds: Set<String> = emptySet()
    )

    enum class EditorMode {
        CREATE,
        EDIT
    }

    sealed interface Event : UiEvent {
        data object EnsureLoaded : Event
        data object Refresh : Event
        data object Retry : Event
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
