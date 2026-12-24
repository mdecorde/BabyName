/*
 * Copyright (C) 2025 Baby Name Developers
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package fr.hnit.babyname

import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BackupRecoveryPersistenceTest {
    @Test
    fun portableRecoveryDataSurvivesAndroidReplacement() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.cacheDir, "backup-recovery-test-${UUID.randomUUID()}")
        check(root.mkdir())
        try {
            val project = BabyNameProject().apply {
                iD = "legacy"
                nameIdLayoutVersion = 0
                nexts = listOf(0, 1)
                reactions[1] = Reaction.LOVE
            }
            val names = listOf("Alice", "Zoe")
            val metadata = JSONObject().put("schemaVersion", 1).put("originalNameIdLayoutVersion", 0)
                .put("selectedLayout", "beforeReload")
                .put("beforeReload", JSONObject().put("0", "Alice").put("1", "Zoe"))
                .put("afterReload", JSONObject().put("0", "Alice").put("1", "Zoe"))
                .toString()
            val snapshot = BackupSnapshot(
                "Alice;France:F;\n".toByteArray(), false, "test", listOf(project), listOf("Zoe"),
                pending = listOf(BackupPendingRecovery("legacy", names, names)),
                history = listOf(BackupRecoveryHistory("legacy.baby.backup", project, metadata))
            )
            val archive = ByteArrayOutputStream()
            BackupArchive.write(snapshot, archive)
            val incoming = BackupArchive.read(ByteArrayInputStream(archive.toByteArray()))
            val current = BackupSnapshot("Ava;France:F;\n".toByteArray(), false, "test", emptyList())
            BackupRestoreTransaction.restore(root, incoming, current)
            val (pending, history) = BackupRecoveryData.read(root)
            assertEquals(snapshot.pending, pending)
            assertEquals(snapshot.history.single().filename, history.single().filename)
            assertEquals(mapOf(1 to Reaction.LOVE), history.single().project.reactions)
            assertEquals(0, BackupRecoveryData.readLocalProject(File(root, "legacy.baby")).nameIdLayoutVersion)
            assertFalse(File(root, ".backup-restore").exists())
        } finally {
            check(root.deleteRecursively())
        }
    }
}
