package com.sekusarisu.nenami.domain.repository

import com.sekusarisu.nenami.domain.model.DashboardSession
import com.sekusarisu.nenami.domain.model.LoadRecord
import com.sekusarisu.nenami.domain.model.Node
import com.sekusarisu.nenami.domain.model.PingTask
import kotlinx.coroutines.flow.Flow

data class NodeSnapshot(val now: Long, val nodes: List<Node>)

interface NodeRepository {
    fun observeNodes(session: DashboardSession): Flow<NodeSnapshot>

    suspend fun loadHistory(session: DashboardSession, node: Node): List<LoadRecord>

    suspend fun pingHistory(session: DashboardSession, uuid: String): List<PingTask>
}
