/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import fr.hnit.babyname.ui.theme.BabyNameTheme

class TopNamesActivity : AppCompatActivity() {
    private lateinit var project: BabyNameProject

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        supportActionBar?.hide()

        val index = intent.getIntExtra(MainActivity.PROJECT_EXTRA, -1)
        if (index !in MainActivity.projects.indices) {
            finish()
            return
        }
        project = MainActivity.projects[index]

        setContent {
            BabyNameTheme {
                val mode = MainActivity.settings.judgmentMode
                val names = project.getTop10(mode).map { id ->
                    val babyName = MainActivity.database.getName(id)
                    TopNameRow(
                        name = babyName.name,
                        origins = project.getShortOriginsString(applicationContext, babyName),
                        score = project.scores[id] ?: 0f,
                        reaction = if (mode == ReviewJudgmentMode.REACTIONS) project.reactions[id] else null
                    )
                }
                TopNamesScreen(
                    title = project.getDisplayTitle(this),
                    names = names,
                    judgmentMode = mode,
                    onBack = { finish() },
                    onCopy = { copyTopNames(names) }
                )
            }
        }
    }

    private fun copyTopNames(names: List<TopNameRow>) {
        val emptyMessage = getString(
            if (MainActivity.settings.judgmentMode == ReviewJudgmentMode.STARS) R.string.no_name_rated
            else R.string.no_reactions_shortlist
        )
        val text = formatTopNames(names, emptyMessage) { getString(reactionLabel(it)) }
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("baby top10", text))
        Toast.makeText(this, R.string.text_copied, Toast.LENGTH_LONG).show()
    }

    companion object {
        fun createIntent(context: Context, project: BabyNameProject): Intent =
            Intent(context, TopNamesActivity::class.java).putExtra(
                MainActivity.PROJECT_EXTRA,
                MainActivity.projects.indexOf(project)
            )
    }
}
