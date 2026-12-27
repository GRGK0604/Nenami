package com.sekusarisu.nenami.domain.repository

import com.sekusarisu.nenami.domain.model.*

interface PingTaskRepository {
    suspend fun listPingTasks(session: DashboardSession, clients: List<ManagedClient>): List<AdminPingTask>
    suspend fun addPingTask(session: DashboardSession, draft: AdminPingTaskDraft)
    suspend fun updatePingTasks(session: DashboardSession, original: List<AdminPingTask>, tasks: List<AdminPingTask>)
    suspend fun deletePingTasks(session: DashboardSession, ids: List<String>)
    suspend fun reorderPingTasks(session: DashboardSession, weights: Map<String, Int>)
}
