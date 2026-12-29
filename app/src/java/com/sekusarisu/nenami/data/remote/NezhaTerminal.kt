package com.sekusarisu.nenami.data.remote

import com.sekusarisu.nenami.domain.model.DashboardSession
import com.sekusarisu.nenami.domain.model.dashboardUri
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.websocket.Frame
import java.util.UUID
import kotlinx.serialization.json.*

internal suspend fun NezhaApi.terminal(
    session: DashboardSession,
    serverId: String,
    block: suspend DefaultClientWebSocketSession.() -> Unit
) {
    val id = serverId.toULong()
    val request = buildJsonObject {
        put("protocol", if (dashboardUri(session.baseUrl).scheme == "https") "wss" else "ws")
        put("server_id", JsonPrimitive(id))
    }
    val data = post(session, "terminal", request).jsonObject
    require(data.getValue("server_id").jsonPrimitive.content.toULong() == id)
    val stream = UUID.fromString(data.getValue("session_id").jsonPrimitive.content)
    socket(session, "terminal/$stream", block)
}

// The agent consumes a one-byte discriminator on input only. Output is raw PTY data.
internal fun terminalInput(bytes: ByteArray) = Frame.Binary(true, byteArrayOf(0) + bytes)

internal fun terminalResize(cols: Int, rows: Int): Frame.Binary {
    val size = buildJsonObject {
        put("Cols", cols.coerceIn(2, 1000))
        put("Rows", rows.coerceIn(2, 500))
    }
    return Frame.Binary(true, byteArrayOf(1) + size.toString().encodeToByteArray())
}
