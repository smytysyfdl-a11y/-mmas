package com.example.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import com.example.model.QuestionType
import com.example.model.QuizQuestion
import com.example.model.UserAnswer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class VoiceQuizManager(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = TextToSpeech(appContext, this)
    private var isTtsReady = false
    private var pendingSpeakText: String? = null

    private var speechRecognizer: SpeechRecognizer? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val arabicLocale = Locale.forLanguageTag("ar")
            val result = tts?.setLanguage(arabicLocale)
            isTtsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED
            if (!isTtsReady) {
                tts?.language = Locale.getDefault()
                isTtsReady = true
            }
            tts?.setSpeechRate(0.95f)
            pendingSpeakText?.let { text ->
                pendingSpeakText = null
                speak(text)
            }
        }
    }

    fun speakQuestion(question: QuizQuestion) {
        val sb = StringBuilder(question.prompt)
        if (question.questionType == QuestionType.MCQ && question.options.isNotEmpty()) {
            val labels = listOf("أ", "ب", "ج", "د")
            sb.append(". الخيارات هي: ")
            question.options.forEachIndexed { idx, opt ->
                val label = labels.getOrElse(idx) { "${idx + 1}" }
                sb.append(" $label: $opt.")
            }
        } else if (question.questionType == QuestionType.TRUE_FALSE) {
            sb.append(". أجب بصح أو غلط.")
        }
        speak(sb.toString())
    }

    fun speak(text: String) {
        if (text.isBlank()) return
        if (!isTtsReady) {
            pendingSpeakText = text
            return
        }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ekhtiberni_tts")
    }

    fun stopSpeaking() {
        tts?.stop()
    }

    fun startListening(onResultText: (String) -> Unit) {
        _voiceError.value = null
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _voiceError.value = "التعرف الصوتي غير متوفر على هذا الجهاز."
            return
        }

        stopSpeaking()
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _isListening.value = false
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _voiceError.value = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "لم أسمع إجابة واضحة، حاول مرة أخرى."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "انتهى وقت الاستماع، اضغط وتحدث مجدداً."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "يرجى السماح بصلاحية الميكروفون."
                        else -> "تعذر التعرف على الصوت، حاول مجدداً."
                    }
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val spoken = matches?.firstOrNull().orEmpty().trim()
                    if (spoken.isNotBlank()) {
                        onResultText(spoken)
                    } else {
                        _voiceError.value = "لم يتم التقاط كلمات واضحة."
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        _isListening.value = true
        speechRecognizer?.startListening(intent)
    }

    fun stopListening() {
        _isListening.value = false
        speechRecognizer?.stopListening()
    }

    fun clearError() {
        _voiceError.value = null
    }

    fun shutdown() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    companion object {
        fun mapSpokenTextToAnswer(question: QuizQuestion, spokenRaw: String): UserAnswer? {
            val norm = ArabicTextUtils.normalizeForComparison(spokenRaw)
            if (norm.isBlank()) return null

            return when (question.questionType) {
                QuestionType.TRUE_FALSE -> {
                    when {
                        norm.contains("صح") || norm.contains("صحيح") || norm.contains("نعم") || norm.contains("اكيد") ->
                            UserAnswer.TrueFalse(true)
                        norm.contains("غلط") || norm.contains("خطا") || norm == "لا" ->
                            UserAnswer.TrueFalse(false)
                        else -> null
                    }
                }

                QuestionType.MCQ -> {
                    val options = question.options
                    val byIndex = when {
                        norm == "ا" || norm == "الف" || norm.contains("الاول") || norm.contains("واحد") || norm == "1" -> 0
                        norm == "ب" || norm == "باء" || norm.contains("الثاني") || norm.contains("تاني") || norm.contains("اتنين") || norm == "2" -> 1
                        norm == "ج" || norm == "جيم" || norm.contains("الثالث") || norm.contains("تالت") || norm.contains("تلاته") || norm == "3" -> 2
                        norm == "د" || norm == "دال" || norm.contains("الرابع") || norm.contains("رابع") || norm.contains("اربعه") || norm == "4" -> 3
                        else -> -1
                    }
                    if (byIndex in options.indices) {
                        UserAnswer.Choice(options[byIndex])
                    } else {
                        val matched = options.firstOrNull { opt ->
                            val normOpt = ArabicTextUtils.normalizeForComparison(opt)
                            normOpt == norm || normOpt.contains(norm) || norm.contains(normOpt)
                        }
                        matched?.let { UserAnswer.Choice(it) }
                    }
                }

                QuestionType.FILL_BLANK, QuestionType.SHORT_ESSAY -> UserAnswer.Text(spokenRaw.trim())
                QuestionType.MATCHING -> null
            }
        }
    }
}
