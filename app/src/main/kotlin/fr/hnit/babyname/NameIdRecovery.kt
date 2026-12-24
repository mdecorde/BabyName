/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import android.content.Context
import android.util.AtomicFile
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.IOException
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

internal data class PendingNameIdRecovery(
    val beforeReload: List<String>,
    val afterReload: List<String>,
    val originalSha256: String
)

private fun recoveryFileHash(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }

private fun pendingFile(context: Context, filename: String): File =
    File(File(context.filesDir, "recovery-pending"), "$filename.json")

internal fun hasPendingNameIdRecovery(context: Context, filename: String): Boolean {
    val file = pendingFile(context, filename)
    return file.exists() || File(file.path + ".bak").exists()
}

internal fun loadOrCreatePendingRecovery(
    context: Context,
    filename: String,
    original: ByteArray,
    before: List<String>,
    after: List<String>
): PendingNameIdRecovery {
    val file = pendingFile(context, filename)
    val atomic = AtomicFile(file)
    val hash = recoveryFileHash(original)
    if (hasPendingNameIdRecovery(context, filename)) {
        val metadata = JSONObject(atomic.readFully().toString(Charsets.UTF_8))
        require(metadata.getInt("schemaVersion") == 1 && metadata.getString("originalSha256") == hash) {
            "Recovery snapshot does not match the saved run"
        }
        fun readNames(key: String): List<String> {
            val array = metadata.getJSONArray(key)
            return List(array.length()) { array.getString(it) }
        }
        return PendingNameIdRecovery(readNames("beforeReload"), readNames("afterReload"), hash)
    }
    if (!file.parentFile!!.isDirectory && !file.parentFile!!.mkdirs()) {
        throw IOException("Cannot create pending recovery directory")
    }
    val metadata = JSONObject()
        .put("schemaVersion", 1)
        .put("originalSha256", hash)
        .put("beforeReload", JSONArray(before))
        .put("afterReload", JSONArray(after))
    val encoded = metadata.toString().toByteArray(Charsets.UTF_8)
    val output = atomic.startWrite()
    try {
        output.write(encoded)
        atomic.finishWrite(output)
    } catch (e: Exception) {
        atomic.failWrite(output)
        throw e
    }
    if (!atomic.readFully().contentEquals(encoded)) throw IOException("Recovery snapshot was not saved")
    return PendingNameIdRecovery(before, after, hash)
}

internal fun clearPendingNameIdRecovery(context: Context, filename: String) {
    val file = pendingFile(context, filename)
    if (file.exists() && !file.delete()) throw IOException("Cannot remove completed recovery snapshot")
    val backup = File(file.path + ".bak")
    if (backup.exists() && !backup.delete()) throw IOException("Cannot remove recovery snapshot backup")
}

internal data class NameIdRecoveryPreview(
    val rows: List<String>,
    val canRecover: Boolean
)

internal fun remapRecoveredProject(
    project: BabyNameProject,
    sourceNames: List<String>,
    targetNames: List<String>
) {
    val targetIds = targetNames.withIndex().associate { it.value to it.index }
    val referenced = project.nexts.toSet() + project.scores.keys + project.reactions.keys + project.removedNames.keys
    val mapping = referenced.associateWith { id ->
        val name = sourceNames.getOrNull(id)
            ?: throw IllegalArgumentException("Invalid name ID: $id")
        targetIds[name] ?: throw IllegalArgumentException("Name is missing: $name")
    }
    require(mapping.values.toSet().size == mapping.size) { "Multiple saved IDs resolve to the same name" }
    fun mapId(id: Int) = mapping.getValue(id)
    val nexts = project.nexts.map(::mapId)
    val nextIds = nexts.toHashSet()
    val scoreIds = project.scores.keys.map(::mapId)
    val reactionIds = project.reactions.keys.map(::mapId)
    val removedIds = project.removedNames.keys.map(::mapId)
    require(nextIds.size == nexts.size &&
        scoreIds.distinct().size == scoreIds.size &&
        reactionIds.distinct().size == reactionIds.size &&
        removedIds.distinct().size == removedIds.size &&
        removedIds.none { it in nextIds }
    ) { "Multiple saved IDs resolve to the same name" }
    require(project.nextsIndex in -1 until project.nexts.size) { "Invalid current name position" }

    project.nexts = nexts
    project.scores = HashMap(project.scores.mapKeys { mapId(it.key) })
    project.reactions = HashMap(project.reactions.mapKeys { mapId(it.key) })
    project.removedNames = HashMap(project.removedNames.mapKeys { mapId(it.key) })
    project.nameIdLayoutVersion = BabyNameProject.CURRENT_NAME_ID_LAYOUT_VERSION
    project.needSaving = false
}

