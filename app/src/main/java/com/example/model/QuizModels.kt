package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SourceType(val labelAr: String) {
    TEXT("نص"),
    IMAGE("صور"),
    PDF("PDF"),
    SHARED("مشترك");

    companion object {
        fun fromRaw(raw: String?): SourceType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class Difficulty(val labelAr: String, val descriptionAr: String) {
    EASY("سهل", "مفاهيم أساسية واسترجاع مباشر"),
    MEDIUM("متوسط", "فهم وتطبيق وتحليل متوازن"),
    HARD("صعب", "استنتاج عميق وتمييز دقيق");

    companion object {
        fun fromRaw(raw: String?): Difficulty =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class PlayMode(val labelAr: String, val subtitleAr: String) {
    STUDY("وضع المذاكرة", "إجابة وشرح فوري بعد كل سؤال"),
    EXAM("وضع الامتحان", "أجب عن الكل ثم تظهر الدرجة والشرح");

    companion object {
        fun fromRaw(raw: String?): PlayMode =
            entries.firstOrNull { it.name == raw } ?: STUDY
    }
}

enum class QuestionType(val labelAr: String) {
    MCQ("اختيار من متعدد"),
    TRUE_FALSE("صح وغلط"),
    FILL_BLANK("أكمل الفراغ"),
    MATCHING("وصل بين العمودين"),
    SHORT_ESSAY("مقالي قصير");

    companion object {
        fun fromRaw(raw: String?): QuestionType =
            entries.firstOrNull { it.name == raw } ?: MCQ
    }
}

@Keep
@IgnoreExtraProperties
data class QuizQuestion(
    val id: String = "",
    val type: String = QuestionType.MCQ.name,
    val topic: String = "عام",
    val prompt: String = "",
    val options: List<String> = emptyList(),
    val correctAnswer: String = "",
    val acceptedAnswers: List<String> = emptyList(),
    val matchingLeft: List<String> = emptyList(),
    val matchingRight: List<String> = emptyList(),
    val explanation: String = "",
) {
    val questionType: QuestionType
        get() = QuestionType.fromRaw(type)

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id.ifBlank { "q" },
        "type" to questionType.name,
        "topic" to topic.trim().ifBlank { "عام" }.take(80),
        "prompt" to prompt.take(1500),
        "options" to options.take(6).map { it.take(400) },
        "correctAnswer" to correctAnswer.take(1000),
        "acceptedAnswers" to acceptedAnswers.take(10).map { it.take(300) },
        "matchingLeft" to matchingLeft.take(6).map { it.take(300) },
        "matchingRight" to matchingRight.take(6).map { it.take(300) },
        "explanation" to explanation.take(2000),
    )
}

@Keep
@IgnoreExtraProperties
data class SavedQuiz(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "عام",
    val sourceType: String = SourceType.TEXT.name,
    val difficulty: String = Difficulty.MEDIUM.name,
    val tashkeelEnabled: Boolean = true,
    val questionCount: Long = 5L,
    val timerMinutes: Long = 0L,
    val shareCode: String = "",
    val questions: List<QuizQuestion> = emptyList(),
    val lastScorePercent: Long = 0L,
    val attemptCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val difficultyEnum: Difficulty get() = Difficulty.fromRaw(difficulty)
    val sourceTypeEnum: SourceType get() = SourceType.fromRaw(sourceType)
}

@Keep
@IgnoreExtraProperties
data class QuizAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val quizId: String = "",
    val quizTitle: String = "",
    val subject: String = "عام",
    val playMode: String = PlayMode.STUDY.name,
    val difficulty: String = Difficulty.MEDIUM.name,
    val scorePercent: Long = 0L,
    val correctCount: Long = 0L,
    val totalQuestions: Long = 1L,
    val elapsedSeconds: Long = 0L,
    val timedOut: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val playModeEnum: PlayMode get() = PlayMode.fromRaw(playMode)
    val difficultyEnum: Difficulty get() = Difficulty.fromRaw(difficulty)
}

@Keep
@IgnoreExtraProperties
data class SharedQuiz(
    @DocumentId val shareCode: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val title: String = "",
    val subject: String = "عام",
    val difficulty: String = Difficulty.MEDIUM.name,
    val tashkeelEnabled: Boolean = true,
    val questionCount: Long = 5L,
    val timerMinutes: Long = 0L,
    val questions: List<QuizQuestion> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val difficultyEnum: Difficulty get() = Difficulty.fromRaw(difficulty)
}

@Keep
@IgnoreExtraProperties
data class UserProfileStats(
    @DocumentId val id: String = "",
    val userId: String = "",
    val xp: Long = 0L,
    val coins: Long = 30L,
    val unlockedThemes: List<String> = listOf("ROYAL_BLUE"),
    val unlockedAvatars: List<String> = listOf("OWL"),
    val activeTheme: String = "ROYAL_BLUE",
    val activeAvatar: String = "OWL",
    val streakCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChallengeEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val avatarId: String = "OWL",
    val scorePercent: Long = 0L,
    val correctCount: Long = 0L,
    val totalQuestions: Long = 1L,
    val elapsedSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class GeneratedQuizPayload(
    val title: String,
    val subject: String,
    val questions: List<QuizQuestion>,
)

data class EssayGradeResult(
    val scorePercent: Int,
    val isCorrect: Boolean,
    val feedback: String,
)

sealed interface UserAnswer {
    data class Choice(val selected: String) : UserAnswer
    data class TrueFalse(val value: Boolean) : UserAnswer
    data class Text(val text: String) : UserAnswer
    data class Matching(val pairs: Map<Int, Int>) : UserAnswer
}

data class QuestionResult(
    val questionId: String,
    val isCorrect: Boolean,
    val scoreFraction: Double,
    val userDisplayAnswer: String,
    val correctDisplayAnswer: String,
    val aiFeedback: String? = null,
)
