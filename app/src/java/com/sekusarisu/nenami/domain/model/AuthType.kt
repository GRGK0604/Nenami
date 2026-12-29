package com.sekusarisu.nenami.domain.model

/** 认证方式 */
enum class AuthType {
    /** 账号密码认证 */
    PASSWORD,
    /** Nezha PAT 认证 */
    PAT,
    /** 游客模式（无认证） */
    GUEST
}

internal fun String.isNezhaPat() = startsWith("nzp_") && length > 4 && none { it.isWhitespace() }
