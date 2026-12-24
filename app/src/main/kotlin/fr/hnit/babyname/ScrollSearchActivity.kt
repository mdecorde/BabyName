/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import fr.hnit.babyname.BabyNameProject.Companion.DROP_RATE_PERCENT
import fr.hnit.babyname.ui.theme.BabyNameTheme
import kotlin.concurrent.thread

internal data class ReviewMatch(val begin: Int, val length: Int)

internal fun sortReviewSnapshot(
    ids: List<Int>,
    comparator: (Int, Int) -> Int
): List<Int> = ids.sortedWith(comparator)

internal fun mergeReviewCandidates(original: List<Int>, current: List<Int>): List<Int> {
    val currentSet = current.toHashSet()
    val originalSet = original.toHashSet()
    return original.filter { it in currentSet } + current.filter { it !in originalSet }
}

class ScrollSearchActivity : AppCompatActivity() {
    private lateinit var project: BabyNameProject
    private var nexts = ArrayList<Int>()
    private var scores = HashMap<Int, Float>()
    private var needSaving = false
    private var sortPattern = ArrayList<String>()
    private var sortText by mutableStateOf("")
    private val screenRevision = mutableIntStateOf(0)
    private val sortRevision = mutableIntStateOf(0)
    private var scrollTarget by mutableStateOf<Pair<Int, Int>?>(null)
    private var scrollRequest = 0
    private lateinit var builder: AlertDialog.Builder

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        supportActionBar?.hide()

        builder = AlertDialog.Builder(this, R.style.AlertDialogTheme)

        val index = intent.getIntExtra(MainActivity.PROJECT_EXTRA, 0)
        if (index >= 0 && MainActivity.projects.size > index) {
            project = MainActivity.projects[index]
        } else {
            finish()
            return
        }

        if (project.nexts.isEmpty()) {
            Toast.makeText(applicationContext, R.string.message_no_name_to_review, Toast.LENGTH_LONG).show()
            finish()
            return
        }

        nexts = ArrayList(project.nexts)
        scores = HashMap(project.scores)
        needSaving = project.needSaving

        setContent {
            BabyNameTheme {
                val revision = screenRevision.intValue
                val matchCount = remember(revision) { getMatchCount() }
                val reviewItems = remember(revision) { getReviewListItems() }
                ListReviewScreen(
                    title = project.getDisplayTitle(this),
                    searchText = sortText,
                    matchCount = matchCount,
                    total = nexts.size,
                    sortRevision = sortRevision.intValue,
                    items = reviewItems,
                    scrollTarget = scrollTarget,
                    onSelectCandidate = { id -> scrollTarget = id to ++scrollRequest },
                    onAddCandidate = { name -> addCandidate(name) },
                    onBack = { finish() },
                    onSearchTextChange = { text ->
                        sortText = text
                        sortPattern = ArrayList(text.split("\\s".toRegex()))
                        sortNexts()
                    },
                    onSort = { sortNexts() },
                    onRatingChange = { nameId, rating ->
                        onRatingChangeListener(nameId, rating)
                    },
                    onDetails = { name, details -> showNameDetails(name, details) },
                    onRemove = { nameId -> removeName(nameId) },
                    onMenuAction = { action -> onReviewMenuAction(action) }
                )
            }
        }

