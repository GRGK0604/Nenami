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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.PingTaskType

@Composable
internal fun PingTaskManagementPane(
    state: PingTaskManagementContract.State,
    onEvent: (PingTaskManagementContract.Event) -> Unit,
    refreshingClients: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    when {
        state.isLoading -> LoadingPane(modifier)
        state.error != null -> ErrorPane(state.error, modifier, onRefresh)
        else -> {
            PullToRefreshBox(
                isRefreshing = refreshingClients || state.isRefreshing,
                onRefresh = onRefresh,
                modifier = modifier.fillMaxSize()
            ) {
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

    PingTaskDialogs(state, onEvent)
}

@Composable
private fun TaskViewSection(
    state: PingTaskManagementContract.State,
    onEvent: (PingTaskManagementContract.Event) -> Unit,
    modifier: Modifier = Modifier
) {
    val clientNames = remember(state.clients) {
        state.clients.associate { it.uuid to it.name.ifBlank { it.uuid } }
    }
    val displayed = if (state.isSortMode) state.tasks else state.filteredTasks
    Column(modifier = modifier.fillMaxSize()) {
        TaskFilters(state, displayed.size, onEvent)
        ManagementList(
            rows = displayed,
            key = { it.id },
            emptyMessage = R.string.ping_task_management_empty,
            sorting = state.isSortMode,
            busy = state.isReordering || state.isRefreshing || state.isSaving,
            onCommit = { onEvent(PingTaskManagementContract.Event.CommitReorder(it)) },
            sortCard = { task, dragging, handle -> SortModePingTaskCard(task, clientNames, dragging, handle) }
        ) { task ->
            PingTaskCard(
                task = task,
                clientNameMap = clientNames,
                onEdit = { onEvent(PingTaskManagementContract.Event.EditClicked(task.id)) },
                onDelete = { onEvent(PingTaskManagementContract.Event.DeleteClicked(task.id)) }
            )
        }
    }
}

@Composable
private fun ServerViewSection(
    state: PingTaskManagementContract.State,
    onEvent: (PingTaskManagementContract.Event) -> Unit,
    modifier: Modifier = Modifier
) {
    val tasksByClient = remember(state.tasks) {
        val names = mutableMapOf<String, MutableList<String>>()
        for (task in state.tasks) {
            for (id in task.clients) names.getOrPut(id) { mutableListOf() }.add(task.name)
        }
        names
    }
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
            ServerBindingCard(
                client = client,
                boundTaskLabels = tasksByClient[client.uuid].orEmpty(),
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
            text = stringResource(R.string.management_total_count, displayedCount, state.tasks.size),
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(modifier = Modifier.weight(1f))

        SortToggle(state.isSortMode, state.isReordering || state.isRefreshing || state.isSaving) {
            onEvent(PingTaskManagementContract.Event.ToggleSortMode(it))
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

    SortHint(state.isSortMode, state.isReordering)
}
