package com.matrix.smartpixel.data

import com.matrix.smartpixel.net.PlaylistItem

data class PlaylistEntry(val id: Long, val item: PlaylistItem, val name: String = "")

fun matchNames(items: List<PlaylistItem>, saved: List<Pair<PlaylistItem, String>>): List<String> {
    val names = arrayOfNulls<String>(items.size)
    val left = saved.toMutableList<Pair<PlaylistItem, String>?>()

    fun take(i: Int, k: Int) {
        names[i] = left[k]?.second
        left[k] = null
    }
    items.forEachIndexed { i, item -> if (left.getOrNull(i)?.first == item) take(i, i) }
    items.forEachIndexed { i, item ->
        if (names[i] == null) left.indexOfFirst { it?.first == item }.takeIf { it >= 0 }?.let { take(i, it) }
    }
    items.forEachIndexed { i, item -> if (names[i] == null && left.getOrNull(i)?.first?.effect == item.effect) take(i, i) }
    return names.map { it.orEmpty() }
}
