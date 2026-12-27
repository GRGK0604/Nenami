package com.sekusarisu.nenami.ui.screen.nodedetail

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.sekusarisu.nenami.data.local.preferences.UserPreferences
import com.sekusarisu.nenami.data.local.preferences.UserPreferencesRepository
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.ui.screen.soundClick
import com.sekusarisu.nenami.ui.screen.server.AddServerScreen
import com.sekusarisu.nenami.ui.screen.server.ServerListScreen
import com.sekusarisu.nenami.ui.screen.server.ServerReLoginScreen
import com.sekusarisu.nenami.ui.screen.terminal.SshTerminalScreen
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

/**
 * 节点详情页面
 *
 * 展示服务器信息总览、负载历史图表、Ping 延迟监控。
 */
class NodeDetailScreen(private val uuid: String) : Screen {

    @Composable
    override fun Content() {
        val viewModel = koinScreenModel<NodeDetailViewModel> { parametersOf(uuid) }
        val state by viewModel.state.collectAsStateWithLifecycle()
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val prefsRepo = koinInject<UserPreferencesRepository>()
        val prefs by
                prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
        val chartAnimationEnabled = prefs.chartAnimationEnabled

        DisposableEffect(lifecycleOwner, viewModel) {
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                viewModel.onScreenStarted()
            }
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> viewModel.onScreenStarted()
                    Lifecycle.Event.ON_STOP -> viewModel.onScreenStopped()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                viewModel.onScreenStopped()
            }
        }

        LaunchedEffect(Unit) {
            viewModel.effect.collect { effect ->
                when (effect) {
                    is NodeDetailContract.Effect.ShowToast -> {
                        Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
                    }
                    is NodeDetailContract.Effect.NavigateToServerRelogin -> {
                        navigator.replaceAll(ServerListScreen())
                        navigator.push(
                                ServerReLoginScreen(
                                        serverId = effect.serverId,
                                )
                        )
                    }
                    is NodeDetailContract.Effect.NavigateToServerEdit -> {
                        navigator.replaceAll(ServerListScreen())
                        navigator.push(AddServerScreen(editServerId = effect.serverId))
                    }
                }
            }
        }

        NodeDetailScaffold(
                state = state,
                chartAnimationEnabled = chartAnimationEnabled,
                onBack = { navigator.pop() },
                onTerminal = { navigator.push(SshTerminalScreen(uuid, state.node?.name ?: uuid)) },
                onEvent = viewModel::onEvent
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NodeDetailScaffold(
        state: NodeDetailContract.State,
        chartAnimationEnabled: Boolean,
        onBack: () -> Unit,
        onTerminal: () -> Unit,
        onEvent: (NodeDetailContract.Event) -> Unit
) {
    Scaffold(
            topBar = {
                NodeDetailBar(state, onBack, onTerminal)
            }
    ) { innerPadding ->
        when {
            state.isLoading -> {
                LoadingContent(modifier = Modifier.fillMaxSize().padding(innerPadding))
            }
            state.error != null -> {
                ErrorContent(
                        error = state.error,
                        onRetry = { onEvent(NodeDetailContract.Event.Retry) },
                        modifier = Modifier.fillMaxSize().padding(innerPadding)
                )
            }
            state.node != null -> {
                PullToRefreshBox(
                        isRefreshing = false,
                        onRefresh = { onEvent(NodeDetailContract.Event.Refresh) },
                        modifier = Modifier.fillMaxSize().padding(innerPadding)
                ) {
                    NodeDetailContent(
                            state = state,
                            chartAnimationEnabled = chartAnimationEnabled,
                            onLoadHoursChanged = {
                                onEvent(NodeDetailContract.Event.LoadHoursChanged(it))
                            },
                            onPingHoursChanged = {
                                onEvent(NodeDetailContract.Event.PingHoursChanged(it))
                            }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NodeDetailBar(state: NodeDetailContract.State, onBack: () -> Unit, onTerminal: () -> Unit) {
    TopAppBar(
        title = {
            Text(
                text = state.node?.name ?: stringResource(R.string.node_detail_title),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            IconButton(onClick = soundClick(onBack)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
            }
        },
        actions = {
            IconButton(
                onClick = soundClick(onTerminal),
                enabled = state.node?.isOnline == true && state.authType != AuthType.GUEST
            ) {
                Icon(Icons.Filled.Terminal, stringResource(R.string.action_ssh_terminal))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
    )
}
