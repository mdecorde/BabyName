/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.util.UUID
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class NameIdRecoveryPersistenceTest {
    @Test
    fun deferredLayoutsAndConfirmedOriginalSurviveRecovery() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val filename = "recovery-test-${UUID.randomUUID()}.baby"
        val originalFile = File(context.filesDir, filename)
        val pendingFile = File(File(context.filesDir, "recovery-pending"), "$filename.json")
        val backupFile = File(File(context.filesDir, "recovery-backups"), "$filename.backup")
        val backupMetadata = File(backupFile.path + ".json")
        try {
            val project = BabyNameProject().apply {
                nexts = listOf(1)
                scores[1] = 4f
                reactions[1] = Reaction.LOVE
                reactions[0] = Reaction.PASS
                removedNames[2] = RemovedName(null, 0, Reaction.MAYBE)
                nameIdLayoutVersion = 0
            }
            val original = ByteArrayOutputStream().also {
                ObjectOutputStream(it).use { stream -> stream.writeObject(project) }
            }.toByteArray()
            originalFile.writeBytes(original)
            val before = listOf("Alice", "Bob", "Zoë")
            val after = listOf("Alice", "Zoë", "Bob")
            loadOrCreatePendingRecovery(context, filename, original, before, after)
            val pending = loadOrCreatePendingRecovery(context, filename, original, listOf("changed"), emptyList())
            assertEquals(before, pending.beforeReload)
            assertEquals(after, pending.afterReload)
            assertThrows(IllegalArgumentException::class.java) {
                loadOrCreatePendingRecovery(context, filename, byteArrayOf(42), before, after)
            }

            originalFile.writeBytes(byteArrayOf(42))
            assertThrows(IllegalArgumentException::class.java) {
                saveRecoveredProject(
                    context, filename, project, after, before, after, "afterReload", before, pending.originalSha256
                )
            }
            assertFalse(backupFile.exists())
            originalFile.writeBytes(original)
            val recovered = saveRecoveredProject(
                context, filename, project, after, before, after, "afterReload", before, pending.originalSha256
            )
            assertEquals(listOf(2), recovered.nexts)
            assertArrayEquals(original, backupFile.readBytes())
            val metadata = JSONObject(backupMetadata.readText())
            assertEquals("Bob", metadata.getJSONObject("beforeReload").getString("1"))
            assertEquals("Zoë", metadata.getJSONObject("afterReload").getString("1"))
            assertEquals("Alice", metadata.getJSONObject("afterReload").getString("0"))
            assertEquals("Bob", metadata.getJSONObject("afterReload").getString("2"))
            val saved = ObjectInputStream(originalFile.inputStream()).use { it.readObject() as BabyNameProject }
            assertEquals(listOf(2), saved.nexts)
            assertEquals(mapOf(2 to Reaction.LOVE, 0 to Reaction.PASS), saved.reactions)
            assertEquals(Reaction.MAYBE, saved.removedNames[1]?.reaction)
            assertEquals(1, saved.nameIdLayoutVersion)
            clearPendingNameIdRecovery(context, filename)
            assertFalse(pendingFile.exists())
        } finally {
            originalFile.delete()
            pendingFile.delete()
            backupFile.delete()
            backupMetadata.delete()
        }
    }
}
