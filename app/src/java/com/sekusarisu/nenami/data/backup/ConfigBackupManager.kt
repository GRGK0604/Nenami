package com.sekusarisu.nenami.data.backup

import android.content.Context
import android.net.Uri
import com.sekusarisu.nenami.data.local.preferences.UserPreferencesRepository
import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.domain.model.isNezhaPat
import com.sekusarisu.nenami.domain.model.ServerInstance
import com.sekusarisu.nenami.domain.model.TerminalSnippet
import com.sekusarisu.nenami.domain.repository.ServerRepository
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class ConfigBackupManager(
        private val context: Context,
        private val serverRepository: ServerRepository,
        private val userPreferencesRepository: UserPreferencesRepository
) {

    private val json = Json {
        ignoreUnknownKeys = false
        prettyPrint = true
        encodeDefaults = true
    }

    suspend fun exportToUri(uri: Uri): ConfigExportSummary {
        val servers = serverRepository.getAll()
        val snippets = userPreferencesRepository.terminalSnippets.first()
        val backup =
                ConfigBackup(
                        version = ConfigBackup.CURRENT_VERSION,
                        servers = servers.map { it.toBackupServer() },
                        snippets = snippets
                )

        val content = json.encodeToString(backup)
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
            writer.write(content)
        } ?: throw IllegalStateException("无法打开备份文件进行写入")

        return ConfigExportSummary(serverCount = servers.size, snippetCount = snippets.size)
    }

    suspend fun importFromUri(uri: Uri): ConfigImportSummary {
        val content =
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                    reader.readText()
                } ?: throw IllegalStateException("无法读取备份文件")

        val root = json.parseToJsonElement(content).jsonObject
        require(root["version"]?.jsonPrimitive?.intOrNull == ConfigBackup.CURRENT_VERSION) {
            "仅支持版本 ${ConfigBackup.CURRENT_VERSION} 的 Nezha 备份"
        }
        val backup = json.decodeFromJsonElement<ConfigBackup>(root)

        val existingServers = serverRepository.getAll()
        val currentSnippets = userPreferencesRepository.terminalSnippets.first()

        var addedServerCount = 0
        var updatedServerCount = 0
        var skippedServerCount = 0
        var activeServerIdToRestore: Long? = null

        val existingServersByKey = existingServers.associateBy { it.mergeKey() }.toMutableMap()

        backup.servers.forEach { backupServer ->
            val normalizedServer = backupServer.toValidatedServerOrNull()
            if (normalizedServer == null) {
                skippedServerCount++
                return@forEach
            }

            val existing = existingServersByKey[normalizedServer.mergeKey()]
            if (existing != null) {
                val updated =
                        existing.copy(
                                name = normalizedServer.name,
                                baseUrl = normalizedServer.baseUrl,
                                username = normalizedServer.username,
                                password = normalizedServer.password,
                                sessionToken = null,
                                authType = normalizedServer.authType,
                                pat = normalizedServer.pat
                        )
                serverRepository.update(updated)
                existingServersByKey[updated.mergeKey()] = updated
                updatedServerCount++
                if (backupServer.isActive) {
                    activeServerIdToRestore = updated.id
                }
            } else {
                val newId = serverRepository.add(normalizedServer.copy(isActive = false))
                val inserted = normalizedServer.copy(id = newId, isActive = false)
                existingServersByKey[inserted.mergeKey()] = inserted
                addedServerCount++
                if (backupServer.isActive) {
                    activeServerIdToRestore = newId
                }
            }
        }

        activeServerIdToRestore?.let { activeServerId ->
            serverRepository.setActive(activeServerId)
        }

        val mergedSnippets = currentSnippets.toMutableList()
        var addedSnippetCount = 0
        var updatedSnippetCount = 0
        var skippedSnippetCount = 0

        backup.snippets.forEach { rawSnippet ->
            val snippet = rawSnippet.normalizedOrNull()
            if (snippet == null) {
                skippedSnippetCount++
                return@forEach
            }

            val sameIdIndex = mergedSnippets.indexOfFirst { it.id == snippet.id }
            if (sameIdIndex >= 0) {
                mergedSnippets[sameIdIndex] = snippet
                updatedSnippetCount++
                return@forEach
            }

            val sameContentIndex =
                    mergedSnippets.indexOfFirst {
                        it.title.trim() == snippet.title &&
                                normalizeSnippetContent(it.content) == snippet.content
                    }
            if (sameContentIndex >= 0) {
                val existing = mergedSnippets[sameContentIndex]
                mergedSnippets[sameContentIndex] =
                        existing.copy(
                                title = snippet.title,
                                content = snippet.content,
                                appendEnter = snippet.appendEnter
                        )
                updatedSnippetCount++
                return@forEach
            }

            mergedSnippets += snippet
            addedSnippetCount++
        }

        userPreferencesRepository.setTerminalSnippets(
                mergedSnippets.sortedBy { it.title.lowercase() }
        )

        return ConfigImportSummary(
                addedServerCount = addedServerCount,
                updatedServerCount = updatedServerCount,
                skippedServerCount = skippedServerCount,
                addedSnippetCount = addedSnippetCount,
                updatedSnippetCount = updatedSnippetCount,
                skippedSnippetCount = skippedSnippetCount
        )
    }

    private fun ServerInstance.toBackupServer(): BackupServer {
        return BackupServer(
                name = name,
                baseUrl = baseUrl.trim().trimEnd('/'),
                username = username.trim(),
                password = password,
                isActive = isActive,
                createdAt = createdAt,
                authType = authType,
                pat = pat
        )
    }

    private fun BackupServer.toValidatedServerOrNull(): ServerInstance? {
        val normalizedName = name.trim()
        val normalizedBaseUrl = baseUrl.trim().trimEnd('/')
        val normalizedUsername = username.trim()
        val normalizedPat = pat?.trim()?.ifBlank { null }

        if (normalizedName.isBlank() || normalizedBaseUrl.isBlank()) {
            return null
        }

        return when (authType) {
            AuthType.PASSWORD -> {
                if (normalizedUsername.isBlank() || password.isBlank()) {
                    null
                } else {
                    ServerInstance(
                            name = normalizedName,
                            baseUrl = normalizedBaseUrl,
                            username = normalizedUsername,
                            password = password,
                            isActive = false,
                            createdAt = createdAt,
                            authType = authType,
                            pat = null
                    )
                }
            }
            AuthType.PAT -> {
                if (normalizedPat == null || !normalizedPat.isNezhaPat()) {
                    null
                } else {
                    ServerInstance(
                            name = normalizedName,
                            baseUrl = normalizedBaseUrl,
                            username = "",
                            password = "",
                            isActive = false,
                            createdAt = createdAt,
                            authType = authType,
                            pat = normalizedPat
                    )
                }
            }
            AuthType.GUEST -> {
                ServerInstance(
                        name = normalizedName,
                        baseUrl = normalizedBaseUrl,
                        username = "",
                        password = "",
                        isActive = false,
                        createdAt = createdAt,
                        authType = authType,
                        pat = null
                )
            }
        }
    }

    private fun ServerInstance.mergeKey(): String {
        return buildString {
            append(baseUrl.trim().trimEnd('/'))
            append('|')
            append(authType.name)
            append('|')
            append(username.trim())
        }
    }

    private fun TerminalSnippet.normalizedOrNull(): TerminalSnippet? {
        val normalizedTitle = title.trim()
        val normalizedContent = normalizeSnippetContent(content)
        if (id.isBlank() || normalizedTitle.isBlank() || normalizedContent.isBlank()) {
            return null
        }
        return copy(title = normalizedTitle, content = normalizedContent)
    }

    private fun normalizeSnippetContent(content: String): String {
        return content.replace("\r\n", "\n").replace('\r', '\n')
    }
}
