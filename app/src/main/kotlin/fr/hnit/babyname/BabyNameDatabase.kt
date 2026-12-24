/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import android.content.Context
import android.util.AtomicFile
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import org.json.JSONArray

import fr.hnit.babyname.BabyName.Origin
import fr.hnit.babyname.BabyName.Frequency
import fr.hnit.babyname.BabyName.Gender
import fr.hnit.babyname.BabyNameSettings.Companion.fileExists
import fr.hnit.babyname.BabyNameSettings.Companion.readInternalFile
import fr.hnit.babyname.BabyNameSettings.Companion.writeInternalFile

class BabyNameDatabase {
    public var isLoaded = false
    private var allNames = arrayListOf<BabyName>()
    private var customNames = listOf<String>()
    internal var legacyReloadNames: List<String> = emptyList()
        private set
    internal val hasCustomNames: Boolean get() = customNames.isNotEmpty()

    @Synchronized
    fun initialize(ctx: Context) {
        if (fileExists(ctx, DATABASE_PATH)) {
            Log.d(this, "initialize() loadDatabase")
            loadDatabase(ctx)
        } else {
            // First startup.
            Log.d(this, "initialize() resetDatabase")
            resetDatabase(ctx)
        }
    }

    @Synchronized
    fun resetDatabase(ctx: Context) {
        check(!MainActivity.restoreInProgress.value && !MainActivity.restoreNeedsReload.value) {
            "Cannot change the database during restore"
        }
        // Overwrite database with database from assets.
        val csv = BufferedReader(InputStreamReader(ctx.assets.open("babynames_original.csv")))
            .use(BufferedReader::readText)
        writeInternalFile(ctx, DATABASE_PATH, csv.toByteArray())
        loadDatabase(ctx)
    }

    @Synchronized
    fun loadDatabase(ctx: Context) {
        val databaseBytes = readInternalFile(ctx, DATABASE_PATH)
        val databaseString = String(databaseBytes, Charsets.UTF_8)
        val names = deserializeNames(databaseString)
        val customFile = AtomicFile(File(ctx.filesDir, CUSTOM_NAMES_PATH))
        customNames = if (customFile.baseFile.exists() ||
            File(ctx.filesDir, "$CUSTOM_NAMES_PATH.bak").exists()
        ) {
            val array = JSONArray(customFile.readFully().toString(Charsets.UTF_8))
            List(array.length()) { array.getString(it) }
        } else {
            emptyList()
        }
        //Log.d(this, "Loaded ${allNames.size} names")
        setNames(names)
    }

    fun getName(index: Int): BabyName {
        //Log.d(this, "index: $index, size: ${allNames.size}")
        return allNames[index]
    }

    fun size(): Int {
        return allNames.size
    }

    internal fun customNamesSnapshot(): List<String> = customNames.toList()

    fun findName(name: String): BabyName? =
        allNames.firstOrNull { it.name.equals(name, ignoreCase = true) }

