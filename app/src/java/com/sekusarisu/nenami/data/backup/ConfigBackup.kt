package com.sekusarisu.nenami.data.backup

import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.domain.model.TerminalSnippet
import kotlinx.serialization.Serializable

@Serializable
data class ConfigBackup(
        val version: Int,
        val exportedAt: Long = System.currentTimeMillis(),
        val servers: List<BackupServer> = emptyList(),
        val snippets: List<TerminalSnippet> = emptyList()
) {
    companion object {
        const val CURRENT_VERSION = 2
    }
}

@Serializable
data class BackupServer(
        val name: String,
        val baseUrl: String,
        val username: String = "",
        val password: String = "",
        val isActive: Boolean = false,
        val createdAt: Long = System.currentTimeMillis(),
        val authType: AuthType,
        val pat: String? = null
)

data class ConfigExportSummary(
        val serverCount: Int,
        val snippetCount: Int
)

data class ConfigImportSummary(
        val addedServerCount: Int,
        val updatedServerCount: Int,
        val skippedServerCount: Int,
        val addedSnippetCount: Int,
        val updatedSnippetCount: Int,
        val skippedSnippetCount: Int
)
