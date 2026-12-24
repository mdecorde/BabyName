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
        for (id in project.nexts) {
            val removed = project.removedNames.remove(id)
            if (removed?.score != null && id !in project.scores) {
                project.scores[id] = removed.score
            }
        }
    } else {
        project.scores.clear()
        project.removedNames.clear()
    }
    project.nextsIndex = -1
    project.needSaving = true
}
