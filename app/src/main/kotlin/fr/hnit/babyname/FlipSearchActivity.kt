/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableIntStateOf
import fr.hnit.babyname.BabyNameProject.Companion.DROP_RATE_PERCENT
import fr.hnit.babyname.ui.theme.BabyNameTheme

open class FlipSearchActivity : AppCompatActivity() {
    private lateinit var project: BabyNameProject
    private var currentBabyName: BabyName? = null

    private var nexts = ArrayList<Int>()
    private var scores = HashMap<Int, Float>()
    private var removedNames = HashMap<Int, RemovedName>()
    private var nextsIndex = -1
    private var needSaving = false
    private val screenRevision = mutableIntStateOf(0)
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

        nexts = ArrayList(project.nexts)
        scores = HashMap(project.scores)
        removedNames = HashMap(project.removedNames)
        nextsIndex = project.nextsIndex
        needSaving = project.needSaving

        if ((nextsIndex < 0 || nextsIndex >= nexts.size) && nexts.isNotEmpty()) {
            nextsIndex = 0
        }

        currentBabyName = getCurrentName()
        if (currentBabyName == null && removedNames.isEmpty()) {
            Toast.makeText(applicationContext, R.string.message_no_name_to_review, Toast.LENGTH_LONG).show()
            finish()
            return
        }

