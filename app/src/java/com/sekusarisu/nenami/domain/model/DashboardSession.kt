package com.sekusarisu.nenami.domain.model

/** A session belongs to one dashboard. Never look up credentials globally when sending a request. */
class DashboardSession(
    val baseUrl: String,
    val token: String? = null,
    val csrf: String? = null
)
