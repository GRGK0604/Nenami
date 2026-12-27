package com.sekusarisu.nenami.ui.screen.terminal

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.TerminalSnippet
import com.sekusarisu.nenami.ui.screen.soundClick
import org.koin.core.parameter.parametersOf

class SshTerminalScreen(private val uuid: String, private val nodeName: String) : Screen {

    @Composable
    override fun Content() {
        val viewModel = koinScreenModel<SshTerminalViewModel> { parametersOf(uuid) }
        val state by viewModel.state.collectAsState()
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current

        LaunchedEffect(Unit) {
            viewModel.effect.collect { effect ->
                when (effect) {
                    is SshTerminalContract.Effect.NavigateBack -> navigator.pop()
                    is SshTerminalContract.Effect.ShowToast ->
                            Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
                }
            }
        }

        var showDisconnectDialog by remember { mutableStateOf(false) }
        var showRebootDialog by remember { mutableStateOf(false) }

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TerminalTopBar(
                    nodeName = nodeName,
                    state = state,
                    onBack = { navigator.pop() },
                    onDisconnect = { showDisconnectDialog = true },
                    onReboot = { showRebootDialog = true },
                    onSnippets = { viewModel.onEvent(SshTerminalContract.Event.ToggleSnippetsPanel) }
                )
            }
        ) { innerPadding ->
            Box(Modifier.fillMaxSize().padding(innerPadding).imePadding().background(Color.Black)) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        TerminalContent(viewModel, state.fontSize)
                        TerminalStatus(state) { navigator.pop() }
                    }
                    HorizontalDivider(color = Color.DarkGray, thickness = 0.5.dp)

                    SpecialKeysToolbar(
                            ctrlActive = state.ctrlActive,
                            altActive = state.altActive,
                            fnMode = state.fnMode,
                            onKey = viewModel::sendInput,
                            onToggleCtrl = { viewModel.onEvent(SshTerminalContract.Event.ToggleCtrl) },
                            onToggleAlt = { viewModel.onEvent(SshTerminalContract.Event.ToggleAlt) },
                            onToggleFn = { viewModel.onEvent(SshTerminalContract.Event.ToggleFn) },
                            isCursorAppMode = viewModel.terminalBridge::isCursorAppMode,
                            modifier =
                                    Modifier.fillMaxWidth()
                                            .background(MaterialTheme.colorScheme.primaryContainer)
                    )
                }
                TerminalSnippets(state, viewModel)
            }
        }

        if (showDisconnectDialog) {
            TerminalConfirmation(
                title = stringResource(R.string.ssh_disconnect_title),
                message = stringResource(R.string.ssh_disconnect_confirm),
                onDismiss = { showDisconnectDialog = false },
                onConfirm = { viewModel.sendInput(byteArrayOf(4)) }
            )
        }
        if (showRebootDialog) {
            TerminalConfirmation(
                title = stringResource(R.string.ssh_reboot_title),
                message = stringResource(R.string.ssh_reboot_confirm),
                onDismiss = { showRebootDialog = false },
                onConfirm = { viewModel.sendInput("reboot\n".toByteArray()) }
            )
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TerminalTopBar(
    nodeName: String,
    state: SshTerminalContract.State,
    onBack: () -> Unit,
    onDisconnect: () -> Unit,
    onReboot: () -> Unit,
    onSnippets: () -> Unit
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = nodeName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = when {
                        state.isConnecting -> "正在连接…"
                        state.isConnected -> "已连接"
                        state.error != null -> "连接失败"
                        else -> "SSH 终端"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = soundClick { onBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
            }
        },
        actions = {
            IconButton(onClick = soundClick { onDisconnect() }, enabled = state.isConnected) {
                Icon(Icons.Filled.LinkOff, stringResource(R.string.ssh_disconnect_title))
            }
            IconButton(onClick = soundClick { onReboot() }, enabled = state.isConnected) {
                Icon(Icons.Filled.RestartAlt, stringResource(R.string.ssh_reboot_title))
            }
            IconButton(onClick = soundClick { onSnippets() }) {
                Icon(Icons.Filled.Code, stringResource(R.string.terminal_snippets_title))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
    )
}

@Composable
private fun TerminalStatus(state: SshTerminalContract.State, onBack: () -> Unit) {
    if (state.isConnecting) {
        Box(
                modifier =
                        Modifier.fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.8f)),
                contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Color.White)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                        "正在连接 SSH…",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }

    if (!state.isConnecting && state.error != null) {
        Box(
                modifier =
                        Modifier.fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
        ) {
            Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
            ) {
                Text(
                        "连接失败",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                        state.error,
                        color = Color.LightGray,
                        style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(onClick = soundClick { onBack() }) {
                    Text("返回", color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun TerminalSnippets(state: SshTerminalContract.State, viewModel: SshTerminalViewModel) {
    val context = LocalContext.current
    val snippetNameEmptyMessage = stringResource(R.string.terminal_snippet_name_empty)
    val snippetContentEmptyMessage = stringResource(R.string.terminal_snippet_content_empty)
    var showSnippetEditorDialog by rememberSaveable { mutableStateOf(false) }
    var editingSnippetId by rememberSaveable { mutableStateOf<String?>(null) }
    var snippetTitle by rememberSaveable { mutableStateOf("") }
    var snippetContent by rememberSaveable { mutableStateOf("") }
    var snippetAppendEnter by rememberSaveable { mutableStateOf(false) }
    var snippetPendingDelete by remember { mutableStateOf<TerminalSnippet?>(null) }

    fun resetSnippetEditor(snippet: TerminalSnippet? = null) {
        editingSnippetId = snippet?.id
        snippetTitle = snippet?.title.orEmpty()
        snippetContent = snippet?.content.orEmpty()
        snippetAppendEnter = snippet?.appendEnter ?: false
    }

    SnippetsSidebar(
            visible = state.isSnippetsPanelOpen,
            snippets = state.snippets,
            isConnected = state.isConnected,
            onDismiss = {
                viewModel.onEvent(SshTerminalContract.Event.SetSnippetsPanelOpen(false))
            },
            onStartCreate = {
                resetSnippetEditor()
                showSnippetEditorDialog = true
            },
            onStartEdit = {
                resetSnippetEditor(it)
                showSnippetEditorDialog = true
            },
            onDeleteRequest = { snippetPendingDelete = it },
            onSend = viewModel::sendSnippet
    )

    if (showSnippetEditorDialog) {
        SnippetEditorDialog(
            editingSnippetId = editingSnippetId,
            snippetTitle = snippetTitle,
            snippetContent = snippetContent,
            snippetAppendEnter = snippetAppendEnter,
            onDismiss = { showSnippetEditorDialog = false },
            onTitleChange = { snippetTitle = it },
            onContentChange = { snippetContent = it },
            onAppendEnterChange = { snippetAppendEnter = it },
            onSave = {
                when {
                    snippetTitle.isBlank() ->
                        Toast.makeText(context, snippetNameEmptyMessage, Toast.LENGTH_SHORT).show()
                    snippetContent.isBlank() ->
                        Toast.makeText(context, snippetContentEmptyMessage, Toast.LENGTH_SHORT).show()
                    viewModel.saveSnippet(editingSnippetId, snippetTitle, snippetContent, snippetAppendEnter) -> {
                        showSnippetEditorDialog = false
                        resetSnippetEditor()
                    }
                }
            }
        )
    }

    snippetPendingDelete?.let { snippet ->
        TerminalConfirmation(
            title = stringResource(R.string.terminal_snippet_delete_title),
            message = stringResource(R.string.terminal_snippet_delete_confirm, snippet.title),
            confirmLabel = stringResource(R.string.action_delete),
            onDismiss = { snippetPendingDelete = null },
            onConfirm = {
                viewModel.deleteSnippet(snippet.id)
                if (editingSnippetId == snippet.id) resetSnippetEditor()
            }
        )
    }
}

@Composable
private fun TerminalConfirmation(
    title: String,
    message: String,
    confirmLabel: String = stringResource(R.string.action_confirm),
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = soundClick {
                onDismiss()
                onConfirm()
            }) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = soundClick { onDismiss() }) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
