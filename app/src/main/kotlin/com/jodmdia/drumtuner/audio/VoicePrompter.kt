package com.jodmdia.drumtuner.audio

import android.content.Context
import android.media.AudioAttributes
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

interface VoicePrompter {
    /** True while the phone talks, and for a moment after, until the room is quiet again. */
    val isSpeaking: Boolean

    /** Replaces a prompt that is still running: only the newest instruction matters. */
    fun say(text: String)
    fun stop()
}

class AndroidVoicePrompter(private val context: Context) : VoicePrompter {
    private var engine: TextToSpeech? = null
    private var ready = false
    private var waiting: String? = null

    @Volatile
    private var active = false

    @Volatile
    private var quietAt = 0L

    override val isSpeaking: Boolean get() = active || SystemClock.elapsedRealtime() < quietAt

    override fun say(text: String) {
        val current = engine
        if (current == null) {
            waiting = text
            engine = TextToSpeech(context) { status -> onReady(status) }
        } else if (ready) {
            speak(current, text)
        } else {
            waiting = text
        }
    }

    private fun onReady(status: Int) {
        val tts = engine ?: return
        if (status != TextToSpeech.SUCCESS) return
        val locale: Locale = context.resources.configuration.locales[0]
        if (tts.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE) tts.language = locale
        tts.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) {
                active = true
            }

            override fun onDone(utteranceId: String) = end()

            @Deprecated("Required by the platform class")
            override fun onError(utteranceId: String) = end()
            override fun onError(utteranceId: String, errorCode: Int) = end()
            override fun onStop(utteranceId: String, interrupted: Boolean) = end()
        })
        ready = true
        waiting?.let { speak(tts, it) }
        waiting = null
    }

    private fun speak(tts: TextToSpeech, text: String) {
        active = true
        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "prompt") != TextToSpeech.SUCCESS) active = false
    }

    private fun end() {
        quietAt = SystemClock.elapsedRealtime() + ROOM_TAIL_MS
        active = false
    }

    override fun stop() {
        waiting = null
        engine?.stop()
        active = false
    }

    private companion object {
        const val ROOM_TAIL_MS = 180L
    }
}
