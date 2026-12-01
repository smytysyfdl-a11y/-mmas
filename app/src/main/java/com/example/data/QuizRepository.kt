package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.ChallengeEntry
import com.example.model.Difficulty
import com.example.model.PlayMode
import com.example.model.QuizAttempt
import com.example.model.QuizQuestion
import com.example.model.SavedQuiz
import com.example.model.SharedQuiz
import com.example.model.SourceType
import com.example.model.UserProfileStats
import com.example.util.ArabicTextUtils
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class QuizRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfileStats> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$userId/profile/stats"
        emitAll(
            db.collection("users").document(userId).collection("profile").document("stats")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfileStats::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserProfileStats(id = "stats", userId = userId)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String): Result<Unit> {
        var docPath = "users/$userId/profile/stats"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user access rejected." }
            val ref = db.collection("users").document(uid).collection("profile").document("stats")
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "xp" to 0L,
                    "coins" to 30L, // Welcome bonus coins
                    "unlockedThemes" to listOf("ROYAL_BLUE"),
                    "unlockedAvatars" to listOf("OWL"),
                    "activeTheme" to "ROYAL_BLUE",
                    "activeAvatar" to "OWL",
                    "streakCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun awardXpAndCoins(
        userId: String,
        xpDelta: Long,
        coinsDelta: Long,
        streakDelta: Long,
    ): Result<Unit> {
        var docPath = "users/$userId/profile/stats"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user write rejected." }
            ensureUserProfile(uid)
            val ref = db.collection("users").document(uid).collection("profile").document("stats")
            docPath = ref.path
            val snap = ref.get().await()
            val current = snap.toObject(UserProfileStats::class.java) ?: UserProfileStats(userId = uid)
            val nextXp = (current.xp + xpDelta).coerceIn(0L, 10_000_000L)
            val nextCoins = (current.coins + coinsDelta).coerceIn(0L, 10_000_000L)
            val nextStreak = (current.streakCount + streakDelta).coerceIn(0L, 100_000L)
            ref.update(
                mapOf(
                    "xp" to nextXp,
                    "coins" to nextCoins,
                    "streakCount" to nextStreak,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun unlockOrEquipTheme(
        userId: String,
        themeId: String,
        costCoins: Int,
        currentProfile: UserProfileStats,
    ): Result<Unit> {
        var docPath = "users/$userId/profile/stats"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user write rejected." }
            ensureUserProfile(uid)
            val ref = db.collection("users").document(uid).collection("profile").document("stats")
            docPath = ref.path

            val alreadyUnlocked = themeId in currentProfile.unlockedThemes
            if (!alreadyUnlocked && currentProfile.coins < costCoins) {
                return Result.failure(IllegalStateException("لا توجد كوينز كافية لفتح هذا المظهر."))
            }

            val updatedThemes = if (alreadyUnlocked) {
                currentProfile.unlockedThemes
            } else {
                (currentProfile.unlockedThemes + themeId).distinct().take(20)
            }
            val nextCoins = if (alreadyUnlocked) currentProfile.coins else (currentProfile.coins - costCoins).coerceAtLeast(0L)

            ref.update(
                mapOf(
                    "coins" to nextCoins,
                    "unlockedThemes" to updatedThemes,
                    "activeTheme" to themeId.take(40),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun unlockOrEquipAvatar(
        userId: String,
        avatarId: String,
        costCoins: Int,
        currentProfile: UserProfileStats,
    ): Result<Unit> {
        var docPath = "users/$userId/profile/stats"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user write rejected." }
            ensureUserProfile(uid)
            val ref = db.collection("users").document(uid).collection("profile").document("stats")
            docPath = ref.path

            val alreadyUnlocked = avatarId in currentProfile.unlockedAvatars
            if (!alreadyUnlocked && currentProfile.coins < costCoins) {
                return Result.failure(IllegalStateException("لا توجد كوينز كافية لفتح هذه الشخصية."))
            }

            val updatedAvatars = if (alreadyUnlocked) {
                currentProfile.unlockedAvatars
            } else {
                (currentProfile.unlockedAvatars + avatarId).distinct().take(20)
            }
            val nextCoins = if (alreadyUnlocked) currentProfile.coins else (currentProfile.coins - costCoins).coerceAtLeast(0L)

            ref.update(
                mapOf(
                    "coins" to nextCoins,
                    "unlockedAvatars" to updatedAvatars,
                    "activeAvatar" to avatarId.take(40),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeQuizzes(userId: String): Flow<List<SavedQuiz>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$userId/quizzes"
        emitAll(
            db.collection("users").document(userId).collection("quizzes")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedQuiz::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAttempts(userId: String): Flow<List<QuizAttempt>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$userId/attempts"
        emitAll(
            db.collection("users").document(userId).collection("attempts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        QuizAttempt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveQuiz(
        userId: String,
        title: String,
        subject: String,
        sourceType: SourceType,
        difficulty: Difficulty,
        tashkeelEnabled: Boolean,
        timerMinutes: Int,
        questions: List<QuizQuestion>,
        shareCode: String = "",
    ): Result<SavedQuiz> {
        var docPath = "users/$userId/quizzes"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user write rejected." }
            require(questions.isNotEmpty()) { "الاختبار يجب أن يحتوي على سؤال واحد على الأقل." }

            val boundedQuestions = questions.take(30)
            val sanitizedTitle = title.trim().ifBlank { "اختبار جديد" }.take(120)
            val sanitizedSubject = subject.trim().ifBlank { "عام" }.take(60)
            val sanitizedShareCode = shareCode.trim().take(64)
            val docRef = db.collection("users").document(uid).collection("quizzes").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "title" to sanitizedTitle,
                "subject" to sanitizedSubject,
                "sourceType" to sourceType.name,
                "difficulty" to difficulty.name,
                "tashkeelEnabled" to tashkeelEnabled,
                "questionCount" to boundedQuestions.size.toLong(),
                "timerMinutes" to timerMinutes.coerceIn(0, 180).toLong(),
                "shareCode" to sanitizedShareCode,
                "questions" to boundedQuestions.map { it.toFirestoreMap() },
                "lastScorePercent" to 0L,
                "attemptCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()

            val created = SavedQuiz(
                id = docRef.id,
                userId = uid,
                title = sanitizedTitle,
                subject = sanitizedSubject,
                sourceType = sourceType.name,
                difficulty = difficulty.name,
                tashkeelEnabled = tashkeelEnabled,
                questionCount = boundedQuestions.size.toLong(),
                timerMinutes = timerMinutes.coerceIn(0, 180).toLong(),
                shareCode = sanitizedShareCode,
                questions = boundedQuestions,
                lastScorePercent = 0L,
                attemptCount = 0L,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now(),
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordAttemptAndUpdateQuiz(
        userId: String,
        quizId: String,
        quizTitle: String,
        subject: String,
        difficulty: Difficulty,
        previousAttemptCount: Long,
        playMode: PlayMode,
        scorePercent: Int,
        correctCount: Int,
        totalQuestions: Int,
        elapsedSeconds: Long,
        timedOut: Boolean,
    ): Result<Unit> {
        var docPath = "users/$userId/attempts"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user write rejected." }
            val boundedScore = scorePercent.coerceIn(0, 100).toLong()
            val boundedTotal = totalQuestions.coerceIn(1, 30).toLong()
            val boundedCorrect = correctCount.coerceIn(0, 30).toLong()
            val boundedElapsed = elapsedSeconds.coerceIn(0L, 10800L)
            val safeSubject = subject.trim().ifBlank { "عام" }.take(60)

            val attemptRef = db.collection("users").document(uid).collection("attempts").document()
            docPath = attemptRef.path
            val attemptPayload = mapOf(
                "userId" to uid,
                "quizId" to quizId.ifBlank { "temp_quiz" }.take(128),
                "quizTitle" to quizTitle.trim().ifBlank { "اختبار" }.take(120),
                "subject" to safeSubject,
                "playMode" to playMode.name,
                "difficulty" to difficulty.name,
                "scorePercent" to boundedScore,
                "correctCount" to boundedCorrect,
                "totalQuestions" to boundedTotal,
                "elapsedSeconds" to boundedElapsed,
                "timedOut" to timedOut,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            attemptRef.set(attemptPayload).await()

            if (quizId.isNotBlank() && !quizId.startsWith("offline_")) {
                val quizRef = db.collection("users").document(uid).collection("quizzes").document(quizId)
                docPath = quizRef.path
                val snap = quizRef.get().await()
                if (snap.exists()) {
                    quizRef.update(
                        mapOf(
                            "lastScorePercent" to boundedScore,
                            "attemptCount" to (previousAttemptCount + 1L).coerceAtMost(100000L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun publishShareCode(
        userId: String,
        ownerName: String,
        quiz: SavedQuiz,
    ): Result<String> {
        if (quiz.shareCode.isNotBlank()) {
            return Result.success(quiz.shareCode)
        }
        var docPath = "shared_quizzes"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user write rejected." }
            val code = generateShareCode()
            val sharedRef = db.collection("shared_quizzes").document(code)
            docPath = sharedRef.path

            val boundedQuestions = quiz.questions.take(30)
            val safeOwnerName = ownerName.trim().ifBlank { "مستخدم اختبرني" }.take(80)
            val safeTitle = quiz.title.trim().ifBlank { "اختبار مشترك" }.take(120)
            val safeSubject = quiz.subject.trim().ifBlank { "عام" }.take(60)

            val sharedPayload = mapOf(
                "ownerId" to uid,
                "ownerName" to safeOwnerName,
                "title" to safeTitle,
                "subject" to safeSubject,
                "difficulty" to quiz.difficultyEnum.name,
                "tashkeelEnabled" to quiz.tashkeelEnabled,
                "questionCount" to boundedQuestions.size.toLong().coerceIn(1L, 30L),
                "timerMinutes" to quiz.timerMinutes.coerceIn(0L, 180L),
                "questions" to boundedQuestions.map { it.toFirestoreMap() },
                "createdAt" to FieldValue.serverTimestamp(),
            )
            sharedRef.set(sharedPayload).await()

            if (quiz.id.isNotBlank()) {
                val quizRef = db.collection("users").document(uid).collection("quizzes").document(quiz.id)
                docPath = quizRef.path
                quizRef.update(
                    mapOf(
                        "shareCode" to code,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchSharedQuiz(rawCodeOrUrl: String): Result<SharedQuiz> {
        val code = ArabicTextUtils.extractShareCode(rawCodeOrUrl)
        if (code.isBlank() || !code.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
            return Result.failure(IllegalArgumentException("كود أو رابط الاختبار غير صالح."))
        }
        val docPath = "shared_quizzes/$code"
        return try {
            requireUserId()
            val snapshot = db.collection("shared_quizzes").document(code).get().await()
            if (!snapshot.exists()) {
                Result.failure(NoSuchElementException("لم يتم العثور على اختبار بهذا الكود."))
            } else {
                val shared = snapshot.toObject(
                    SharedQuiz::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return Result.failure(IllegalStateException("تعذر قراءة بيانات الاختبار المشترك."))
                Result.success(shared)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun importSharedQuiz(userId: String, sharedQuiz: SharedQuiz): Result<SavedQuiz> {
        return saveQuiz(
            userId = userId,
            title = sharedQuiz.title,
            subject = sharedQuiz.subject,
            sourceType = SourceType.SHARED,
            difficulty = sharedQuiz.difficultyEnum,
            tashkeelEnabled = sharedQuiz.tashkeelEnabled,
            timerMinutes = sharedQuiz.timerMinutes.toInt(),
            questions = sharedQuiz.questions,
            shareCode = sharedQuiz.shareCode,
        )
    }

    suspend fun submitChallengeScore(
        shareCode: String,
        userId: String,
        displayName: String,
        avatarId: String,
        scorePercent: Int,
        correctCount: Int,
        totalQuestions: Int,
        elapsedSeconds: Long,
    ): Result<Unit> {
        if (shareCode.isBlank()) return Result.success(Unit)
        var docPath = "shared_quizzes/$shareCode/leaderboard/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user leaderboard write rejected." }
            val ref = db.collection("shared_quizzes")
                .document(shareCode)
                .collection("leaderboard")
                .document(uid)
            docPath = ref.path

            val safeName = displayName.trim().ifBlank { "متسابق" }.take(80)
            val safeAvatar = avatarId.trim().ifBlank { "OWL" }.take(40)
            val boundedScore = scorePercent.coerceIn(0, 100).toLong()
            val boundedCorrect = correctCount.coerceIn(0, 30).toLong()
            val boundedTotal = totalQuestions.coerceIn(1, 30).toLong()
            val boundedElapsed = elapsedSeconds.coerceIn(0L, 10800L)

            val existingSnap = ref.get().await()
            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "avatarId" to safeAvatar,
                    "scorePercent" to boundedScore,
                    "correctCount" to boundedCorrect,
                    "totalQuestions" to boundedTotal,
                    "elapsedSeconds" to boundedElapsed,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            } else {
                val prev = existingSnap.toObject(ChallengeEntry::class.java)
                val shouldReplace = prev == null ||
                    boundedScore > prev.scorePercent ||
                    (boundedScore == prev.scorePercent && boundedElapsed < prev.elapsedSeconds)
                if (shouldReplace) {
                    ref.update(
                        mapOf(
                            "displayName" to safeName,
                            "avatarId" to safeAvatar,
                            "scorePercent" to boundedScore,
                            "correctCount" to boundedCorrect,
                            "totalQuestions" to boundedTotal,
                            "elapsedSeconds" to boundedElapsed,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeChallengeLeaderboard(shareCode: String): Flow<List<ChallengeEntry>> = flow {
        requireUserId()
        val path = "shared_quizzes/$shareCode/leaderboard"
        emitAll(
            db.collection("shared_quizzes")
                .document(shareCode)
                .collection("leaderboard")
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChallengeEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<ChallengeEntry> { it.scorePercent }
                            .thenBy { it.elapsedSeconds }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun deleteQuiz(userId: String, quizId: String): Result<Unit> {
        var docPath = "users/$userId/quizzes/$quizId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user delete rejected." }
            require(quizId.isNotBlank()) { "Quiz ID cannot be blank" }
            val ref = db.collection("users").document(uid).collection("quizzes").document(quizId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun generateShareCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val randomSuffix = (1..7).map { chars.random() }.joinToString("")
        return "EKH$randomSuffix"
    }
}
