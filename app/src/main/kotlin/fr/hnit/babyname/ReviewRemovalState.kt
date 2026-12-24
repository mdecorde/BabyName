/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import java.io.Serializable

internal data class RemovedName(
    val score: Float?,
    val position: Int,
    val reaction: Reaction? = null
) : Serializable {
    companion object {
        private const val serialVersionUID = 1L
    }
}

internal class ReviewRemovalState(
    private val nexts: MutableList<Int>,
    private val scores: MutableMap<Int, Float>,
    private val removed: MutableMap<Int, RemovedName>,
    private val reactions: MutableMap<Int, Reaction> = mutableMapOf()
) {
    fun remove(id: Int): Boolean {
        val position = nexts.indexOf(id)
        if (position < 0) return false
        nexts.removeAt(position)
        removed[id] = RemovedName(scores.remove(id), position, reactions.remove(id))
        return true
    }

    fun removeAll(ids: Set<Int>) {
        val retained = ArrayList<Int>(nexts.size)
        nexts.forEachIndexed { index, id ->
            if (id in ids) {
                removed[id] = RemovedName(scores.remove(id), index, reactions.remove(id))
            } else {
                retained.add(id)
            }
        }
        nexts.clear()
        nexts.addAll(retained)
    }

    fun restore(id: Int): Boolean {
        val entry = removed[id] ?: return false
        if (id in nexts) return false
        nexts.add(entry.position.coerceIn(0, nexts.size), id)
        entry.score?.let { scores[id] = it }
        entry.reaction?.let { reactions[id] = it }
        removed.remove(id)
        return true
    }
}
