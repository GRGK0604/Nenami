package com.sekusarisu.nenami.ui.screen.client

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.AdminPingTask
import com.sekusarisu.nenami.domain.model.PingTaskType
import com.sekusarisu.nenami.ui.screen.AdaptiveContentPane
import com.sekusarisu.nenami.ui.screen.soundClick
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PingTaskManagementPane(
    state: PingTaskManagementContract.State,
    onEvent: (PingTaskManagementContract.Event) -> Unit,
    modifier: Modifier = Modifier
) {
    when {
        state.isLoading -> LoadingPane(modifier)
        state.error != null -> ErrorPane(state.error.orEmpty(), onEvent, modifier)
        else -> {
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { onEvent(PingTaskManagementContract.Event.Refresh) },
                modifier = modifier.fillMaxSize()
            ) {
                AdaptiveContentPane(modifier = Modifier.fillMaxSize(), maxWidth = 920.dp) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp)
                    ) {
                        PingTaskSearch(state, onEvent)

                        when (state.currentView) {
                            PingTaskManagementContract.ContentView.TASKS -> {
                                TaskViewSection(
                                    state = state,
                                    onEvent = onEvent,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            PingTaskManagementContract.ContentView.SERVERS -> {
                                ServerViewSection(
                                    state = state,
                                    onEvent = onEvent,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    PingTaskDialogs(state, onEvent)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskViewSection(
    state: PingTaskManagementContract.State,
    onEvent: (PingTaskManagementContract.Event) -> Unit,
    modifier: Modifier = Modifier
) {
    val lazyListState = rememberLazyListState()
    var sortModeTasks by remember(state.tasks, state.isSortMode) { mutableStateOf(state.tasks) }
    val displayedTasks = if (state.isSortMode) sortModeTasks else state.filteredTasks
    val reorderableLazyListState =
        rememberReorderableLazyListState(lazyListState = lazyListState) { from, to ->
            if (!state.isSortMode || state.isReordering) return@rememberReorderableLazyListState
            sortModeTasks = sortModeTasks.moveItem(from.index, to.index)
        }

    Column(modifier = modifier.fillMaxSize()) {
        TaskFilters(state, displayedTasks.size, onEvent)

        if (displayedTasks.isEmpty()) {
            Text(
                text = stringResource(R.string.ping_task_management_empty),
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(items = displayedTasks, key = { _, task -> task.id }) { _, task ->
                    if (state.isSortMode) {
                        ReorderableItem(state = reorderableLazyListState, key = task.id) { isDragging ->
                            SortModePingTaskCard(
                                task = task,
                                clients = state.clients,
                                isDragging = isDragging,
                                modifier =
                                    Modifier.longPressDraggableHandle(
                                        enabled = !state.isReordering,
                                        onDragStopped = {
                                            onEvent(
                                                PingTaskManagementContract.Event.CommitReorder(
                                                    sortModeTasks.map { it.id }
                                                )
                                            )
                                        }
                                    )
                            )
                        }
                    } else {
                        PingTaskCard(
                            task = task,
                            clients = state.clients,
                            onEdit = {
                                onEvent(PingTaskManagementContract.Event.EditClicked(task.id))
                            },
                            onDelete = {
                                onEvent(PingTaskManagementContract.Event.DeleteClicked(task.id))
                            }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ServerViewSection(
    state: PingTaskManagementContract.State,
    onEvent: (PingTaskManagementContract.Event) -> Unit,
    modifier: Modifier = Modifier
) {
    if (state.filteredClients.isEmpty()) {
        Column(modifier = modifier.fillMaxSize()) {
            Text(
                text =
                    stringResource(
                        R.string.ping_task_management_server_total_count,
                        0,
                        state.clients.size
                    ),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.ping_task_management_server_empty),
                style = MaterialTheme.typography.bodyMedium
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text =
                    stringResource(
                        R.string.ping_task_management_server_total_count,
                        state.filteredClients.size,
                        state.clients.size
                    ),
                style = MaterialTheme.typography.bodyMedium
            )
        }

        items(items = state.filteredClients, key = { it.uuid }) { client ->
            val boundTaskLabels =
                state.tasks
                    .filter { task -> client.uuid in task.clients }
                    .map { task -> task.name }
            ServerBindingCard(
                client = client,
                boundTaskLabels = boundTaskLabels,
                onEdit = {
                    onEvent(
                        PingTaskManagementContract.Event.EditServerBindingClicked(client.uuid)
                    )
                }
            )
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun LoadingPane(modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun ErrorPane(
    error: String,
    onEvent: (PingTaskManagementContract.Event) -> Unit,
    modifier: Modifier
) {
    AdaptiveContentPane(modifier = modifier, maxWidth = 920.dp) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Text(text = error, color = MaterialTheme.colorScheme.error)
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(onClick = soundClick { onEvent(PingTaskManagementContract.Event.Retry) }) {
                Text(stringResource(R.string.action_retry))
            }
        }
    }
}

private fun List<AdminPingTask>.moveItem(fromIndex: Int, toIndex: Int): List<AdminPingTask> {
    if (fromIndex == toIndex || fromIndex !in indices || toIndex !in indices) return this
    return toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
}

@Composable
private fun PingTaskSearch(
    state: PingTaskManagementContract.State,
    onEvent: (PingTaskManagementContract.Event) -> Unit
) {
    OutlinedTextField(
        value = state.searchQuery,
        onValueChange = {
            onEvent(PingTaskManagementContract.Event.SearchChanged(it))
        },
        enabled =
            !(state.currentView == PingTaskManagementContract.ContentView.TASKS &&
                state.isSortMode),
        label = {
            Text(
                stringResource(
                    if (state.currentView == PingTaskManagementContract.ContentView.TASKS) {
                        R.string.ping_task_management_search
                    } else {
                        R.string.ping_task_management_server_search
                    }
                )
            )
        },
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(modifier = Modifier.height(12.dp))

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
            selected =
                state.currentView == PingTaskManagementContract.ContentView.TASKS,
            onClick = {
                onEvent(
                    PingTaskManagementContract.Event.ViewChanged(
                        PingTaskManagementContract.ContentView.TASKS
                    )
                )
            },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
        ) {
            Text(stringResource(R.string.ping_task_management_task_view))
        }
        SegmentedButton(
            selected =
                state.currentView ==
                    PingTaskManagementContract.ContentView.SERVERS,
            onClick = {
                onEvent(
                    PingTaskManagementContract.Event.ViewChanged(
                        PingTaskManagementContract.ContentView.SERVERS
                    )
                )
            },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
        ) {
            Text(stringResource(R.string.ping_task_management_server_view))
        }
    }

    Spacer(modifier = Modifier.height(12.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskFilters(
    state: PingTaskManagementContract.State,
    displayedCount: Int,
    onEvent: (PingTaskManagementContract.Event) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.ping_task_management_total_count, displayedCount, state.tasks.size),
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(modifier = Modifier.weight(1f))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.ping_task_management_sort_mode),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = state.isSortMode,
                onCheckedChange = { onEvent(PingTaskManagementContract.Event.ToggleSortMode(it)) }
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = state.selectedType == null,
            enabled = !state.isSortMode,
            onClick = { onEvent(PingTaskManagementContract.Event.TypeFilterChanged(null)) },
            label = { Text(stringResource(R.string.node_filter_all)) }
        )
        PingTaskType.entries.forEach { type ->
            FilterChip(
                selected = state.selectedType == type,
                enabled = !state.isSortMode,
                onClick = {
                    onEvent(PingTaskManagementContract.Event.TypeFilterChanged(type))
                },
                label = { Text(type.toLabel()) }
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    if (state.isSortMode) {
        Text(
            text = stringResource(R.string.ping_task_management_sort_mode_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))
    }

    if (state.isReordering) {
        Text(
            text = stringResource(R.string.ping_task_management_reordering),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
}
