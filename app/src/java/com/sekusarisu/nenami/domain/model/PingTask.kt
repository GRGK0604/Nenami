package com.sekusarisu.nenami.domain.model

enum class PingTaskType(val code: Int) {
    ICMP(2), TCP(3), HTTP(1)
}

data class AdminPingTask(
    val id: String,
    val weight: Int,
    val name: String,
    val clients: List<String>,
    val type: PingTaskType,
    val target: String,
    val interval: Int,
    val groupMembers: Set<String>
)

data class AdminPingTaskDraft(
    val name: String = "",
    val target: String = "",
    val type: PingTaskType = PingTaskType.ICMP,
    val interval: String = "60",
    val selectedClientUuids: Set<String> = emptySet()
)

fun AdminPingTask.toDraft() =
    AdminPingTaskDraft(name, target, type, interval.toString(), clients.toSet())

fun AdminPingTaskDraft.validate() {
    require(name.isNotBlank() && target.isNotBlank()) { "请填写监测名称和目标" }
    require(interval.trim().toIntOrNull() in 1..2_592_000) { "监测间隔必须为 1 至 2592000 秒之间的整数" }
    require(selectedClientUuids.all { it.toULong() > 0uL })
}

fun AdminPingTaskDraft.applyTo(task: AdminPingTask): AdminPingTask {
    validate()
    return task.copy(
        name = name.trim(), target = target.trim(), type = type,
        interval = interval.trim().toInt(), clients = selectedClientUuids.toList()
    )
}
