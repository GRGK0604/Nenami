package com.sekusarisu.nenami.ui.screen.nodedetail

import android.content.Context
import cafe.adriel.voyager.core.model.screenModelScope
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.*
import com.sekusarisu.nenami.domain.repository.NodeRepository
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.mvi.MviViewModel
import com.sekusarisu.nenami.ui.screen.isSessionAuthError
import java.time.Instant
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
    }

    override fun onEvent(event: NodeDetailContract.Event) {
        when (event) {
            NodeDetailContract.Event.Refresh, NodeDetailContract.Event.Retry -> startStream()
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

    private fun startStream() {
        onScreenStopped()
        setState { copy(isLoading = node == null, error = null) }
        stream = screenModelScope.launch {
            var server: ServerInstance? = null
            try {
                server = serverRepository.getActive()
                    ?: error(context.getString(R.string.error_no_server_selected))
                val connection = serverRepository.ensureSession(server)
                nodeRepository.observeNodes(connection).collect { snapshot ->
                    val node = snapshot.nodes.find { it.uuid == uuid }
                        ?: error(context.getString(R.string.node_detail_not_found))
                    now = snapshot.now
                    if (node.isOnline) appendSample(node)
                    setState {
                        copy(
                            node = node,
                            isLoading = false,
                            authType = server.authType,
                            realtimeLoadChartData = realtime.chart()
                        )
                    }
                    if (session == null) {
                        session = connection
                        loadRecords()
                        loadPing()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = context.getString(R.string.node_detail_load_failed, e.message)
                setState { copy(isLoading = false, error = message) }
                if (server != null && e.isSessionAuthError()) {
                    when (server.authType) {
                        AuthType.PAT -> sendEffect(NodeDetailContract.Effect.NavigateToServerEdit(server.id))
                        AuthType.PASSWORD -> sendEffect(NodeDetailContract.Effect.NavigateToServerRelogin(server.id))
                        AuthType.GUEST -> return@launch
                    }
                    sendEffect(NodeDetailContract.Effect.ShowToast(message))
                }
            }
        }
    }

    private fun appendSample(node: Node) {
        val time = Instant.ofEpochMilli(now).toString()
        if (realtime.lastOrNull()?.time == time) return
        if (realtime.size == 120) realtime.removeFirst()
        realtime.addLast(LoadRecord(
            time = time,
            cpu = node.cpuUsage,
            ramPercent = if (node.memTotal > 0) node.memUsed * 100.0 / node.memTotal else 0.0,
            netIn = node.netIn,
            netOut = node.netOut,
            process = node.processes,
            connections = node.tcp,
            connectionsUdp = node.udp
        ))
    }

    private fun loadRecords() {
        loadJob?.cancel()
        val hours = currentState.selectedLoadHours
        val connection = session ?: return
        val node = currentState.node ?: return
        setState { copy(isLoadRecordsLoading = hours > 0, loadChartData = NodeDetailContract.LoadChartData()) }
        if (hours == 0) return
        loadJob = screenModelScope.launch {
            try {
                val records = nodeRepository.loadHistory(connection, node, now, hours)
                setState { copy(loadChartData = records.chart(), isLoadRecordsLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setState { copy(isLoadRecordsLoading = false) }
                reportHistoryError(e)
            }
        }
    }

    private fun loadPing() {
        pingJob?.cancel()
        val connection = session ?: return
        val hours = currentState.selectedPingHours
        setState { copy(isPingRecordsLoading = true, pingTasks = emptyList(), pingChartByTaskId = emptyMap()) }
        pingJob = screenModelScope.launch {
            try {
                val history = nodeRepository.pingHistory(connection, uuid, now, hours)
                val charts = history.records.groupBy { it.taskId }.mapValues { (_, points) ->
                    NodeDetailContract.PingChartData(points.map { it.value }, points.map { it.time })
                }
                setState { copy(pingTasks = history.tasks, pingChartByTaskId = charts, isPingRecordsLoading = false) }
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

    private fun List<LoadRecord>.chart() = NodeDetailContract.LoadChartData(
        timeLabels = map { it.time },
        cpuSeries = map { it.cpu },
        ramSeries = map { it.ramPercent },
        netInSeries = map { it.netIn.toDouble() },
        netOutSeries = map { it.netOut.toDouble() },
        tcpSeries = map { it.connections },
        udpSeries = map { it.connectionsUdp },
        processSeries = map { it.process.toDouble() }
    )
}
