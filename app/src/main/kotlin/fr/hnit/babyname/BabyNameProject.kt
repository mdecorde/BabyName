/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.Serializable
import java.util.UUID
import java.util.regex.Pattern
import kotlin.math.min

import fr.hnit.babyname.BabyName.Gender

class BabyNameProject() : Serializable {
    var needSaving = false
    var iD: String = UUID.randomUUID().toString()
    var title: String? = null
    var genderSelection = GenderSelection.ALL
    var includeNeutralNames = false
    var originsSelection = ArrayList<String>()
    var originsSelectionLogic = OriginsLogic.OR
    // A regular expression.
    var pattern = Pattern.compile(".*")
    // Scores. Each key must always be present in nexts.
    var scores = HashMap<Int, Float>()
    // List of indexes into the database
    var nexts = listOf<Int>()
    // Index into nexts, may be -1 .. (nexts.size - 1)
    var nextsIndex = -1
    // Absent in older serialized projects, where JVM deserialization supplies zero.
    internal var nameIdLayoutVersion = CURRENT_NAME_ID_LAYOUT_VERSION
    // Missing reference fields deserialize as null in projects saved before this field existed.
    private var removedNamesData: HashMap<Int, RemovedName>? = HashMap()
    private var reactionsData: HashMap<Int, Reaction>? = HashMap()

    internal var removedNames: HashMap<Int, RemovedName>
        get() = removedNamesData ?: HashMap<Int, RemovedName>().also { removedNamesData = it }
        set(value) { removedNamesData = value }

    internal var reactions: HashMap<Int, Reaction>
        get() = reactionsData ?: HashMap<Int, Reaction>().also { reactionsData = it }
        set(value) { reactionsData = value }

    fun getDisplayTitle(context: Context): String {
        return resolveRunTitle(title) {
            buildRunTitle(
                context,
                genderSelection,
                originsSelection,
                originsSelectionLogic,
                pattern.toString(),
                includeNeutralNames
            )
        }
    }

    enum class OriginsLogic {
        OR,
        AND
    }

    // gender selection
    enum class GenderSelection {
        ALL,
        MALE,
        FEMALE,
        NEUTRAL
    }

    fun cloneProject(): BabyNameProject {
        val project = BabyNameProject()
        project.genderSelection = genderSelection
        project.includeNeutralNames = includeNeutralNames
        project.title = title
        project.originsSelection = ArrayList(originsSelection)
        project.originsSelectionLogic = originsSelectionLogic
        project.pattern = pattern
        project.scores = HashMap(scores)
        project.reactions = HashMap(reactions)
        project.nexts = nexts.toMutableList()
        project.nextsIndex = nextsIndex
        project.nameIdLayoutVersion = nameIdLayoutVersion
        project.removedNames = HashMap(removedNames)
        return project
    }

    fun resetScores() {
        scores.clear()
        for ((id, entry) in removedNames.toMap()) {
            removedNames[id] = entry.copy(score = null)
        }
    }

    internal fun resetReactions() {
        reactions.clear()
        for ((id, entry) in removedNames.toMap()) {
            removedNames[id] = entry.copy(reaction = null)
        }
    }

    internal fun getBest(mode: ReviewJudgmentMode = ReviewJudgmentMode.STARS): BabyName? {
        if (mode == ReviewJudgmentMode.REACTIONS) {
            return getTop10(mode).firstOrNull()?.let { MainActivity.database.getName(it) }
        }
        var bestScoreIndex = -1
        var bestScoreValue = 0f

        for (entry in scores.iterator()) {
            if (entry.value > bestScoreValue) {
                bestScoreIndex = entry.key
                bestScoreValue = entry.value
            }
        }

        if (bestScoreIndex == -1) {
            return null
        } else {
            return MainActivity.database.getName(bestScoreIndex)
        }
    }

    // fix name ids when the database changes
    fun updateIDs(changeMap: HashMap<Int, Int>) {
        val newNexts = ArrayList<Int>()
        for (next in nexts) {
            val newIndex = changeMap.get(next)
            if (newIndex != null) {
                if (newIndex >= 0) {
                    // new index
                    newNexts.add(newIndex)
                } else {
                    // name deleted
                }

                // invalidate
                nextsIndex = -1
                needSaving = true
            } else {
                // no change
                newNexts.add(next)
            }
        }
        nexts = newNexts

        val newScores = hashMapOf<Int, Float>()
        for ((id, score) in scores) {
            val newIndex = changeMap.get(id)
            if (newIndex != null) {
                if (newIndex >= 0) {
                    // new index
                    newScores[newIndex] = score
                } else {
                    // name deleted
                }
                needSaving = true
            } else {
                newScores[id] = score
            }
        }
        scores = newScores

        val newReactions = HashMap<Int, Reaction>()
        for ((id, reaction) in reactions) {
            val newId = changeMap[id] ?: id
            if (newId >= 0) newReactions[newId] = reaction
            if (newId != id) needSaving = true
        }
        reactions = newReactions

        val newRemovedNames = HashMap<Int, RemovedName>()
        for ((id, removedName) in removedNames) {
            val newId = changeMap[id] ?: id
            if (newId >= 0 && newId !in nexts) {
                newRemovedNames[newId] = removedName
            }
            if (newId != id || newId in nexts) needSaving = true
        }
        removedNames = newRemovedNames
    }