        setContent {
            BabyNameTheme {
                val revision = screenRevision.intValue
                val babyName = currentBabyName
                FlipReviewScreen(
                    title = project.getDisplayTitle(this),
                    name = babyName?.name,
                    origins = babyName?.let {
                        project.getShortOriginsString(applicationContext, it)
                    }.orEmpty(),
                    details = babyName?.let {
                        project.getLongOriginsString(applicationContext, it)
                    }.orEmpty(),
                    position = nextsIndex + 1,
                    total = nexts.size,
                    revision = revision,
                    rating = babyName?.let { scores[it.id] } ?: 0f,
                    canGoPrevious = nextsIndex > 0,
                    canGoNext = nextsIndex + 1 < nexts.size,
                    onBack = { finish() },
                    onPrevious = { previousName() },
                    onNext = { nextName() },
                    onRemove = { removeName() },
                    onRatingChange = { rating -> updateRating(rating) },
                    onMenuAction = { action -> onReviewMenuAction(action) }
                )
            }
        }
    }

    private fun refreshScreen() {
        screenRevision.intValue += 1
    }

    private fun updateName() {
        currentBabyName = getCurrentName()

        refreshScreen()
    }

    private fun nextName() {
        currentBabyName = getNextName()
        updateName()
    }

    private fun removeName(): () -> Unit {
        val nameId = nexts[nextsIndex]
        removalState().remove(nameId)
        val removedEntry = removedNames[nameId]
        nextsIndex = nextsIndex.coerceAtMost(nexts.size - 1)
        needSaving = true
        updateName()

        return {
            if (removedNames[nameId] === removedEntry && removalState().restore(nameId)) {
                nextsIndex = nexts.indexOf(nameId)
                needSaving = true
                currentBabyName = getCurrentName()
                refreshScreen()
            }
        }
    }

    private fun removalState() = ReviewRemovalState(nexts, scores, removedNames)

    private fun showRemovedNames() {
        showRestoreNamesDialog(this, removedNames.keys) { id ->
            val currentId = getCurrentName()?.id
            if (removalState().restore(id)) {
                nextsIndex = nexts.indexOf(currentId ?: id)
                needSaving = true
                updateName()
            }
        }
    }

    private fun getCurrentName(): BabyName? {
        return if (nextsIndex >= 0 && nextsIndex < nexts.size) {
            MainActivity.database.getName(nexts[nextsIndex])
        } else {
            null
        }
    }

    private fun getPreviousName(): BabyName? {
        return if (nextsIndex > 0 && nextsIndex <= nexts.size) {
            nextsIndex -= 1
            MainActivity.database.getName(nexts[nextsIndex])
        } else {
            null
        }
    }

    private fun getNextName(): BabyName? {
        return if (nextsIndex >= -1 && nextsIndex + 1 < nexts.size) {
            needSaving = true
            nextsIndex += 1
            MainActivity.database.getName(nexts[nextsIndex])
        } else {
            null
        }
    }

    private fun previousName() {
        currentBabyName = getPreviousName()
        updateName()
    }

    private fun updateRating(rating: Float) {
        val babyName = currentBabyName ?: return
        scores[babyName.id] = rating
        Toast.makeText(
            applicationContext,
            String.format(getString(R.string.name_rated_score), babyName.name, rating),
            Toast.LENGTH_SHORT
        ).show()
        needSaving = true
        refreshScreen()

        if (MainActivity.settings.nextOnRating) {
            Handler(Looper.getMainLooper()).postDelayed({
                if (babyName == currentBabyName) {
                    nextName()
                }
            }, 500)
        }
    }

    private fun dropUnratedDialog() {
        val amountToRemove = nexts.count { !scores.containsKey(it) }
        builder.setTitle(R.string.dialog_drop_unrated_title)
        builder.setMessage(
            String.format(
                getString(R.string.dialog_drop_unrated_message),
                amountToRemove,
                nexts.size
            )
        )
        builder.setPositiveButton(R.string.yes) { dialog, _ ->
            if (amountToRemove > 0) {
                removalState().removeAll(nexts.filter { !scores.containsKey(it) }.toSet())
                nextsIndex = -1
                needSaving = true
                nextName()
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
            String.format(
                getString(R.string.dialog_drop_worst_message),
                amountToRemove,
                nexts.size
            )
        )
        builder.setPositiveButton(R.string.yes) { dialog, _ ->
            if (amountToRemove > 0) {
                val nextCopy = ArrayList(nexts)
                nextCopy.sortWith { i1, i2 ->
                    (2 * ((scores[i2] ?: 0F) - (scores[i1] ?: 0F))).toInt()
                }
                val dropSet = HashSet(nextCopy.takeLast(amountToRemove))
                removalState().removeAll(dropSet)
                nextsIndex = -1
                needSaving = true
                nextName()
            }
            dialog.dismiss()
        }
        builder.setNegativeButton(R.string.no) { dialog, _ -> dialog.dismiss() }
        builder.create().show()
    }

    private fun jumpToStart() {
        nextsIndex = -1
        needSaving = true
        nextName()
    }

    private fun jumpToEnd() {
        if (nexts.isNotEmpty()) {
            nextsIndex = nexts.size - 2
            needSaving = true
        }
        nextName()
    }

    private fun onReviewMenuAction(action: ReviewMenuAction) {
        when (action) {
            ReviewMenuAction.SHUFFLE -> {
                nexts.shuffle()
                jumpToStart()
            }
            ReviewMenuAction.DROP_UNRATED -> dropUnratedDialog()
            ReviewMenuAction.DROP_WORST -> drop20PCDialog()
            ReviewMenuAction.RESTORE_REMOVED -> showRemovedNames()
            ReviewMenuAction.JUMP_START -> jumpToStart()
            ReviewMenuAction.JUMP_END -> jumpToEnd()
            ReviewMenuAction.ABORT -> {
                needSaving = false
                finish()
            }
            ReviewMenuAction.SETTINGS -> startActivity(
                android.content.Intent(this, SettingsActivity::class.java)
            )
            ReviewMenuAction.TOP_NAMES -> startActivity(TopNamesActivity.createIntent(this, project))
        }
    }

    public override fun onStop() {
        if (needSaving) {
            project.nexts = nexts.toList()
            project.scores = HashMap(scores)
            project.removedNames = HashMap(removedNames)
            project.nextsIndex = nextsIndex
            project.needSaving = true
            if (BabyNameProject.storeProject(project, this)) {
                needSaving = false
            } else {
                Toast.makeText(this, R.string.review_save_failed, Toast.LENGTH_LONG).show()
            }
            MainActivity.instance?.updateView()
        }
        super.onStop()
    }
}
