package com.kzamora.englishlab.core

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Reproductor de pronunciacion usando exclusivamente el motor TTS nativo de Android.
 */
class TtsManager(context: Context) : TextToSpeech.OnInitListener {
    private val tts = TextToSpeech(context.applicationContext, this)
    private var isReady: Boolean = false
    private var pendingText: String? = null

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts.setLanguage(Locale.US)
            isReady = result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED
            tts.setSpeechRate(0.95f)
            pendingText?.let {
                speak(it)
                pendingText = null
            }
        }
    }

    fun speak(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        if (!isReady) {
            pendingText = clean
            return
        }
        tts.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "el_${clean.hashCode()}")
    }

    fun stop() {
        tts.stop()
    }

    fun shutdown() {
        pendingText = null
        tts.stop()
        tts.shutdown()
    }
}
