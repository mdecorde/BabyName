/*
* Copyright (C) 2025 Baby Name Developers
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package fr.hnit.babyname

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast

internal interface NameSpeechEngine {
    fun speak(name: String, utteranceId: String): Boolean
    fun stop()
    fun close()
}

internal class NameSpeechPreview(
    private val createEngine: ((Boolean) -> Unit, (String) -> Unit) -> NameSpeechEngine,
    private val onUnavailable: () -> Unit
) {
    private var engine: NameSpeechEngine? = null
    private var ready = false
    private var closed = false
    private var pendingName: String? = null
    private var currentId: String? = null
    private var nextId = 0

    fun preview(name: String) {
        if (closed || name.isBlank()) return
        pendingName = name
        if (ready) {
            speakPending()
        } else if (engine == null) {
            try {
                engine = createEngine(::onInitialized, ::onSpeechError)
            } catch (_: RuntimeException) {
                pendingName = null
                onUnavailable()
            }
        }
    }

    private fun onInitialized(success: Boolean) {
        if (closed) return
        if (!success) {
            engine?.close()
            engine = null
            pendingName = null
            onUnavailable()
            return
        }
        ready = true
        speakPending()
    }

    private fun speakPending() {
        val name = pendingName ?: return
        pendingName = null
        val id = (++nextId).toString()
        currentId = id
        if (engine?.speak(name, id) != true) {
            currentId = null
            onUnavailable()
        }
    }

    private fun onSpeechError(id: String) {
        if (!closed && currentId == id) {
            currentId = null
            onUnavailable()
        }
    }

    fun stop() {
        pendingName = null
        currentId = null
        engine?.stop()
    }

    fun close() {
        closed = true
        pendingName = null
        currentId = null
        engine?.close()
        engine = null
    }
}

internal fun createNameSpeechPreview(context: Context): NameSpeechPreview {
    val mainHandler = Handler(Looper.getMainLooper())
    return NameSpeechPreview(
        createEngine = { onInitialized, onError ->
            val tts = TextToSpeech(context.applicationContext) { status ->
                mainHandler.post { onInitialized(status == TextToSpeech.SUCCESS) }
            }
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String) = Unit
                override fun onDone(utteranceId: String) = Unit
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String) {
                    mainHandler.post { onError(utteranceId) }
                }
            })
            object : NameSpeechEngine {
                override fun speak(name: String, utteranceId: String): Boolean =
                    tts.speak(name, TextToSpeech.QUEUE_FLUSH, null, utteranceId) == TextToSpeech.SUCCESS

                override fun stop() {
                    tts.stop()
                }

                override fun close() {
                    tts.stop()
                    tts.shutdown()
                }
            }
        },
        onUnavailable = {
            Toast.makeText(context, R.string.speech_unavailable, Toast.LENGTH_LONG).show()
        }
    )
}
