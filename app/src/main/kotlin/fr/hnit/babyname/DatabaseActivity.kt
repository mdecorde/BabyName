/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableStateOf
import fr.hnit.babyname.BabyNameDatabase.Companion.DATABASE_PATH
import fr.hnit.babyname.BabyNameSettings.Companion.readInternalFile
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.concurrent.thread

class DatabaseActivity : AppCompatActivity() {
    private lateinit var builder: AlertDialog.Builder
    private val isBusy = mutableStateOf(false)

    private fun showErrorMessage(title: String, message: String) {
        builder.setTitle(title)
        builder.setMessage(message)
        builder.setPositiveButton(android.R.string.ok, null)
        builder.show()
    }

    public override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        supportActionBar?.hide()
        builder = AlertDialog.Builder(this, R.style.AlertDialogTheme)

        setContent {
            fr.hnit.babyname.ui.theme.BabyNameTheme {
                DatabaseScreen(
                    busy = isBusy.value,
                    onBack = { finish() },
                    onAdd = { launchDatabasePicker(addFileLauncher) },
                    onReplace = { launchDatabasePicker(replaceFileLauncher) },
                    onExport = { launchExportPicker() },
                    onReset = { resetDatabase() }
                )
            }
        }
    }

    private fun launchDatabasePicker(
        launcher: androidx.activity.result.ActivityResultLauncher<Intent>
    ) {
        val intent = Intent(Intent.ACTION_GET_CONTENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.type = "text/*"
        launcher.launch(intent)
    }

    private fun launchExportPicker() {
        val timestamp = SimpleDateFormat("yyyy-MM-dd-hh-mm").format(Date())
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.putExtra(Intent.EXTRA_TITLE, "baby-names-${timestamp}.csv")
        intent.type = "text/*"
        exportFileLauncher.launch(intent)
    }

    private var addFileLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val intent = result.data ?: return@registerForActivityResult
            val uri = intent.data ?: return@registerForActivityResult

            setBusy(true)

            thread(start = true) {
                importDatabase(uri, true)
                runOnUiThread { setBusy(false) }
            }
        }
    }

    private var replaceFileLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val intent = result.data ?: return@registerForActivityResult
            val uri = intent.data ?: return@registerForActivityResult

            setBusy(true)

            thread(start = true) {
                importDatabase(uri, false)
                runOnUiThread { setBusy(false) }
            }
        }
    }

    private var exportFileLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val intent = result.data ?: return@registerForActivityResult
            val uri: Uri = intent.data ?: return@registerForActivityResult

            setBusy(true)

            thread(start = true) {
                try {
                    val csv = readInternalFile(applicationContext, DATABASE_PATH)
                    val fos = contentResolver.openOutputStream(uri)
                    fos!!.write(csv)
                    fos.close()

                    runOnUiThread {
                        Toast.makeText(this, "Exported ${csv.size} bytes.", Toast.LENGTH_LONG).show()
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        showErrorMessage("Error", e.toString())
                    }
                }

                runOnUiThread {
                    setBusy(false)
                }
            }
        }
    }

    private fun resetDatabase() {
        setBusy(true)

        thread(start = true) {
            try {
                MainActivity.database.resetDatabase(applicationContext)
                MainActivity.storeProjects(this)
                runOnUiThread {
                    Toast.makeText(this, "Database reset done.", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    showErrorMessage("Error", e.toString())
                }
            }

            runOnUiThread {
                setBusy(false)
            }
        }
    }

    private fun setBusy(busy: Boolean) {
        isBusy.value = busy
    }

    private fun importDatabase(uri: Uri, doAdd: Boolean) {
        try {
            val byteData = readFile(this, uri)
            val oldCount = MainActivity.database.size()
            if (doAdd) {
                MainActivity.database.addDatabase(applicationContext, byteData)
                val newCount = MainActivity.database.size()
                MainActivity.storeProjects(this)
                runOnUiThread {
                    Toast.makeText(this, "Added ${newCount - oldCount} names. $newCount total.", Toast.LENGTH_LONG).show()
                }
            } else {
                MainActivity.database.setDatabase(applicationContext, byteData)
                MainActivity.storeProjects(this)
                val newCount = MainActivity.database.size()
                runOnUiThread {
                    Toast.makeText(this, "Replaced database with $newCount names.", Toast.LENGTH_LONG).show()
                }
            }
        } catch (e: Exception) {
            runOnUiThread {
                showErrorMessage("Error", e.toString())
            }
        }
    }

    companion object {
        private fun getFileSize(ctx: Context, uri: Uri?): Long {
            val cursor = ctx.contentResolver.query(uri!!, null, null, null, null)
            cursor!!.moveToFirst()
            val size = cursor.getLong(cursor.getColumnIndex(OpenableColumns.SIZE).coerceAtLeast(0))
            cursor.close()
            return size
        }

        private fun readFile(ctx: Context, uri: Uri): ByteArray {
            val size = getFileSize(ctx, uri).toInt()
            val iStream = ctx.contentResolver.openInputStream(uri)
            val buffer = ByteArrayOutputStream()
            var nRead: Int
            val data = ByteArray(size)
            while (iStream!!.read(data, 0, data.size).also { nRead = it } != -1) {
                buffer.write(data, 0, nRead)
            }
            iStream.close()
            return data
        }
    }
}
