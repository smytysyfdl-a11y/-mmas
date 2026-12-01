package com.example.data

import android.content.Context
import com.example.model.PlayMode
import com.example.model.QuizAttempt
import com.example.model.QuizQuestion
import com.example.model.SavedQuiz
import com.example.model.UserProfileStats
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class PendingOfflineAttempt(
    val quizId: String,
    val quizTitle: String,
    val subject: String,
    val playMode: PlayMode,
    val difficulty: String,
    val scorePercent: Int,
    val correctCount: Int,
    val totalQuestions: Int,
    val elapsedSeconds: Long,
    val timedOut: Boolean,
)

class OfflineQuizStore(context: Context) {
    private val appContext = context.applicationContext
    private val quizzesFile = File(appContext.filesDir, "offline_quizzes_v1.json")
    private val attemptsFile = File(appContext.filesDir, "pending_attempts_v1.json")
    private val localQuizzesFile = File(appContext.filesDir, "local_quizzes_v1.json")
    private val localAttemptsFile = File(appContext.filesDir, "local_attempts_v1.json")
    private val localProfileFile = File(appContext.filesDir, "local_profile_v1.json")

    // --- Offline Commute Downloads ---

    @Synchronized
    fun getDownloadedQuizzes(): List<SavedQuiz> {
        return readQuizList(quizzesFile)
    }

    @Synchronized
    fun getDownloadedIds(): Set<String> = getDownloadedQuizzes().map { it.id }.toSet()

    @Synchronized
    fun saveOfflineQuiz(quiz: SavedQuiz) {
        val current = getDownloadedQuizzes().filterNot { it.id == quiz.id }.toMutableList()
        current.add(0, quiz)
        writeQuizList(quizzesFile, current)
    }

    @Synchronized
    fun removeOfflineQuiz(quizId: String) {
        val remaining = getDownloadedQuizzes().filterNot { it.id == quizId }
        writeQuizList(quizzesFile, remaining)
    }

    // --- Full No-Login Local Library & Progress Storage ---

    @Synchronized
    fun getLocalQuizzes(): List<SavedQuiz> {
        return readQuizList(localQuizzesFile)
    }

    @Synchronized
    fun saveLocalQuiz(quiz: SavedQuiz): SavedQuiz {
        val assignedId = quiz.id.ifBlank { "local_${System.currentTimeMillis()}" }
        val normalized = quiz.copy(id = assignedId)
        val current = getLocalQuizzes().filterNot { it.id == assignedId }.toMutableList()
        current.add(0, normalized)
        writeQuizList(localQuizzesFile, current)
        return normalized
    }

    @Synchronized
    fun updateLocalQuizScore(quizId: String, scorePercent: Int) {
        val current = getLocalQuizzes()
        val updated = current.map { q ->
            if (q.id == quizId) {
                q.copy(
                    lastScorePercent = scorePercent.toLong(),
                    attemptCount = q.attemptCount + 1L,
                )
            } else q
        }
        writeQuizList(localQuizzesFile, updated)
    }

    @Synchronized
    fun deleteLocalQuiz(quizId: String) {
        val remaining = getLocalQuizzes().filterNot { it.id == quizId }
        writeQuizList(localQuizzesFile, remaining)
    }

    @Synchronized
    fun getLocalAttempts(): List<QuizAttempt> {
        if (!localAttemptsFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(localAttemptsFile.readText())
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                QuizAttempt(
                    id = obj.optString("id", "att_${i}"),
                    userId = obj.optString("userId", "local"),
                    quizId = obj.optString("quizId", ""),
                    quizTitle = obj.optString("quizTitle", "اختبار"),
                    subject = obj.optString("subject", "عام"),
                    playMode = obj.optString("playMode", PlayMode.STUDY.name),
                    difficulty = obj.optString("difficulty", "MEDIUM"),
                    scorePercent = obj.optLong("scorePercent", 0L),
                    correctCount = obj.optLong("correctCount", 0L),
                    totalQuestions = obj.optLong("totalQuestions", 1L),
                    elapsedSeconds = obj.optLong("elapsedSeconds", 0L),
                    timedOut = obj.optBoolean("timedOut", false),
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun saveLocalAttempt(attempt: QuizAttempt) {
        val assignedId = attempt.id.ifBlank { "att_${System.currentTimeMillis()}" }
        val current = getLocalAttempts().toMutableList()
        current.add(0, attempt.copy(id = assignedId))
        val arr = JSONArray()
        current.take(200).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("userId", item.userId)
                    put("quizId", item.quizId)
                    put("quizTitle", item.quizTitle)
                    put("subject", item.subject)
                    put("playMode", item.playMode)
                    put("difficulty", item.difficulty)
                    put("scorePercent", item.scorePercent)
                    put("correctCount", item.correctCount)
                    put("totalQuestions", item.totalQuestions)
                    put("elapsedSeconds", item.elapsedSeconds)
                    put("timedOut", item.timedOut)
                }
            )
        }
        localAttemptsFile.writeText(arr.toString())
    }

