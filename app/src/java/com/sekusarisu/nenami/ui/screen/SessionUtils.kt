package com.sekusarisu.nenami.ui.screen

import android.content.Context
import cafe.adriel.voyager.navigator.Navigator
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.domain.model.DashboardSession
import com.sekusarisu.nenami.domain.model.ServerInstance
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.domain.repository.SessionExpiredException
import com.sekusarisu.nenami.ui.screen.server.AddServerScreen
import com.sekusarisu.nenami.ui.screen.server.ServerListScreen
import com.sekusarisu.nenami.ui.screen.server.ServerReLoginScreen
import kotlinx.coroutines.CancellationException

private fun Throwable.isSessionAuthError(): Boolean =
    this is SessionExpiredException || message?.contains("401 Unauthorized") == true

data class SessionRecovery(val serverId: Long, val authType: AuthType)

internal suspend fun ServerRepository.withActiveSession(
    context: Context,
    guestMessage: Int? = null,
    onError: (Exception, SessionRecovery?) -> Unit,
    block: suspend (DashboardSession, ServerInstance) -> Unit
) {
    var server: ServerInstance? = null
    try {
        server = getActive() ?: error(context.getString(R.string.error_no_server_selected))
        if (guestMessage != null && server.authType == AuthType.GUEST) error(context.getString(guestMessage))
        block(ensureSession(server), server)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val recovery = if (server != null && server.authType != AuthType.GUEST && e.isSessionAuthError()) {
            SessionRecovery(server.id, server.authType)
        } else null
        onError(e, recovery)
    }
}

internal fun Navigator.recoverSession(recovery: SessionRecovery) {
    val screen = when (recovery.authType) {
        AuthType.PAT -> AddServerScreen(editServerId = recovery.serverId)
        AuthType.PASSWORD -> ServerReLoginScreen(recovery.serverId)
        AuthType.GUEST -> return
    }
    replaceAll(ServerListScreen())
    push(screen)
}