    fun getLongOriginsString(context: Context, name: BabyName): String {
        return buildString {
            for (origin in name.origins) {
                append(Origins.getLocaleOriginName(context, origin.name))
                append(": ")
                append(Origins.getLocaleOriginGender(context, origin.gender))
                if (origin.frequency != null) {
                    append(" (")
                    append(BabyName.getFrequencyApproximation(origin.frequency))
                    append(")")
                }
                append("\n")
            }
        }
    }

    /*
    * Show a simplified origin information.
    * - Only origins that were used as match (4 at most).
    * - Show genders only as Male/Female/Unisex.
    * - No frequency.
    */
    fun getShortOriginsString(context: Context, name: BabyName): String {
        if (name.origins.isEmpty()) return ""
        fun showGender(gender: Gender): Boolean {
            return when (genderSelection) {
                GenderSelection.ALL -> gender == Gender.MALE || gender == Gender.FEMALE || gender == Gender.UNISEX
                GenderSelection.MALE -> gender == Gender.MALE ||
                    (includeNeutralNames && gender == Gender.UNISEX)
                GenderSelection.FEMALE -> gender == Gender.FEMALE ||
                    (includeNeutralNames && gender == Gender.UNISEX)
                GenderSelection.NEUTRAL -> gender == Gender.UNISEX
            }
        }

        fun simplifyGender(gender: Gender): Gender {
            return when (gender) {
                Gender.MALE, Gender.MOSTLY_MALE, -> Gender.MALE
                Gender.FEMALE, Gender.MOSTLY_FEMALE -> Gender.FEMALE
                Gender.UNISEX, Gender.SOMEWHAT_MALE, Gender.SOMEWHAT_FEMALE -> Gender.UNISEX
            }
        }

        val matchedOrigins = if (originsSelection.isNotEmpty()) {
            name.origins.filter { it.name in originsSelection }.ifEmpty {
                // can happen after we edit the project
                name.origins.toList()
            }
        } else {
            name.origins.toList()
        }
        matchedOrigins.sortedBy { it.frequency }

        val showNames = matchedOrigins.map { it.name }.distinct().take(4)
        val matchedOriginGenders = matchedOrigins.map { it.gender }.distinct()
        val showGenders = matchedOriginGenders.map { simplifyGender(it) }.filter { showGender(it) }.distinct()

        showGenders.sortedBy { it.ordinal }

        // Translate to native strings.
        val showGendersPrint = showGenders.map { Origins.getLocaleOriginGender(context, it) }.toMutableList()
        val showNamesPrint = showNames.map { Origins.getLocaleOriginName(context, it) }.toMutableList()

        if (name.origins.map { it.name }.distinct().size != showNames.size) {
            showNamesPrint.add("...")
        }

        if (name.origins.map { it.gender }.distinct().size != showGenders.size) {
            showGendersPrint.add("...")
        }

        return "$showGendersPrint $showNamesPrint"
    }

    // check if a name matches
    fun isNameValid(name: BabyName?): Boolean {
        if (name == null) {
            return false
        }

        if (!name.origins.any { matchGender(genderSelection, it.gender, includeNeutralNames) }) {
            return false
        }

        if (originsSelection.isNotEmpty()) {
            if (originsSelectionLogic == OriginsLogic.OR) {
                var originMatches = false
                for (originName in originsSelection) {
                    if (name.origins.any {
                            it -> it.name == originName && matchGender(genderSelection, it.gender, includeNeutralNames)
                        }) {
                        originMatches = true
                        break
                    }
                }

                if (!originMatches) {
                    return false
                }
            }

            if (originsSelectionLogic == OriginsLogic.AND) {
                for (origin in originsSelection) {
                    if (!name.origins.any {
                            it -> it.name == origin && matchGender(genderSelection, it.gender, includeNeutralNames)
                        }) {
                        return false
                    }
                }
            }
        }

        if (pattern.toString() != ".*") {
            return pattern.matcher(name.name).matches()
        }

        return true
    }

    internal fun getTop10(mode: ReviewJudgmentMode = ReviewJudgmentMode.STARS): List<Int> {
        val activeScores = activeJudgmentScores(mode, scores, reactions)
        val names = activeScores.keys.filter {
            mode != ReviewJudgmentMode.REACTIONS || reactions[it] != Reaction.PASS
        }.toMutableList()

        //Log.d("names before sort: "+names+" scores: "+scores);
        names.sortWith { b1: Int, b2: Int -> (activeScores[b2] ?: 0f).compareTo(activeScores[b1] ?: 0f) }

        //Log.d("names after sort: "+names);
        val min = min(10, names.size)
        return names.subList(0, min)
    }