internal fun previewNameIdRecovery(
    project: BabyNameProject,
    sourceNames: List<String>,
    targetNames: List<String>,
    unknownName: (Int) -> String,
    candidateRow: (Int, String, String, Reaction?) -> String,
    removedRow: (Int, String, String, Reaction?) -> String
): NameIdRecoveryPreview {
    val candidateIds = project.nexts.toHashSet()
    val rows = project.nexts.map { id ->
        candidateRow(id, sourceNames.getOrNull(id) ?: unknownName(id), project.scores[id]?.toString() ?: "—", project.reactions[id])
    } + project.removedNames.entries.sortedBy { it.value.position }.map { (id, removed) ->
        removedRow(id, sourceNames.getOrNull(id) ?: unknownName(id), removed.score?.toString() ?: "—", removed.reaction)
    } + (project.scores.keys + project.reactions.keys).filter { it !in candidateIds }.sorted().map { id ->
        candidateRow(id, sourceNames.getOrNull(id) ?: unknownName(id), project.scores[id]?.toString() ?: "—", project.reactions[id])
    }
    val canRecover = try {
        val copy = copyProject(project)
        remapRecoveredProject(copy, sourceNames, targetNames)
        true
    } catch (_: IllegalArgumentException) {
        false
    }
    return NameIdRecoveryPreview(rows, canRecover)
}

private fun copyProject(project: BabyNameProject): BabyNameProject {
    val bytes = ByteArrayOutputStream().also { bytes ->
        ObjectOutputStream(bytes).use { it.writeObject(project) }
    }.toByteArray()
    return ObjectInputStream(ByteArrayInputStream(bytes)).use { it.readObject() as BabyNameProject }
}

internal fun saveRecoveredProject(
    context: Context,
    filename: String,
    project: BabyNameProject,
    sourceNames: List<String>,
    beforeNames: List<String>,
    legacyNames: List<String>,
    selectedLayout: String,
    targetNames: List<String>,
    originalSha256: String
): BabyNameProject {
    val recovered = copyProject(project)
    remapRecoveredProject(recovered, sourceNames, targetNames)
    val bytes = ByteArrayOutputStream().also { buffer ->
        ObjectOutputStream(buffer).use { it.writeObject(recovered) }
    }.toByteArray()
    val original = File(context.filesDir, filename)
    val originalBytes = AtomicFile(original).openRead().use { it.readBytes() }
    require(recoveryFileHash(originalBytes) == originalSha256) { "Saved run changed during recovery" }
    val backupDir = File(context.filesDir, "recovery-backups")
    if (!backupDir.isDirectory && !backupDir.mkdirs()) throw IOException("Cannot create recovery backup directory")
    var suffix = 0
    var backup: File
    do {
        val number = if (suffix == 0) "" else ".$suffix"
        backup = File(backupDir, "$filename$number.backup")
        suffix++
    } while (!backup.createNewFile())
    FileOutputStream(backup).use { output ->
        output.write(originalBytes)
        output.fd.sync()
    }
    val referenced = project.nexts.toSet() + project.scores.keys + project.reactions.keys + project.removedNames.keys
    fun namesForIds(names: List<String>) = JSONObject().apply {
        referenced.sorted().forEach { id ->
            put(id.toString(), names.getOrNull(id) ?: JSONObject.NULL)
        }
    }
    val metadata = JSONObject()
        .put("schemaVersion", 1)
        .put("originalNameIdLayoutVersion", project.nameIdLayoutVersion)
        .put("selectedLayout", selectedLayout)
        .put("beforeReload", namesForIds(beforeNames))
        .put("afterReload", namesForIds(legacyNames))
    val metadataFile = File(backup.path + ".json")
    if (!metadataFile.createNewFile()) throw IOException("Recovery metadata already exists")
    FileOutputStream(metadataFile).use { output ->
        output.write(metadata.toString().toByteArray(Charsets.UTF_8))
        output.fd.sync()
    }
    val file = AtomicFile(original)
    val output = file.startWrite()
    try {
        output.write(bytes)
        file.finishWrite(output)
    } catch (e: Exception) {
        file.failWrite(output)
        throw e
    }
    if (!file.readFully().contentEquals(bytes)) throw IOException("Recovered run was not saved")
    return recovered
}
