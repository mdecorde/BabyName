/*
 * Copyright (C) 2025 Baby Name Developers
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package fr.hnit.babyname

import android.system.Os
import android.system.OsConstants
import java.io.File
import java.io.FileOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.security.MessageDigest

internal interface RestoreFileOperations {
    fun syncDirectory(directory: File)
    fun rename(source: File, destination: File)
}

internal class RestoreUncertainException(cause: Throwable) :
    IllegalStateException("Restore may have been applied; check your data before retrying", cause)

internal object BackupRestoreTransaction {
    private const val WORK = ".backup-restore"
    private const val FINISHED = ".backup-restore-finished"
    private const val DATABASE = "babynames.csv"
    private const val CUSTOM_NAMES = "custom_names.json"
    private const val SETTINGS = "settings.json"
    private const val INVENTORY = "inventory.json"

    private fun managed(name: String): Boolean =
        name == DATABASE || name == CUSTOM_NAMES || name == SETTINGS || name.endsWith(".baby")

    fun requireSupportedFiles(files: File) {
        val unknown = files.listFiles()?.filter {
            when (it.name) {
                WORK, FINISHED -> !it.isDirectory
                "profileInstalled" -> !it.isFile
                BackupRecoveryData.PENDING, BackupRecoveryData.HISTORY -> !it.isDirectory
                else -> !it.isFile || !managed(it.name)
            }
        }
            ?: error("Cannot list app data")
        require(unknown.isEmpty()) { "Backup does not support all app data" }
    }

    private object AndroidFileOperations : RestoreFileOperations {
        override fun syncDirectory(directory: File) {
            val fd = Os.open(directory.absolutePath, OsConstants.O_RDONLY, 0)
            try {
                Os.fsync(fd)
            } finally {
                Os.close(fd)
            }
        }

        override fun rename(source: File, destination: File) {
            Os.rename(source.absolutePath, destination.absolutePath)
        }
    }

    private fun writeFile(file: File, write: (FileOutputStream) -> Unit) {
        FileOutputStream(file).use { output ->
            write(output)
            output.fd.sync()
        }
    }

    private fun replace(source: File, destination: File, operations: RestoreFileOperations) {
        if (!destination.parentFile!!.exists()) {
            check(destination.parentFile!!.mkdir()) { "Cannot create recovery directory" }
            operations.syncDirectory(destination.parentFile!!.parentFile!!)
        }
        val temp = File(destination.parentFile, ".backup-restore-tmp")
        writeFile(temp) { output -> source.inputStream().use { it.copyTo(output) } }
        operations.rename(temp, destination)
        operations.syncDirectory(destination.parentFile!!)
    }

    private fun managedFiles(root: File): Map<String, File> {
        val result = linkedMapOf<String, File>()
        val entries = root.listFiles() ?: error("Cannot list app data")
        for (entry in entries) {
            if (managed(entry.name)) {
                check(entry.isFile) { "Invalid app data" }
                result[entry.name] = entry
            } else if (entry.name == BackupRecoveryData.PENDING || entry.name == BackupRecoveryData.HISTORY) {
                check(entry.isDirectory) { "Invalid recovery data" }
                val children = entry.listFiles() ?: error("Cannot list recovery data")
                for (file in children) {
                    check(file.isFile && BackupRecoveryData.managedName(entry.name, file.name)) {
                        "Unsupported recovery data"
                    }
                    result["${entry.name}/${file.name}"] = file
                }
            }
        }
        return result
    }

    private fun destination(root: File, name: String): File {
        val parts = name.split('/')
        check(parts.size in 1..2) { "Invalid managed path" }
        return if (parts.size == 1) File(root, parts[0]) else File(File(root, parts[0]), parts[1])
    }

    private fun removeTemporaryFiles(root: File, operations: RestoreFileOperations) {
        for (directory in listOf(root, File(root, BackupRecoveryData.PENDING), File(root, BackupRecoveryData.HISTORY))) {
            val temporary = File(directory, ".backup-restore-tmp")
            if (temporary.exists()) {
                check(temporary.delete()) { "Cannot remove restore temporary file" }
                operations.syncDirectory(directory)
            }
        }
    }

    private fun removeEmptyRecoveryDirectories(root: File, operations: RestoreFileOperations) {
        for (name in listOf(BackupRecoveryData.PENDING, BackupRecoveryData.HISTORY)) {
            val dir = File(root, name)
            if (dir.isDirectory && dir.listFiles()?.isEmpty() == true) {
                check(dir.delete()) { "Cannot remove empty recovery directory" }
                operations.syncDirectory(root)
            }
        }
    }

    private fun removeFinished(finished: File, operations: RestoreFileOperations) {
        if (finished.exists()) {
            check(finished.deleteRecursively()) { "Could not remove restore staging directory" }
            operations.syncDirectory(finished.parentFile!!)
        }
    }

    private fun finishWork(work: File, operations: RestoreFileOperations) {
        val finished = File(work.parentFile, FINISHED)
        check(!finished.exists()) { "Restore cleanup is incomplete" }
        operations.rename(work, finished)
        operations.syncDirectory(work.parentFile!!)
        removeFinished(finished, operations)
    }

    fun recover(files: File, operations: RestoreFileOperations = AndroidFileOperations) {
        removeFinished(File(files, FINISHED), operations)
        val work = File(files, WORK)
        if (!work.exists()) return
        val prepared = File(work, "prepared")
        val committed = File(work, "committed")
        if (prepared.exists() && !committed.exists()) {
            val original = File(work, "original")
            check(original.isDirectory) { "Restore recovery data is missing" }
            readSnapshot(original)
            removeTemporaryFiles(files, operations)
            val originals = managedFiles(original)
            val live = managedFiles(files)
            live.filterKeys { it !in originals }.values.forEach {
                check(it.delete()) { "Cannot remove ${it.name}" }
                operations.syncDirectory(it.parentFile!!)
            }
            originals.forEach { (name, source) -> replace(source, destination(files, name), operations) }
            removeEmptyRecoveryDirectories(files, operations)
            operations.syncDirectory(files)
        }
        removeTemporaryFiles(files, operations)
        finishWork(work, operations)
    }

    private fun writeSnapshot(directory: File, snapshot: BackupSnapshot) {
        writeFile(File(directory, DATABASE)) { it.write(snapshot.database) }
        writeFile(File(directory, CUSTOM_NAMES)) {
            it.write(org.json.JSONArray(snapshot.customNames).toString().toByteArray(Charsets.UTF_8))
        }
        val settings = org.json.JSONObject()
            .put("version", snapshot.settingsVersion)
            .put("next_on_rating", snapshot.nextOnRating)
            .put("judgment_mode", snapshot.judgmentMode.name)
            .toString().toByteArray(Charsets.UTF_8)
        writeFile(File(directory, SETTINGS)) { it.write(settings) }
        snapshot.projects.forEach { project ->
            writeFile(File(directory, "${project.iD}.baby")) { output ->
                val objects = ObjectOutputStream(output)
                objects.writeObject(project)
                objects.flush()
            }
        }
        BackupRecoveryData.write(directory, snapshot) { file, bytes -> writeFile(file) { it.write(bytes) } }
        val inventory = org.json.JSONObject()
        managedFiles(directory).forEach { (name, file) -> inventory.put(name, digest(file)) }
        writeFile(File(directory, INVENTORY)) { it.write(inventory.toString().toByteArray(Charsets.UTF_8)) }
    }

    private fun digest(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun readSnapshot(directory: File): BackupSnapshot {
        val files = managedFiles(directory)
        val names = files.keys
        val inventoryFile = File(directory, INVENTORY)
        check(DATABASE in names && CUSTOM_NAMES in names && SETTINGS in names && inventoryFile.isFile &&
            files.values.all { it.length() <= 128L * 1024 * 1024 } &&
            files.values.sumOf { it.length() } + inventoryFile.length() <= 128L * 1024 * 1024) {
            "Invalid staged data"
        }
        val inventory = org.json.JSONObject(File(directory, INVENTORY).readText(Charsets.UTF_8))
        check(inventory.keys().asSequence().toSet() == names &&
            files.all { (name, file) -> inventory.getString(name) == digest(file) }) {
            "Staged data verification failed"
        }
        val settings = org.json.JSONObject(File(directory, SETTINGS).readText(Charsets.UTF_8))
        val custom = org.json.JSONArray(File(directory, CUSTOM_NAMES).readText(Charsets.UTF_8))
        val customNames = List(custom.length()) { custom.getString(it) }
        val projects = files.filterKeys { '/' !in it && it.endsWith(".baby") }.values.map { file ->
            val project = ObjectInputStream(file.inputStream().buffered()).use { it.readObject() as BabyNameProject }
            check(file.name == "${project.iD}.baby") { "Invalid staged project" }
            project
        }
        val (pending, history) = BackupRecoveryData.read(directory)
        return BackupSnapshot(
            File(directory, DATABASE).readBytes(), settings.getBoolean("next_on_rating"),
            settings.getString("version"), projects, customNames,
            ReviewJudgmentMode.valueOf(settings.getString("judgment_mode")), pending, history
        ).also(BackupArchive::validate)
    }

    private fun verifySnapshot(directory: File, expected: BackupSnapshot) {
        val actual = readSnapshot(directory)
        check(actual.database.contentEquals(expected.database) &&
            actual.nextOnRating == expected.nextOnRating && actual.settingsVersion == expected.settingsVersion &&
            actual.customNames == expected.customNames && actual.judgmentMode == expected.judgmentMode &&
            actual.pending == expected.pending) {
            "Staged data verification failed"
        }
        val byId = expected.projects.associateBy { it.iD }
        fun sameProject(project: BabyNameProject, other: BabyNameProject?) =
            other != null && project.iD == other.iD && project.needSaving == other.needSaving &&
                project.nameIdLayoutVersion == other.nameIdLayoutVersion && project.title == other.title &&
                project.genderSelection == other.genderSelection &&
                project.includeNeutralNames == other.includeNeutralNames &&
                project.originsSelection == other.originsSelection &&
                project.originsSelectionLogic == other.originsSelectionLogic &&
                project.pattern.pattern() == other.pattern.pattern() &&
                project.pattern.flags() == other.pattern.flags() &&
                project.scores == other.scores && project.reactions == other.reactions && project.nexts == other.nexts &&
                project.removedNames == other.removedNames && project.nextsIndex == other.nextsIndex
        check(actual.projects.size == byId.size && actual.projects.all { project ->
            val other = byId[project.iD]
            sameProject(project, other)
        }) { "Staged project verification failed" }
        val history = expected.history.associateBy { it.filename }
        check(actual.history.size == history.size && actual.history.all {
            val other = history[it.filename]
            other != null && it.metadata == other.metadata && sameProject(it.project, other.project)
        }) { "Staged recovery verification failed" }
    }

    fun restore(
        files: File,
        snapshot: BackupSnapshot,
        current: BackupSnapshot,
        operations: RestoreFileOperations = AndroidFileOperations
    ) {
        BackupArchive.validate(snapshot)
        BackupArchive.validate(current)
        recover(files, operations)
        requireSupportedFiles(files)
        val work = File(files, WORK)
        val original = File(work, "original")
        val replacement = File(work, "replacement")
        check(original.mkdirs() && replacement.mkdir()) { "Cannot prepare restore" }
        var committing = false
        try {
            val existing = managedFiles(files)
            val currentProjectFiles = current.projects.map { "${it.iD}.baby" }.toSet()
            require(existing.keys.filter { '/' !in it && it.endsWith(".baby") }.all { it in currentProjectFiles }) {
                "Some saved runs were not loaded"
            }
            writeSnapshot(original, current)
            writeSnapshot(replacement, snapshot)
            verifySnapshot(original, current)
            verifySnapshot(replacement, snapshot)
            operations.syncDirectory(original)
            operations.syncDirectory(replacement)
            for (root in listOf(original, replacement)) {
                for (name in listOf(BackupRecoveryData.PENDING, BackupRecoveryData.HISTORY)) {
                    val directory = File(root, name)
                    if (directory.exists()) operations.syncDirectory(directory)
                }
            }
            operations.syncDirectory(work)
            operations.syncDirectory(files)
            writeFile(File(work, "prepared")) { }
            operations.syncDirectory(work)
            val incoming = managedFiles(replacement)
            existing.filterKeys { it !in incoming }.values.forEach {
                check(it.delete()) { "Cannot remove ${it.name}" }
                operations.syncDirectory(it.parentFile!!)
            }
            incoming.forEach { (name, source) -> replace(source, destination(files, name), operations) }
            removeEmptyRecoveryDirectories(files, operations)
            operations.syncDirectory(files)
            committing = true
            writeFile(File(work, "committed")) { }
            operations.syncDirectory(work)
            finishWork(work, operations)
        } catch (failure: Exception) {
            var recoveryFailed = false
            try {
                recover(files, operations)
            } catch (recovery: Exception) {
                recoveryFailed = true
                failure.addSuppressed(recovery)
            }
            if (committing || recoveryFailed) throw RestoreUncertainException(failure)
            throw failure
        }
    }
}