        sortNexts()
    }

    private fun refreshScreen() {
        screenRevision.intValue += 1
    }

    private fun addCandidate(name: String): Boolean {
        return try {
            val candidate = MainActivity.database.addCustomName(applicationContext, name)
            if (candidate.id !in nexts) nexts.add(candidate.id)
            needSaving = true
            refreshScreen()
            scrollTarget = candidate.id to ++scrollRequest
            true
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.review_add_failed, e.localizedMessage), Toast.LENGTH_LONG).show()
            false
        }
    }

    private fun getReviewListItems(): List<ReviewListItem> = nexts.map { nameId ->
        val babyName = MainActivity.database.getName(nameId)
        ReviewListItem(
            id = nameId,
            name = babyName.name,
            origins = project.getShortOriginsString(applicationContext, babyName),
            details = project.getLongOriginsString(applicationContext, babyName),
            score = scores[nameId] ?: 0f,
            matchRanges = getMatches(babyName.name, sortPattern)
        )
    }

    private fun getMatchCount(): Int {
        if (sortPattern.isEmpty()) {
            return nexts.size
        }
        return nexts.count { nameId ->
            getMatches(MainActivity.database.getName(nameId).name, sortPattern).isNotEmpty()
        }
    }

    private fun removeName(nameId: Int): (() -> Unit)? {
        val position = nexts.indexOf(nameId)
        if (position == -1) {
            return null
        }

        val removedId = nexts.removeAt(position)
        val scoreBackup = scores.remove(removedId)
        needSaving = true
        refreshScreen()

        return {
            nexts.add(position, removedId)
            needSaving = true
            if (scoreBackup != null) {
                scores[removedId] = scoreBackup
            }
            refreshScreen()
        }
    }

    private fun dropUnratedDialog() {
        val amountToRemove = nexts.count { !scores.containsKey(it) }
        builder.setTitle(R.string.dialog_drop_unrated_title)
        builder.setMessage(
            String.format(getString(R.string.dialog_drop_unrated_message), amountToRemove, nexts.size)
        )
        builder.setPositiveButton(R.string.yes) { dialog, _ ->
            if (amountToRemove > 0) {
                nexts.removeAll { !scores.containsKey(it) }
                needSaving = true
                sortRevision.intValue += 1
                refreshScreen()
            }
            dialog.dismiss()
        }
        builder.setNegativeButton(R.string.no) { dialog, _ -> dialog.dismiss() }
        builder.create().show()
    }

    private fun drop20PCDialog() {
        val amountToRemove = DROP_RATE_PERCENT * nexts.size / 100
        builder.setTitle(R.string.dialog_drop_worst_title)
        builder.setMessage(
            String.format(getString(R.string.dialog_drop_worst_message), amountToRemove, nexts.size)
        )
        builder.setPositiveButton(R.string.yes) { dialog, _ ->
            if (amountToRemove > 0) {
                val nextCopy = ArrayList(nexts)
                nextCopy.sortWith { i1, i2 ->
                    (2 * ((scores[i2] ?: 0F) - (scores[i1] ?: 0F))).toInt()
                }
                val dropSet = HashSet(nextCopy.takeLast(amountToRemove))
                dropSet.forEach(scores::remove)
                nexts.removeAll(dropSet::contains)
                needSaving = true
                sortRevision.intValue += 1
                refreshScreen()
            }
            dialog.dismiss()
        }
        builder.setNegativeButton(R.string.no) { dialog, _ -> dialog.dismiss() }
        builder.create().show()
    }

    private fun onRatingChangeListener(nameId: Int, rating: Float) {
        val oldRating = scores[nameId] ?: 0F
        if (rating != oldRating) {
            scores[nameId] = rating
            needSaving = true
            refreshScreen()
        }
    }

    private fun sortNexts() {
        val nextsCopy = nexts.toList()
        val sortPatternCopy = sortPattern.toMutableList()
        val scoresCopy = HashMap(scores)
        thread(start = true) {
            val sortedNexts = sortReviewSnapshot(nextsCopy) { i, j ->
                val a = MainActivity.database.getName(i)
                val b = MainActivity.database.getName(j)
                val aMatchLength = getMatchPercent(a.name, sortPatternCopy)
                val bMatchLength = getMatchPercent(b.name, sortPatternCopy)

                if (aMatchLength != bMatchLength) {
                    bMatchLength - aMatchLength
                } else {
                    val aScore = ((scoresCopy[a.id] ?: 0f) * 2f).toInt()
                    val bScore = ((scoresCopy[b.id] ?: 0f) * 2f).toInt()
                    if (aScore != bScore) {
                        bScore - aScore
                    } else {
                        val aSoundexScore = getSoundexScore(scoresCopy, a)
                        val bSoundexScore = getSoundexScore(scoresCopy, b)
                        if (aSoundexScore != bSoundexScore) {
                            bSoundexScore - aSoundexScore
                        } else {
                            getOriginScore(scoresCopy, b) - getOriginScore(scoresCopy, a)
                        }
                    }
                }
            }
            runOnUiThread {
                if (isFinishing || isDestroyed ||
                    sortPatternCopy != sortPattern ||
                    scoresCopy != scores ||
                    nextsCopy.size != nexts.size ||
                    nextsCopy.toSet() != nexts.toSet()
                ) {
                    return@runOnUiThread
                }
                nexts = ArrayList(sortedNexts)
                sortRevision.intValue += 1
                refreshScreen()
            }
        }
    }

    private fun showNameDetails(name: String, details: String) {
        builder
            .setTitle(name)
            .setMessage(details)
            .setPositiveButton(R.string.ok) { dialog, _ -> dialog.dismiss() }
            .create()
            .show()
    }

    private fun onReviewMenuAction(action: ReviewMenuAction) {
        when (action) {
            ReviewMenuAction.DROP_UNRATED -> dropUnratedDialog()
            ReviewMenuAction.DROP_WORST -> drop20PCDialog()
            ReviewMenuAction.ABORT -> {
                needSaving = false
                finish()
            }
            ReviewMenuAction.SETTINGS -> startActivity(
                android.content.Intent(this, SettingsActivity::class.java)
            )
            ReviewMenuAction.TOP_NAMES -> startActivity(TopNamesActivity.createIntent(this, project))
            else -> Unit
        }
    }

    public override fun onStop() {
        if (needSaving) {
            val newNexts = mergeReviewCandidates(project.nexts, nexts)

            if (project.nextsIndex >= 0 && project.nextsIndex < project.nexts.size) {
                val oldNextId = project.nexts[project.nextsIndex]
                project.nextsIndex = newNexts.indexOf(oldNextId)
            } else {
                project.nextsIndex = -1
            }

            project.nexts = newNexts
            project.scores = scores
            project.needSaving = needSaving
            MainActivity.instance?.updateView()
        }
        super.onStop()
    }

    companion object {
        private fun getMatchPercent(value: String, patterns: List<String>): Int {
            if (patterns.isEmpty()) return 0
            val matches = getMatches(value, patterns)
            return ((10000 * matches.sumOf { it.length }) / value.length) / 100
        }

        private fun getOriginScore(scores: HashMap<Int, Float>, target: BabyName): Int {
            var maxScore = 0
            for (id in scores.keys) {
                var score = 0
                val source = MainActivity.database.getName(id)
                for (targetOrigin in target.origins) {
                    if (targetOrigin in source.origins) {
                        score += ((scores[id] ?: 0f) * 2f).toInt()
                    }
                }
                if (score > maxScore) maxScore = score
            }
            return maxScore
        }

        private fun getSoundexScore(scores: HashMap<Int, Float>, target: BabyName): Int {
            var maxScore = 0
            for (id in scores.keys) {
                val source = MainActivity.database.getName(id)
                if (target.soundex == source.soundex) {
                    val score = ((scores[id] ?: 0f) * 2f).toInt()
                    if (score > maxScore) maxScore = score
                }
            }
            return maxScore
        }

        private fun getMatches(value: String, patterns: List<String>): List<ReviewMatch> {
            val caseSensitive = patterns.any { it.isNotEmpty() && it[0].isUpperCase() }
            val matchedValue = if (caseSensitive) value else value.lowercase()
            val matches = mutableListOf<ReviewMatch>()
            for (pattern in patterns) {
                val index = matchedValue.indexOf(pattern)
                if (index == -1) return emptyList()
                matches.add(ReviewMatch(index, pattern.length))
            }
            matches.sortBy { it.begin }

            var previous: ReviewMatch? = null
            val ranges = mutableListOf<ReviewMatch>()
            for (match in matches) {
                if (previous != null && match.begin <= previous.begin + previous.length) {
                    val length = previous.length.coerceAtLeast(match.begin + match.length - previous.begin)
                    previous = ReviewMatch(previous.begin, length)
                } else {
                    ranges.add(match)
                    previous = match
                }
            }
            return ranges
        }
    }
}
