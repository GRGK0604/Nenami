package com.sekusarisu.nenami.domain.repository

import com.sekusarisu.nenami.domain.model.DashboardSession
import com.sekusarisu.nenami.domain.model.LoadRecord
import com.sekusarisu.nenami.domain.model.Node
import com.sekusarisu.nenami.domain.model.PingHistory
import kotlinx.coroutines.flow.Flow

data class NodeSnapshot(val now: Long, val nodes: List<Node>)

interface NodeRepository {
    fun observeNodes(session: DashboardSession): Flow<NodeSnapshot>

    suspend fun loadHistory(session: DashboardSession, node: Node, now: Long, hours: Int): List<LoadRecord>

    suspend fun pingHistory(session: DashboardSession, uuid: String, now: Long, hours: Int): PingHistory
}
