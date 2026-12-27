package com.sekusarisu.nenami.ui.screen.client

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.ui.screen.AdaptiveContentPane
import com.sekusarisu.nenami.ui.screen.soundClick
import com.sekusarisu.nenami.ui.screen.terminal.SshTerminalScreen
import kotlinx.coroutines.flow.merge

private enum class NodeAdminSection {
    CLIENTS,
    PING
}

class ClientManagementScreen : Screen {

    @Composable
    override fun Content() {
        val clientViewModel = koinScreenModel<ClientManagementViewModel>()
        val clientState by clientViewModel.state.collectAsState()
        val pingViewModel = koinScreenModel<PingTaskManagementViewModel>()
        val pingState by pingViewModel.state.collectAsState()
        val navigator = LocalNavigator.currentOrThrow
        val lifecycleOwner = LocalLifecycleOwner.current
        var activeSection by rememberSaveable { mutableStateOf(NodeAdminSection.CLIENTS) }

        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    clientViewModel.refreshIfLoaded()
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        val directory = clientState.directory
        val busy = pingState.isSaving || pingState.isReordering
        LaunchedEffect(activeSection, directory, busy) {
            if (activeSection == NodeAdminSection.PING && directory != null && !busy) {
                pingViewModel.showDirectory(directory)
            }
        }

        ManagementEffects(remember(clientViewModel, pingViewModel) {
            merge(clientViewModel.effect, pingViewModel.effect)
        })

        Scaffold(
            topBar = {
                ManagementTopBar(
                    activeSection,
                    showCreate = activeSection == NodeAdminSection.CLIENTS ||
                        (pingState.directory != null &&
                            pingState.currentView == PingTaskManagementContract.ContentView.TASKS),
                    onBack = { navigator.pop() },
                    onCreate = {
                        when (activeSection) {
                            NodeAdminSection.CLIENTS ->
                                clientViewModel.onEvent(ClientManagementContract.Event.ShowInstallCommandClicked)
                            NodeAdminSection.PING ->
                                pingViewModel.onEvent(PingTaskManagementContract.Event.AddClicked)
                        }
                    }
                )
            },
            bottomBar = { ManagementNavigation(activeSection) { activeSection = it } }
        ) { innerPadding ->
            val modifier = Modifier.fillMaxSize().padding(innerPadding)
            when {
                clientState.isLoading -> LoadingPane(modifier)
                clientState.error != null -> ErrorPane(clientState.error.orEmpty(), modifier) {
                    clientViewModel.onEvent(ClientManagementContract.Event.Retry)
                }
                activeSection == NodeAdminSection.CLIENTS -> ClientManagementPane(
                    state = clientState,
                    onEvent = clientViewModel::onEvent,
                    onOpenTerminal = { id, name -> navigator.push(SshTerminalScreen(id, name)) },
                    onNavigateToEdit = { navigator.push(ClientEditScreen(it)) },
                    modifier = modifier
                )
                else -> PingTaskManagementPane(
                    state = pingState,
                    onEvent = pingViewModel::onEvent,
                    refreshingClients = clientState.isRefreshing,
                    onRefresh = clientViewModel::refreshIfLoaded,
                    modifier = modifier
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManagementTopBar(
    section: NodeAdminSection,
    showCreate: Boolean,
    onBack: () -> Unit,
    onCreate: () -> Unit
) {
    val clients = section == NodeAdminSection.CLIENTS
    TopAppBar(
        title = {
            Text(stringResource(if (clients) R.string.client_management_title else R.string.ping_task_management_title))
        },
        navigationIcon = {
            IconButton(onClick = soundClick { onBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
            }
        },
        actions = {
            if (showCreate) {
                IconButton(onClick = soundClick { onCreate() }) {
                    Icon(
                        Icons.Default.Add,
                        stringResource(if (clients) R.string.client_management_create else R.string.ping_task_management_create)
                    )
                }
            }
        }
    )
}

@Composable
private fun ManagementNavigation(activeSection: NodeAdminSection, select: (NodeAdminSection) -> Unit) {
    NavigationBar {
        NavigationBarItem(
            selected = activeSection == NodeAdminSection.CLIENTS,
            onClick = { select(NodeAdminSection.CLIENTS) },
            icon = { Icon(Icons.Default.Storage, contentDescription = null) },
            label = { Text(stringResource(R.string.client_management_nav_clients)) }
        )
        NavigationBarItem(
            selected = activeSection == NodeAdminSection.PING,
            onClick = { select(NodeAdminSection.PING) },
            icon = { Icon(Icons.Default.Speed, contentDescription = null) },
            label = { Text(stringResource(R.string.client_management_nav_ping)) }
        )
    }
}

@Composable
internal fun LoadingPane(modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
    }
}

@Composable
internal fun ErrorPane(
    error: String,
    modifier: Modifier,
    onRetry: () -> Unit
) {
    AdaptiveContentPane(modifier = modifier, maxWidth = 920.dp) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Text(text = error, color = MaterialTheme.colorScheme.error)
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(onClick = soundClick { onRetry() }) {
                Text(stringResource(R.string.action_retry))
            }
        }
    }
}
