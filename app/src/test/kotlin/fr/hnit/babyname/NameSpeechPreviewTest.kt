/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NameSpeechPreviewTest {
    private class FakeEngine : NameSpeechEngine {
        val spoken = mutableListOf<Pair<String, String>>()
        var acceptsSpeech = true
        var closed = false
        var stopped = false

        override fun speak(name: String, utteranceId: String): Boolean {
            spoken.add(name to utteranceId)
            return acceptsSpeech
        }

        override fun stop() {
            stopped = true
        }

        override fun close() {
            closed = true
        }
    }

    @Test
    fun initializationSpeaksOnlyLatestRequestedName() {
        val engine = FakeEngine()
        lateinit var initialized: (Boolean) -> Unit
        var errors = 0
        val preview = NameSpeechPreview(
            { onInit, _ -> initialized = onInit; engine },
            { errors++ }
        )

        preview.preview("Alice")
        preview.preview("Lou")
        assertTrue(engine.spoken.isEmpty())
        initialized(true)
        preview.preview("Camille")

        assertEquals(listOf("Lou", "Camille"), engine.spoken.map { it.first })
        assertEquals(0, errors)
    }

    @Test
    fun unavailableEngineReportsFailureAndAllowsRetry() {
        val engines = mutableListOf<FakeEngine>()
        lateinit var initialized: (Boolean) -> Unit
        var errors = 0
        val preview = NameSpeechPreview(
            { onInit, _ ->
                initialized = onInit
                FakeEngine().also { engines.add(it) }
            },
            { errors++ }
        )

        preview.preview("Alice")
        initialized(false)
        assertTrue(engines.single().closed)
        preview.preview("Alice")
        engines.last().acceptsSpeech = false
        initialized(true)

        assertEquals(2, errors)
        assertEquals(2, engines.size)
    }

    @Test
    fun onlyCurrentSpeechErrorIsReportedAndCloseIgnoresCallbacks() {
        val engine = FakeEngine()
        lateinit var initialized: (Boolean) -> Unit
        lateinit var speechError: (String) -> Unit
        var errors = 0
        val preview = NameSpeechPreview(
            { onInit, onError -> initialized = onInit; speechError = onError; engine },
            { errors++ }
        )
        preview.preview("Alice")
        initialized(true)
        preview.preview("Lou")
        speechError(engine.spoken.first().second)
        speechError(engine.spoken.last().second)
        assertEquals(1, errors)

        preview.close()
        speechError(engine.spoken.last().second)
        initialized(true)
        preview.preview("Camille")
        assertTrue(engine.closed)
        assertEquals(1, errors)
        assertEquals(2, engine.spoken.size)
    }

    @Test
    fun closingBeforeInitializationSuppressesPendingSpeech() {
        val engine = FakeEngine()
        lateinit var initialized: (Boolean) -> Unit
        val preview = NameSpeechPreview(
            { onInit, _ -> initialized = onInit; engine },
            { error("Closed preview must not report errors") }
        )
        preview.preview("Alice")
        preview.close()
        initialized(true)
        assertTrue(engine.closed)
        assertTrue(engine.spoken.isEmpty())
    }

    @Test
    fun stoppingWhileInitializingCancelsPendingName() {
        val engine = FakeEngine()
        lateinit var initialized: (Boolean) -> Unit
        val preview = NameSpeechPreview(
            { onInit, _ -> initialized = onInit; engine },
            { error("Stopping must not report errors") }
        )
        preview.preview("Alice")
        preview.stop()
        initialized(true)
        assertTrue(engine.stopped)
        assertTrue(engine.spoken.isEmpty())
        preview.preview("Lou")
        assertEquals(listOf("Lou"), engine.spoken.map { it.first })
    }
}
