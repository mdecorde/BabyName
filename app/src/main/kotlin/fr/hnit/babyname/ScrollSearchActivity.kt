/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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

internal fun nextVisibleReviewId(visibleIds: List<Int>, currentId: Int, enabled: Boolean): Int? {
    if (!enabled) return null
    val index = visibleIds.indexOf(currentId)
    return if (index >= 0) visibleIds.getOrNull(index + 1) else null
}

class ScrollSearchActivity : AppCompatActivity() {
    private lateinit var project: BabyNameProject
    private lateinit var nameMeaningDatabase: NameMeaningDatabase
    private var nexts = ArrayList<Int>()
    private var scores = HashMap<Int, Float>()
    private var reactions = HashMap<Int, Reaction>()
    private var removedNames = HashMap<Int, RemovedName>()
    private var needSaving = false
    private var handoff = ReviewEditHandoff()
    private var filters by mutableStateOf(ReviewFilters())
    private val sortPattern: List<String>
        get() = if (filters.pattern.isEmpty()) emptyList() else filters.pattern.split("\\s".toRegex())
    private var sortGeneration = 0
    private val screenRevision = mutableIntStateOf(0)
    private val sortRevision = mutableIntStateOf(0)
    private var scrollTarget by mutableStateOf<Pair<Int, Int>?>(null)
    private var scrollRequest = 0
    private lateinit var builder: AlertDialog.Builder
    private var speechPreview: NameSpeechPreview? = null
    private val editProject = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        handoff.finish()
        reloadReview()
    }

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
        handoff = ReviewEditHandoff(savedInstanceState?.getBoolean("editorOpen") ?: false)

        if (project.nexts.isEmpty() && project.removedNames.isEmpty()) {
            Toast.makeText(applicationContext, R.string.message_no_name_to_review, Toast.LENGTH_LONG).show()
            finish()
            return
        }

        nexts = ArrayList(project.nexts)
        scores = HashMap(project.scores)
        reactions = HashMap(project.reactions)
        removedNames = HashMap(project.removedNames)
        needSaving = project.needSaving
        nameMeaningDatabase = NameMeaningDatabase.load(this)
        if (savedInstanceState != null) {
            filters = ReviewFilters(
                pattern = savedInstanceState.getString("reviewPattern", ""),
                gender = BabyNameProject.GenderSelection.valueOf(
                    savedInstanceState.getString("reviewGender", BabyNameProject.GenderSelection.ALL.name)
                ),
                includeNeutral = savedInstanceState.getBoolean("reviewIncludeNeutral"),
                origins = savedInstanceState.getStringArrayList("reviewOrigins")?.toSet() ?: emptySet(),
                originsLogic = BabyNameProject.OriginsLogic.valueOf(
                    savedInstanceState.getString("reviewOriginsLogic", BabyNameProject.OriginsLogic.OR.name)
                ),
                sort = ReviewSort.valueOf(savedInstanceState.getString("reviewSort", ReviewSort.RELEVANCE.name))
            )
        }

        setContent {
            BabyNameTheme {
                val revision = screenRevision.intValue
                val activeFilters = filters
                val visibleIds = remember(revision, activeFilters) {
                    val matches = activeFilters.matcher()
                    nexts.filter { matches(MainActivity.database.getName(it)) }
                }
                val matchCount = remember(revision, activeFilters) { getMatchCount(visibleIds) }
                val reviewItems = remember(revision, activeFilters) { getReviewListItems(visibleIds) }
                ListReviewScreen(
                    title = project.getDisplayTitle(this),
                    filters = activeFilters,
                    origins = remember {
                        MainActivity.database.getAllOriginNames()
                            .sortedBy { Origins.getLocaleOriginName(this, it) }
                    },
                    matchCount = matchCount,
                    total = nexts.size,
                    sortRevision = sortRevision.intValue,
                    items = reviewItems,
                    judgmentMode = MainActivity.settings.judgmentMode,
                    candidates = remember(revision) {
                        nexts.map { it to MainActivity.database.getName(it).name }
                    },
                    scrollTarget = scrollTarget,
                    onSelectCandidate = { id -> selectCandidate(id) },
                    onAddCandidate = { name -> addCandidate(name) },
                    onBack = { finish() },
                    onFiltersChange = { updated ->
                        val needsSort = updated.pattern != filters.pattern || updated.sort != filters.sort
                        filters = updated
                        if (needsSort) sortNexts()
                    },
                    onRatingChange = { nameId, rating ->
                        scrollRequest++
                        val nextId = nextVisibleReviewId(visibleIds, nameId, MainActivity.settings.nextOnRating)
                        onRatingChangeListener(nameId, rating, nextId)
                    },
                    onReactionChange = { nameId, reaction ->
                        scrollRequest++
                        val nextId = nextVisibleReviewId(visibleIds, nameId, MainActivity.settings.nextOnRating)
                        reactions[nameId] = reaction
                        needSaving = true
                        refreshScreen()
                        sortNexts(resetPosition = false, advanceTo = nextId)
                    },
                    onDetails = { name, details -> showNameDetails(name, details) },
                    onSpeak = { name ->
                        val preview = speechPreview ?: createNameSpeechPreview(this).also {
                            speechPreview = it
                        }
                        preview.preview(name)
                    },
                    onRemove = { nameId -> removeName(nameId) },
                    onMenuAction = { action -> onReviewMenuAction(action) }
                )
            }
        }

        sortNexts(resetPosition = false)
    }

    private fun refreshScreen() {
        screenRevision.intValue += 1
    }

    private fun addCandidate(name: String): Boolean {
        return try {
            val candidate = MainActivity.database.addCustomName(applicationContext, name)
            if (candidate.id !in nexts && !removalState().restore(candidate.id)) nexts.add(candidate.id)
            needSaving = true
            refreshScreen()
            selectCandidate(candidate.id)
            sortNexts(resetPosition = false)
            true
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.review_add_failed, e.localizedMessage), Toast.LENGTH_LONG).show()
            false
        }
    }

    private fun selectCandidate(id: Int) {
        if (!filters.matcher()(MainActivity.database.getName(id))) {
            filters = filters.copy(
                gender = BabyNameProject.GenderSelection.ALL,
                includeNeutral = false,
                origins = emptySet()
            )
            Toast.makeText(this, R.string.review_search_filters_cleared, Toast.LENGTH_LONG).show()
        }
        scrollTarget = id to ++scrollRequest
    }

    private fun getReviewListItems(ids: List<Int>): List<ReviewListItem> = ids.map { nameId ->
        val babyName = MainActivity.database.getName(nameId)
        ReviewListItem(
            id = nameId,
            name = babyName.name,
            origins = project.getShortOriginsString(applicationContext, babyName),
            details = project.getLongOriginsString(applicationContext, babyName),
            score = scores[nameId] ?: 0f,
            matchRanges = getMatches(babyName.name, sortPattern),
            reaction = reactions[nameId],
            meaning = nameMeaningDatabase.find(babyName.name)
        )
    }

    private fun getMatchCount(ids: List<Int>): Int {
        if (sortPattern.isEmpty()) {
            return ids.size
        }
        return ids.count { nameId ->
            getMatches(MainActivity.database.getName(nameId).name, sortPattern).isNotEmpty()
        }
    }

    private fun removeName(nameId: Int): (() -> Unit)? {
        val generation = handoff.generation
        if (!removalState().remove(nameId)) {
            return null
        }
        val removedEntry = removedNames[nameId]
        speechPreview?.stop()
        needSaving = true
        refreshScreen()
        sortNexts(resetPosition = false)

        return undo@{
            if (generation != handoff.generation || isFinishing || isDestroyed) return@undo
            if (removedNames[nameId] === removedEntry && removalState().restore(nameId)) {
                needSaving = true
                refreshScreen()
                sortNexts(resetPosition = false)
            }
        }
    }

    private fun removalState() = ReviewRemovalState(nexts, scores, removedNames, reactions)

    private fun showRemovedNames() {
        showRestoreNamesDialog(this, removedNames.keys) { id ->
            if (removalState().restore(id)) {
                needSaving = true
                sortNexts()
                refreshScreen()
            }
        }
    }

    private fun dropUnratedDialog() {
        val judgments = activeJudgmentScores(MainActivity.settings.judgmentMode, scores, reactions)
        val amountToRemove = nexts.count { !judgments.containsKey(it) }
        builder.setTitle(R.string.dialog_drop_unrated_title)
        builder.setMessage(
            String.format(getString(R.string.dialog_drop_unrated_message), amountToRemove, nexts.size)
        )
        builder.setPositiveButton(R.string.yes) { dialog, _ ->
            if (amountToRemove > 0) {
                removalState().removeAll(nexts.filter { !judgments.containsKey(it) }.toSet())
                needSaving = true
                sortRevision.intValue += 1
                refreshScreen()
                sortNexts(resetPosition = false)
            }
            dialog.dismiss()
        }
        builder.setNegativeButton(R.string.no) { dialog, _ -> dialog.dismiss() }
        builder.create().show()
    }

    private fun drop20PCDialog() {
        val judgments = activeJudgmentScores(MainActivity.settings.judgmentMode, scores, reactions)
        val amountToRemove = DROP_RATE_PERCENT * nexts.size / 100
        builder.setTitle(R.string.dialog_drop_worst_title)
        builder.setMessage(
            String.format(getString(R.string.dialog_drop_worst_message), amountToRemove, nexts.size)
        )
        builder.setPositiveButton(R.string.yes) { dialog, _ ->
            if (amountToRemove > 0) {
                val nextCopy = ArrayList(nexts)
                nextCopy.sortWith { i1, i2 ->
                    (judgments[i2] ?: -1f).compareTo(judgments[i1] ?: -1f)
                }
                val dropSet = HashSet(nextCopy.takeLast(amountToRemove))
                removalState().removeAll(dropSet)
                needSaving = true
                sortRevision.intValue += 1
                refreshScreen()
                sortNexts(resetPosition = false)
            }
            dialog.dismiss()
        }
        builder.setNegativeButton(R.string.no) { dialog, _ -> dialog.dismiss() }
        builder.create().show()
    }

    private fun onRatingChangeListener(nameId: Int, rating: Float, advanceTo: Int?) {
        val oldRating = scores[nameId] ?: 0F
        val changed = rating != oldRating || nameId !in scores
        if (changed) {
            scores[nameId] = rating
            needSaving = true
            refreshScreen()
        }
        if (changed || advanceTo != null) {
            sortNexts(resetPosition = false, advanceTo = advanceTo)
        }
    }

    private fun sortNexts(resetPosition: Boolean = true, advanceTo: Int? = null) {
        val handoffGeneration = handoff.generation
        val nextsCopy = nexts.toList()
        val sortPatternCopy = sortPattern.toMutableList()
        val mode = MainActivity.settings.judgmentMode
        val scoresCopy = HashMap(activeJudgmentScores(mode, scores, reactions))
        val similarityScores = if (mode == ReviewJudgmentMode.REACTIONS) {
            HashMap(scoresCopy.filterValues { it > 1f })
        } else {
            scoresCopy
        }
        val sortChoice = filters.sort
        val generation = ++sortGeneration
        val advanceRequest = if (advanceTo != null) ++scrollRequest else null
        thread(start = true) {
            val sortedNexts = sortReviewSnapshot(nextsCopy) { i, j ->
                val a = MainActivity.database.getName(i)
                val b = MainActivity.database.getName(j)
                compareReviewItems(sortChoice, a, b, scoresCopy[i] ?: 0f, scoresCopy[j] ?: 0f) {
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
                            val aSoundexScore = getSoundexScore(similarityScores, a)
                            val bSoundexScore = getSoundexScore(similarityScores, b)
                            if (aSoundexScore != bSoundexScore) {
                                bSoundexScore - aSoundexScore
                            } else {
                                getOriginScore(similarityScores, b) - getOriginScore(similarityScores, a)
                            }
                        }
                    }
                }
            }
            runOnUiThread {
                if (isFinishing || isDestroyed || handoff.editorOpen ||
                    handoffGeneration != handoff.generation ||
                    generation != sortGeneration ||
                    sortPatternCopy != sortPattern ||
                    sortChoice != filters.sort ||
                    mode != MainActivity.settings.judgmentMode ||
                    scoresCopy != activeJudgmentScores(mode, scores, reactions) ||
                    nextsCopy != nexts
                ) {
                    return@runOnUiThread
                }
                nexts = ArrayList(sortedNexts)
                if (resetPosition) sortRevision.intValue += 1
                refreshScreen()
                if (advanceTo != null && advanceRequest != null && advanceRequest == scrollRequest) {
                    scrollTarget = advanceTo to advanceRequest
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("editorOpen", handoff.editorOpen)
        outState.putString("reviewPattern", filters.pattern)
        outState.putString("reviewGender", filters.gender.name)
        outState.putBoolean("reviewIncludeNeutral", filters.includeNeutral)
        outState.putStringArrayList("reviewOrigins", ArrayList(filters.origins))
        outState.putString("reviewOriginsLogic", filters.originsLogic.name)
        outState.putString("reviewSort", filters.sort.name)
        super.onSaveInstanceState(outState)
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
            ReviewMenuAction.RESTORE_REMOVED -> showRemovedNames()
            ReviewMenuAction.ABORT -> {
                needSaving = false
                finish()
            }
            ReviewMenuAction.EDIT_FILTERS -> openEditor()
            ReviewMenuAction.SETTINGS -> startActivity(
                android.content.Intent(this, SettingsActivity::class.java)
            )
            ReviewMenuAction.TOP_NAMES -> {
                if (needSaving) {
                    saveScrollReview(project, nexts, scores, removedNames, reactions)
                    if (!BabyNameProject.storeProject(project, this)) {
                        Toast.makeText(this, R.string.review_save_failed, Toast.LENGTH_LONG).show()
                        return
                    }
                    needSaving = false
                    MainActivity.instance?.updateView()
                }
                startActivity(TopNamesActivity.createIntent(this, project))
            }
            else -> Unit
        }
    }

    private fun openEditor() {
        val index = MainActivity.projects.indexOf(project)
        if (index < 0) {
            Toast.makeText(this, R.string.review_project_unavailable, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        if (needSaving) {
            saveScrollReview(project, nexts, scores, removedNames, reactions)
            if (!BabyNameProject.storeProject(project, this)) {
                Toast.makeText(this, R.string.review_save_failed, Toast.LENGTH_LONG).show()
                return
            }
            MainActivity.instance?.updateView()
            needSaving = false
        }
        handoff.begin()
        editProject.launch(
            android.content.Intent(this, EditActivity::class.java)
                .putExtra(MainActivity.PROJECT_EXTRA, index)
        )
    }

    private fun reloadReview() {
        nexts = ArrayList(project.nexts)
        scores = HashMap(project.scores)
        reactions = HashMap(project.reactions)
        removedNames = HashMap(project.removedNames)
        needSaving = false
        if (nexts.isEmpty() && removedNames.isEmpty()) {
            Toast.makeText(applicationContext, R.string.message_no_name_to_review, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        refreshScreen()
        sortNexts()
    }

    override fun onResume() {
        super.onResume()
        if (::project.isInitialized) {
            refreshScreen()
            sortNexts(resetPosition = false)
        }
    }

    public override fun onStop() {
        speechPreview?.close()
        speechPreview = null
        if (needSaving && !handoff.editorOpen) {
            saveScrollReview(project, nexts, scores, removedNames, reactions)
            if (BabyNameProject.storeProject(project, this)) {
                needSaving = false
            } else {
                Toast.makeText(this, R.string.review_save_failed, Toast.LENGTH_LONG).show()
            }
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

        internal fun getMatches(value: String, patterns: List<String>): List<ReviewMatch> {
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
