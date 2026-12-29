package com.sekusarisu.nenami.domain.model

import java.net.URI
import java.net.URISyntaxException

/** A session belongs to one dashboard. Never look up credentials globally when sending a request. */
class DashboardSession(
    val baseUrl: String,
    val token: String? = null,
    val csrf: String? = null
)

internal fun dashboardUri(baseUrl: String): URI {
    val uri = try {
        URI(baseUrl.trim().trimEnd('/'))
    } catch (e: URISyntaxException) {
        throw IllegalArgumentException("Nezha 面板地址无效", e)
    }
    require((uri.scheme == "https" || uri.scheme == "http") && uri.host != null &&
        (uri.port == -1 || uri.port in 1..65535) && !uri.rawAuthority.endsWith(':') &&
        uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null) {
        "Nezha 面板地址无效"
    }
    return uri
}