    @Synchronized
    fun addCustomName(ctx: Context, input: String): BabyName {
        check(!MainActivity.restoreInProgress.value && !MainActivity.restoreNeedsReload.value) {
            "Cannot change the database during restore"
        }
        val name = input.trim()
        require(isValidCustomName(name))
        findName(name)?.let { return it }

        val updated = customNames + name
        val file = AtomicFile(File(ctx.filesDir, CUSTOM_NAMES_PATH))
        val output = file.startWrite()
        try {
            output.write(JSONArray(updated).toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(output)
        } catch (e: Exception) {
            file.failWrite(output)
            throw e
        }
        customNames = updated
        return BabyName(allNames.size, name, emptyArray()).also { allNames.add(it) }
    }

    @Synchronized
    fun addDatabase(ctx: Context, addDatabaseBytes: ByteArray) {
        check(!MainActivity.restoreInProgress.value && !MainActivity.restoreNeedsReload.value) {
            "Cannot change the database during restore"
        }
        val addDatabaseString = String(addDatabaseBytes, 0, addDatabaseBytes.size)
        val databaseBytes = readInternalFile(ctx, DATABASE_PATH)
        val newNames = deserializeNames(addDatabaseString)
        if (newNames.isNotEmpty()) {
            writeInternalFile(ctx, DATABASE_PATH,
                databaseBytes, "\n".toByteArray(), addDatabaseBytes)
            loadDatabase(ctx)
        } else {
            throw Exception("Empty Database")
        }
    }

    @Synchronized
    fun setDatabase(ctx: Context, databaseBytes: ByteArray) {
        check(!MainActivity.restoreInProgress.value && !MainActivity.restoreNeedsReload.value) {
            "Cannot change the database during restore"
        }
        val databaseString = String(databaseBytes, 0, databaseBytes.size)
        val newNames = deserializeNames(databaseString)
        if (newNames.isNotEmpty()) {
            writeInternalFile(ctx, DATABASE_PATH, databaseBytes)
            loadDatabase(ctx)
        } else {
            throw Exception("Empty Database")
        }
    }

    private fun mergeBabyNames(first: BabyName, second: BabyName): BabyName {
        assert(first.name == second.name)

        val originNames = first.origins.map { it.name }.toSet() + second.origins.map { it.name }.toSet()
        val origins = ArrayList<Origin>()

        for (originName in originNames) {
            val firstOrigin = first.origins.firstOrNull { it.name == originName }
            val secondOrigin = second.origins.firstOrNull { it.name == originName }
            if (firstOrigin != null) {
                if (secondOrigin != null) {
                    if (firstOrigin.gender == secondOrigin.gender) {
                        if (firstOrigin.frequency == secondOrigin.frequency) {
                            origins.add(firstOrigin)
                        } else if (firstOrigin.frequency == null) {
                            origins.add(secondOrigin)
                        } else if (secondOrigin.frequency == null) {
                            origins.add(firstOrigin)
                        } else {
                            // conflicting data, take first
                            origins.add(firstOrigin)
                        }
                    } else {
                        // conflicting data, take first
                        origins.add(firstOrigin)
                    }
                } else {
                    origins.add(firstOrigin)
                }
            } else {
                if (secondOrigin != null) {
                    origins.add(secondOrigin)
                } else {
                    continue
                }
            }
        }

        origins.sortBy { it.name }
        return BabyName(first.id, first.name, origins.toTypedArray())
    }

    // The input is expected to be a sorted and distinct list
    @Synchronized
    fun setNames(newNamesInput: ArrayList<BabyName>) {
        val newNames = buildNameList(newNamesInput, customNames, legacyReload = false)
        legacyReloadNames = if (customNames.isEmpty()) newNames.map { it.name }
            else buildNameList(newNamesInput, customNames, legacyReload = true).map { it.name }

        if (allNames.isNotEmpty()) {
            val map = HashMap<Int, Int>()
            val newIds = newNames.associate { it.name to it.id }
            for (oldIndex in allNames.indices) {
                map[oldIndex] = newIds[allNames[oldIndex].name] ?: -1
            }
            for (project in MainActivity.projects) {
                project.updateIDs(map)
            }
        }

        allNames = newNames
        isLoaded = true
    }

    internal fun buildNameList(
        input: List<BabyName>, customNames: List<String>, legacyReload: Boolean
    ): ArrayList<BabyName> {
        val newNamesInput = input.map { BabyName(it.id, it.name, it.origins) }.toMutableList()
        newNamesInput.sortBy { it.name }

        val newNames = ArrayList<BabyName>()
        for ((index, name) in newNamesInput.withIndex()) {
            val last = newNames.lastOrNull()
            if (last != null && name.name == last.name) {
                val mergedName = mergeBabyNames(last, name)
                newNames[newNames.lastIndex] = mergedName
            } else {
                newNames.add(name)
            }

            if (legacyReload && index == 0) appendCustomNames(newNames, customNames)
        }
        if (!legacyReload) appendCustomNames(newNames, customNames)

        for (id in newNames.indices) {
            newNames[id].id = id
        }
        return newNames
    }

    internal fun namesInIdOrder(): List<String> = allNames.map { it.name }

    internal fun buildLegacyNames(input: ArrayList<BabyName>, customNames: List<String>): ArrayList<BabyName> =
        buildNameList(input, customNames, legacyReload = true)

    fun getAllOriginNames(): HashSet<String> {
        val all = HashSet<String>()
        for (name in allNames) {
            for (origin in name.origins) {
                all.add(origin.name)
            }
        }
        return all
    }

    companion object {
        const val DATABASE_PATH = "babynames.csv"
        internal const val CUSTOM_NAMES_PATH = "custom_names.json"

        internal fun isValidCustomName(name: String): Boolean =
            name.isNotBlank() && name.none { it.isISOControl() }

        internal fun appendCustomNames(names: ArrayList<BabyName>, customNames: List<String>) {
            val databaseNames = names.map { it.name }.toHashSet()
            for (name in customNames) {
                if (databaseNames.add(name)) {
                    names.add(BabyName(names.size, name, emptyArray()))
                }
            }
        }

        private fun getExcerpt(str: String, max: Int = 32): String {
            if (str.length < max) {
                return str
            } else {
                return str.substring(0, max) + "..."
            }
        }

        private fun parseNameCSV(name: String): String? {
            if (name.isNotEmpty() && name == name.trim()) {
                return name
            } else {
                return null
            }
        }

        private fun parseOriginName(country: String): String? {
            if (country.isNotEmpty() && country == country.trim()) {
                return country
            } else {
                return null
            }
        }

        private fun parseFrequency(frequency: String): Frequency? {
            return when (frequency) {
                "1" -> Frequency.FREQUENCY_1 // very rare
                "2" -> Frequency.FREQUENCY_2
                "3" -> Frequency.FREQUENCY_3
                "4" -> Frequency.FREQUENCY_4
                "5" -> Frequency.FREQUENCY_5
                "6" -> Frequency.FREQUENCY_6
                "7" -> Frequency.FREQUENCY_7
                "8" -> Frequency.FREQUENCY_8
                "9" -> Frequency.FREQUENCY_9
                "10" -> Frequency.FREQUENCY_10
                "11" -> Frequency.FREQUENCY_11
                "12" -> Frequency.FREQUENCY_12
                "13" -> Frequency.FREQUENCY_13 // very common
                else -> null
            }
        }

        private fun frequencyString(frequency: Frequency): String {
            return when (frequency) {
                Frequency.FREQUENCY_1 -> "1" // very rare
                Frequency.FREQUENCY_2 -> "2"
                Frequency.FREQUENCY_3 -> "3"
                Frequency.FREQUENCY_4 -> "4"
                Frequency.FREQUENCY_5 -> "5"
                Frequency.FREQUENCY_6 -> "6"
                Frequency.FREQUENCY_7 -> "7"
                Frequency.FREQUENCY_8 -> "8"
                Frequency.FREQUENCY_9 -> "9"
                Frequency.FREQUENCY_10 -> "10"
                Frequency.FREQUENCY_11 -> "11"
                Frequency.FREQUENCY_12 -> "12"
                Frequency.FREQUENCY_13 -> "13" // very common
            }
        }

        private fun parseGender(entry: String): Gender? {
            return when (entry) {
                "M" -> Gender.MALE
                "F" -> Gender.FEMALE
                "1M" -> Gender.MOSTLY_MALE
                "1F" -> Gender.MOSTLY_FEMALE
                "?M" -> Gender.SOMEWHAT_MALE
                "?F" -> Gender.SOMEWHAT_FEMALE
                "?" -> Gender.UNISEX
                else -> null
            }
        }

        private fun genderString(gender: Gender): String {
            return when (gender) {
                Gender.MALE -> "M"
                Gender.FEMALE -> "F"
                Gender.MOSTLY_MALE -> "1M"
                Gender.MOSTLY_FEMALE -> "1F"
                Gender.SOMEWHAT_MALE -> "?M"
                Gender.SOMEWHAT_FEMALE -> "?F"
                Gender.UNISEX -> "?"
            }
        }

        private fun originString(origin: Origin): String {
            if (origin.frequency != null) {
                return "${origin.name}:${genderString(origin.gender)}:${frequencyString(origin.frequency)}"
            } else {
                return "${origin.name}:${genderString(origin.gender)}"
            }
        }

        private fun parseOriginsCSV(entry: String): Array<Origin>? {
            val origins = ArrayList<Origin>()

            for (item in entry.split(",")) {
                val tokens = item.split(":")
                if (tokens.size == 2) {
                    val originName = parseOriginName(tokens[0])
                    val originGender = parseGender(tokens[1])

                    if (originName == null || originGender == null) {
                        return null
                    }

                    origins.add(Origin(originName, originGender, null))
                } else if (tokens.size == 3) {
                    val originName = parseOriginName(tokens[0])
                    val originGender = parseGender(tokens[1])
                    val originFrequency = parseFrequency(tokens[2])
                    if (originName == null || originGender  == null || originFrequency == null) {
                        return null
                    }

                    origins.add(Origin(originName, originGender, originFrequency))
                } else {
                    return null
                }
            }

            return sortOrigins(origins.toTypedArray())
        }

        // Sort Origin Array in-line.
        private fun sortOrigins(origins: Array<Origin>): Array<Origin> {
            // Sort by frequency first, then by name.
            origins.sortWith { o1: Origin, o2: Origin ->
                if (o1.frequency != null && o2.frequency != null && o1.frequency != o2.frequency) {
                    o2.frequency.ordinal - o1.frequency.ordinal
                } else {
                    o1.name.compareTo(o2.name)
                }
            }
            return origins
        }

        fun deserializeNames(text: String): ArrayList<BabyName> {
            val names = arrayListOf<BabyName>()
            for ((lineIndex, line) in text.lineSequence().withIndex()) {
                val lineNumber = lineIndex + 1
                if (line.isBlank() || line.startsWith("#")) {
                    continue
                }

                val items = line.split(";")
                if (items.size != 3) {
                    throw Exception("Failed to parse line $lineNumber: ${getExcerpt(line)}")
                }

                val name = parseNameCSV(items[0])
                val origins = parseOriginsCSV(items[1])
                val description = items[2].trim() // not used yet

                if (name == null) {
                    throw Exception("Invalid name in line $lineNumber: ${getExcerpt(line)}")
                }

                if (origins == null) {
                    throw Exception("Invalid origin in line $lineNumber: ${getExcerpt(line)}")
                }

                if (origins.map { originString(it) }.distinct().size != origins.size) {
                    throw Exception("Duplicate origin in line $lineNumber: ${getExcerpt(line)}")
                }

                names.add(BabyName(names.size, name, origins))
            }

            return names
        }

/*
        fun serializeNames(names: ArrayList<BabyName>): String {
            return buildString {
                for (name in names) {
                    append(name.name)
                    append(";")
                    append(
                        name.origins.joinToString(",") { originString(it) }
                    )
                    append(";")
                    append("\n")
                }
            }
        }
 */
    }
}
