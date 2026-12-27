package com.sekusarisu.nenami.ui.screen.client

import android.content.Context
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.domain.model.DashboardSession
import com.sekusarisu.nenami.domain.model.ServerInstance
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.ui.screen.isSessionAuthError
import kotlinx.coroutines.CancellationException

internal class ManagementSession(
    private val repository: ServerRepository,
    private val context: Context,
    private val guestMessage: Int,
    private val sendEffect: (ManagementEffect) -> Unit,
    private val onExpired: () -> Unit
) {
    suspend fun run(
        onError: (Throwable) -> Unit,
        block: suspend (DashboardSession, Long) -> Unit
    ) {
        var server: ServerInstance? = null
        try {
            server = repository.getActive() ?: error(context.getString(R.string.error_no_server_selected))
            check(server.authType != AuthType.GUEST) { context.getString(guestMessage) }
            block(repository.ensureSession(server), server.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (server == null || server.authType == AuthType.GUEST || !e.isSessionAuthError()) {
                onError(e)
                return
            }
            onExpired()
            sendEffect(ManagementEffect.ShowToast(e.message ?: context.getString(R.string.error_no_session)))
            sendEffect(
                if (server.authType == AuthType.PAT) ManagementEffect.NavigateToServerEdit(server.id)
                else ManagementEffect.NavigateToServerRelogin(server.id)
            )
        }
    }
}
