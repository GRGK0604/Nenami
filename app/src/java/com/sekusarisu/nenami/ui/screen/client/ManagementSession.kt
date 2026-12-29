package com.sekusarisu.nenami.ui.screen.client

import android.content.Context
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.DashboardSession
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.ui.screen.withActiveSession

internal class ManagementSession(
    private val repository: ServerRepository,
    private val context: Context,
    private val guestMessage: Int,
    private val sendEffect: (ManagementEffect) -> Unit,
    private val onExpired: () -> Unit
) {
    suspend fun run(
        directory: ClientDirectory? = null,
        onError: (Throwable) -> Unit,
        block: suspend (DashboardSession, Long) -> Unit
    ) {
        repository.withActiveSession(context, guestMessage, onError = { e, recovery ->
            if (recovery == null) {
                onError(e)
            } else {
                onExpired()
                sendEffect(ManagementEffect.ShowToast(e.message ?: context.getString(R.string.error_no_session)))
                sendEffect(ManagementEffect.RecoverSession(recovery))
            }
        }) { session, server ->
            if (directory != null) {
                check(directory.serverId == server.id && directory.baseUrl == session.baseUrl) {
                    "面板已切换，请刷新后重试"
                }
            }
            block(session, server.id)
        }
    }
}
