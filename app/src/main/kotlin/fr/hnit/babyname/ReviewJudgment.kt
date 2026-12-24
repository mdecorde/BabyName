/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

internal enum class ReviewJudgmentMode {
    STARS,
    REACTIONS
}

internal enum class Reaction {
    PASS,
    MAYBE,
    LOVE
}

internal fun initialJudgmentMode(hasExistingData: Boolean): ReviewJudgmentMode =
    if (hasExistingData) ReviewJudgmentMode.STARS else ReviewJudgmentMode.REACTIONS

internal fun savedJudgmentMode(value: String?): ReviewJudgmentMode =
    if (value == null) ReviewJudgmentMode.STARS else ReviewJudgmentMode.valueOf(value)

internal fun projectFileName(name: String): String? = when {
    name.endsWith(".baby") -> name
    name.endsWith(".baby.bak") -> name.removeSuffix(".bak")
    else -> null
}

internal fun activeJudgmentScores(
    mode: ReviewJudgmentMode,
    scores: Map<Int, Float>,
    reactions: Map<Int, Reaction>
): Map<Int, Float> = when (mode) {
    ReviewJudgmentMode.STARS -> scores
    ReviewJudgmentMode.REACTIONS -> reactions.mapValues { (_, reaction) ->
        when (reaction) {
            Reaction.PASS -> 1f
            Reaction.MAYBE -> 2f
            Reaction.LOVE -> 3f
        }
    }
}
