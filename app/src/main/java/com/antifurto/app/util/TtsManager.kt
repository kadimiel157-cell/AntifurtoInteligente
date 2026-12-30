package com.antifurto.app.util

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class TtsManager(context: Context) {

    private var tts: TextToSpeech? = null
    private var ready = false
    private var looping = false
    private val handler = Handler(Looper.getMainLooper())

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                // CORREÇÃO: antes assumíamos que pt-BR sempre está disponível. Se o
                // idioma não estiver instalado no aparelho, isSpeaking continuaria "pronto"
                // mas sem nunca falar nada — agora verificamos o resultado de setLanguage.
                val result = tts?.setLanguage(Locale("pt", "BR"))
                ready = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }
    }

    /** Repete [message] a cada [intervalSeconds], reiniciando após cada reprodução, até [stop] ser chamado. */
    fun startLoop(message: String, intervalSeconds: Int) {
        looping = true
        speakOnceThenScheduleNext(message, intervalSeconds)
    }

    private fun speakOnceThenScheduleNext(message: String, intervalSeconds: Int) {
        if (!looping) return
        if (!ready) {
            handler.postDelayed({ speakOnceThenScheduleNext(message, intervalSeconds) }, 500)
            return
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                handler.postDelayed({ speakOnceThenScheduleNext(message, intervalSeconds) }, intervalSeconds * 1000L)
            }
            override fun onError(utteranceId: String?) {
                handler.postDelayed({ speakOnceThenScheduleNext(message, intervalSeconds) }, intervalSeconds * 1000L)
            }
        })
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "antifurto_msg")
    }

    fun stop() {
        looping = false
        handler.removeCallbacksAndMessages(null)
        tts?.stop()
    }

    fun shutdown() {
        stop()
        tts?.shutdown()
    }
}
