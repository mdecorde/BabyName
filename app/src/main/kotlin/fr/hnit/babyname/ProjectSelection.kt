/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

internal fun updateProjectCandidates(
    project: BabyNameProject,
    matchingNameIds: List<Int>,
    keepExistingNames: Boolean,
    existingNexts: List<Int>,
    existingScores: Map<Int, Float>
) {
    val selectedIds = if (keepExistingNames) {
        matchingNameIds + existingNexts + existingScores.keys
    } else {
        matchingNameIds
    }

    project.nexts = selectedIds.distinct().shuffled()
    if (keepExistingNames) {
        project.scores = HashMap(existingScores)
    } else {
        project.scores.clear()
    }
    project.nextsIndex = -1
    project.needSaving = true
}
