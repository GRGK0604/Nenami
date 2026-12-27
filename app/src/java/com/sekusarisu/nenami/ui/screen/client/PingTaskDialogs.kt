package com.sekusarisu.nenami.ui.screen.client

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.AdminPingTask
import com.sekusarisu.nenami.domain.model.AdminPingTaskDraft
import com.sekusarisu.nenami.domain.model.ManagedClient
import com.sekusarisu.nenami.domain.model.PingTaskType

@Composable
internal fun PingTaskDialogs(
    state: PingTaskManagementContract.State,
    onEvent: (PingTaskManagementContract.Event) -> Unit
) {
    state.editor?.let { editor ->
        PingTaskEditorDialog(
            editor = editor,
            clients = state.clients,
            groupMembers = state.tasks.find { it.id == editor.taskId }?.groupMembers.orEmpty(),
            isSaving = state.isSaving,
            onDismiss = { onEvent(PingTaskManagementContract.Event.DismissEditor) },
            onNameChanged = { onEvent(PingTaskManagementContract.Event.EditorNameChanged(it)) },
            onTargetChanged = {
                onEvent(PingTaskManagementContract.Event.EditorTargetChanged(it))
            },
            onTypeChanged = { onEvent(PingTaskManagementContract.Event.EditorTypeChanged(it)) },
            onIntervalChanged = {
                onEvent(PingTaskManagementContract.Event.EditorIntervalChanged(it))
            },
            onToggleClient = {
                onEvent(PingTaskManagementContract.Event.ToggleEditorClient(it))
            },
            onSave = { onEvent(PingTaskManagementContract.Event.SaveEditor) }
        )
    }

    state.serverBindingEditor?.let { editor ->
        ServerBindingEditorDialog(
            editor = editor,
            tasks = state.tasks,
            isSaving = state.isSaving,
            onDismiss = { onEvent(PingTaskManagementContract.Event.DismissServerBinding) },
            onToggleTask = { onEvent(PingTaskManagementContract.Event.ToggleServerTask(it)) },
            onSave = { onEvent(PingTaskManagementContract.Event.SaveServerBinding) }
        )
    }

    state.pendingDeleteTask?.let { task ->
        AlertDialog(
            onDismissRequest = { onEvent(PingTaskManagementContract.Event.DismissDelete) },
            title = { Text(stringResource(R.string.ping_task_management_delete_title)) },
            text = {
                Text(stringResource(R.string.ping_task_management_delete_confirm, task.name))
            },
            confirmButton = {
                TextButton(onClick = { onEvent(PingTaskManagementContract.Event.ConfirmDelete) }) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(PingTaskManagementContract.Event.DismissDelete) }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PingTaskEditorDialog(
    editor: PingTaskManagementContract.EditorState,
    clients: List<ManagedClient>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onNameChanged: (String) -> Unit,
    onTargetChanged: (String) -> Unit,
    onTypeChanged: (PingTaskType) -> Unit,
    onIntervalChanged: (String) -> Unit,
    onToggleClient: (String) -> Unit,
    groupMembers: Set<String>,
    onSave: () -> Unit
) {
    val draft: AdminPingTaskDraft = editor.draft

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (editor.mode == PingTaskManagementContract.EditorMode.CREATE) {
                        R.string.ping_task_management_create
                    } else {
                        R.string.action_edit
                    }
                )
            )
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PingTaskFields(draft, onNameChanged, onTargetChanged, onTypeChanged, onIntervalChanged)

                Text(
                    text = stringResource(R.string.ping_task_management_clients),
                    style = MaterialTheme.typography.labelLarge
                )
                if (clients.isEmpty()) {
                    Text(
                        text = stringResource(R.string.ping_task_management_no_clients),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        clients.forEach { client ->
                            FilterChip(
                                selected = draft.selectedClientUuids.contains(client.uuid),
                                enabled = client.uuid !in groupMembers,
                                onClick = { onToggleClient(client.uuid) },
                                label = { Text(client.name.ifBlank { client.uuid }) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = !isSaving) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServerBindingEditorDialog(
    editor: PingTaskManagementContract.ServerBindingEditorState,
    tasks: List<AdminPingTask>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onToggleTask: (String) -> Unit,
    onSave: () -> Unit
) {
    val clientLabel = editor.client.name.ifBlank { editor.client.uuid }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    R.string.ping_task_management_server_binding_title,
                    clientLabel
                )
            )
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.ping_task_management_server_binding_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (tasks.isEmpty()) {
                    Text(
                        text = stringResource(R.string.ping_task_management_empty),
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tasks.forEach { task ->
                            FilterChip(
                                selected = task.id in editor.selectedTaskIds,
                                enabled = editor.client.uuid !in task.groupMembers,
                                onClick = { onToggleTask(task.id) },
                                label = { Text(task.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = !isSaving) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PingTaskFields(
    draft: AdminPingTaskDraft,
    onNameChanged: (String) -> Unit,
    onTargetChanged: (String) -> Unit,
    onTypeChanged: (PingTaskType) -> Unit,
    onIntervalChanged: (String) -> Unit
) {
    OutlinedTextField(
        value = draft.name,
        onValueChange = onNameChanged,
        label = { Text(stringResource(R.string.client_edit_name)) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    OutlinedTextField(
        value = draft.target,
        onValueChange = onTargetChanged,
        label = { Text(stringResource(R.string.ping_task_management_target)) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    OutlinedTextField(
        value = draft.interval,
        onValueChange = onIntervalChanged,
        label = { Text(stringResource(R.string.ping_task_management_interval_label)) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )

    Text(
        text = stringResource(R.string.ping_task_management_type),
        style = MaterialTheme.typography.labelLarge
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PingTaskType.entries.forEach { type ->
            FilterChip(
                selected = draft.type == type,
                onClick = { onTypeChanged(type) },
                label = { Text(type.toLabel()) }
            )
        }
    }
}
