package com.kzamora.englishlab.core

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Pronunciation player using Android's native TTS engine.
 * Initialized lazily on the first speak() call to avoid blocking app cold start.
 */
class TtsManager(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isReady: Boolean = false
    private var pendingText: String? = null

    override fun onInit(status: Int) {
        val instance = tts ?: return
        if (status == TextToSpeech.SUCCESS) {
            val result = instance.setLanguage(Locale.US)
            isReady = result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED
            instance.setSpeechRate(0.95f)
            pendingText?.let {
                speak(it)
                pendingText = null
            }
        }
    }

    fun speak(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val instance = tts ?: TextToSpeech(appContext, this).also { tts = it }
        if (!isReady) {
            pendingText = clean
            return
        }
        instance.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "el_${clean.hashCode()}")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        pendingText = null
        isReady = false
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
