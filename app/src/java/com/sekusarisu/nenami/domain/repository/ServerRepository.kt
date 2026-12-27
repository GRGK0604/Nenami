package com.sekusarisu.nenami.domain.repository

import com.sekusarisu.nenami.domain.model.ServerInstance
import com.sekusarisu.nenami.domain.model.DashboardSession
import kotlinx.coroutines.flow.Flow

/** 服务端实例仓库接口 */
interface ServerRepository {

    /** 获取所有实例（一次性） */
    suspend fun getAll(): List<ServerInstance>

    /** 获取所有实例（Flow，实时更新） */
    fun getAllFlow(): Flow<List<ServerInstance>>

    /** 获取当前激活的实例 */
    suspend fun getActive(): ServerInstance?

    /** 根据 ID 获取实例 */
    suspend fun getById(id: Long): ServerInstance?

    /**
     * 添加新实例
     *
     * @return 新实例的 ID
     */
    suspend fun add(instance: ServerInstance): Long

    /** 更新实例 */
    suspend fun update(instance: ServerInstance)

    /** 删除实例 */
    suspend fun remove(id: Long)

    /** 设置指定实例为活跃 */
    suspend fun setActive(id: Long)

    suspend fun testConnection(instance: ServerInstance): String?

    suspend fun relogin(instance: ServerInstance)

    suspend fun ensureSession(instance: ServerInstance): DashboardSession
}

class SessionExpiredException(message: String) : Exception(message)
