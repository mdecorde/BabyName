/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import android.content.Context
import android.util.AtomicFile
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

class BabyNameSettings() {
    @Volatile var isLoaded = false
    var version = BuildConfig.VERSION_NAME
    var nextOnRating = false
    internal var judgmentMode = ReviewJudgmentMode.STARS

    @Synchronized
    fun load(ctx: Context) {
        if (isLoaded) return
        val settingsFile = File(ctx.filesDir, SETTINGS_FILE)
        if (!settingsFile.isFile && !File(ctx.filesDir, "$SETTINGS_FILE.bak").isFile) {
            judgmentMode = initialJudgmentMode(ctx.fileList().any { projectFileName(it) != null })
            isLoaded = save(ctx)
            return
        }

        try {
            val stringData = AtomicFile(settingsFile).openRead().use { it.readBytes() }
            val obj = JSONObject(
                String(stringData, Charsets.UTF_8)
            )
            nextOnRating = obj.optBoolean("next_on_rating", nextOnRating)
            version = obj.optString("version", version)
            judgmentMode = savedJudgmentMode(
                if (obj.has("judgment_mode")) obj.getString("judgment_mode") else null
            )
            isLoaded = true
        } catch (e: Exception) {
          e.printStackTrace()
        }
	}

    @Synchronized
    fun save(ctx: Context): Boolean {
        return try {
            val obj = JSONObject()
            obj.put("version", version)
            obj.put("next_on_rating", nextOnRating)
            obj.put("judgment_mode", judgmentMode.name)
            val file = AtomicFile(File(ctx.filesDir, SETTINGS_FILE))
            val output = file.startWrite()
            try {
                output.write(obj.toString().toByteArray(Charsets.UTF_8))
                file.finishWrite(output)
            } catch (e: IOException) {
                file.failWrite(output)
                throw e
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
	}

    companion object {
        private const val SETTINGS_FILE = "settings.json"

        fun fileExists(ctx: Context, fileName: String) : Boolean {
            val file = File(ctx.filesDir, fileName)
            return file.exists() && file.isFile
        }

        fun writeInternalFile(ctx: Context, fileName: String, vararg dataArrays: ByteArray) {
            val file = File(ctx.filesDir, fileName)
            if (file.exists() && file.isFile) {
                if (!file.delete()) {
                    throw IOException("Failed to delete existing file: $fileName")
                }
            }
            file.createNewFile()
            val fos = FileOutputStream(file)
            for (dataArray in dataArrays) {
                fos.write(dataArray)
            }
            fos.close()
        }

        fun readInternalFile(ctx: Context, fileName: String): ByteArray {
            val file = File(ctx.filesDir, fileName)
            if (!file.exists() || !file.isFile) {
                throw IOException("File does not exist: $fileName")
            }
            val fis = FileInputStream(file)
            var nRead: Int
            val dataArray = ByteArray(16384)
            val buffer = ByteArrayOutputStream()
            while (fis.read(dataArray, 0, dataArray.size).also { nRead = it } != -1) {
                buffer.write(dataArray, 0, nRead)
            }
            fis.close()
            return buffer.toByteArray()
        }
	}
}
