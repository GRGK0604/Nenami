package com.sekusarisu.nenami.ui.screen.client

import android.content.Context
import cafe.adriel.voyager.core.model.screenModelScope
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.applyTo
import com.sekusarisu.nenami.domain.model.AdminPingTaskDraft
import com.sekusarisu.nenami.domain.model.DashboardSession
import com.sekusarisu.nenami.ui.screen.client.PingTaskManagementContract.Event
import com.sekusarisu.nenami.ui.screen.client.PingTaskManagementContract.EditorState
import com.sekusarisu.nenami.ui.screen.client.PingTaskManagementContract.ServerBindingEditorState
import com.sekusarisu.nenami.domain.repository.PingTaskRepository
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.mvi.MviViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class PingTaskManagementViewModel(
    private val pingTaskRepository: PingTaskRepository,
    serverRepository: ServerRepository,
    private val context: Context
) :
    MviViewModel<
        PingTaskManagementContract.State,
        PingTaskManagementContract.Event,
        ManagementEffect
    >(PingTaskManagementContract.State()) {

    private val management = ManagementSession(
        serverRepository, context, R.string.ping_task_management_guest_unsupported, ::sendEffect
    ) {
        setState { copy(isLoading = false, isRefreshing = false, isReordering = false, isSaving = false, error = null) }
    }

    private var loadJob: Job? = null
    private var requestedDirectory: ClientDirectory? = null

    override fun onEvent(event: Event) {
        if (currentState.isSaving || currentState.isReordering) return
        when (event) {
            is Event.SearchChanged -> {
                setState { copy(searchQuery = event.query) }
                applyFilters()
            }
            is Event.ViewChanged -> {
                val showTasks = event.view == PingTaskManagementContract.ContentView.TASKS
                setState { copy(currentView = event.view, isSortMode = showTasks && isSortMode) }
                applyFilters()
            }
            is Event.TypeFilterChanged -> {
                setState { copy(selectedType = event.type) }
                applyFilters()
            }
            is Event.ToggleSortMode -> toggleSortMode(event.enabled)
            is Event.AddClicked -> setState { copy(editor = EditorState()) }
            is Event.EditClicked -> {
                val task = currentState.tasks.find { it.id == event.id } ?: return
                setState { copy(editor = EditorState(task)) }
            }
            is Event.DismissEditor -> setState { copy(editor = null) }
            is Event.EditorNameChanged -> updateDraft { copy(name = event.value) }
            is Event.EditorTargetChanged -> updateDraft { copy(target = event.value) }
            is Event.EditorTypeChanged -> updateDraft { copy(type = event.value) }
            is Event.EditorIntervalChanged -> updateDraft { copy(interval = event.value) }
            is Event.ToggleEditorClient -> setState { copy(editor = editor?.toggleClient(event.uuid)) }
            is Event.SaveEditor -> saveEditor()
            is Event.DeleteClicked -> {
                setState { copy(pendingDeleteTask = tasks.find { it.id == event.id }) }
            }
            is Event.DismissDelete -> setState { copy(pendingDeleteTask = null) }
            is Event.ConfirmDelete -> deletePendingTask()
            is Event.EditServerBindingClicked -> openServerBindingEditor(event.uuid)
            is Event.ToggleServerTask -> {
                val task = currentState.tasks.find { it.id == event.id } ?: return
                setState { copy(serverBindingEditor = serverBindingEditor?.toggleTask(task)) }
            }
            is Event.DismissServerBinding -> setState { copy(serverBindingEditor = null) }
            is Event.SaveServerBinding -> saveServerBinding()
            is Event.CommitReorder -> commitReorder(event.orderedIds)
        }
    }

    fun showDirectory(directory: ClientDirectory) {
        if (directory !== requestedDirectory) loadTasks(directory)
    }

    private fun reloadTasks() {
        requestedDirectory?.let { loadTasks(it) }
    }

    private fun loadTasks(directory: ClientDirectory) {
        loadJob?.cancel()
        requestedDirectory = directory
        val previous = currentState.directory
        val refresh = previous?.serverId == directory.serverId && previous.baseUrl == directory.baseUrl
        setState {
            if (refresh) copy(isRefreshing = true)
            else PingTaskManagementContract.State(isLoading = true)
        }
        loadJob = screenModelScope.launch {
            management.run(
                directory = directory,
                onError = { e ->
                    if (refresh) {
                        setState { copy(isRefreshing = false) }
                        val message = context.getString(R.string.ping_task_management_refresh_failed, e.message)
                        sendEffect(ManagementEffect.ShowToast(message))
                    } else {
                        val message = context.getString(R.string.ping_task_management_load_failed, e.message)
                        setState { copy(isLoading = false, error = message) }
                    }
                }
            ) { session, _ ->
                val tasks = pingTaskRepository.listPingTasks(session, directory.clients)
                setState {
                    copy(directory = directory, tasks = tasks, isLoading = false, isRefreshing = false, error = null)
                }
                applyFilters()
            }
        }
    }

    private fun openServerBindingEditor(uuid: String) {
        val client = currentState.clients.find { it.uuid == uuid } ?: return
        val selected = currentState.tasks.mapNotNullTo(mutableSetOf()) { task ->
            task.id.takeIf { uuid in task.clients }
        }
        setState { copy(serverBindingEditor = ServerBindingEditorState(client, selected)) }
    }

    private fun toggleSortMode(enabled: Boolean) {
        if (enabled && (currentState.searchQuery.isNotBlank() || currentState.selectedType != null)) {
            sendEffect(
                ManagementEffect.ShowToast(
                    context.getString(R.string.ping_task_management_sort_mode_requires_all)
                )
            )
            return
        }
        setState { copy(isSortMode = enabled) }
    }

    private fun updateDraft(change: AdminPingTaskDraft.() -> AdminPingTaskDraft) {
        val editor = currentState.editor ?: return
        setState { copy(editor = editor.copy(draft = editor.draft.change())) }
    }

    private fun saveEditor() {
        val state = currentState
        val editor = state.editor ?: return
        val original = editor.original
        saveChange(R.string.ping_task_management_save_failed) { session ->
            if (original == null) {
                pingTaskRepository.addPingTask(session, editor.draft)
                context.getString(R.string.ping_task_management_created)
            } else {
                val updated = editor.draft.applyTo(original)
                pingTaskRepository.updatePingTasks(session, state.tasks, listOf(updated))
                context.getString(R.string.ping_task_management_saved)
            }
        }
    }

    private fun deletePendingTask() {
        val target = currentState.pendingDeleteTask ?: return
        saveChange(R.string.ping_task_management_delete_failed) { session ->
            pingTaskRepository.deletePingTasks(session, listOf(target.id))
            context.getString(R.string.management_deleted, target.name)
        }
    }

    private fun saveServerBinding() {
        val state = currentState
        val editor = state.serverBindingEditor ?: return
        val changes = editor.changes(state.tasks)
        if (changes.isEmpty()) {
            setState { copy(serverBindingEditor = null) }
            return
        }
        saveChange(R.string.ping_task_management_server_binding_save_failed) { session ->
            pingTaskRepository.updatePingTasks(session, state.tasks, changes)
            context.getString(
                R.string.ping_task_management_server_binding_saved, editor.client.name.ifBlank { editor.client.uuid }
            )
        }
    }

    private fun saveChange(errorMessage: Int, change: suspend (DashboardSession) -> String) {
        val directory = currentState.directory ?: return
        setState { copy(isSaving = true, pendingDeleteTask = null) }
        screenModelScope.launch {
            management.run(directory, onError = { e ->
                setState { copy(isSaving = false) }
                sendEffect(ManagementEffect.ShowToast(context.getString(errorMessage, e.message)))
            }) { session, _ ->
                val message = change(session)
                setState { copy(isSaving = false, editor = null, serverBindingEditor = null) }
                sendEffect(ManagementEffect.ShowToast(message))
                reloadTasks()
            }
        }
    }

    private fun commitReorder(orderedIds: List<String>) {
        val state = currentState
        val directory = state.directory ?: return
        if (!state.isSortMode || state.isRefreshing) return
        val weights = reorderWeights(state.tasks.map { it.id }, orderedIds) ?: return
        setState { copy(isReordering = true) }
        screenModelScope.launch {
            management.run(directory, onError = { e ->
                setState { copy(isReordering = false, isSortMode = false) }
                reloadTasks()
                val message = context.getString(R.string.ping_task_management_reorder_failed, e.message)
                sendEffect(ManagementEffect.ShowToast(message))
            }) { session, _ ->
                pingTaskRepository.reorderPingTasks(session, weights)
                setState { copy(isReordering = false) }
                reloadTasks()
            }
        }
    }

    private fun applyFilters() {
        val state = currentState
        val query = state.searchQuery.trim()
        if (state.currentView == PingTaskManagementContract.ContentView.SERVERS) {
            val clients = state.clients.filter { it.matchesSearch(query) }
            setState { copy(filteredClients = clients, filteredTasks = emptyList()) }
        } else {
            val tasks = state.tasks.filter { task ->
                (state.selectedType == null || task.type == state.selectedType) &&
                    (query.isBlank() || task.name.contains(query, ignoreCase = true) ||
                        task.target.contains(query, ignoreCase = true) ||
                        task.type.name.contains(query, ignoreCase = true) ||
                        task.clients.any { it.contains(query, ignoreCase = true) })
            }
            setState { copy(filteredTasks = tasks, filteredClients = emptyList()) }
        }
    }
}
