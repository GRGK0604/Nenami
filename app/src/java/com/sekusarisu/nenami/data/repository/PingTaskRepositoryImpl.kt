package com.sekusarisu.nenami.data.repository

import com.sekusarisu.nenami.data.remote.NezhaApi
import com.sekusarisu.nenami.data.remote.items
import com.sekusarisu.nenami.domain.model.*
import com.sekusarisu.nenami.domain.repository.PingTaskRepository
import kotlinx.serialization.json.*

private val requiredFields = setOf(
    "name", "target", "type", "cover", "display_index", "duration", "min_latency", "max_latency",
    "fail_trigger_tasks", "recover_trigger_tasks", "skip_servers", "notification_group_id"
)

private val serviceFields = requiredFields + setOf(
    "server_group_ids", "notify", "latency_notify", "enable_trigger_task", "hide_for_guest"
)

private fun JsonObject.cover() = getValue("cover").jsonPrimitive.int.also { require(it in 0..1) }

private fun JsonObject.selected(): MutableSet<String> {
    val skip = getValue("skip_servers")
    if (skip == JsonNull) return mutableSetOf()
    return skip.jsonObject.filterValues { it.jsonPrimitive.boolean }.keys.toMutableSet()
}

internal fun JsonObject.task(clients: List<ManagedClient>): AdminPingTask {
    val explicit = selected()
    val groups = get("server_group_ids")?.items().orEmpty().map { it.jsonPrimitive.content.toULong() }
    val inherited = clients.filter { server -> groups.any { it in server.groups } }.map { it.uuid }.toSet()
    val covered = when (cover()) {
        0 -> clients.map { it.uuid }.filterNot { it in explicit }
        else -> (explicit + inherited).toList()
    }
    val type = getValue("type").jsonPrimitive.int
    return AdminPingTask(
        id = id(),
        name = getValue("name").jsonPrimitive.content,
        weight = getValue("display_index").jsonPrimitive.int,
        type = PingTaskType.entries.single { it.code == type },
        target = getValue("target").jsonPrimitive.content,
        interval = getValue("duration").jsonPrimitive.int.let { if (it == 0) 30 else it },
        clients = covered,
        groupMembers = inherited
    )
}

private fun JsonObjectBuilder.putSelection(ids: Collection<String>) {
    putJsonObject("skip_servers") { ids.forEach { put(it.toULong().toString(), true) } }
}

internal fun AdminPingTaskDraft.createForm(): JsonObject {
    validate()
    require(selectedClientUuids.isNotEmpty()) { "请至少选择一台服务器" }
    return buildJsonObject {
        put("name", name.trim())
        put("target", target.trim())
        put("type", type.code)
        put("duration", interval.trim().toInt())
        put("cover", 1)
        putSelection(selectedClientUuids)
    }
}

private fun JsonObject.serviceForm(): Map<String, JsonElement> {
    require(keys.containsAll(requiredFields)) { "Nezha 监测任务配置不完整" }
    return filterKeys { it in serviceFields }
}

internal fun JsonObject.editForm(before: AdminPingTask, after: AdminPingTask): JsonObject {
    val coverAll = cover() == 0
    val removed = before.clients.toSet() - after.clients.toSet()
    val added = after.clients.toSet() - before.clients.toSet()
    require(removed.none { it in before.groupMembers }) { "请在 Nezha 面板中调整分组成员" }
    return buildJsonObject {
        serviceForm().forEach { (key, value) -> put(key, value) }
        if (before.name != after.name) put("name", after.name)
        if (before.target != after.target) put("target", after.target)
        if (before.type != after.type) put("type", after.type.code)
        if (before.interval != after.interval) put("duration", after.interval)
        if (added.isNotEmpty() || removed.isNotEmpty()) {
            // cover=0 is a deny-list. cover=1 combines explicit servers with live group membership.
            val selection = selected()
            selection.removeAll(if (coverAll) added else removed)
            selection.addAll(if (coverAll) removed else added)
            putSelection(selection)
        }
    }
}

class PingTaskRepositoryImpl(private val api: NezhaApi) : PingTaskRepository {
    override suspend fun listPingTasks(session: DashboardSession, clients: List<ManagedClient>) =
        api.records(session, "service/list").values.map { it.task(clients) }.sortedByDescending { it.weight }

    override suspend fun addPingTask(session: DashboardSession, draft: AdminPingTaskDraft) {
        val id = api.post(session, "service", draft.createForm()).jsonPrimitive.content.toULong()
        require(id > 0uL)
    }

    override suspend fun updatePingTasks(
        session: DashboardSession,
        original: List<AdminPingTask>,
        tasks: List<AdminPingTask>
    ) {
        val records = api.records(session, "service/list")
        val previous = original.associateBy { it.id }
        val updates = tasks.associate { task ->
            val row = records.getValue(task.id)
            task.id to row.editForm(previous.getValue(task.id), task)
        }
        updates.forEach { (id, form) -> api.patch(session, "service/$id", form) }
    }

    override suspend fun deletePingTasks(session: DashboardSession, ids: List<String>) {
        api.post(session, "batch-delete/service", JsonArray(ids.map { JsonPrimitive(it.toULong()) }))
    }

    override suspend fun reorderPingTasks(session: DashboardSession, weights: Map<String, Int>) {
        val services = api.records(session, "service/list")
        require(services.keys == weights.keys) { "监测任务列表已变更，请刷新后重试" }
        weights.forEach { (id, index) ->
            val service = services.getValue(id)
            if (service.getValue("display_index").jsonPrimitive.int != index) {
                val body = JsonObject(service.serviceForm() + ("display_index" to JsonPrimitive(index)))
                api.patch(session, "service/$id", body)
            }
        }
    }
}
