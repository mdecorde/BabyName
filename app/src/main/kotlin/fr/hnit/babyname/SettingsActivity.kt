/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableStateOf
import fr.hnit.babyname.ui.theme.BabyNameTheme

class SettingsActivity : AppCompatActivity() {
    private val nextOnRating = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        supportActionBar?.hide()
        nextOnRating.value = MainActivity.settings.nextOnRating

        setContent {
            BabyNameTheme {
                SettingsScreen(
                    nextOnRating = nextOnRating.value,
                    onNextOnRatingChanged = { isChecked ->
                        nextOnRating.value = isChecked
                        MainActivity.settings.nextOnRating = isChecked
                        MainActivity.settings.save(applicationContext)
                    },
                    onBack = { finish() },
                    onDatabase = {
                        startActivity(Intent(this, DatabaseActivity::class.java))
                    }
                )
            }
        }
    }
}
