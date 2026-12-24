/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

internal fun showNameIdRecovery(
    activity: AppCompatActivity,
    filename: String,
    project: BabyNameProject,
    beforeReload: List<String>,
    afterReload: List<String>,
    target: List<String>,
    originalSha256: String,
    onFinished: (BabyNameProject?) -> Unit
) {
    val title = project.getDisplayTitle(activity)
    fun chooseLayout() {
        AlertDialog.Builder(activity, R.style.AlertDialogTheme)
            .setTitle(activity.getString(R.string.recovery_title, title))
            .setMessage(R.string.recovery_choose_layout)
            .setPositiveButton(R.string.recovery_before_reload) { _, _ ->
                showRecoveryPreview(activity, filename, project, beforeReload, target, beforeReload, afterReload, "beforeReload", originalSha256, onFinished)
            }
            .setNegativeButton(R.string.recovery_after_reload) { _, _ ->
                showRecoveryPreview(activity, filename, project, afterReload, target, beforeReload, afterReload, "afterReload", originalSha256, onFinished)
            }
            .setNeutralButton(R.string.recovery_defer) { _, _ -> onFinished(null) }
            .setCancelable(false)
            .show()
    }
    chooseLayout()
}

private fun showRecoveryPreview(
    activity: AppCompatActivity,
    filename: String,
    project: BabyNameProject,
    source: List<String>,
    target: List<String>,
    before: List<String>,
    legacy: List<String>,
    selectedLayout: String,
    originalSha256: String,
    onFinished: (BabyNameProject?) -> Unit
) {
    fun reactionLabel(reaction: Reaction?): String = when (reaction) {
        Reaction.LOVE -> activity.getString(R.string.reaction_love)
        Reaction.MAYBE -> activity.getString(R.string.reaction_maybe)
        Reaction.PASS -> activity.getString(R.string.reaction_pass)
        null -> "—"
    }
    val preview = previewNameIdRecovery(
        project, source, target,
        unknownName = { activity.getString(R.string.recovery_unknown_id, it) },
        candidateRow = { id, name, score, reaction -> activity.getString(R.string.recovery_candidate, id, name, score, reactionLabel(reaction)) },
        removedRow = { id, name, score, reaction -> activity.getString(R.string.recovery_removed, id, name, score, reactionLabel(reaction)) }
    )
    val list = ListView(activity).apply {
        addHeaderView(android.widget.TextView(activity).apply {
            text = activity.getString(
                if (preview.canRecover) R.string.recovery_preview_intro else R.string.recovery_invalid
            )
            setPadding(32, 24, 32, 24)
        }, null, false)
        adapter = ArrayAdapter(activity, android.R.layout.simple_list_item_1, preview.rows)
    }
    val dialog = AlertDialog.Builder(activity, R.style.AlertDialogTheme)
        .setTitle(R.string.recovery_preview_title)
        .setView(list)
        .setPositiveButton(R.string.recovery_confirm, null)
        .setNegativeButton(R.string.recovery_choose_again) { _, _ ->
            showNameIdRecovery(activity, filename, project, before, legacy, target, originalSha256, onFinished)
        }
        .setNeutralButton(R.string.recovery_defer) { _, _ -> onFinished(null) }
        .setCancelable(false)
        .create()
    dialog.setOnShowListener {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).apply {
            isEnabled = preview.canRecover
            setOnClickListener {
                try {
                    val recovered = saveRecoveredProject(activity, filename, project, source, before, legacy, selectedLayout, target, originalSha256)
                    dialog.dismiss()
                    onFinished(recovered)
                } catch (e: Exception) {
                    Toast.makeText(activity, activity.getString(R.string.recovery_save_failed, e.localizedMessage), Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    dialog.show()
}
