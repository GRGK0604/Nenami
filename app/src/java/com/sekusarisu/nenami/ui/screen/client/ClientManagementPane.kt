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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sekusarisu.nenami.R

@Composable
internal fun ClientManagementPane(
    state: ClientManagementContract.State,
    onEvent: (ClientManagementContract.Event) -> Unit,
    onOpenTerminal: (String, String) -> Unit,
    onNavigateToEdit: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val displayed = if (state.isSortMode) state.clients else state.filteredClients
    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = { onEvent(ClientManagementContract.Event.Refresh) },
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            ClientFilters(state, displayed.size, onEvent)
            ManagementList(
                rows = displayed,
                key = { it.uuid },
                emptyMessage = R.string.client_management_empty,
                sorting = state.isSortMode,
                busy = state.isReordering || state.isRefreshing,
                onCommit = { onEvent(ClientManagementContract.Event.CommitReorder(it)) },
                sortCard = { client, dragging, handle -> SortModeClientCard(client, dragging, handle) }
            ) { client ->
                ClientCard(
                    client = client,
                    maskIpAddress = state.maskIpAddress,
                    onShowInstallCommand = { onEvent(ClientManagementContract.Event.ShowInstallCommandClicked) },
                    onOpenTerminal = { onOpenTerminal(client.uuid, client.name) },
                    onEdit = { onNavigateToEdit(client.uuid) },
                    onDelete = { onEvent(ClientManagementContract.Event.DeleteClicked(client.uuid)) }
                )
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
            stringResource(R.string.management_total_count, count, state.clients.size),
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
        SortToggle(state.isSortMode, state.isReordering || state.isRefreshing) {
            onEvent(ClientManagementContract.Event.ToggleSortMode(it))
        }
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
    SortHint(state.isSortMode, state.isReordering)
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
                        R.string.delete_named_confirm,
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