    companion object {
        internal const val CURRENT_NAME_ID_LAYOUT_VERSION = 1
        private const val serialVersionUID = -8303271013051883667L

        const val DROP_RATE_PERCENT = 20

        private fun matchGender(
            genderSelection: GenderSelection,
            gender: Gender,
            includeNeutralNames: Boolean
        ): Boolean {
            val matchesSelection = when (genderSelection) {
                GenderSelection.ALL -> true
                GenderSelection.MALE -> when (gender) {
                    Gender.MALE, Gender.MOSTLY_MALE, Gender.SOMEWHAT_MALE -> true
                    else -> false
                }
                GenderSelection.FEMALE -> when (gender) {
                    Gender.FEMALE, Gender.MOSTLY_FEMALE, Gender.SOMEWHAT_FEMALE -> true
                    else -> false
                }
                GenderSelection.NEUTRAL -> when (gender) {
                    Gender.UNISEX, Gender.SOMEWHAT_MALE, Gender.SOMEWHAT_FEMALE -> true
                    else -> false
                }
            }
            val matchesNeutral = includeNeutralNames &&
                genderSelection != GenderSelection.ALL &&
                genderSelection != GenderSelection.NEUTRAL &&
                (gender == Gender.UNISEX ||
                    gender == Gender.SOMEWHAT_MALE ||
                    gender == Gender.SOMEWHAT_FEMALE)
            return matchesSelection || matchesNeutral
        }

        internal fun buildRunTitle(
            context: Context,
            genderSelection: BabyNameProject.GenderSelection,
            origins: List<String>,
            originsLogic: BabyNameProject.OriginsLogic,
            pattern: String,
            includeNeutralNames: Boolean = false
        ): String {
            val gender = when (genderSelection) {
                BabyNameProject.GenderSelection.ALL -> context.getString(R.string.run_title_all_genders)
                BabyNameProject.GenderSelection.MALE -> context.getString(R.string.gender_male)
                BabyNameProject.GenderSelection.FEMALE -> context.getString(R.string.gender_female)
                BabyNameProject.GenderSelection.NEUTRAL -> context.getString(R.string.gender_neutral)
            }
            val originLabels = origins
                .map { Origins.getLocaleOriginName(context, it) }
                .sorted()
            return formatRunTitle(
                genderLabel = gender,
                originLabels = originLabels,
                originsLogic = originsLogic,
                anyOriginLabel = context.getString(R.string.run_title_any_origin),
                andLabel = context.getString(R.string.separator_and),
                orLabel = context.getString(R.string.separator_or),
                pattern = pattern,
                patternLabelFormat = context.getString(R.string.run_title_pattern),
                includeNeutralNames = includeNeutralNames &&
                    (genderSelection == BabyNameProject.GenderSelection.MALE ||
                        genderSelection == BabyNameProject.GenderSelection.FEMALE),
                neutralNamesLabel = context.getString(R.string.run_title_neutral_names)
            )
        }

        internal fun formatRunTitle(
            genderLabel: String,
            originLabels: List<String>,
            originsLogic: BabyNameProject.OriginsLogic,
            anyOriginLabel: String,
            andLabel: String,
            orLabel: String,
            pattern: String,
            patternLabelFormat: String,
            includeNeutralNames: Boolean = false,
            neutralNamesLabel: String = "neutral names"
        ): String {
            val originSummary = if (originLabels.isEmpty()) {
                anyOriginLabel
            } else {
                val separator = if (originsLogic == BabyNameProject.OriginsLogic.AND) andLabel else orLabel
                originLabels.joinToString(" $separator ")
            }
            val genderSummary = if (includeNeutralNames) {
                "$genderLabel + $neutralNamesLabel"
            } else {
                genderLabel
            }
            val parts = mutableListOf(genderSummary, originSummary)
            if (pattern != ".*") {
                parts.add(String.format(patternLabelFormat, pattern))
            }
            return parts.joinToString(" · ")
        }

        internal fun resolveRunTitle(title: String?, fallback: () -> String): String {
            return title?.trim()?.takeIf(String::isNotEmpty) ?: fallback()
        }

        fun readProject(filename: String, context: Context): BabyNameProject? {
            var project: BabyNameProject? = null
            try {
                ObjectInputStream(AtomicFile(File(context.filesDir, filename)).openRead()).use {
                    project = it.readObject() as BabyNameProject
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            return project
        }

        fun storeProject(project: BabyNameProject, context: Context): Boolean {
            val fileName = project.iD + ".baby"
            try {
                val file = AtomicFile(File(context.filesDir, fileName))
                val output = file.startWrite()
                try {
                    val serializer = ObjectOutputStream(output)
                    serializer.writeObject(project)
                    serializer.flush()
                    file.finishWrite(output)
                } catch (e: Exception) {
                    file.failWrite(output)
                    throw e
                }

                project.needSaving = false
            } catch (e: Exception) {
                Log.e(this, "Cannot open $fileName")
                e.printStackTrace()
                return false
            }

            return true
        }
    }
}