    @Synchronized
    fun getLocalProfile(): UserProfileStats {
        if (!localProfileFile.exists()) {
            return UserProfileStats(
                id = "stats",
                userId = "local",
                xp = 0L,
                coins = 30L,
                unlockedThemes = listOf("ROYAL_BLUE"),
                unlockedAvatars = listOf("OWL"),
                activeTheme = "ROYAL_BLUE",
                activeAvatar = "OWL",
                streakCount = 0L,
            )
        }
        return try {
            val obj = JSONObject(localProfileFile.readText())
            val themes = jsonArrayToList(obj.optJSONArray("unlockedThemes"))
                .ifEmpty { listOf("ROYAL_BLUE") }
            val avatars = jsonArrayToList(obj.optJSONArray("unlockedAvatars"))
                .ifEmpty { listOf("OWL") }
            UserProfileStats(
                id = "stats",
                userId = "local",
                xp = obj.optLong("xp", 0L),
                coins = obj.optLong("coins", 30L),
                unlockedThemes = themes,
                unlockedAvatars = avatars,
                activeTheme = obj.optString("activeTheme", "ROYAL_BLUE").ifBlank { "ROYAL_BLUE" },
                activeAvatar = obj.optString("activeAvatar", "OWL").ifBlank { "OWL" },
                streakCount = obj.optLong("streakCount", 0L),
            )
        } catch (_: Exception) {
            UserProfileStats(id = "stats", userId = "local")
        }
    }

    @Synchronized
    fun saveLocalProfile(profile: UserProfileStats) {
        val obj = JSONObject().apply {
            put("xp", profile.xp)
            put("coins", profile.coins)
            put("unlockedThemes", JSONArray(profile.unlockedThemes.ifEmpty { listOf("ROYAL_BLUE") }))
            put("unlockedAvatars", JSONArray(profile.unlockedAvatars.ifEmpty { listOf("OWL") }))
            put("activeTheme", profile.activeTheme.ifBlank { "ROYAL_BLUE" })
            put("activeAvatar", profile.activeAvatar.ifBlank { "OWL" })
            put("streakCount", profile.streakCount)
        }
        localProfileFile.writeText(obj.toString())
    }

    // --- Pending Sync Queue ---

