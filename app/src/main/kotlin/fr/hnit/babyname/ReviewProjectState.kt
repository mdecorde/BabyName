/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

internal class ReviewEditHandoff(editorOpen: Boolean = false) {
    var editorOpen = editorOpen
        private set
    var generation = 0
        private set

    fun begin() {
        generation += 1
        editorOpen = true
    }

    fun finish() {
        generation += 1
        editorOpen = false
    }
}

internal fun saveFlipReview(
    project: BabyNameProject,
    nexts: List<Int>,
    scores: Map<Int, Float>,
    nextsIndex: Int,
    removedNames: Map<Int, RemovedName> = project.removedNames,
    reactions: Map<Int, Reaction> = project.reactions
) {
    project.nexts = nexts.toList()
    project.scores = HashMap(scores)
    project.reactions = HashMap(reactions)
    project.removedNames = HashMap(removedNames)
    project.nextsIndex = nextsIndex
    project.needSaving = true
}

internal fun saveScrollReview(
    project: BabyNameProject,
    nexts: List<Int>,
    scores: Map<Int, Float>,
    removedNames: Map<Int, RemovedName> = project.removedNames,
    reactions: Map<Int, Reaction> = project.reactions
) {
    val selectedIds = nexts.toHashSet()
    val oldCurrentId = project.nexts.getOrNull(project.nextsIndex)
    val originalIds = project.nexts.toHashSet()
    val retained = project.nexts.filter { it in selectedIds } + nexts.filter { it !in originalIds }
    project.nexts = retained
    project.nextsIndex = oldCurrentId?.let(retained::indexOf) ?: -1
    project.scores = HashMap(scores)
    project.reactions = HashMap(reactions)
    project.removedNames = HashMap(removedNames)
    project.needSaving = true
}
