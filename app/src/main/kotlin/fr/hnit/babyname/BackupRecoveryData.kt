/*
 * Copyright (C) 2025 Baby Name Developers
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package fr.hnit.babyname

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.ObjectStreamClass
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

internal object BackupRecoveryData {
    const val PENDING = "recovery-pending"
    const val HISTORY = "recovery-backups"
    private const val MAX_FILE = 32 * 1024 * 1024
    private val pendingName = Regex("([A-Za-z0-9_-]{1,128})\\.baby\\.json")
    private val historyName = Regex("([A-Za-z0-9_-]{1,128})\\.baby(?:\\.([0-9]+))?\\.backup")

    fun managedName(directory: String, name: String): Boolean = when (directory) {
        PENDING -> pendingName.matches(name)
        HISTORY -> historyName.matches(name) ||
            (name.endsWith(".json") && historyName.matches(name.removeSuffix(".json")))
        else -> false
    }

    private fun JSONObject.fields(vararg names: String) {
        require(keys().asSequence().toSet() == names.toSet()) { "Unsupported recovery metadata" }
    }

    private fun text(file: File): String {
        require(file.isFile && file.length() <= MAX_FILE) { "Invalid recovery file" }
        return Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(file.readBytes())).toString()
    }

    fun hash(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    fun serialize(project: BabyNameProject): ByteArray = ByteArrayOutputStream().also {
        ObjectOutputStream(it).use { output -> output.writeObject(project) }
    }.toByteArray()

    fun readLocalProject(file: File): BabyNameProject {
        require(file.isFile && file.length() <= MAX_FILE) { "Invalid recovery project" }
        val bytes = file.readBytes()
        val stream = object : ObjectInputStream(ByteArrayInputStream(bytes)) {
            override fun readClassDescriptor(): ObjectStreamClass {
                val descriptor = super.readClassDescriptor()
                val type = when (descriptor.name) {
                    BabyNameProject::class.java.name -> BabyNameProject::class.java
                    RemovedName::class.java.name -> RemovedName::class.java
                    else -> null
                }
                if (type != null) {
                    val known = ObjectStreamClass.lookup(type).fields.associateBy { it.name }
                    require(descriptor.fields.all { field ->
                        known[field.name]?.let { it.typeCode == field.typeCode && it.typeString == field.typeString } == true
                    }) { "Unsupported recovery project fields" }
                }
                return descriptor
            }
        }
        return stream.use { it.readObject() as BabyNameProject }
    }

    private fun names(array: JSONArray): List<String> = List(array.length()) { index ->
        array.get(index).let { require(it is String) { "Invalid recovery name" }; it }
    }

    private fun children(root: File, directory: String): List<File> {
        val path = File(root, directory)
        if (!path.exists()) return emptyList()
        require(path.isDirectory) { "Invalid recovery directory" }
        return path.listFiles()?.toList() ?: error("Cannot list recovery data")
    }

    fun read(root: File): Pair<List<BackupPendingRecovery>, List<BackupRecoveryHistory>> {
        val pending = children(root, PENDING).map { file ->
            val id = pendingName.matchEntire(file.name)?.groupValues?.get(1)
                ?: error("Unsupported pending recovery file")
            val metadata = JSONObject(text(file))
            metadata.fields("schemaVersion", "originalSha256", "beforeReload", "afterReload")
            require(metadata.get("schemaVersion") == 1 && metadata.get("originalSha256") is String) {
                "Unsupported pending recovery"
            }
            val projectFile = File(root, "$id.baby")
            require(projectFile.isFile && projectFile.length() <= MAX_FILE &&
                hash(projectFile.readBytes()) == metadata.getString("originalSha256")) {
                "Recovery snapshot does not match the saved run"
            }
            BackupPendingRecovery(id, names(metadata.getJSONArray("beforeReload")),
                names(metadata.getJSONArray("afterReload")))
        }
        val historyFiles = children(root, HISTORY)
        val byName = historyFiles.associateBy { it.name }
        require(byName.size == historyFiles.size) { "Duplicate recovery file" }
        val backups = historyFiles.filter { historyName.matches(it.name) }
        require(historyFiles.size == backups.size * 2) { "Incomplete recovery history" }
        val history = backups.map { file ->
            val metadata = byName["${file.name}.json"] ?: error("Missing recovery metadata")
            BackupRecoveryHistory(file.name, readLocalProject(file), text(metadata))
        }
        require(historyFiles.all { it in backups || it.name.removeSuffix(".json") in backups.map { f -> f.name } }) {
            "Unsupported recovery file"
        }
        return pending to history
    }

    fun validate(snapshot: BackupSnapshot) {
        val projects = snapshot.projects.associateBy { it.iD }
        snapshot.pending.forEach {
            require(projects[it.projectId]?.nameIdLayoutVersion == 0) { "Invalid pending recovery" }
        }
        val filenames = HashSet<String>()
        snapshot.history.forEach { item ->
            val id = historyName.matchEntire(item.filename)?.groupValues?.get(1)
                ?: error("Invalid recovery backup name")
            require(filenames.add(item.filename) && item.project.iD == id &&
                item.project.nameIdLayoutVersion in 0..BabyNameProject.CURRENT_NAME_ID_LAYOUT_VERSION) {
                "Invalid recovery backup"
            }
            BackupArchive.validateProject(item.project, null)
            val metadata = JSONObject(item.metadata)
            metadata.fields("schemaVersion", "originalNameIdLayoutVersion", "selectedLayout", "beforeReload", "afterReload")
            require(metadata.get("schemaVersion") == 1 &&
                metadata.get("originalNameIdLayoutVersion") == item.project.nameIdLayoutVersion &&
                metadata.get("selectedLayout") in setOf("beforeReload", "afterReload")) {
                "Unsupported recovery metadata"
            }
            val expected = (item.project.nexts.toSet() + item.project.scores.keys + item.project.reactions.keys +
                item.project.removedNames.keys).map { it.toString() }.toSet()
            for (key in listOf("beforeReload", "afterReload")) {
                val map = metadata.getJSONObject(key)
                require(map.keys().asSequence().toSet() == expected && expected.all {
                    map.isNull(it) || map.get(it) is String
                }) { "Invalid recovery identity map" }
            }
        }
    }

    fun write(root: File, snapshot: BackupSnapshot, write: (File, ByteArray) -> Unit) {
        if (snapshot.pending.isNotEmpty()) {
            val directory = File(root, PENDING)
            check(directory.mkdir()) { "Cannot create pending recovery directory" }
            snapshot.pending.forEach {
                val project = File(root, "${it.projectId}.baby")
                val metadata = JSONObject().put("schemaVersion", 1)
                    .put("originalSha256", hash(project.readBytes()))
                    .put("beforeReload", JSONArray(it.before)).put("afterReload", JSONArray(it.after))
                write(File(directory, "${it.projectId}.baby.json"), metadata.toString().toByteArray(Charsets.UTF_8))
            }
        }
        if (snapshot.history.isNotEmpty()) {
            val directory = File(root, HISTORY)
            check(directory.mkdir()) { "Cannot create recovery history directory" }
            snapshot.history.forEach {
                write(File(directory, it.filename), serialize(it.project))
                write(File(directory, "${it.filename}.json"), it.metadata.toByteArray(Charsets.UTF_8))
            }
        }
    }
}
