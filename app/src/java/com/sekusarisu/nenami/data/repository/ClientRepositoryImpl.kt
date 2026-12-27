package com.sekusarisu.nenami.data.repository

import com.sekusarisu.nenami.data.remote.NezhaApi
import com.sekusarisu.nenami.data.remote.dto.Host
import com.sekusarisu.nenami.data.remote.items
import com.sekusarisu.nenami.data.remote.nezhaJson
import com.sekusarisu.nenami.domain.model.DashboardSession
import com.sekusarisu.nenami.domain.model.ManagedClient
import com.sekusarisu.nenami.domain.model.ManagedClientDraft
import com.sekusarisu.nenami.domain.repository.ClientRepository
import kotlinx.serialization.json.*

private val serverFields = setOf(
    "name", "note", "public_note", "display_index", "hide_for_guest",
    "enable_ddns", "ddns_profiles", "override_ddns_domains"
)

internal fun JsonObject.field(key: String) = get(key)?.jsonPrimitive?.contentOrNull.orEmpty()

internal fun JsonObject.id() = getValue("id").jsonPrimitive.content.toULong().toString()

internal suspend fun NezhaApi.records(session: DashboardSession, path: String) =
    get(session, path).items().map { it.jsonObject }.associateBy { it.id() }

internal fun JsonObject.managedClient(groups: Map<ULong, String>): ManagedClient {
    val host = get("host")?.let { nezhaJson.decodeFromJsonElement<Host>(it) } ?: Host()
    val geo = get("geoip")?.jsonObject
    val ip = geo?.get("ip")?.jsonObject
    return ManagedClient(
        uuid = id(),
        name = getValue("name").jsonPrimitive.content,
        cpuName = host.cpu.joinToString(),
        os = host.os,
        ipv4 = ip?.field("ipv4_addr").orEmpty(),
        ipv6 = ip?.field("ipv6_addr").orEmpty(),
        region = geo?.field("country_code").orEmpty().countryFlag(),
        remark = field("note"),
        publicRemark = field("public_note"),
        version = host.version,
        weight = getValue("display_index").jsonPrimitive.int,
        groups = groups,
        hidden = get("hide_for_guest")?.jsonPrimitive?.boolean ?: false
    )
}

// PATCH binds a full ServerForm. Copy only form fields and retain all DDNS settings.
internal fun JsonObject.serverForm(draft: ManagedClientDraft? = null, index: Int): JsonObject {
    require(containsKey("name") && containsKey("display_index"))
    return buildJsonObject {
        filterKeys { it in serverFields }.forEach { (key, value) -> put(key, value) }
        if (draft != null) {
            require(draft.name.isNotBlank()) { "服务器名称不能为空" }
            put("name", draft.name.trim())
            put("note", draft.remark)
            put("public_note", draft.publicRemark)
            put("hide_for_guest", draft.hidden)
        }
        put("display_index", index)
    }
}

class ClientRepositoryImpl(private val api: NezhaApi) : ClientRepository {
    override suspend fun listClients(session: DashboardSession): List<ManagedClient> {
        val membership = api.groupsByServer(session)
        return api.records(session, "server").map { (id, data) ->
            data.managedClient(membership[id.toULong()].orEmpty())
        }.sortedByDescending { it.weight }
    }

    private suspend fun server(session: DashboardSession, uuid: String) =
        api.records(session, "server?id=${uuid.toULong()}").getValue(uuid)

    override suspend fun getClient(session: DashboardSession, uuid: String) =
        server(session, uuid).managedClient(emptyMap())

    override suspend fun updateClient(session: DashboardSession, uuid: String, draft: ManagedClientDraft) {
        val index = draft.weight.trim().toIntOrNull() ?: error("显示顺序必须是整数")
        val body = server(session, uuid).serverForm(draft, index)
        api.patch(session, "server/$uuid", body)
    }

    override suspend fun deleteClient(session: DashboardSession, uuid: String) {
        api.post(session, "batch-delete/server", JsonArray(listOf(JsonPrimitive(uuid.toULong()))))
    }

    override suspend fun reorderClients(session: DashboardSession, weights: Map<String, Int>) {
        val servers = api.records(session, "server")
        require(weights.keys == servers.keys) { "服务器列表已变更，请刷新后重试" }
        weights.forEach { (id, index) ->
            val row = servers.getValue(id)
            if (row.getValue("display_index").jsonPrimitive.int != index) {
                api.patch(session, "server/$id", row.serverForm(index = index))
            }
        }
    }
}
