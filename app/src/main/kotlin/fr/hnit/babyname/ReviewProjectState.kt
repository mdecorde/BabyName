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
    removedNames: Map<Int, RemovedName> = project.removedNames
) {
    project.nexts = nexts.toList()
    project.scores = HashMap(scores)
    project.removedNames = HashMap(removedNames)
    project.nextsIndex = nextsIndex
    project.needSaving = true
}

internal fun saveScrollReview(
    project: BabyNameProject,
    nexts: List<Int>,
    scores: Map<Int, Float>,
    removedNames: Map<Int, RemovedName> = project.removedNames
) {
    val selectedIds = nexts.toHashSet()
    val oldCurrentId = project.nexts.getOrNull(project.nextsIndex)
    val retained = project.nexts.filter { it in selectedIds }
    val retainedSet = retained.toSet()
    project.nexts = retained + nexts.filter { it !in retainedSet }
    project.nextsIndex = oldCurrentId?.let(project.nexts::indexOf) ?: -1
    project.scores = HashMap(scores)
    project.removedNames = HashMap(removedNames)
    project.needSaving = true
}
