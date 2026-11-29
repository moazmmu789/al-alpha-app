package com.alphaxk.bot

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
import java.util.*

class VoiceManager(
    private val context: Context,
    private val onSpeechResult: (String) -> Unit
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isListening = false
    private var isSpeaking = false
    private val handler = Handler(Looper.getMainLooper())

    init {
        handler.post {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    configureNaturalHumanVoice()
                }
            }
            setupRecognizer()
        }
    }

    private fun configureNaturalHumanVoice() {
        val arabicEgypt = Locale("ar", "EG")
        val arabicStandard = Locale("ar", "SA")
        val targetLocale = if (tts?.isLanguageAvailable(arabicEgypt) ?: -1 >= TextToSpeech.LANG_AVAILABLE) {
            arabicEgypt
        } else {
            arabicStandard
        }
        tts?.language = targetLocale

        // اختيار أعلى صوت بشري طبيعي متوفر على الجهاز
        try {
            val bestVoice = tts?.voices
                ?.filter { it.locale.language == "ar" && !it.isNetworkConnectionRequired }
                ?.maxByOrNull { it.quality }
                ?: tts?.voices?.filter { it.locale.language == "ar" }?.maxByOrNull { it.quality }

            if (bestVoice != null) {
                tts?.voice = bestVoice
            }
        } catch (_: Exception) {}

        // ضبط السرعة والنبرة لتكون قريبة من الحديث البشري الطبيعي
        tts?.setSpeechRate(1.02f)
        tts?.setPitch(0.98f)

        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                isSpeaking = true
            }
            override fun onDone(utteranceId: String?) {
                isSpeaking = false
                handler.postDelayed({ restartListening() }, 300)
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                isSpeaking = false
                handler.postDelayed({ restartListening() }, 500)
            }
        })
    }

    private fun setupRecognizer() {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    onSpeechResult(matches[0])
                } else {
                    handler.postDelayed({ restartListening() }, 500)
                }
            }

            override fun onError(error: Int) {
                isListening = false
                handler.postDelayed({ restartListening() }, 800)
            }

            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    fun startListening() {
        if (!isListening && !isSpeaking) {
            handler.post {
                try {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    }
                    speechRecognizer?.startListening(intent)
                    isListening = true
                } catch (e: Exception) {
                    isListening = false
                }
            }
        }
    }

    private fun restartListening() {
        isListening = false
        startListening()
    }

    fun speak(text: String) {
        handler.post {
            if (tts != null) {
                speechRecognizer?.stopListening()
                isListening = false
                isSpeaking = true
                val params = Bundle().apply {
                    putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "AlphaBotReply")
                }
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "AlphaBotReply")
            }
        }
    }
}
