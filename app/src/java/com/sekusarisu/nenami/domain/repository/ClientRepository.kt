package com.sekusarisu.nenami.domain.repository

import com.sekusarisu.nenami.domain.model.DashboardSession
import com.sekusarisu.nenami.domain.model.ManagedClient
import com.sekusarisu.nenami.domain.model.ManagedClientDraft

interface ClientRepository {
    suspend fun listClients(session: DashboardSession): List<ManagedClient>
    suspend fun getClient(session: DashboardSession, uuid: String): ManagedClient
    suspend fun updateClient(session: DashboardSession, uuid: String, draft: ManagedClientDraft)
    suspend fun deleteClient(session: DashboardSession, uuid: String)
    suspend fun reorderClients(session: DashboardSession, weights: Map<String, Int>)
}
