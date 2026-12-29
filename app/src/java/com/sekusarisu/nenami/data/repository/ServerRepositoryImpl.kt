package com.sekusarisu.nenami.data.repository

import com.sekusarisu.nenami.data.local.crypto.CryptoManager
import androidx.room.withTransaction
import com.sekusarisu.nenami.data.local.NenamiDatabase
import com.sekusarisu.nenami.data.local.entity.ServerInstanceEntity
import com.sekusarisu.nenami.data.remote.NezhaApi
import com.sekusarisu.nenami.data.remote.items
import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.domain.model.isNezhaPat
import com.sekusarisu.nenami.domain.model.DashboardSession
import com.sekusarisu.nenami.domain.model.ServerInstance
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.domain.repository.SessionExpiredException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class ServerRepositoryImpl(
    private val database: NenamiDatabase,
    private val cryptoManager: CryptoManager,
    private val api: NezhaApi
) : ServerRepository {

    private val dao = database.serverInstanceDao()

    override fun getAllFlow(): Flow<List<ServerInstance>> =
        dao.getAllFlow().map { entities -> entities.map { it.toDomain() } }.flowOn(Dispatchers.IO)

    override suspend fun getActive() = withContext(Dispatchers.IO) { dao.getActive()?.toDomain() }

    override suspend fun getById(id: Long) = withContext(Dispatchers.IO) { dao.getById(id)?.toDomain() }

    override suspend fun addAndActivate(instance: ServerInstance) {
        database.withTransaction {
            setActive(dao.insert(instance.toEntity()))
        }
    }

    override suspend fun update(instance: ServerInstance) {
        val entity = withContext(Dispatchers.IO) { instance.toEntity() }
        database.withTransaction {
            val current = checkNotNull(dao.getById(instance.id)) { "服务器实例已不存在" }
            dao.update(entity.copy(isActive = current.isActive))
        }
    }

    override suspend fun remove(id: Long) {
        val entity = dao.getById(id) ?: return
        dao.delete(entity)
    }

    override suspend fun setActive(id: Long) {
        check(dao.activateById(id) > 0) { "服务器实例已不存在" }
    }

    override suspend fun testConnection(instance: ServerInstance): String? {
        val session = authenticate(instance)
        // /setting is public even with force_auth. Validate actual inventory access first.
        if (instance.authType == AuthType.PAT) {
            api.get(session, "server").items()
            return null
        }
        api.get(session, "server-group").items()
        return api.get(session, "setting").jsonObject["version"]?.jsonPrimitive?.contentOrNull
    }

    private suspend fun authenticate(instance: ServerInstance): DashboardSession =
        when (instance.authType) {
            AuthType.GUEST -> DashboardSession(instance.baseUrl)
            AuthType.PAT -> {
                val pat = instance.pat?.trim().orEmpty()
                if (!pat.isNezhaPat()) {
                    throw SessionExpiredException("请填写以 nzp_ 开头的 Nezha 个人访问令牌")
                }
                DashboardSession(instance.baseUrl, pat)
            }
            AuthType.PASSWORD -> api.login(instance.baseUrl, instance.username, instance.password)
        }

    override suspend fun relogin(instance: ServerInstance) {
        require(instance.authType == AuthType.PASSWORD)
        val session = authenticate(instance)
        update(instance.copy(sessionToken = session.token))
    }

    override suspend fun ensureSession(instance: ServerInstance): DashboardSession {
        val token = instance.sessionToken
        if (instance.authType == AuthType.PASSWORD && !token.isNullOrBlank()) {
            try {
                return api.restore(instance.baseUrl, token)
            } catch (_: SessionExpiredException) {
                dao.updateSessionToken(instance.id, null)
            }
        }
        val session = authenticate(instance)
        if (instance.authType == AuthType.PASSWORD) {
            val encrypted = withContext(Dispatchers.IO) { cryptoManager.encrypt(checkNotNull(session.token)) }
            dao.updateSessionToken(instance.id, encrypted)
        }
        return session
    }

    private fun ServerInstanceEntity.toDomain() = ServerInstance(
        id = id,
        name = name,
        baseUrl = baseUrl,
        username = decryptOrNull(encryptedUsername).orEmpty(),
        password = decryptOrNull(encryptedPassword).orEmpty(),
        sessionToken = encryptedSessionToken?.let(::decryptOrNull),
        isActive = isActive,
        createdAt = createdAt,
        authType = AuthType.valueOf(authType),
        pat = encryptedPat?.let(::decryptOrNull)
    )

    // Restoring the database on another device does not restore its Android KeyStore keys.
    private fun decryptOrNull(value: String): String? =
        runCatching { cryptoManager.decrypt(value) }.getOrNull()

    private fun ServerInstance.toEntity() = ServerInstanceEntity(
        id = id,
        name = name,
        baseUrl = baseUrl,
        encryptedUsername = cryptoManager.encrypt(username),
        encryptedPassword = cryptoManager.encrypt(password),
        encryptedSessionToken = sessionToken?.let(cryptoManager::encrypt),
        isActive = isActive,
        createdAt = createdAt,
        authType = authType.name,
        encryptedPat = pat?.let(cryptoManager::encrypt)
    )
}
