package com.hanontrainer.app.playback

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.hanontrainer.app.domain.model.AudioSourceType
import java.util.Locale
import java.util.UUID

/**
 * UK/AU音声パック未ダウンロード時の軽量フォールバック＆診断テスト用キュー読み上げ（Android内蔵TextToSpeech）。
 */
class OnDeviceTtsFallback(context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready: Boolean = false
    private val completionCallbacks = mutableMapOf<String, () -> Unit>()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit

                    override fun onDone(utteranceId: String?) {
                        dispatchDone(utteranceId)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        dispatchDone(utteranceId)
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        dispatchDone(utteranceId)
                    }
                })
            }
        }
    }

    private fun dispatchDone(utteranceId: String?) {
        if (utteranceId == null) return
        val cb = synchronized(completionCallbacks) { completionCallbacks.remove(utteranceId) } ?: return
        mainHandler.post(cb)
    }

    fun speak(text: String, sourceType: AudioSourceType): Boolean {
        val engine = tts ?: return false
        if (!ready || text.isBlank()) return false
        applyLocaleAndPitch(engine, sourceType)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "hanon_tts_preview")
        return true
    }

    fun speakWithCompletion(
        text: String,
        sourceType: AudioSourceType = AudioSourceType.US_OFFICIAL,
        onDone: () -> Unit,
    ): Boolean {
        val engine = tts ?: return false
        if (!ready || text.isBlank()) return false
        val utteranceId = "hanon_diag_${UUID.randomUUID()}"
        synchronized(completionCallbacks) {
            completionCallbacks.clear()
            completionCallbacks[utteranceId] = onDone
        }
        applyLocaleAndPitch(engine, sourceType)
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result != TextToSpeech.SUCCESS) {
            synchronized(completionCallbacks) { completionCallbacks.remove(utteranceId) }
            return false
        }
        return true
    }

    private fun applyLocaleAndPitch(engine: TextToSpeech, sourceType: AudioSourceType) {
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
    }

    fun stop() {
        synchronized(completionCallbacks) { completionCallbacks.clear() }
        tts?.stop()
    }

    fun shutdown() {
        synchronized(completionCallbacks) { completionCallbacks.clear() }
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}
