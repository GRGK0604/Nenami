package com.sekusarisu.nenami.ui.screen.client

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.sekusarisu.nenami.ui.screen.AdaptiveContentPane
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
internal fun ClientManagementPane(
    state: ClientManagementContract.State,
    onEvent: (ClientManagementContract.Event) -> Unit,
    onOpenTerminal: (String, String) -> Unit,
    onNavigateToEdit: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lazyListState = rememberLazyListState()
    var sortModeClients by remember(state.clients, state.isSortMode) { mutableStateOf(state.clients) }
    val displayedClients = if (state.isSortMode) sortModeClients else state.filteredClients
    val reorderableLazyListState =
        rememberReorderableLazyListState(lazyListState = lazyListState) { from, to ->
            if (!state.isSortMode || state.isReordering) return@rememberReorderableLazyListState
            sortModeClients = sortModeClients.moveItem(from.index, to.index)
        }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = { onEvent(ClientManagementContract.Event.Refresh) },
        modifier = modifier
    ) {
        AdaptiveContentPane(modifier = Modifier.fillMaxSize(), maxWidth = 920.dp) {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                ClientFilters(state, displayedClients.size, onEvent)
                if (displayedClients.isEmpty()) {
                    Text(stringResource(R.string.client_management_empty), style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(state = lazyListState, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(displayedClients, key = { it.uuid }) { client ->
                            if (state.isSortMode) {
                                ReorderableItem(state = reorderableLazyListState, key = client.uuid) { isDragging ->
                                    SortModeClientCard(
                                        client = client,
                                        isDragging = isDragging,
                                        modifier = Modifier.longPressDraggableHandle(
                                            enabled = !state.isReordering,
                                            onDragStopped = {
                                                val order = sortModeClients.map { it.uuid }
                                                onEvent(ClientManagementContract.Event.CommitReorder(order))
                                            }
                                        )
                                    )
                                }
                            } else {
                                ClientCard(
                                    client = client,
                                    maskIpAddress = state.maskIpAddress,
                                    onShowInstallCommand = {
                                        onEvent(ClientManagementContract.Event.ShowInstallCommandClicked)
                                    },
                                    onOpenTerminal = { onOpenTerminal(client.uuid, client.name) },
                                    onEdit = { onNavigateToEdit(client.uuid) },
                                    onDelete = { onEvent(ClientManagementContract.Event.DeleteClicked(client.uuid)) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    ClientDialogs(state, onEvent)
}

@Composable
private fun ClientFilters(
    state: ClientManagementContract.State,
    count: Int,
    onEvent: (ClientManagementContract.Event) -> Unit
) {
    OutlinedTextField(
        value = state.searchQuery,
        onValueChange = { onEvent(ClientManagementContract.Event.SearchChanged(it)) },
        enabled = !state.isSortMode,
        label = { Text(stringResource(R.string.client_management_search)) },
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(12.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.client_management_total_count, count, state.clients.size),
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(modifier = Modifier.weight(1f))
        Text(stringResource(R.string.client_management_mask_ip), style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = state.maskIpAddress,
            onCheckedChange = { onEvent(ClientManagementContract.Event.ToggleMaskIpAddress(it)) },
            enabled = !state.isSortMode
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(stringResource(R.string.client_management_sort_mode), style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = state.isSortMode,
            onCheckedChange = { onEvent(ClientManagementContract.Event.ToggleSortMode(it)) }
        )
    }
    Spacer(modifier = Modifier.height(8.dp))
    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
        FilterChip(
            selected = state.selectedGroup == null,
            enabled = !state.isSortMode,
            onClick = { onEvent(ClientManagementContract.Event.GroupSelected(null)) },
            label = { Text(stringResource(R.string.node_filter_all)) }
        )
        state.groups.forEach { group ->
            Spacer(modifier = Modifier.width(8.dp))
            FilterChip(
                selected = state.selectedGroup == group,
                enabled = !state.isSortMode,
                onClick = { onEvent(ClientManagementContract.Event.GroupSelected(group)) },
                label = { Text(group) }
            )
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
    if (state.isSortMode) SortHint(R.string.client_management_sort_mode_hint)
    if (state.isReordering) SortHint(R.string.client_management_reordering)
}

@Composable
private fun SortHint(message: Int) {
    Text(
        text = stringResource(message),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary
    )
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
private fun ClientDialogs(
    state: ClientManagementContract.State,
    onEvent: (ClientManagementContract.Event) -> Unit
) {
    if (state.showInstallGuide) {
        InstallCommandDialog(
            serverBaseUrl = state.directory?.baseUrl.orEmpty(),
            onDismiss = {
                onEvent(ClientManagementContract.Event.DismissInstallCommand)
            }
        )
    }

    state.pendingDeleteClient?.let { client ->
        AlertDialog(
            onDismissRequest = { onEvent(ClientManagementContract.Event.DismissDelete) },
            title = { Text(stringResource(R.string.client_management_delete_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.client_management_delete_confirm,
                        client.name
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { onEvent(ClientManagementContract.Event.ConfirmDelete) }
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onEvent(ClientManagementContract.Event.DismissDelete) }
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