    @Synchronized
    fun queuePendingAttempt(attempt: PendingOfflineAttempt) {
        val list = getPendingAttempts().toMutableList()
        list.add(attempt)
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("quizId", item.quizId)
                    put("quizTitle", item.quizTitle)
                    put("subject", item.subject)
                    put("playMode", item.playMode.name)
                    put("difficulty", item.difficulty)
                    put("scorePercent", item.scorePercent)
                    put("correctCount", item.correctCount)
                    put("totalQuestions", item.totalQuestions)
                    put("elapsedSeconds", item.elapsedSeconds)
                    put("timedOut", item.timedOut)
                }
            )
        }
        attemptsFile.writeText(arr.toString())
    }

    @Synchronized
    fun getPendingAttempts(): List<PendingOfflineAttempt> {
        if (!attemptsFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(attemptsFile.readText())
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                PendingOfflineAttempt(
                    quizId = obj.optString("quizId", ""),
                    quizTitle = obj.optString("quizTitle", "اختبار"),
                    subject = obj.optString("subject", "عام"),
                    playMode = PlayMode.fromRaw(obj.optString("playMode", "STUDY")),
                    difficulty = obj.optString("difficulty", "MEDIUM"),
                    scorePercent = obj.optInt("scorePercent", 0),
                    correctCount = obj.optInt("correctCount", 0),
                    totalQuestions = obj.optInt("totalQuestions", 1),
                    elapsedSeconds = obj.optLong("elapsedSeconds", 0L),
                    timedOut = obj.optBoolean("timedOut", false),
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun clearPendingAttempts() {
        if (attemptsFile.exists()) {
            attemptsFile.delete()
        }
    }

    private fun readQuizList(file: File): List<SavedQuiz> {
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { i -> jsonToQuiz(arr.optJSONObject(i)) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeQuizList(file: File, quizzes: List<SavedQuiz>) {
        val arr = JSONArray()
        quizzes.forEach { arr.put(quizToJson(it)) }
        file.writeText(arr.toString())
    }

    private fun quizToJson(quiz: SavedQuiz): JSONObject {
        val qArr = JSONArray()
        quiz.questions.forEach { q ->
            qArr.put(
                JSONObject().apply {
                    put("id", q.id)
                    put("type", q.type)
                    put("topic", q.topic)
                    put("prompt", q.prompt)
                    put("options", JSONArray(q.options))
                    put("correctAnswer", q.correctAnswer)
                    put("acceptedAnswers", JSONArray(q.acceptedAnswers))
                    put("matchingLeft", JSONArray(q.matchingLeft))
                    put("matchingRight", JSONArray(q.matchingRight))
                    put("explanation", q.explanation)
                }
            )
        }
        return JSONObject().apply {
            put("id", quiz.id.ifBlank { "offline_${System.currentTimeMillis()}" })
            put("userId", quiz.userId)
            put("title", quiz.title)
            put("subject", quiz.subject)
            put("sourceType", quiz.sourceType)
            put("difficulty", quiz.difficulty)
            put("tashkeelEnabled", quiz.tashkeelEnabled)
            put("questionCount", quiz.questionCount)
            put("timerMinutes", quiz.timerMinutes)
            put("shareCode", quiz.shareCode)
            put("lastScorePercent", quiz.lastScorePercent)
            put("attemptCount", quiz.attemptCount)
            put("questions", qArr)
        }
    }

    private fun jsonToQuiz(obj: JSONObject?): SavedQuiz? {
        if (obj == null) return null
        val qArr = obj.optJSONArray("questions") ?: return null
        val questions = (0 until qArr.length()).mapNotNull { idx ->
            val qObj = qArr.optJSONObject(idx) ?: return@mapNotNull null
            QuizQuestion(
                id = qObj.optString("id", "q_${idx + 1}"),
                type = qObj.optString("type", "MCQ"),
                topic = qObj.optString("topic", "عام"),
                prompt = qObj.optString("prompt", ""),
                options = jsonArrayToList(qObj.optJSONArray("options")),
                correctAnswer = qObj.optString("correctAnswer", ""),
                acceptedAnswers = jsonArrayToList(qObj.optJSONArray("acceptedAnswers")),
                matchingLeft = jsonArrayToList(qObj.optJSONArray("matchingLeft")),
                matchingRight = jsonArrayToList(qObj.optJSONArray("matchingRight")),
                explanation = qObj.optString("explanation", ""),
            )
        }
        return SavedQuiz(
            id = obj.optString("id", ""),
            userId = obj.optString("userId", ""),
            title = obj.optString("title", "اختبار محمّل"),
            subject = obj.optString("subject", "عام"),
            sourceType = obj.optString("sourceType", "TEXT"),
            difficulty = obj.optString("difficulty", "MEDIUM"),
            tashkeelEnabled = obj.optBoolean("tashkeelEnabled", true),
            questionCount = obj.optLong("questionCount", questions.size.toLong()),
            timerMinutes = obj.optLong("timerMinutes", 0L),
            shareCode = obj.optString("shareCode", ""),
            questions = questions,
            lastScorePercent = obj.optLong("lastScorePercent", 0L),
            attemptCount = obj.optLong("attemptCount", 0L),
        )
    }

    private fun jsonArrayToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            arr.optString(idx, "").takeIf { it.isNotBlank() }
        }
    }
}
