/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableIntStateOf
import fr.hnit.babyname.ui.theme.BabyNameTheme
import kotlin.concurrent.thread

interface UpdateViewListener {
    fun updateView()
}

class MainActivity : UpdateViewListener, AppCompatActivity() {
    private val projectRevision = mutableIntStateOf(0)
    private lateinit var builder: AlertDialog.Builder

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        supportActionBar?.hide()

        builder = AlertDialog.Builder(this, R.style.AlertDialogTheme)

        setContent {
            BabyNameTheme {
                SavedRunsScreen(
                    projects = projects,
                    projectRevision = projectRevision.intValue,
                    projectsLoaded = projects_isLoaded,
                    onReviewNames = { project, mode ->
                        when (mode) {
                            NameReviewMode.SCROLL -> doScrollSearch(project)
                            NameReviewMode.FLIP -> doFlipSearch(project)
                        }
                    },
                    onEditFilters = { project -> doEditProject(project) },
                    onClone = { project -> doCloneProject(project) },
                    onResetScores = { project -> doResetScores(project) },
                    onDelete = { project -> doDeleteProject(project) },
                    onShowTopNames = { project -> doShowTop10(project) },
                    onNewRun = { doNewBaby() },
                    onSettings = {
                        startActivity(Intent(applicationContext, SettingsActivity::class.java))
                    },
                    onDatabase = {
                        startActivity(Intent(applicationContext, DatabaseActivity::class.java))
                    },
                    onAbout = {
                        startActivity(Intent(applicationContext, AboutActivity::class.java))
                    }
                )
            }
        }

        if (!database.isLoaded || !settings.isLoaded || !projects_isLoaded) {
            thread(start = true) {
                if (!settings.isLoaded) {
                    settings.load(applicationContext)
                }

                if (!database.isLoaded) {
                    try {
                        database.initialize(this)
                    } catch (e: Exception) {
                        runOnUiThread {
                            Toast.makeText(applicationContext, e.message, Toast.LENGTH_LONG).show()
                        }
                        // continue with crash
                        throw e
                    }
                }

                if (!projects_isLoaded) {
                    initializeProjects()
                }

                runOnUiThread {
                    updateView()
                }
            }
        }

        instance = this
    }

    override fun updateView() {
        projectRevision.intValue += 1
    }

    override fun onResume() {
        updateView()
        storeProjects(this)
        super.onResume()
    }

    override fun onPause() {
        super.onPause()
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    private fun initializeProjects() {
        for (filename in this.fileList()) {
            if (filename.endsWith(".baby")) {
                //Log.d(this, "Loading $filename")
                try {
                    val project = BabyNameProject.readProject(filename, this)
                    if (project != null) {
                        projects.add(project)
                    } else {
                        runOnUiThread {
                            Toast.makeText(
                                this@MainActivity,
                                "Error: could not read baby name project from $filename",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        projects_isLoaded = true
    }

    private fun doResetScores(project: BabyNameProject) {
        builder.setTitle(R.string.reset_question_title)
        builder.setMessage(R.string.reset_question_content)

        builder.setPositiveButton(R.string.yes) { dialog, _ ->
            project.scores.clear()
            project.needSaving = true
            updateView()
            if (!BabyNameProject.storeProject(project, this@MainActivity)) {
                Toast.makeText(
                    this@MainActivity,
                    "Error: could not save reset changes to babyname project: $project",
                    Toast.LENGTH_LONG
                ).show()
            }
            dialog.dismiss()
        }

        builder.setNegativeButton(R.string.no) { dialog, _ ->
            dialog.dismiss()
        }

        val alert = builder.create()
        alert.show()
    }

    private fun doCloneProject(project: BabyNameProject) {
        val cloned = project.cloneProject()
        cloned.needSaving = true
        projects.add(cloned)
        updateView()
    }

    fun doDeleteProject(project: BabyNameProject) {
        builder.setTitle(R.string.delete_question_title)
        builder.setMessage(R.string.delete_question_content)

        builder.setPositiveButton(R.string.yes) { dialog, _ ->
            projects.remove(project)
            this@MainActivity.deleteFile(project.iD + ".baby")
            updateView()
            dialog.dismiss()
        }

        builder.setNegativeButton(R.string.no) { dialog, _ ->
            dialog.dismiss()
        }

        val alert = builder.create()
        alert.show()
    }

    fun doShowTop10(project: BabyNameProject) {
        val ids = project.getTop10()

        val buffer = StringBuffer()
        for (id in ids) {
            buffer.append("${database.getName(id).name}: ${project.scores[id]}\n")
        }

        if (ids.isEmpty()) {
            buffer.append(getString(R.string.no_name_rated))
        }

        builder.setTitle(R.string.top_title)
        builder.setMessage(buffer.toString())

        builder.setPositiveButton(R.string.ok) { dialog, _ -> dialog.dismiss() }

        if (ids.isNotEmpty()) {
            builder.setNegativeButton(R.string.copy) { _, _ ->
                val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                val clip = ClipData.newPlainText("baby top10", buffer.toString())
                clipboard.setPrimaryClip(clip)
                Toast.makeText(this, R.string.text_copied, Toast.LENGTH_LONG).show()
            }
        }

        val alert = builder.create()
        alert.show()

        //Toast.makeText(this, buffer.toString(), Toast.LENGTH_LONG).show();
    }

    fun doFlipSearch(project: BabyNameProject) {
        val intent = Intent(this, FlipSearchActivity::class.java)
        intent.putExtra(PROJECT_EXTRA, projects.indexOf(project))
        startActivity(intent)
    }

    fun doScrollSearch(project: BabyNameProject) {
        val intent = Intent(this, ScrollSearchActivity::class.java)
        intent.putExtra(PROJECT_EXTRA, projects.indexOf(project))
        startActivity(intent)
    }

    fun doEditProject(project: BabyNameProject?) {
        val intent = Intent(this, EditActivity::class.java)
        if (project != null) {
            intent.putExtra(PROJECT_EXTRA, projects.indexOf(project))
        }
        startActivity(intent)
    }

    private fun doNewBaby() {
        Toast.makeText(this, R.string.new_baby, Toast.LENGTH_LONG).show()
        doEditProject(null)
    }

    companion object {
        const val PROJECT_EXTRA = "project_position"
        val settings = BabyNameSettings()
        val database = BabyNameDatabase()
        val projects = ArrayList<BabyNameProject>()
        var projects_isLoaded = false
        var instance: UpdateViewListener? = null

        fun storeProjects(ctx: Activity) {
            for (project in projects) {
                if (!project.needSaving) {
                    continue
                }

                if (!BabyNameProject.storeProject(project, ctx)) {
                    ctx.runOnUiThread {
                        Toast.makeText(
                            ctx,
                            "Error: could not save changes to babyname project: $project",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }
}
