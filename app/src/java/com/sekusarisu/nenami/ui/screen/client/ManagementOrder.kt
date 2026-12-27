package com.sekusarisu.nenami.ui.screen.client

internal fun <T> List<T>.moveItem(fromIndex: Int, toIndex: Int): List<T> {
    if (fromIndex == toIndex || fromIndex !in indices || toIndex !in indices) return this
    return toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
}

internal fun reorderWeights(current: List<String>, ordered: List<String>): Map<String, Int>? {
    if (ordered == current || ordered.size != current.size) return null
    if (ordered.toSet() != current.toSet()) return null
    return ordered.mapIndexed { index, id -> id to (ordered.size - index) * 10 }.toMap()
}
