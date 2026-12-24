/*
 * Copyright (C) 2025 Baby Name Developers
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package fr.hnit.babyname

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.File
import java.io.FilterOutputStream
import java.io.ByteArrayInputStream
import java.io.ObjectStreamClass
import java.lang.reflect.Modifier
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.regex.Pattern
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

internal data class BackupSnapshot(
    val database: ByteArray,
    val nextOnRating: Boolean,
    val settingsVersion: String,
    val projects: List<BabyNameProject>,
    val customNames: List<String> = emptyList(),
    val judgmentMode: ReviewJudgmentMode = ReviewJudgmentMode.STARS,
    val pending: List<BackupPendingRecovery> = emptyList(),
    val history: List<BackupRecoveryHistory> = emptyList()
)

internal data class BackupPendingRecovery(val projectId: String, val before: List<String>, val after: List<String>)
internal data class BackupRecoveryHistory(val filename: String, val project: BabyNameProject, val metadata: String)

internal object BackupArchive {
    private const val MAX_ARCHIVE_BYTES = 64 * 1024 * 1024
    private const val MAX_ENTRY_BYTES = 32 * 1024 * 1024
    private val legacyEntries = setOf("manifest.json", "babynames.csv", "projects.json", "settings.json")
    private val oldEntries = legacyEntries + "custom_names.json"
    private val entries = oldEntries + "recovery.json"
    internal val validId = Regex("[A-Za-z0-9_-]{1,128}")

    private fun JSONObject.requireFields(vararg names: String) {
        require(keys().asSequence().toSet() == names.toSet()) { "Invalid backup fields" }
    }

    private fun integer(value: Any): Int {
        require(value is Int || value is Long) { "Invalid integer" }
        val number = (value as Number).toLong()
        require(number in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) { "Integer out of range" }
        return number.toInt()
    }

    private fun JSONObject.string(name: String): String =
        get(name).let { require(it is String) { "Invalid text" }; it }

    private fun JSONObject.boolean(name: String): Boolean =
        get(name).let { require(it is Boolean) { "Invalid boolean" }; it }

    private fun requireSupportedAppSchema() {
        val projectFields = ObjectStreamClass.lookup(BabyNameProject::class.java).fields.map { it.name }.toSet()
        require(projectFields == setOf(
            "needSaving", "iD", "title", "genderSelection", "includeNeutralNames",
            "originsSelection", "originsSelectionLogic", "pattern", "scores", "nexts", "nextsIndex",
            "removedNamesData", "reactionsData", "nameIdLayoutVersion"
        )) { "Backup does not support this project version" }
        require(ObjectStreamClass.lookup(RemovedName::class.java).fields.map { it.name }.toSet() ==
            setOf("score", "position", "reaction")) { "Backup does not support this removed-name version" }
        val settingsFields = BabyNameSettings::class.java.declaredFields
            .filterNot { Modifier.isStatic(it.modifiers) || it.isSynthetic }
            .map { it.name }.toSet()
        require(settingsFields == setOf("isLoaded", "version", "nextOnRating", "judgmentMode")) {
            "Backup does not support this settings version"
        }
    }

    fun writePrepared(snapshot: BackupSnapshot, cache: File, openOutput: () -> OutputStream) {
        val staged = File.createTempFile("baby-name-backup-", ".zip", cache)
        try {
            staged.outputStream().use { write(snapshot, it) }
            openOutput().use { destination -> staged.inputStream().use { it.copyTo(destination) } }
        } finally {
            check(staged.delete()) { "Cannot remove temporary backup" }
        }
    }

    fun write(snapshot: BackupSnapshot, output: OutputStream) {
        requireSupportedAppSchema()
        validate(snapshot)
        val projects = JSONArray()
        snapshot.projects.forEach { project -> projects.put(encodeProject(project)) }
        val pending = JSONArray()
        snapshot.pending.forEach {
            pending.put(JSONObject().put("projectId", it.projectId)
                .put("beforeReload", JSONArray(it.before)).put("afterReload", JSONArray(it.after)))
        }
        val history = JSONArray()
        snapshot.history.forEach {
            history.put(JSONObject().put("filename", it.filename)
                .put("project", encodeProject(it.project)).put("metadata", JSONObject(it.metadata)))
        }
        val contents = linkedMapOf(
            "manifest.json" to JSONObject().put("format", 4)
                .put("producer", BuildConfig.VERSION_NAME).toString().toByteArray(Charsets.UTF_8),
            "babynames.csv" to snapshot.database,
            "custom_names.json" to JSONArray(snapshot.customNames).toString().toByteArray(Charsets.UTF_8),
            "projects.json" to projects.toString().toByteArray(Charsets.UTF_8),
            "recovery.json" to JSONObject().put("pending", pending).put("history", history)
                .toString().toByteArray(Charsets.UTF_8),
            "settings.json" to JSONObject().put("nextOnRating", snapshot.nextOnRating)
                .put("version", snapshot.settingsVersion)
                .put("judgmentMode", snapshot.judgmentMode.name)
                .toString().toByteArray(Charsets.UTF_8)
        )
        writeContents(contents, output)
    }

    private fun encodeProject(project: BabyNameProject): JSONObject {
            val scores = JSONArray()
            project.scores.toSortedMap().forEach { (id, score) ->
                scores.put(JSONObject().put("id", id).put("score", score.toDouble()))
            }
            val removed = JSONArray()
            project.removedNames.toSortedMap().forEach { (id, entry) ->
                removed.put(JSONObject().put("id", id).put("position", entry.position)
                    .put("score", entry.score?.toDouble() ?: JSONObject.NULL)
                    .put("reaction", entry.reaction?.name ?: JSONObject.NULL))
            }
            val reactions = JSONArray()
            project.reactions.toSortedMap().forEach { (id, reaction) ->
                reactions.put(JSONObject().put("id", id).put("reaction", reaction.name))
            }
            return JSONObject()
                .put("id", project.iD)
                .put("title", project.title ?: JSONObject.NULL)
                .put("gender", project.genderSelection.name)
                .put("includeNeutral", project.includeNeutralNames)
                .put("origins", JSONArray(project.originsSelection))
                .put("originsLogic", project.originsSelectionLogic.name)
                .put("pattern", project.pattern.pattern())
                .put("patternFlags", project.pattern.flags())
                .put("scores", scores)
                .put("reactions", reactions)
                .put("removed", removed)
                .put("nexts", JSONArray(project.nexts))
                .put("nextsIndex", project.nextsIndex)
                .put("nameIdLayoutVersion", project.nameIdLayoutVersion)
                .put("needSaving", project.needSaving)
    }

    private fun writeContents(contents: Map<String, ByteArray>, output: OutputStream) {
        require(contents.values.all { it.size <= MAX_ENTRY_BYTES }) { "Backup data is too large" }
        require(contents.values.sumOf { it.size.toLong() } <= MAX_ARCHIVE_BYTES) { "Backup data is too large" }
        val bounded = object : FilterOutputStream(output) {
            private var written = 0L
            override fun write(value: Int) {
                require(++written <= MAX_ARCHIVE_BYTES) { "Backup is too large" }
                out.write(value)
            }
            override fun write(data: ByteArray, offset: Int, length: Int) {
                written += length
                require(written <= MAX_ARCHIVE_BYTES) { "Backup is too large" }
                out.write(data, offset, length)
            }
        }
        ZipOutputStream(bounded).use { zip ->
            contents.forEach { (name, data) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
    }

    fun read(input: InputStream): BackupSnapshot {
        requireSupportedAppSchema()
        val archive = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        input.use {
            while (true) {
                val count = it.read(buffer)
                if (count < 0) break
                require(archive.size() + count <= MAX_ARCHIVE_BYTES) { "Backup is too large" }
                archive.write(buffer, 0, count)
            }
        }
        val bytes = archive.toByteArray()
        val directory = verifyDirectory(bytes)
        val contents = mutableMapOf<String, ByteArray>()
        var total = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(!entry.isDirectory && entry.name in entries && entry.name !in contents) {
                    "Invalid backup entry"
                }
                val buffer = ByteArray(8192)
                val bytes = ByteArrayOutputStream()
                while (true) {
                    val count = zip.read(buffer)
                    if (count < 0) break
                    total += count
                    require(bytes.size() + count <= MAX_ENTRY_BYTES && total <= MAX_ARCHIVE_BYTES) {
                        "Backup is too large"
                    }
                    bytes.write(buffer, 0, count)
                }
                contents[entry.name] = bytes.toByteArray()
                zip.closeEntry()
                val metadata = directory.getValue(entry.name)
                require(entry.size == metadata.size && entry.compressedSize == metadata.compressedSize &&
                    entry.crc == metadata.crc && entry.method == metadata.method) { "Invalid backup entry metadata" }
            }
        }
        require(contents.keys in setOf(entries, oldEntries, legacyEntries)) { "Backup is incomplete" }
        fun text(name: String): String = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(contents.getValue(name))).toString()
        val manifest = JSONObject(text("manifest.json"))
        manifest.requireFields("format", "producer")
        val format = integer(manifest.get("format"))
        require((format == 1 && contents.keys == legacyEntries) ||
            (format in 2..3 && contents.keys == oldEntries) || (format == 4 && contents.keys == entries)) {
            "Unsupported backup format"
        }
        manifest.string("producer")
        val settings = JSONObject(text("settings.json"))
        settings.requireFields(*(if (format >= 3) arrayOf("nextOnRating", "version", "judgmentMode")
            else arrayOf("nextOnRating", "version")))
        text("babynames.csv")
        fun decodeProject(json: JSONObject, format: Int): BabyNameProject {
            val projectFields = arrayOf("id", "title", "gender", "includeNeutral", "origins", "originsLogic",
                "pattern", "patternFlags", "scores", "nexts", "nextsIndex")
            json.requireFields(*(when (format) {
                4 -> projectFields + arrayOf("removed", "reactions", "nameIdLayoutVersion", "needSaving")
                3 -> projectFields + arrayOf("removed", "reactions")
                2 -> projectFields + "removed"
                else -> projectFields
            }))
            val project = BabyNameProject()
            if (format >= 4) {
                project.nameIdLayoutVersion = integer(json.get("nameIdLayoutVersion"))
                project.needSaving = json.boolean("needSaving")
            }
            project.iD = json.string("id")
            project.title = if (json.isNull("title")) null else json.string("title")
            project.genderSelection = BabyNameProject.GenderSelection.valueOf(json.string("gender"))
            project.includeNeutralNames = json.boolean("includeNeutral")
            val origins = json.getJSONArray("origins")
            project.originsSelection = ArrayList((0 until origins.length()).map {
                origins.get(it).let { value -> require(value is String) { "Invalid origin" }; value }
            })
            project.originsSelectionLogic = BabyNameProject.OriginsLogic.valueOf(json.string("originsLogic"))
            project.pattern = Pattern.compile(json.string("pattern"), integer(json.get("patternFlags")))
            val nexts = json.getJSONArray("nexts")
            project.nexts = (0 until nexts.length()).map { integer(nexts.get(it)) }
            project.nextsIndex = integer(json.get("nextsIndex"))
            val scores = json.getJSONArray("scores")
            for (j in 0 until scores.length()) {
                val score = scores.getJSONObject(j)
                score.requireFields("id", "score")
                val id = integer(score.get("id"))
                require(id !in project.scores) { "Duplicate score" }
                val raw = score.get("score")
                require(raw is Number) { "Invalid score" }
                val value = raw.toDouble()
                val floatValue = value.toFloat()
                require(value.isFinite() && floatValue.isFinite() && floatValue.toDouble() == value) {
                    "Invalid score"
                }
                project.scores[id] = floatValue
            }
            if (format >= 2) {
                val removed = json.getJSONArray("removed")
                for (j in 0 until removed.length()) {
                    val entry = removed.getJSONObject(j)
                    entry.requireFields(*(if (format >= 3) arrayOf("id", "position", "score", "reaction")
                        else arrayOf("id", "position", "score")))
                    val id = integer(entry.get("id"))
                    require(id !in project.removedNames) { "Duplicate removed name" }
                    val score = if (entry.isNull("score")) null else {
                        val raw = entry.get("score")
                        require(raw is Number) { "Invalid score" }
                        val value = raw.toDouble()
                        val floatValue = value.toFloat()
                        require(value.isFinite() && floatValue.isFinite() && floatValue.toDouble() == value) {
                            "Invalid score"
                        }
                        floatValue
                    }
                    val reaction = if (format >= 3 && !entry.isNull("reaction")) {
                        Reaction.valueOf(entry.string("reaction"))
                    } else null
                    project.removedNames[id] = RemovedName(score, integer(entry.get("position")), reaction)
                }
            }
            if (format >= 3) {
                val reactions = json.getJSONArray("reactions")
                for (j in 0 until reactions.length()) {
                    val entry = reactions.getJSONObject(j)
                    entry.requireFields("id", "reaction")
                    val id = integer(entry.get("id"))
                    require(id !in project.reactions) { "Duplicate reaction" }
                    project.reactions[id] = Reaction.valueOf(entry.string("reaction"))
                }
            }
            return project
        }
        val projectsJson = JSONArray(text("projects.json"))
        val projects = List(projectsJson.length()) { decodeProject(projectsJson.getJSONObject(it), format) }
        val customNames = if (format >= 2) {
            val array = JSONArray(text("custom_names.json"))
            List(array.length()) { index ->
                array.get(index).let { require(it is String) { "Invalid custom name" }; it }
            }
        } else emptyList()
        val pending = ArrayList<BackupPendingRecovery>()
        val history = ArrayList<BackupRecoveryHistory>()
        if (format == 4) {
            val recovery = JSONObject(text("recovery.json"))
            recovery.requireFields("pending", "history")
            val pendingJson = recovery.getJSONArray("pending")
            for (i in 0 until pendingJson.length()) {
                val item = pendingJson.getJSONObject(i)
                item.requireFields("projectId", "beforeReload", "afterReload")
                fun names(key: String): List<String> {
                    val array = item.getJSONArray(key)
                    return List(array.length()) {
                        array.get(it).let { value -> require(value is String) { "Invalid recovery name" }; value }
                    }
                }
                pending.add(BackupPendingRecovery(item.string("projectId"), names("beforeReload"), names("afterReload")))
            }
            val historyJson = recovery.getJSONArray("history")
            for (i in 0 until historyJson.length()) {
                val item = historyJson.getJSONObject(i)
                item.requireFields("filename", "project", "metadata")
                history.add(BackupRecoveryHistory(item.string("filename"),
                    decodeProject(item.getJSONObject("project"), 4), item.getJSONObject("metadata").toString()))
            }
        }
        val snapshot = BackupSnapshot(contents.getValue("babynames.csv"), settings.boolean("nextOnRating"),
            settings.string("version"), projects, customNames,
            if (format >= 3) ReviewJudgmentMode.valueOf(settings.string("judgmentMode"))
            else ReviewJudgmentMode.STARS, pending, history)
        val restored = if (format < 4) {
            val legacy = BabyNameDatabase().buildLegacyNames(
                BabyNameDatabase.deserializeNames(text("babynames.csv")), customNames
            )
            remapForReload(snapshot, legacy)
        } else snapshot
        return restored.also(::validate)
    }

    private data class EntryMetadata(val size: Long, val compressedSize: Long, val crc: Long, val method: Int)

    private fun verifyDirectory(bytes: ByteArray): Map<String, EntryMetadata> {
        fun u16(index: Int): Int {
            require(index >= 0 && index + 2 <= bytes.size) { "Truncated backup" }
            return (bytes[index].toInt() and 255) or ((bytes[index + 1].toInt() and 255) shl 8)
        }
        fun u32(index: Int): Long = u16(index).toLong() or (u16(index + 2).toLong() shl 16)
        require(bytes.size >= 22) { "Truncated backup" }
        val end = bytes.size - 22
        require(u32(end) == 0x06054b50L && u16(end + 20) == 0) { "Invalid backup directory" }
        val count = u16(end + 10)
        require(u16(end + 4) == 0 && u16(end + 6) == 0 &&
            u16(end + 8) == count && count in setOf(legacyEntries.size, oldEntries.size, entries.size)) {
            "Invalid backup directory"
        }
        val offset = u32(end + 16)
        val size = u32(end + 12)
        require(offset + size == end.toLong() && offset <= end) { "Invalid backup directory" }
        var position = offset.toInt()
        val records = mutableMapOf<String, EntryMetadata>()
        val localOffsets = mutableSetOf<Long>()
        repeat(count) {
            require(u32(position) == 0x02014b50L) { "Invalid backup directory entry" }
            val nameSize = u16(position + 28)
            val extraSize = u16(position + 30)
            val commentSize = u16(position + 32)
            val localOffset = u32(position + 42)
            val next = position.toLong() + 46 + nameSize + extraSize + commentSize
            require(next <= end && localOffset < offset && u32(localOffset.toInt()) == 0x04034b50L) {
                "Invalid backup directory entry"
            }
            val name = bytes.copyOfRange(position + 46, position + 46 + nameSize).toString(Charsets.UTF_8)
            val local = localOffset.toInt()
            val localNameSize = u16(local + 26)
            require(local.toLong() + 30 + localNameSize + u16(local + 28) <= offset &&
                localNameSize == nameSize &&
                bytes.copyOfRange(local + 30, local + 30 + localNameSize).contentEquals(
                    bytes.copyOfRange(position + 46, position + 46 + nameSize)
                ) && u16(position + 8) and 1 == 0 &&
                u16(position + 8) == u16(local + 6) &&
                u16(position + 10) == u16(local + 8) && u16(position + 34) == 0 &&
                localOffsets.add(localOffset)) { "Invalid backup entry header" }
            val metadata = EntryMetadata(u32(position + 24), u32(position + 20), u32(position + 16), u16(position + 10))
            require(name in entries && metadata.size <= MAX_ENTRY_BYTES && metadata.method in setOf(0, 8) &&
                records.put(name, metadata) == null) { "Invalid backup entry" }
            position = next.toInt()
        }
        require(position == end && records.keys in setOf(entries, oldEntries, legacyEntries) &&
            0L in localOffsets) { "Invalid backup directory" }
        return records
    }

    internal fun validate(snapshot: BackupSnapshot) {
        require(snapshot.database.size <= MAX_ENTRY_BYTES) { "Database is too large" }
        val csv = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(snapshot.database)).toString()
        require(snapshot.customNames.all {
            it == it.trim() && BabyNameDatabase.isValidCustomName(it)
        } && snapshot.customNames.distinct().size == snapshot.customNames.size) { "Invalid custom names" }
        val names = BabyNameDatabase().buildNameList(
            BabyNameDatabase.deserializeNames(csv), snapshot.customNames, legacyReload = false
        )
        require(names.isNotEmpty()) { "Database is empty" }
        val pendingIds = snapshot.pending.map { it.projectId }
        require(pendingIds.size == pendingIds.toSet().size && pendingIds.all { validId.matches(it) }) {
            "Invalid pending recovery"
        }
        val ids = HashSet<String>()
        snapshot.projects.forEach { project ->
            require(validId.matches(project.iD) && ids.add(project.iD)) { "Invalid or duplicate project ID" }
            val isPending = project.iD in pendingIds
            require(project.nameIdLayoutVersion == if (isPending) 0 else BabyNameProject.CURRENT_NAME_ID_LAYOUT_VERSION) {
                "Invalid name ID layout"
            }
            validateProject(project, if (isPending) null else names.indices)
        }
        require(pendingIds.all { it in ids }) { "Pending run is missing" }
        BackupRecoveryData.validate(snapshot)
    }

    internal fun validateProject(project: BabyNameProject, indices: IntRange?) {
        fun valid(id: Int) = id >= 0 && (indices == null || id in indices)
        require(project.nexts.all(::valid)) { "Invalid candidate ID" }
        val candidates = project.nexts.toHashSet()
        require(project.nextsIndex >= -1 && project.nextsIndex < project.nexts.size) {
            "Invalid candidate position"
        }
        require(project.scores.all { (id, value) ->
            valid(id) && (indices == null || id in candidates) && value.isFinite() && value in 0f..7f
        }) { "Invalid score" }
        require(project.reactions.keys.all { valid(it) && (indices == null || it in candidates) }) { "Invalid reaction" }
        require(project.removedNames.all { (id, entry) ->
            valid(id) && (indices == null || id !in candidates) && entry.position >= 0 &&
                (entry.score == null || (entry.score.isFinite() && entry.score in 0f..7f))
        }) { "Invalid removed name" }
    }

    internal fun remapForReload(
        snapshot: BackupSnapshot,
        liveNames: List<BabyName>
    ): BackupSnapshot {
        val restoredNames = BabyNameDatabase().buildNameList(
            BabyNameDatabase.deserializeNames(snapshot.database.toString(Charsets.UTF_8)), snapshot.customNames,
            legacyReload = false
        )
        fun key(name: BabyName) = name.name to name.origins.toList()
        val targetByName = restoredNames.indices.groupBy { key(restoredNames[it]) }
        val used = HashSet<Int>()
        val mapping = HashMap<Int, Int>()
        val referenced = snapshot.projects.flatMap {
            it.nexts + it.scores.keys + it.reactions.keys + it.removedNames.keys
        }.toSet()
        for (id in referenced.sorted()) {
            require(id in liveNames.indices) { "Invalid live candidate ID" }
            val options = targetByName[key(liveNames[id])].orEmpty()
            val target = options.firstOrNull { it == id && it !in used }
                ?: options.firstOrNull { it !in used }
                ?: error("Cannot preserve candidate ID mapping")
            used.add(target)
            mapping[id] = target
        }
        val projects = snapshot.projects.map { source ->
            source.cloneProject().apply {
                iD = source.iD
                needSaving = source.needSaving
                nexts = source.nexts.map { mapping.getValue(it) }
                scores = HashMap(source.scores.mapKeys { mapping.getValue(it.key) })
                reactions = HashMap(source.reactions.mapKeys { mapping.getValue(it.key) })
                removedNames = HashMap(source.removedNames.mapKeys { mapping.getValue(it.key) })
            }
        }
        return snapshot.copy(projects = projects)
    }
}
