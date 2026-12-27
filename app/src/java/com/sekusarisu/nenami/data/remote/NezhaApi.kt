package com.sekusarisu.nenami.data.remote

import com.sekusarisu.nenami.domain.model.DashboardSession
import com.sekusarisu.nenami.domain.repository.SessionExpiredException
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import java.net.URI
import kotlinx.serialization.json.*

internal val nezhaJson = Json { ignoreUnknownKeys = true }

internal fun JsonElement.items(): JsonArray = if (this == JsonNull) JsonArray(emptyList()) else jsonArray

internal fun dashboardUri(baseUrl: String): URI {
    val uri = URI(baseUrl.trim().trimEnd('/'))
    require(uri.scheme in listOf("https", "http") && uri.host != null &&
        uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null) {
        "Nezha 面板地址无效"
    }
    return uri
}

internal fun responseData(status: Int, body: String): JsonElement {
    val envelope = runCatching { nezhaJson.parseToJsonElement(body).jsonObject }.getOrNull()
    val error = envelope?.get("error")?.jsonPrimitive?.contentOrNull
    if (status == 401 || error?.startsWith("ApiErrorUnauthorized") == true) {
        throw SessionExpiredException(error ?: "HTTP 401")
    }
    if (status !in 200..299 || envelope?.get("success") != JsonPrimitive(true)) {
        throw IllegalStateException(error ?: "Nezha 面板响应异常（HTTP $status）")
    }
    // Go omitempty suppresses data for an empty slice and successful no-content operations.
    return envelope["data"] ?: JsonNull
}

class NezhaApi(private val http: HttpClient) {
    private class Response(val data: JsonElement, val csrf: String?)

    private suspend fun request(
        session: DashboardSession,
        path: String,
        verb: HttpMethod = HttpMethod.Get,
        body: JsonElement? = null
    ): Response {
        val uri = dashboardUri(session.baseUrl)
        val response = http.request("$uri/api/v1/$path") {
            method = verb
            authorize(uri, session)
            if (body != null) {
                session.csrf?.let {
                    header(HttpHeaders.Cookie, "nz-csrf=$it")
                    header("X-CSRF-Token", it)
                }
                contentType(ContentType.Application.Json)
                setBody(body.toString())
            }
        }
        val data = responseData(response.status.value, response.bodyAsText())
        val csrf = response.headers.getAll(HttpHeaders.SetCookie).orEmpty()
            .firstOrNull { it.startsWith("nz-csrf=") }
            ?.substringBefore(';')?.substringAfter('=')?.takeIf { it.isNotBlank() }
        return Response(data, csrf)
    }

    private fun HttpRequestBuilder.authorize(uri: URI, session: DashboardSession) {
        header(HttpHeaders.Origin, "${uri.scheme}://${uri.rawAuthority}")
        session.token?.let { bearerAuth(it) }
    }

    suspend fun login(baseUrl: String, username: String, password: String): DashboardSession {
        val body = buildJsonObject {
            put("username", username.trim())
            put("password", password)
        }
        val result = request(DashboardSession(baseUrl), "login", HttpMethod.Post, body)
        val token = result.data.jsonObject.getValue("token").jsonPrimitive.contentOrNull
        require(!token.isNullOrBlank()) { "Nezha 面板未返回登录令牌" }
        return DashboardSession(baseUrl, token, result.csrf)
    }

    suspend fun restore(baseUrl: String, jwt: String): DashboardSession {
        // The authenticated GET also issues a fresh signed CSRF cookie after a process restart.
        val result = request(DashboardSession(baseUrl, jwt), "profile")
        require(result.data is JsonObject) { "Nezha 用户信息无效" }
        return DashboardSession(baseUrl, jwt, result.csrf)
    }

    suspend fun get(session: DashboardSession, path: String) = request(session, path).data

    suspend fun post(session: DashboardSession, path: String, body: JsonElement) =
        request(session, path, HttpMethod.Post, body).data

    suspend fun patch(session: DashboardSession, path: String, body: JsonObject) {
        request(session, path, HttpMethod.Patch, body)
    }

    suspend fun socket(
        session: DashboardSession,
        path: String,
        block: suspend DefaultClientWebSocketSession.() -> Unit
    ) {
        val uri = dashboardUri(session.baseUrl)
        val url = uri.toString().replaceFirst("http", "ws") + "/api/v1/ws/$path"
        http.webSocket(urlString = url, request = { authorize(uri, session) }, block = block)
    }
}
