package com.sekusarisu.nenami.ui.screen.terminal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.TerminalSnippet
import com.sekusarisu.nenami.ui.screen.isTabletLandscape
import com.sekusarisu.nenami.ui.screen.soundClick

@Composable
internal fun SnippetsSidebar(
        visible: Boolean,
        snippets: List<TerminalSnippet>,
        isConnected: Boolean,
        onDismiss: () -> Unit,
        onStartCreate: () -> Unit,
        onStartEdit: (TerminalSnippet) -> Unit,
        onDeleteRequest: (TerminalSnippet) -> Unit,
        onSend: (TerminalSnippet) -> Unit
) {
    val tabletLandscape = isTabletLandscape()
    val sidebarWidthFraction = if (tabletLandscape) 0.33f else 0.8f

    AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                    modifier =
                            Modifier.fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.42f))
                                    .clickable(onClick = onDismiss)
            )

            AnimatedVisibility(
                    visible = visible,
                    enter = slideInHorizontally { it },
                    exit = slideOutHorizontally { it },
                    modifier =
                            Modifier.align(Alignment.CenterEnd)
                                    .fillMaxHeight()
                                    .widthIn(min = 360.dp, max = 360.dp)
                                    .fillMaxWidth(sidebarWidthFraction)
            ) {
                Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 8.dp,
                        shadowElevation = 12.dp,
                        shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                                modifier =
                                        Modifier.fillMaxWidth()
                                                .padding(start = 20.dp, top = 20.dp, end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                        stringResource(R.string.terminal_snippets_title),
                                        style = MaterialTheme.typography.titleLarge
                                )
                            }
                            IconButton(onClick = soundClick { onStartCreate() }) {
                                Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription =
                                                stringResource(R.string.terminal_snippet_create)
                                )
                            }
                            IconButton(onClick = soundClick { onDismiss() }) {
                                Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription =
                                                stringResource(R.string.terminal_snippets_close)
                                )
                            }
                        }

                        Text(
                                text = stringResource(R.string.terminal_snippets_saved_commands),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        )

                        if (snippets.isEmpty()) {
                            Box(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                                    contentAlignment = Alignment.Center
                            ) {
                                Text(
                                        stringResource(R.string.terminal_snippets_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding =
                                            PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(snippets, key = { it.id }) { snippet ->
                                    SnippetListItem(
                                            snippet = snippet,
                                            isConnected = isConnected,
                                            onEdit = { onStartEdit(snippet) },
                                            onDelete = { onDeleteRequest(snippet) },
                                            onSend = { onSend(snippet) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SnippetEditorDialog(
        editingSnippetId: String?,
        snippetTitle: String,
        snippetContent: String,
        snippetAppendEnter: Boolean,
        onDismiss: () -> Unit,
        onTitleChange: (String) -> Unit,
        onContentChange: (String) -> Unit,
        onAppendEnterChange: (Boolean) -> Unit,
        onSave: () -> Unit
) {
    AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Text(
                        stringResource(
                                if (editingSnippetId == null) {
                                    R.string.terminal_snippet_create
                                } else {
                                    R.string.terminal_snippet_edit
                                }
                        )
                )
            },
            text = {
                Column {
                    OutlinedTextField(
                            value = snippetTitle,
                            onValueChange = onTitleChange,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.terminal_snippet_name_label)) },
                            singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                            value = snippetContent,
                            onValueChange = onContentChange,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.terminal_snippet_content_label)) },
                            minLines = 4,
                            maxLines = 8
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                    stringResource(R.string.terminal_snippet_append_enter),
                                    style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                    stringResource(R.string.terminal_snippet_append_enter_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = snippetAppendEnter, onCheckedChange = onAppendEnterChange)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = soundClick { onSave() }) {
                    Text(
                            stringResource(
                                    if (editingSnippetId == null) {
                                        R.string.terminal_snippet_save
                                    } else {
                                        R.string.terminal_snippet_update
                                    }
                            )
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = soundClick { onDismiss() }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
    )
}

@Composable
private fun SnippetListItem(
        snippet: TerminalSnippet,
        isConnected: Boolean,
        onEdit: () -> Unit,
        onDelete: () -> Unit,
        onSend: () -> Unit
) {
    Card(
            colors =
                    CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                        text = snippet.title,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                )
                if (snippet.appendEnter) {
                    Text(
                            text = stringResource(R.string.terminal_snippet_auto_enter),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                    text = snippet.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                        onClick = soundClick { onSend() },
                        enabled = isConnected,
                        modifier = Modifier.weight(1f)
                ) {
                    Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                            stringResource(
                                    if (isConnected) {
                                        R.string.terminal_snippet_send
                                    } else {
                                        R.string.terminal_snippet_disconnected
                                    }
                            )
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(onClick = soundClick { onEdit() }) {
                    Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.action_edit)
                    )
                }
                IconButton(onClick = soundClick { onDelete() }) {
                    Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.action_delete)
                    )
                }
            }
        }
    }
}
