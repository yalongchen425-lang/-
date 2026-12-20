package com.example.briefing

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

sealed interface VoiceEngineStatus {
    data object Initializing : VoiceEngineStatus
    data class Ready(val localeLabel: String) : VoiceEngineStatus
    data class Unavailable(val reason: String) : VoiceEngineStatus
}

class MorningVoiceManager(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var pendingSpeak: Triple<String, Float, Float>? = null

    private val _status = MutableStateFlow<VoiceEngineStatus>(VoiceEngineStatus.Initializing)
    val status: StateFlow<VoiceEngineStatus> = _status.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        initEngine()
    }

    private fun initEngine() {
        runCatching {
            tts = TextToSpeech(appContext) { initStatus ->
                if (initStatus != TextToSpeech.SUCCESS) {
                    _status.value = VoiceEngineStatus.Unavailable("此裝置目前沒有可用的語音合成引擎")
                    return@TextToSpeech
                }
                val engine = tts ?: return@TextToSpeech
                val twResult = engine.setLanguage(Locale.TRADITIONAL_CHINESE)
                val readyLocale = when {
                    twResult != TextToSpeech.LANG_MISSING_DATA &&
                        twResult != TextToSpeech.LANG_NOT_SUPPORTED -> "繁體中文（zh-TW）"
                    else -> {
                        val zhResult = engine.setLanguage(Locale.CHINESE)
                        if (zhResult != TextToSpeech.LANG_MISSING_DATA &&
                            zhResult != TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            "中文語音"
                        } else {
                            engine.setLanguage(Locale.getDefault())
                            "系統預設語音（建議安裝中文語音包）"
                        }
                    }
                }
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                    }
                })
                _status.value = VoiceEngineStatus.Ready(readyLocale)
                pendingSpeak?.let { (text, rate, pitch) ->
                    pendingSpeak = null
                    speak(text, rate, pitch)
                }
            }
        }.onFailure {
            _status.value = VoiceEngineStatus.Unavailable("無法啟動語音播報服務")
        }
    }

    fun speak(text: String, rate: Float = 0.95f, pitch: Float = 1.05f) {
        val engine = tts
        if (engine == null || _status.value is VoiceEngineStatus.Initializing) {
            pendingSpeak = Triple(text, rate, pitch)
            return
        }
        if (_status.value is VoiceEngineStatus.Unavailable) return

        engine.setSpeechRate(rate.coerceIn(0.6f, 1.4f))
        engine.setPitch(pitch.coerceIn(0.75f, 1.35f))
        val spokenText = text.replace("\n\n", "。")
        val utteranceId = UUID.randomUUID().toString()
        val result = engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result == TextToSpeech.SUCCESS) {
            _isSpeaking.value = true
        }
    }

    fun stop() {
        pendingSpeak = null
        runCatching { tts?.stop() }
        _isSpeaking.value = false
    }

    fun shutdown() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
    }
}
