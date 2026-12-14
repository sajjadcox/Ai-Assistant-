package com.example.voice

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
import android.speech.tts.Voice
import com.example.core.AppLanguage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

sealed interface VoiceUiState {
    data object Idle : VoiceUiState
    data class Listening(val partialText: String = "", val isWakeWordListening: Boolean = false) : VoiceUiState
    data class Speaking(val text: String) : VoiceUiState
    data class Error(val message: String) : VoiceUiState
}

data class VoiceOption(
    val name: String,
    val localeLabel: String,
    val isOfflineCapable: Boolean,
    val isFemaleHint: Boolean
)

class VoiceAssistantManager(
    private val context: Context
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false

    private var onRecognizedCallback: ((String) -> Unit)? = null
    private var onSpeakingFinishedCallback: (() -> Unit)? = null

    private val _voiceState = MutableStateFlow<VoiceUiState>(VoiceUiState.Idle)
    val voiceState: StateFlow<VoiceUiState> = _voiceState.asStateFlow()

    private val _micLevel = MutableStateFlow(0f)
    val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    private val _bengaliVoiceInfo = MutableStateFlow("Checking Bengali female voice...")
    val bengaliVoiceInfo: StateFlow<String> = _bengaliVoiceInfo.asStateFlow()

    private val _launchSystemVoiceFallback = MutableSharedFlow<Intent>(extraBufferCapacity = 4)
    val launchSystemVoiceFallback: SharedFlow<Intent> = _launchSystemVoiceFallback.asSharedFlow()

    private var lastSpokenText: String = ""
    private var currentSpeechRate: Float = 1.0f
    private var preferredVoiceName: String = ""
    private var preferredLanguage: AppLanguage = AppLanguage.AUTO
    private var selectedBengaliFemaleVoice: Voice? = null
    private var lastPartialTranscript: String = ""

    init {
        initTts()
    }

    private fun initTts() {
        textToSpeech = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                selectBestBengaliFemaleVoice()
                refreshVoices()
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _voiceState.value = VoiceUiState.Speaking(lastSpokenText)
                    }

                    override fun onDone(utteranceId: String?) {
                        _voiceState.value = VoiceUiState.Idle
                        mainHandler.post { onSpeakingFinishedCallback?.invoke() }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _voiceState.value = VoiceUiState.Idle
                    }
                })
            } else {
                _bengaliVoiceInfo.value = "TTS engine unavailable on this device"
            }
        }
    }

    private fun isLikelyFemaleVoice(voice: Voice): Boolean {
        val n = voice.name.lowercase()
        val feats = voice.features.orEmpty().joinToString(" ").lowercase()
        if (n.contains("male") && !n.contains("female")) return false
        if (n.contains("bnm") || n.contains("-m-")) return false
        return n.contains("female") ||
            n.contains("bnf") ||
            n.contains("ban") ||
            n.contains("woman") ||
            n.contains("-f-") ||
            feats.contains("female") ||
            !n.contains("male")
    }

    private fun selectBestBengaliFemaleVoice() {
        val tts = textToSpeech ?: return
        val allVoices = runCatching { tts.voices.orEmpty() }.getOrDefault(emptyList())
        val bnVoices = allVoices.filter { it.locale.language.equals("bn", ignoreCase = true) }

        val ranked = bnVoices.sortedWith(
            compareByDescending<Voice> { it.locale.country.equals("BD", ignoreCase = true) }
                .thenByDescending { isLikelyFemaleVoice(it) }
                .thenByDescending { !it.isNetworkConnectionRequired }
                .thenBy { it.latency }
        )

        selectedBengaliFemaleVoice = ranked.firstOrNull()
        val chosen = selectedBengaliFemaleVoice
        if (chosen != null) {
            tts.voice = chosen
            val region = chosen.locale.country.ifEmpty { "BN" }
            _bengaliVoiceInfo.value = "বাঙালি নারী ভয়েস সক্রিয় ($region • ${chosen.name})"
        } else {
            val res = tts.setLanguage(Locale("bn", "BD"))
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                val fallbackIn = tts.setLanguage(Locale("bn", "IN"))
                _bengaliVoiceInfo.value = if (fallbackIn >= 0) {
                    "Bengali voice active (bn-IN)"
                } else {
                    "Bengali TTS pack not installed — tap Install Voice Data in Settings"
                }
            } else {
                _bengaliVoiceInfo.value = "Bengali female voice ready (bn-BD)"
            }
        }
    }

    private fun refreshVoices() {
        val tts = textToSpeech ?: return
        val voices = runCatching {
            tts.voices.orEmpty()
                .filter { v -> v.locale.language.lowercase() in setOf("bn", "en") }
                .sortedWith(
                    compareBy<Voice> { if (it.locale.language == "bn") 0 else 1 }
                        .thenByDescending { isLikelyFemaleVoice(it) }
                        .thenBy { it.locale.country }
                )
                .map { v ->
                    val genderTag = if (isLikelyFemaleVoice(v)) "Female" else "Standard"
                    VoiceOption(
                        name = v.name,
                        localeLabel = "${v.locale.displayLanguage} (${v.locale.country}) • $genderTag",
                        isOfflineCapable = !v.isNetworkConnectionRequired,
                        isFemaleHint = isLikelyFemaleVoice(v)
                    )
                }
        }.getOrDefault(emptyList())
        _availableVoices.value = voices
    }

    fun installBengaliTtsData(): Boolean {
        return runCatching {
            val intent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun updateSettings(
        language: AppLanguage,
        speed: Float,
        voiceName: String
    ) {
        preferredLanguage = language
        currentSpeechRate = speed.coerceIn(0.6f, 1.8f)
        preferredVoiceName = voiceName
    }

    fun buildSystemRecognizerIntent(): Intent {
        val localeTag = when (preferredLanguage) {
            AppLanguage.BENGALI -> "bn-BD"
            AppLanguage.ENGLISH -> "en-US"
            AppLanguage.AUTO -> "bn-BD"
        }
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
            putExtra(
                RecognizerIntent.EXTRA_SUPPORTED_LANGUAGES,
                arrayListOf("bn-BD", "bn-IN", "en-US", "en-GB")
            )
            putExtra(RecognizerIntent.EXTRA_PROMPT, "ZARA শুনছে — বাংলা বা ইংরেজিতে বলুন")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2400L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1200L)
        }
    }

    fun startListening(
        preferOffline: Boolean,
        isWakeWordMode: Boolean = false,
        onResult: (String) -> Unit
    ) {
        onRecognizedCallback = onResult
        lastPartialTranscript = ""

        mainHandler.post {
            stopSpeaking()

            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _voiceState.value = VoiceUiState.Idle
                _launchSystemVoiceFallback.tryEmit(buildSystemRecognizerIntent())
                return@post
            }

            destroyRecognizer()

            try {
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer = recognizer

                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _voiceState.value = VoiceUiState.Listening("", isWakeWordMode)
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        _micLevel.value = normalized
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _micLevel.value = 0f
                    }

                    override fun onError(error: Int) {
                        _micLevel.value = 0f
                        // If we already captured partial speech, process it immediately instead of failing!
                        val partial = lastPartialTranscript.trim()
                        if (partial.isNotEmpty() &&
                            (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                        ) {
                            lastPartialTranscript = ""
                            _voiceState.value = VoiceUiState.Idle
                            onRecognizedCallback?.invoke(partial)
                            return
                        }

                        // If inline recognizer service failed on emulator/ROM, open reliable system voice dialog
                        if (error == SpeechRecognizer.ERROR_CLIENT ||
                            error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                            error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                            error == SpeechRecognizer.ERROR_SERVER
                        ) {
                            _voiceState.value = VoiceUiState.Idle
                            _launchSystemVoiceFallback.tryEmit(buildSystemRecognizerIntent())
                            return
                        }

                        val reason = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Audio error — try again or use keyboard"
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Offline speech pack unavailable; opening system voice..."
                            SpeechRecognizer.ERROR_NO_MATCH -> "শুনতে পাইনি, আবার বলুন।"
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "কোনো কথা শোনা যায়নি।"
                            else -> "Voice error ($error)"
                        }
                        if (error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) {
                            _voiceState.value = VoiceUiState.Idle
                            _launchSystemVoiceFallback.tryEmit(buildSystemRecognizerIntent())
                        } else {
                            _voiceState.value = VoiceUiState.Error(reason)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        _micLevel.value = 0f
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val best = matches?.firstOrNull()?.trim()
                            ?.ifEmpty { lastPartialTranscript.trim() }
                            ?: lastPartialTranscript.trim()
                        lastPartialTranscript = ""
                        _voiceState.value = VoiceUiState.Idle
                        if (best.isNotEmpty()) {
                            onRecognizedCallback?.invoke(best)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val partial = matches?.firstOrNull()?.trim().orEmpty()
                        if (partial.isNotEmpty()) {
                            lastPartialTranscript = partial
                            _voiceState.value = VoiceUiState.Listening(partial, isWakeWordMode)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val intent = buildSystemRecognizerIntent().apply {
                    if (preferOffline && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        // Only hint offline when device is actually offline; don't hard-fail if pack absent
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
                    }
                }
                recognizer.startListening(intent)
            } catch (_: Exception) {
                _voiceState.value = VoiceUiState.Idle
                _launchSystemVoiceFallback.tryEmit(buildSystemRecognizerIntent())
            }
        }
    }

    fun handleExternalVoiceResult(recognizedText: String) {
        val clean = recognizedText.trim()
        if (clean.isNotEmpty()) {
            _voiceState.value = VoiceUiState.Idle
            onRecognizedCallback?.invoke(clean)
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { speechRecognizer?.stopListening() }
            runCatching { speechRecognizer?.cancel() }
            _micLevel.value = 0f
            if (_voiceState.value is VoiceUiState.Listening) {
                _voiceState.value = VoiceUiState.Idle
            }
        }
    }

    fun speak(text: String, onFinished: (() -> Unit)? = null) {
        val clean = text
            .replace(Regex("[*#`_]"), " ")
            .replace(Regex("https?://\\S+"), "")
            .trim()
        if (clean.isEmpty() || !isTtsReady) {
            onFinished?.invoke()
            return
        }

        lastSpokenText = clean
        onSpeakingFinishedCallback = onFinished

        val tts = textToSpeech ?: return
        val hasBengali = clean.any { it in '\u0980'..'\u09FF' }
        val targetLang = when {
            preferredLanguage == AppLanguage.BENGALI -> "bn"
            preferredLanguage == AppLanguage.ENGLISH -> "en"
            hasBengali -> "bn"
            else -> "en"
        }

        val userPickedVoice = if (preferredVoiceName.isNotEmpty()) {
            tts.voices?.firstOrNull { it.name == preferredVoiceName }
        } else null

        if (targetLang == "bn") {
            val bnVoice = userPickedVoice?.takeIf { it.locale.language == "bn" } ?: selectedBengaliFemaleVoice
            if (bnVoice != null) {
                tts.voice = bnVoice
            } else {
                val res = tts.setLanguage(Locale("bn", "BD"))
                if (res < 0) tts.setLanguage(Locale("bn", "IN"))
            }
            tts.setPitch(1.06f)
        } else {
            val enFemale = userPickedVoice?.takeIf { it.locale.language == "en" }
                ?: tts.voices?.firstOrNull { it.locale.language == "en" && isLikelyFemaleVoice(it) }
            if (enFemale != null) {
                tts.voice = enFemale
            } else {
                tts.setLanguage(Locale.US)
            }
            tts.setPitch(1.04f)
        }

        tts.setSpeechRate(currentSpeechRate)
        val utteranceId = UUID.randomUUID().toString()
        tts.speak(clean.take(3200), TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun repeatLastResponse() {
        if (lastSpokenText.isNotEmpty()) {
            speak(lastSpokenText)
        }
    }

    fun stopSpeaking() {
        runCatching { textToSpeech?.stop() }
        if (_voiceState.value is VoiceUiState.Speaking) {
            _voiceState.value = VoiceUiState.Idle
        }
    }

    private fun destroyRecognizer() {
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    fun release() {
        destroyRecognizer()
        runCatching {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        }
        textToSpeech = null
    }
}
