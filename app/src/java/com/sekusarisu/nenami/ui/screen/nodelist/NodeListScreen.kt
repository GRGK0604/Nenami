package com.sekusarisu.nenami.ui.screen.nodelist

import android.widget.Toast
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.ui.screen.client.ClientManagementScreen
import com.sekusarisu.nenami.ui.screen.nodedetail.NodeDetailScreen
import com.sekusarisu.nenami.ui.screen.server.AddServerScreen
import com.sekusarisu.nenami.ui.screen.server.ServerListScreen
import com.sekusarisu.nenami.ui.screen.server.ServerReLoginScreen
import com.sekusarisu.nenami.ui.screen.soundClick

class NodeListScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val viewModel = koinScreenModel<NodeListViewModel>()
        val state by viewModel.state.collectAsStateWithLifecycle()
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        var isAllExpanded by remember { mutableStateOf(true) }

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

        val navigateBack = remember(navigator) {
            {
                navigator.pop()
                Unit
            }
        }
        val manageClients = remember(viewModel) {
            { viewModel.onEvent(NodeListContract.Event.ManageClientsClicked) }
        }
        val toggleExpand = remember { { isAllExpanded = !isAllExpanded } }

        LaunchedEffect(Unit) {
            viewModel.effect.collect { effect ->
                when (effect) {
                    is NodeListContract.Effect.ShowToast -> {
                        Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
                    }
                    is NodeListContract.Effect.NavigateToNodeDetail -> {
                        navigator.push(NodeDetailScreen(effect.uuid))
                    }
                    is NodeListContract.Effect.NavigateToClientManagement -> {
                        navigator.push(ClientManagementScreen())
                    }
                    is NodeListContract.Effect.NavigateToServerRelogin -> {
                        navigator.replaceAll(ServerListScreen())
                        navigator.push(
                                ServerReLoginScreen(
                                        serverId = effect.serverId,
                                )
                        )
                    }
                    is NodeListContract.Effect.NavigateToServerEdit -> {
                        navigator.replaceAll(ServerListScreen())
                        navigator.push(AddServerScreen(editServerId = effect.serverId))
                    }
                }
            }
        }

        NodeListScaffoldContent(
                state = state,
                isAllExpanded = isAllExpanded,
                onBackClick = soundClick(navigateBack),
                onManageClientsClick = soundClick(manageClients),
                onToggleExpandClick = soundClick(toggleExpand),
                onRefresh = { viewModel.onEvent(NodeListContract.Event.Refresh) },
                onRetry = { viewModel.onEvent(NodeListContract.Event.Retry) },
                onEvent = viewModel::onEvent
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NodeListScaffoldContent(
        state: NodeListContract.State,
        isAllExpanded: Boolean,
        onBackClick: () -> Unit,
        onManageClientsClick: () -> Unit,
        onToggleExpandClick: () -> Unit,
        onRefresh: () -> Unit,
        onRetry: () -> Unit,
        onEvent: (NodeListContract.Event) -> Unit,
        modifier: Modifier = Modifier
) {
    Scaffold(
            modifier = modifier,
            topBar = {
                NodeListTopBar(state.serverName, isAllExpanded, onBackClick, onManageClientsClick, onToggleExpandClick)
            }
    ) { innerPadding ->
        when {
            state.isLoading -> {
                LoadingContent(modifier = Modifier.fillMaxSize().padding(innerPadding))
            }
            state.error != null -> {
                ErrorContent(
                        error = state.error,
                        onRetry = onRetry,
                        modifier = Modifier.fillMaxSize().padding(innerPadding)
                )
            }
            else -> {
                PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize().padding(innerPadding)
                ) {
                    NodeListContent(
                            state = state,
                            onEvent = onEvent,
                            isAllExpanded = isAllExpanded
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NodeListTopBar(
    serverName: String,
    isAllExpanded: Boolean,
    onBackClick: () -> Unit,
    onManageClientsClick: () -> Unit,
    onToggleExpandClick: () -> Unit
) {
    TopAppBar(
            title = {
                Text(
                        text =
                                serverName.ifBlank {
                                    stringResource(R.string.node_list)
                                },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                )
            },
            navigationIcon = {
                IconButton(onClick = onBackClick) {
                    Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                    )
                }
            },
            actions = {
                IconButton(onClick = onManageClientsClick) {
                    Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription =
                                    stringResource(R.string.client_management_title)
                    )
                }
                IconButton(onClick = onToggleExpandClick) {
                    Icon(
                            imageVector =
                                    if (isAllExpanded) Icons.Default.UnfoldLess
                                    else Icons.Default.UnfoldMore,
                            contentDescription =
                                    if (isAllExpanded)
                                            stringResource(R.string.node_collapse)
                                    else stringResource(R.string.node_expand)
                    )
                }
            },
            colors =
                    TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                    )
    )
}

@Composable
private fun NodeListContent(
        state: NodeListContract.State,
        onEvent: (NodeListContract.Event) -> Unit,
        isAllExpanded: Boolean
) {
    val filteredNodes = remember(state.nodes, state.searchQuery, state.selectedGroup, state.statusFilter) {
        filterNodes(state.nodes, state.searchQuery, state.selectedGroup, state.statusFilter)
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize()
            .swipeGroups(state.groups, state.selectedGroup, onEvent)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SearchBar(
                    query = state.searchQuery,
                    onQueryChange = { onEvent(NodeListContract.Event.SearchQueryChanged(it)) }
            )
        }

        item {
            OverviewCard(
                    onlineCount = state.onlineCount,
                    offlineCount = state.offlineCount,
                    totalCount = state.totalCount,
                    totalNetIn = state.totalNetIn,
                    totalNetOut = state.totalNetOut,
                    totalTrafficUp = state.totalTrafficUp,
                    totalTrafficDown = state.totalTrafficDown,
                    statusFilter = state.statusFilter,
                    onStatusFilterSelected = {
                        onEvent(NodeListContract.Event.StatusFilterSelected(it))
                    }
            )
        }

        if (state.groups.isNotEmpty()) {
            item {
                GroupFilterRow(
                        groups = state.groups,
                        selectedGroup = state.selectedGroup,
                        onGroupSelected = { onEvent(NodeListContract.Event.GroupSelected(it)) }
                )
            }
        }

        if (filteredNodes.isEmpty()) {
            item {
                EmptyNodeList(
                        hasSearchQuery = state.searchQuery.isNotBlank(),
                        hasGroupFilter = state.selectedGroup != null,
                        hasStatusFilter =
                                state.statusFilter != NodeListContract.StatusFilter.ALL
                )
            }
        } else {
            items(filteredNodes, key = { it.uuid }) { node ->
                val onNodeClick = remember(node.uuid, onEvent) {
                    { onEvent(NodeListContract.Event.NodeClicked(node.uuid)) }
                }
                val onNodeCardClick = soundClick(onNodeClick)
                NodeCard(
                        node = node,
                        onClick = onNodeCardClick,
                        isExpanded = isAllExpanded
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private fun Modifier.swipeGroups(
    groups: List<String>,
    selected: String?,
    onEvent: (NodeListContract.Event) -> Unit
): Modifier {
    if (groups.isEmpty()) return this
    return pointerInput(groups, selected) {
        val choices = listOf(null) + groups
        var drag = 0f
        detectHorizontalDragGestures(
            onDragStart = { drag = 0f },
            onHorizontalDrag = { _, delta -> drag += delta },
            onDragEnd = {
                val index = choices.indexOf(selected)
                when {
                    drag > 100f && index > 0 -> onEvent(NodeListContract.Event.GroupSelected(choices[index - 1]))
                    drag < -100f && index < choices.lastIndex -> onEvent(NodeListContract.Event.GroupSelected(choices[index + 1]))
                }
            }
        )
    }
}

private fun filterNodes(
        nodes: List<com.sekusarisu.nenami.domain.model.Node>,
        searchQuery: String,
        selectedGroup: String?,
        statusFilter: NodeListContract.StatusFilter
): List<com.sekusarisu.nenami.domain.model.Node> {
    val trimmedQuery = searchQuery.trim()
    return nodes.filter { node ->
        val matchesSearch =
                trimmedQuery.isBlank() ||
                        node.name.contains(trimmedQuery, ignoreCase = true) ||
                        node.region.contains(trimmedQuery, ignoreCase = true) ||
                        node.os.contains(trimmedQuery, ignoreCase = true) ||
                        node.cpuName.contains(trimmedQuery, ignoreCase = true)

        val matchesGroup = selectedGroup == null || selectedGroup in node.groups
        val matchesStatus =
                when (statusFilter) {
                    NodeListContract.StatusFilter.ALL -> true
                    NodeListContract.StatusFilter.ONLINE -> node.isOnline
                    NodeListContract.StatusFilter.OFFLINE -> !node.isOnline
                }

        matchesSearch && matchesGroup && matchesStatus
    }
}
