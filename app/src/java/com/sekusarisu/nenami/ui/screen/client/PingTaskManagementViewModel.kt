package com.sekusarisu.nenami.ui.screen.client

import android.content.Context
import cafe.adriel.voyager.core.model.screenModelScope
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.AdminPingTask
import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.domain.model.ManagedClient
import com.sekusarisu.nenami.domain.model.ServerInstance
import com.sekusarisu.nenami.domain.model.DashboardSession
import com.sekusarisu.nenami.domain.model.applyTo
import com.sekusarisu.nenami.domain.model.toDraft
import com.sekusarisu.nenami.domain.repository.ClientRepository
import com.sekusarisu.nenami.domain.repository.PingTaskRepository
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.mvi.MviViewModel
import com.sekusarisu.nenami.ui.screen.isSessionAuthError
import kotlinx.coroutines.launch

class PingTaskManagementViewModel(
    private val pingTaskRepository: PingTaskRepository,
    private val clientRepository: ClientRepository,
    private val serverRepository: ServerRepository,
    private val context: Context
) :
    MviViewModel<
        PingTaskManagementContract.State,
        PingTaskManagementContract.Event,
        ManagementEffect
    >(PingTaskManagementContract.State()) {

    private var hasLoadedOnce = false

    override fun onEvent(event: PingTaskManagementContract.Event) {
        when (event) {
            is PingTaskManagementContract.Event.EnsureLoaded -> ensureLoaded()
            is PingTaskManagementContract.Event.Refresh -> loadTasks(refresh = true)
            is PingTaskManagementContract.Event.Retry -> loadTasks()
            is PingTaskManagementContract.Event.SearchChanged -> {
                setState { copy(searchQuery = event.query) }
                applyFilters()
            }
            is PingTaskManagementContract.Event.ViewChanged -> {
                val showTasks = event.view == PingTaskManagementContract.ContentView.TASKS
                setState { copy(currentView = event.view, isSortMode = showTasks && isSortMode) }
                applyFilters()
            }
            is PingTaskManagementContract.Event.TypeFilterChanged -> {
                setState { copy(selectedType = event.type) }
                applyFilters()
            }
            is PingTaskManagementContract.Event.ToggleSortMode -> toggleSortMode(event.enabled)
            is PingTaskManagementContract.Event.AddClicked -> {
                val editor = PingTaskManagementContract.EditorState(PingTaskManagementContract.EditorMode.CREATE)
                setState { copy(editor = editor) }
            }
            is PingTaskManagementContract.Event.EditClicked -> openEditor(event.id)
            is PingTaskManagementContract.Event.DismissEditor -> {
                setState { copy(editor = null) }
            }
            is PingTaskManagementContract.Event.EditorNameChanged -> updateEditor {
                copy(draft = draft.copy(name = event.value))
            }
            is PingTaskManagementContract.Event.EditorTargetChanged -> updateEditor {
                copy(draft = draft.copy(target = event.value))
            }
            is PingTaskManagementContract.Event.EditorTypeChanged -> updateEditor {
                copy(draft = draft.copy(type = event.value))
            }
            is PingTaskManagementContract.Event.EditorIntervalChanged -> updateEditor {
                copy(draft = draft.copy(interval = event.value))
            }
            is PingTaskManagementContract.Event.ToggleEditorClient -> updateEditor {
                val nextSelection =
                    draft.selectedClientUuids.toMutableSet().apply {
                        if (!add(event.uuid)) remove(event.uuid)
                    }
                copy(draft = draft.copy(selectedClientUuids = nextSelection))
            }
            is PingTaskManagementContract.Event.SaveEditor -> saveEditor()
            is PingTaskManagementContract.Event.DeleteClicked -> {
                val target = currentState.tasks.firstOrNull { it.id == event.id } ?: return
                setState { copy(pendingDeleteTask = target) }
            }
            is PingTaskManagementContract.Event.DismissDelete -> {
                setState { copy(pendingDeleteTask = null) }
            }
            is PingTaskManagementContract.Event.ConfirmDelete -> deletePendingTask()
            is PingTaskManagementContract.Event.EditServerBindingClicked -> {
                openServerBindingEditor(event.uuid)
            }
            is PingTaskManagementContract.Event.ToggleServerTask -> {
                updateServerBindingEditor {
                    val nextSelection =
                        selectedTaskIds.toMutableSet().apply {
                            if (!add(event.id)) remove(event.id)
                        }
                    copy(selectedTaskIds = nextSelection)
                }
            }
            is PingTaskManagementContract.Event.DismissServerBinding -> {
                setState { copy(serverBindingEditor = null) }
            }
            is PingTaskManagementContract.Event.SaveServerBinding -> saveServerBinding()
            is PingTaskManagementContract.Event.CommitReorder -> commitReorder(event.orderedIds)
        }
    }

    fun refreshIfLoaded() {
        if (!hasLoadedOnce) return
        if (currentState.isLoading || currentState.isRefreshing || currentState.isSaving || currentState.isReordering) {
            return
        }
        loadTasks(refresh = true)
    }

    private fun ensureLoaded() {
        if (hasLoadedOnce || currentState.isLoading) return
        loadTasks()
    }

    private fun loadTasks(refresh: Boolean = false) {
        setState {
            if (refresh) copy(isRefreshing = true) else copy(isLoading = true, error = null)
        }
        screenModelScope.launch {
            withServerSession(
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
            ) { session ->
                val clients = clientRepository.listClients(session)
                val tasks = pingTaskRepository.listPingTasks(session, clients)
                hasLoadedOnce = true
                updateLoadedState(clients, tasks)
                setState {
                    if (refresh) copy(isRefreshing = false, error = null)
                    else copy(isLoading = false, error = null)
                }
            }
        }
    }

    private fun openEditor(id: String) {
        val task = currentState.tasks.firstOrNull { it.id == id } ?: return
        setState {
            copy(
                editor =
                    PingTaskManagementContract.EditorState(
                        mode = PingTaskManagementContract.EditorMode.EDIT,
                        taskId = task.id,
                        draft = task.toDraft()
                    )
            )
        }
    }

    private fun openServerBindingEditor(uuid: String) {
        val client = currentState.clients.firstOrNull { it.uuid == uuid } ?: return
        val selectedTaskIds =
            currentState.tasks.filter { task -> uuid in task.clients }.map { it.id }.toSet()
        setState {
            copy(
                serverBindingEditor =
                    PingTaskManagementContract.ServerBindingEditorState(
                        client = client,
                        selectedTaskIds = selectedTaskIds
                    )
            )
        }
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

    private fun updateEditor(
        reducer: PingTaskManagementContract.EditorState.() -> PingTaskManagementContract.EditorState
    ) {
        val editor = currentState.editor ?: return
        setState { copy(editor = editor.reducer()) }
    }

    private fun updateServerBindingEditor(
        reducer:
            PingTaskManagementContract.ServerBindingEditorState.() ->
                PingTaskManagementContract.ServerBindingEditorState
    ) {
        val editor = currentState.serverBindingEditor ?: return
        setState { copy(serverBindingEditor = editor.reducer()) }
    }

    private fun saveEditor() {
        val editor = currentState.editor ?: return
        setState { copy(isSaving = true) }
        screenModelScope.launch {
            withServerSession(
                onError = { e ->
                    setState { copy(isSaving = false) }
                    sendEffect(
                        ManagementEffect.ShowToast(
                            context.getString(
                                R.string.ping_task_management_save_failed,
                                e.message
                            )
                        )
                    )
                }
            ) { session ->
                when (editor.mode) {
                    PingTaskManagementContract.EditorMode.CREATE -> {
                        pingTaskRepository.addPingTask(
                            session = session,
                            draft = editor.draft
                        )
                        sendEffect(
                            ManagementEffect.ShowToast(
                                context.getString(R.string.ping_task_management_created)
                            )
                        )
                    }
                    PingTaskManagementContract.EditorMode.EDIT -> {
                        val taskId = editor.taskId ?: throw IllegalArgumentException("缺少任务编号")
                        val originalTask =
                            currentState.tasks.firstOrNull { it.id == taskId }
                                ?: throw IllegalArgumentException("未找到目标任务")
                        pingTaskRepository.updatePingTasks(
                            session = session,
                            original = currentState.tasks,
                            tasks = listOf(editor.draft.applyTo(originalTask))
                        )
                        sendEffect(
                            ManagementEffect.ShowToast(
                                context.getString(R.string.ping_task_management_saved)
                            )
                        )
                    }
                }
                setState { copy(isSaving = false, editor = null) }
                loadTasks(refresh = true)
            }
        }
    }

    private fun deletePendingTask() {
        val target = currentState.pendingDeleteTask ?: return
        setState { copy(pendingDeleteTask = null, isSaving = true) }
        screenModelScope.launch {
            withServerSession(
                onError = { e ->
                    setState { copy(isSaving = false) }
                    sendEffect(
                        ManagementEffect.ShowToast(
                            context.getString(
                                R.string.ping_task_management_delete_failed,
                                e.message
                            )
                        )
                    )
                }
            ) { session ->
                pingTaskRepository.deletePingTasks(
                    session = session,
                    ids = listOf(target.id)
                )
                setState { copy(isSaving = false) }
                sendEffect(
                    ManagementEffect.ShowToast(
                        context.getString(R.string.ping_task_management_deleted, target.name)
                    )
                )
                loadTasks(refresh = true)
            }
        }
    }

    private fun saveServerBinding() {
        val editor = currentState.serverBindingEditor ?: return
        val clientUuid = editor.client.uuid
        val originalSelectedIds =
            currentState.tasks.filter { task -> clientUuid in task.clients }.map { it.id }.toSet()
        val nextSelectedIds = editor.selectedTaskIds
        if (originalSelectedIds == nextSelectedIds) {
            setState { copy(serverBindingEditor = null) }
            return
        }

        val updatedTasks =
            currentState.tasks.mapNotNull { task ->
                val shouldContain = task.id in nextSelectedIds
                val currentlyContains = clientUuid in task.clients
                if (shouldContain == currentlyContains) {
                    null
                } else {
                    task.copy(
                        clients =
                            if (shouldContain) {
                                (task.clients + clientUuid).distinct().sorted()
                            } else {
                                task.clients.filterNot { it == clientUuid }
                            }
                    )
                }
            }

        setState { copy(isSaving = true) }
        screenModelScope.launch {
            withServerSession(
                onError = { e ->
                    setState { copy(isSaving = false) }
                    sendEffect(
                        ManagementEffect.ShowToast(
                            context.getString(
                                R.string.ping_task_management_server_binding_save_failed,
                                e.message
                            )
                        )
                    )
                }
            ) { session ->
                if (updatedTasks.isNotEmpty()) {
                    pingTaskRepository.updatePingTasks(
                        session = session,
                        original = currentState.tasks,
                        tasks = updatedTasks
                    )
                }
                setState { copy(isSaving = false, serverBindingEditor = null) }
                sendEffect(
                    ManagementEffect.ShowToast(
                        context.getString(
                            R.string.ping_task_management_server_binding_saved,
                            editor.client.name.ifBlank { editor.client.uuid }
                        )
                    )
                )
                loadTasks(refresh = true)
            }
        }
    }

    private fun commitReorder(orderedIds: List<String>) {
        val currentTasks = currentState.tasks
        val currentOrder = currentTasks.map { it.id }
        if (orderedIds == currentOrder) return
        if (orderedIds.size != currentTasks.size) return
        if (orderedIds.toSet() != currentOrder.toSet()) return

        val reorderedWeights =
            orderedIds.mapIndexed { index, id ->
                id to (orderedIds.size - index) * 10
            }

        setState { copy(isReordering = true) }
        screenModelScope.launch {
            withServerSession(
                onError = { e ->
                    setState { copy(isReordering = false, isSortMode = false) }
                    loadTasks(refresh = true)
                    sendEffect(
                        ManagementEffect.ShowToast(
                            context.getString(
                                R.string.ping_task_management_reorder_failed,
                                e.message
                            )
                        )
                    )
                }
            ) { session ->
                pingTaskRepository.reorderPingTasks(
                    session = session,
                    weights = reorderedWeights.toMap()
                )
                setState { copy(isReordering = false) }
                loadTasks(refresh = true)
            }
        }
    }

    private fun updateLoadedState(
        clients: List<ManagedClient>,
        tasks: List<AdminPingTask>
    ) {
        setState { copy(tasks = tasks, clients = clients, filteredClients = clients) }
        applyFilters()
    }

    private fun applyFilters() {
        val state = currentState
        val query = state.searchQuery.trim().lowercase()
        val filteredTasks =
            state.tasks.filter { task ->
                val matchesQuery =
                    query.isBlank() ||
                        task.name.lowercase().contains(query) ||
                        task.target.lowercase().contains(query) ||
                        task.type.name.lowercase().contains(query) ||
                        task.clients.any { it.lowercase().contains(query) }
                val matchesType = state.selectedType == null || task.type == state.selectedType
                matchesQuery && matchesType
            }
        val filteredClients =
            state.clients.filter { client ->
                query.isBlank() ||
                    client.name.lowercase().contains(query) ||
                    client.group.lowercase().contains(query) ||
                    client.region.lowercase().contains(query) ||
                    client.os.lowercase().contains(query) ||
                    client.remark.lowercase().contains(query)
            }
        setState {
            copy(
                filteredTasks = filteredTasks,
                filteredClients = filteredClients
            )
        }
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
                throw IllegalStateException(context.getString(R.string.ping_task_management_guest_unsupported))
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
        setState {
            copy(
                isLoading = false,
                isRefreshing = false,
                isSaving = false,
                isReordering = false,
                error = null
            )
        }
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
