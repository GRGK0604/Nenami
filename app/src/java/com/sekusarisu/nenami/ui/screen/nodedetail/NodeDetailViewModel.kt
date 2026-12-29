package com.sekusarisu.nenami.ui.screen.nodedetail

import android.content.Context
import cafe.adriel.voyager.core.model.screenModelScope
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.*
import com.sekusarisu.nenami.domain.repository.NodeRepository
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.mvi.MviViewModel
import com.sekusarisu.nenami.ui.screen.withActiveSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class NodeDetailViewModel(
    private val uuid: String,
    private val nodeRepository: NodeRepository,
    private val serverRepository: ServerRepository,
    private val context: Context
) : MviViewModel<NodeDetailContract.State, NodeDetailContract.Event, NodeDetailContract.Effect>(
    NodeDetailContract.State()
) {
    private var stream: Job? = null
    private var loadJob: Job? = null
    private var pingJob: Job? = null
    private var session: DashboardSession? = null
    private var now = 0L
    private var loadDay: List<LoadRecord>? = null
    private var pingDay: List<PingTask>? = null
    private val realtime = ArrayDeque<LoadRecord>(120)

    fun onScreenStarted() {
        if (stream == null) startStream()
    }

    fun onScreenStopped() {
        stream?.cancel()
        stream = null
        session = null
        loadJob?.cancel()
        pingJob?.cancel()
        loadDay = null
        pingDay = null
    }

    override fun onEvent(event: NodeDetailContract.Event) {
        when (event) {
            NodeDetailContract.Event.Refresh -> startStream(refresh = true)
            NodeDetailContract.Event.Retry -> startStream()
            is NodeDetailContract.Event.LoadHoursChanged -> {
                setState { copy(selectedLoadHours = event.hours) }
                loadRecords()
            }
            is NodeDetailContract.Event.PingHoursChanged -> {
                setState { copy(selectedPingHours = event.hours) }
                loadPing()
            }
        }
    }

    private fun startStream(refresh: Boolean = false) {
        onScreenStopped()
        setState { copy(isLoading = node == null, isRefreshing = refresh, error = null) }
        stream = screenModelScope.launch {
            serverRepository.withActiveSession(context, onError = { e, recovery ->
                val message = context.getString(R.string.node_load_failed, e.message)
                setState { copy(isLoading = false, isRefreshing = false, error = message) }
                if (recovery != null) {
                    sendEffect(NodeDetailContract.Effect.ShowToast(message))
                    sendEffect(NodeDetailContract.Effect.RecoverSession(recovery))
                }
            }) { connection, server ->
                nodeRepository.observeNodes(connection).collect { snapshot ->
                    val node = snapshot.nodes.find { it.uuid == uuid }
                        ?: error(context.getString(R.string.node_detail_not_found))
                    now = snapshot.now
                    val newSample = node.isOnline && realtime.lastOrNull()?.timeMillis != now
                    if (newSample) appendSample(node)
                    setState {
                        copy(
                            node = node,
                            isLoading = false,
                            authType = server.authType,
                            isRefreshing = false,
                            loadRecords = if (newSample && selectedLoadHours == 0) realtime.toList() else loadRecords
                        )
                    }
                    if (session == null) {
                        session = connection
                        if (currentState.selectedLoadHours != 0) loadRecords()
                        loadPing()
                    }
                }
            }
        }
    }

    private fun appendSample(node: Node) {
        if (realtime.size == 120) realtime.removeFirst()
        realtime.addLast(LoadRecord(
            timeMillis = now,
            cpu = node.cpuUsage,
            ramPercent = if (node.memTotal > 0) node.memUsed * 100.0 / node.memTotal else null,
            netIn = node.netIn.toDouble(),
            netOut = node.netOut.toDouble(),
            process = node.processes.toDouble(),
            connections = node.tcp.toDouble(),
            connectionsUdp = node.udp.toDouble()
        ))
    }

    private fun loadRecords() {
        val hours = currentState.selectedLoadHours
        if (hours == 0) {
            setState { copy(loadRecords = realtime.toList(), isLoadRecordsLoading = false) }
            return
        }
        val records = loadDay
        if (records != null) {
            val window = (now - hours * 3_600_000L)..now
            setState { copy(loadRecords = records.filter { it.timeMillis in window }, isLoadRecordsLoading = false) }
            return
        }
        setState { copy(isLoadRecordsLoading = true, loadRecords = emptyList()) }
        val connection = session ?: return
        val node = currentState.node ?: return
        if (loadJob?.isActive == true) return
        loadJob = screenModelScope.launch {
            try {
                loadDay = nodeRepository.loadHistory(connection, node)
                loadRecords()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setState { copy(isLoadRecordsLoading = false) }
                if (currentState.selectedLoadHours != 0) reportHistoryError(e)
            }
        }
    }

    private fun loadPing() {
        val tasks = pingDay
        if (tasks != null) {
            val window = (now - currentState.selectedPingHours * 3_600_000L)..now
            val visible = tasks.mapNotNull { task ->
                val points = task.points.filter { it.timeMillis in window }
                if (points.isEmpty()) null else task.copy(points = points)
            }
            setState { copy(pingTasks = visible, isPingRecordsLoading = false) }
            return
        }
        setState { copy(isPingRecordsLoading = true, pingTasks = emptyList()) }
        val connection = session ?: return
        if (pingJob?.isActive == true) return
        pingJob = screenModelScope.launch {
            try {
                pingDay = nodeRepository.pingHistory(connection, uuid)
                loadPing()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setState { copy(isPingRecordsLoading = false) }
                reportHistoryError(e)
            }
        }
    }

    private fun reportHistoryError(error: Exception) {
        val message = context.getString(R.string.node_detail_records_failed, error.message)
        sendEffect(NodeDetailContract.Effect.ShowToast(message))
    }
}
