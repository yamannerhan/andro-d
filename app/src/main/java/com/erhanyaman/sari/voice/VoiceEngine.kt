package com.erhanyaman.sari.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.erhanyaman.sari.util.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

enum class VoiceState { IDLE, LISTENING, PROCESSING, SPEAKING }

/**
 * Android SpeechRecognizer (tr-TR) + TextToSpeech (Turkce).
 * Mikrofon yalnizca kullanici mikrofona bastiginda (veya uygulama acikken "konusma modu" acikken) dinler.
 * Arka planda gizli dinleme YAPILMAZ.
 */
class VoiceEngine(private val context: Context, private val settings: Settings) {
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private val tr = Locale("tr", "TR")

    private val _state = MutableStateFlow(VoiceState.IDLE)
    val state: StateFlow<VoiceState> = _state
    private val _partial = MutableStateFlow("")
    val partial: StateFlow<String> = _partial
    private val _rms = MutableStateFlow(0f)
    val rms: StateFlow<Float> = _rms
    private val _ttsInfo = MutableStateFlow("Ses motoru hazırlanıyor…")
    val ttsInfo: StateFlow<String> = _ttsInfo

    var onResult: ((String) -> Unit)? = null
    var onError: ((String) -> Unit)? = null
    var onSpeechDone: (() -> Unit)? = null

    fun init() {
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(tr) ?: TextToSpeech.LANG_NOT_SUPPORTED
                ttsReady = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
                _ttsInfo.value = if (ttsReady) "Türkçe ses hazır" else "Türkçe ses paketi yok: Ayarlar > Metin okuma çıkışı'ndan Türkçe ses indirin."
                tts?.voices?.filter { it.locale.language == "tr" && !it.isNetworkConnectionRequired }
                    ?.minByOrNull { it.quality * -1 }?.let { tts?.voice = it }
            } else {
                _ttsInfo.value = "Metin okuma motoru başlatılamadı."
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) { _state.value = VoiceState.SPEAKING }
            override fun onDone(utteranceId: String?) {
                main.post {
                    if (_state.value == VoiceState.SPEAKING) _state.value = VoiceState.IDLE
                    onSpeechDone?.invoke()
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { main.post { _state.value = VoiceState.IDLE } }
        })
    }

    val recognitionAvailable: Boolean get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening() = main.post {
        stopSpeaking()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError?.invoke("Bu cihazda konuşma tanıma servisi yok. Google uygulamasını güncelleyin.")
            return@post
        }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(listener)
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        _partial.value = ""
        _state.value = VoiceState.LISTENING
        recognizer?.startListening(intent)
    }

    fun stopListening() = main.post {
        recognizer?.stopListening()
        recognizer?.cancel()
        if (_state.value == VoiceState.LISTENING) _state.value = VoiceState.IDLE
    }

    fun setProcessing(on: Boolean) {
        if (on) _state.value = VoiceState.PROCESSING
        else if (_state.value == VoiceState.PROCESSING) _state.value = VoiceState.IDLE
    }

    fun speak(text: String) {
        val clean = text.replace(Regex("[*#_`>|]"), "").replace(Regex("https?://\\S+"), "").take(3500)
        if (!ttsReady || clean.isBlank()) { onSpeechDone?.invoke(); return }
        tts?.setSpeechRate(settings.speechRate)
        tts?.setPitch(settings.speechPitch)
        val params = Bundle()
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, params, "sari-${System.nanoTime()}")
    }

    fun stopSpeaking() {
        tts?.stop()
        if (_state.value == VoiceState.SPEAKING) _state.value = VoiceState.IDLE
    }

    fun release() {
        recognizer?.destroy(); recognizer = null
        tts?.shutdown(); tts = null; ttsReady = false
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) { _state.value = VoiceState.LISTENING }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) { _rms.value = rmsdB }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() { _state.value = VoiceState.PROCESSING }
        override fun onError(error: Int) {
            _state.value = VoiceState.IDLE
            val msg = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> null // sessizlik: hata gosterme
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon izni verilmedi."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Ses tanıma için internet bağlantısı gerekli."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Ses tanıma meşgul, tekrar deneyin."
                SpeechRecognizer.ERROR_AUDIO -> "Mikrofon kaydı alınamadı."
                else -> "Ses tanıma hatası ($error)."
            }
            msg?.let { onError?.invoke(it) }
        }
        override fun onResults(results: Bundle?) {
            val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val text = list.firstOrNull().orEmpty()
            _partial.value = text
            _state.value = VoiceState.IDLE
            if (text.isNotBlank()) onResult?.invoke(text)
        }
        override fun onPartialResults(partialResults: Bundle?) {
            partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { _partial.value = it }
        }
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }
}
