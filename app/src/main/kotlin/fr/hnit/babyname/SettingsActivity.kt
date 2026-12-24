/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import androidx.compose.runtime.mutableStateOf
import fr.hnit.babyname.ui.theme.BabyNameTheme

class SettingsActivity : AppCompatActivity() {
    private val nextOnRating = mutableStateOf(false)
    private val judgmentMode = mutableStateOf(ReviewJudgmentMode.REACTIONS)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        supportActionBar?.hide()
        if (!MainActivity.settings.isLoaded) {
            Toast.makeText(this, R.string.settings_load_failed, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        nextOnRating.value = MainActivity.settings.nextOnRating
        judgmentMode.value = MainActivity.settings.judgmentMode

        setContent {
            BabyNameTheme {
                SettingsScreen(
                    nextOnRating = nextOnRating.value,
                    judgmentMode = judgmentMode.value,
                    onJudgmentModeChanged = { mode ->
                        val old = MainActivity.settings.judgmentMode
                        MainActivity.settings.judgmentMode = mode
                        if (MainActivity.settings.save(applicationContext)) {
                            judgmentMode.value = mode
                        } else {
                            MainActivity.settings.judgmentMode = old
                            Toast.makeText(this, R.string.settings_save_failed, Toast.LENGTH_LONG).show()
                        }
                    },
                    onNextOnRatingChanged = { isChecked ->
                        val old = MainActivity.settings.nextOnRating
                        MainActivity.settings.nextOnRating = isChecked
                        if (MainActivity.settings.save(applicationContext)) {
                            nextOnRating.value = isChecked
                        } else {
                            MainActivity.settings.nextOnRating = old
                            Toast.makeText(this, R.string.settings_save_failed, Toast.LENGTH_LONG).show()
                        }
                    },
                    onBack = { finish() },
                    onDatabase = {
                        startActivity(Intent(this, DatabaseActivity::class.java))
                    },
                    onBackup = {
                        startActivity(Intent(this, BackupActivity::class.java))
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (MainActivity.restoreNeedsReload.value && !MainActivity.restoreInProgress.value) {
            try {
                MainActivity.reloadData(applicationContext)
                MainActivity.restoreNeedsReload.value = false
            } catch (e: Exception) {
                AlertDialog.Builder(this).setTitle(R.string.backup_error_title)
                    .setMessage(e.localizedMessage).setCancelable(false)
                    .setPositiveButton(android.R.string.ok) { _, _ -> finish() }.show()
                return
            }
        }
        nextOnRating.value = MainActivity.settings.nextOnRating
        judgmentMode.value = MainActivity.settings.judgmentMode
    }
}
