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
            if (removed?.reaction != null && id !in project.reactions) {
                project.reactions[id] = removed.reaction
            }
        }
    } else {
        project.scores.clear()
        project.reactions.clear()
        project.removedNames.clear()
    }
    project.nextsIndex = -1
    project.needSaving = true
}

internal fun applyEditedProject(project: BabyNameProject, editedProject: BabyNameProject) {
    project.title = editedProject.title
    project.genderSelection = editedProject.genderSelection
    project.includeNeutralNames = editedProject.includeNeutralNames
    project.originsSelection = ArrayList(editedProject.originsSelection)
    project.originsSelectionLogic = editedProject.originsSelectionLogic
    project.pattern = editedProject.pattern
    project.nexts = editedProject.nexts.toList()
    project.scores = HashMap(editedProject.scores)
    project.reactions = HashMap(editedProject.reactions)
    project.removedNames = HashMap(editedProject.removedNames)
    project.nextsIndex = editedProject.nextsIndex
    project.needSaving = true
}
