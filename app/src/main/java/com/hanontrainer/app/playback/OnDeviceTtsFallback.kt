package com.hanontrainer.app.playback

import android.content.Context
import android.speech.tts.TextToSpeech
import com.hanontrainer.app.domain.model.AudioSourceType
import java.util.Locale

/**
 * UK/AU音声パック未ダウンロード時の軽量フォールバック（Android内蔵TextToSpeech）。
 */
class OnDeviceTtsFallback(context: Context) {

    private var tts: TextToSpeech? = null
    private var ready: Boolean = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
        }
    }

    fun speak(text: String, sourceType: AudioSourceType): Boolean {
        val engine = tts ?: return false
        if (!ready || text.isBlank()) return false
        val locale = when (sourceType) {
            AudioSourceType.UK_FEMALE, AudioSourceType.UK_MALE -> Locale.UK
            AudioSourceType.AU_FEMALE, AudioSourceType.AU_MALE -> Locale("en", "AU")
            AudioSourceType.US_OFFICIAL -> Locale.US
        }
        val langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.ENGLISH)
        }
        engine.setPitch(
            when (sourceType) {
                AudioSourceType.UK_MALE, AudioSourceType.AU_MALE -> 0.9f
                else -> 1.02f
            }
        )
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "hanon_tts_preview")
        return true
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}
