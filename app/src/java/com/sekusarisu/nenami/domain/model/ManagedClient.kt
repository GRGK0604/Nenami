package com.sekusarisu.nenami.domain.model

data class ManagedClient(
    val uuid: String,
    val name: String,
    val cpuName: String,
    val os: String,
    val ipv4: String,
    val ipv6: String,
    val region: String,
    val remark: String,
    val publicRemark: String,
    val version: String,
    val weight: Int,
    val groups: Map<ULong, String>,
    val hidden: Boolean
) {
    val group get() = groups.values.joinToString(", ")
}

data class ManagedClientDraft(
    val name: String = "",
    val remark: String = "",
    val publicRemark: String = "",
    val weight: String = "0",
    val hidden: Boolean = false
)

fun ManagedClient.toDraft() =
    ManagedClientDraft(name, remark, publicRemark, weight.toString(), hidden)
