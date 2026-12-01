package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiQuizRepository
import com.example.data.OfflineQuizStore
import com.example.data.PendingOfflineAttempt
import com.example.data.QuizRepository
import com.example.model.ChallengeEntry
import com.example.model.Difficulty
import com.example.model.PlayMode
import com.example.model.QuestionResult
import com.example.model.QuestionType
import com.example.model.QuizAttempt
import com.example.model.QuizQuestion
import com.example.model.SavedQuiz
import com.example.model.SourceType
import com.example.model.UserAnswer
import com.example.model.UserProfileStats
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.TutorAvatar
import com.example.util.ArabicTextUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data object Generating : GenerationUiState
    data class Error(val message: String) : GenerationUiState
}

sealed interface ImportUiState {
    data object Idle : ImportUiState
    data object Loading : ImportUiState
    data class Error(val message: String) : ImportUiState
}

sealed interface ExplainUiState {
    data object Idle : ExplainUiState
    data class Loading(val questionPrompt: String) : ExplainUiState
    data class Ready(val questionPrompt: String, val explanation: String) : ExplainUiState
    data class Error(val questionPrompt: String, val message: String) : ExplainUiState
}

data class CompletedQuizSummary(
    val scorePercent: Int,
    val correctCount: Int,
    val totalQuestions: Int,
    val results: Map<String, QuestionResult>,
    val timedOut: Boolean,
    val elapsedSeconds: Long,
    val coinsEarned: Int = 0,
    val xpEarned: Int = 0,
    val weakTopics: List<String> = emptyList(),
    val missedQuestions: List<QuizQuestion> = emptyList(),
)

data class ActiveQuizSession(
    val quiz: SavedQuiz,
    val playMode: PlayMode,
    val currentIndex: Int = 0,
    val answers: Map<String, UserAnswer> = emptyMap(),
    val shuffledMatchingOrder: Map<String, List<Int>> = emptyMap(),
    val checkedQuestionIds: Set<String> = emptySet(),
    val studyEvaluations: Map<String, QuestionResult> = emptyMap(),
    val gradingQuestionId: String? = null,
    val remainingSeconds: Long = 0L,
    val totalTimerSeconds: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val isVoiceMode: Boolean = false,
    val isSubmitting: Boolean = false,
    val completedSummary: CompletedQuizSummary? = null,
)

sealed interface ShareEvent {
    data class Link(val title: String, val shareCode: String) : ShareEvent
    data class Text(val title: String, val questions: List<QuizQuestion>) : ShareEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class QuizViewModel(
    private val quizRepository: QuizRepository,
    private val aiRepository: AiQuizRepository,
    private val offlineStore: OfflineQuizStore,
    private val currentUserId: String?,
    private val currentUserDisplayName: String,
) : ViewModel() {

    private val isSignedIn: Boolean = !currentUserId.isNullOrBlank()

    private val _localProfile = MutableStateFlow(offlineStore.getLocalProfile())
    private val _localQuizzes = MutableStateFlow(offlineStore.getLocalQuizzes())
    private val _localAttempts = MutableStateFlow(offlineStore.getLocalAttempts())

    val userProfile: StateFlow<UserProfileStats> = if (currentUserId != null) {
        quizRepository.observeUserProfile(currentUserId)
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing user profile", error)
                emit(UserProfileStats(id = "stats", userId = currentUserId))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = _localProfile.value,
            )
    } else {
        _localProfile.asStateFlow()
    }

    val quizzesState: StateFlow<UiState<List<SavedQuiz>>> = if (currentUserId != null) {
        quizRepository.observeQuizzes(currentUserId)
            .map<List<SavedQuiz>, UiState<List<SavedQuiz>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing quizzes", rootError)
                emit(UiState.Error(rootError.message ?: "تعذر تحميل الاختبارات المحفوظة."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )
    } else {
        _localQuizzes
            .map<List<SavedQuiz>, UiState<List<SavedQuiz>>> { UiState.Success(it) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = UiState.Success(_localQuizzes.value),
            )
    }

    val attemptsState: StateFlow<UiState<List<QuizAttempt>>> = if (currentUserId != null) {
        quizRepository.observeAttempts(currentUserId)
            .map<List<QuizAttempt>, UiState<List<QuizAttempt>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing attempts", rootError)
                emit(UiState.Error(rootError.message ?: "تعذر تحميل سجل المحاولات."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )
    } else {
        _localAttempts
            .map<List<QuizAttempt>, UiState<List<QuizAttempt>>> { UiState.Success(it) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = UiState.Success(_localAttempts.value),
            )
    }

    private val _generationState = MutableStateFlow<GenerationUiState>(GenerationUiState.Idle)
    val generationState: StateFlow<GenerationUiState> = _generationState.asStateFlow()

    private val _remediationState = MutableStateFlow<GenerationUiState>(GenerationUiState.Idle)
    val remediationState: StateFlow<GenerationUiState> = _remediationState.asStateFlow()

    private val _activeSession = MutableStateFlow<ActiveQuizSession?>(null)
    val activeSession: StateFlow<ActiveQuizSession?> = _activeSession.asStateFlow()

    private val _importState = MutableStateFlow<ImportUiState>(ImportUiState.Idle)
    val importState: StateFlow<ImportUiState> = _importState.asStateFlow()

    private val _explainState = MutableStateFlow<ExplainUiState>(ExplainUiState.Idle)
    val explainState: StateFlow<ExplainUiState> = _explainState.asStateFlow()

    private val _shareEvent = MutableStateFlow<ShareEvent?>(null)
    val shareEvent: StateFlow<ShareEvent?> = _shareEvent.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _offlineQuizzes = MutableStateFlow(offlineStore.getDownloadedQuizzes())
    val offlineQuizzes: StateFlow<List<SavedQuiz>> = _offlineQuizzes.asStateFlow()

    private val _downloadedQuizIds = MutableStateFlow(offlineStore.getDownloadedIds())
    val downloadedQuizIds: StateFlow<Set<String>> = _downloadedQuizIds.asStateFlow()

    val challengeLeaderboard: StateFlow<List<ChallengeEntry>> = _activeSession
        .map { it?.quiz?.shareCode.orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { code ->
            if (code.isBlank() || currentUserId == null) {
                flowOf(emptyList())
            } else {
                quizRepository.observeChallengeLeaderboard(code)
                    .catch { err ->
                        if (err is CancellationException) throw err
                        Log.w(TAG, "Leaderboard observe failed", err)
                        emit(emptyList())
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    private var timerJob: Job? = null

    init {
        if (currentUserId != null) {
            viewModelScope.launch {
                quizRepository.ensureUserProfile(currentUserId)
                syncPendingOfflineAttempts(currentUserId)
            }
        }
    }

    private suspend fun syncPendingOfflineAttempts(uid: String) {
        val pending = offlineStore.getPendingAttempts()
        if (pending.isEmpty()) return

        var allSynced = true
        var totalXp = 0L
        var totalCoins = 0L
        var syncedCount = 0

        for (item in pending) {
            val res = quizRepository.recordAttemptAndUpdateQuiz(
                userId = uid,
                quizId = item.quizId,
                quizTitle = item.quizTitle,
                subject = item.subject,
                difficulty = Difficulty.fromRaw(item.difficulty),
                previousAttemptCount = 0L,
                playMode = item.playMode,
                scorePercent = item.scorePercent,
                correctCount = item.correctCount,
                totalQuestions = item.totalQuestions,
                elapsedSeconds = item.elapsedSeconds,
                timedOut = item.timedOut,
            )
            if (res.isSuccess) {
                syncedCount++
                totalXp += (item.correctCount * 20L) + if (item.scorePercent >= 80) 30L else 10L
                totalCoins += (item.correctCount * 5L) + if (item.scorePercent >= 80) 15L else if (item.scorePercent >= 50) 5L else 0L
            } else {
                allSynced = false
                break
            }
        }

        if (totalXp > 0L || totalCoins > 0L) {
            quizRepository.awardXpAndCoins(uid, totalXp, totalCoins, syncedCount.toLong())
        }
        if (allSynced) {
            offlineStore.clearPendingAttempts()
            _bannerMessage.value = "تمت مزامنة $syncedCount محاولة من وضع بدون نت (+$totalCoins كوينز)!"
        }
    }

    fun clearBannerMessage() {
        _bannerMessage.value = null
    }

    fun clearGenerationError() {
        if (_generationState.value is GenerationUiState.Error) {
            _generationState.value = GenerationUiState.Idle
        }
    }

    fun clearImportState() {
        _importState.value = ImportUiState.Idle
    }

    fun consumeShareEvent() {
        _shareEvent.value = null
    }

    fun dismissExplanation() {
        _explainState.value = ExplainUiState.Idle
    }

    fun generateAndStartQuiz(
        sourceText: String,
        images: List<Bitmap>,
        pdfBytes: ByteArray?,
        sourceType: SourceType,
        questionCount: Int,
        difficulty: Difficulty,
        selectedTypes: Set<QuestionType>,
        playMode: PlayMode,
        timerMinutes: Int,
        tashkeelEnabled: Boolean,
    ) {
        if (_generationState.value is GenerationUiState.Generating) return

        viewModelScope.launch {
            _generationState.value = GenerationUiState.Generating
            val aiResult = aiRepository.generateQuiz(
                sourceText = sourceText,
                images = images,
                pdfBytes = pdfBytes,
                questionCount = questionCount,
                difficulty = difficulty,
                selectedTypes = selectedTypes,
                tashkeelEnabled = tashkeelEnabled,
            )

            aiResult.onFailure { err ->
                _generationState.value = GenerationUiState.Error(
                    err.message ?: "تعذر إنشاء الاختبار. حاول مرة أخرى."
                )
            }.onSuccess { payload ->
                val effectiveTimer = if (playMode == PlayMode.EXAM) timerMinutes else 0
                val quizToPlay = if (currentUserId != null) {
                    val saveResult = quizRepository.saveQuiz(
                        userId = currentUserId,
                        title = payload.title,
                        subject = payload.subject,
                        sourceType = sourceType,
                        difficulty = difficulty,
                        tashkeelEnabled = tashkeelEnabled,
                        timerMinutes = effectiveTimer,
                        questions = payload.questions,
                    )
                    saveResult.getOrElse { saveErr ->
                        Log.w(TAG, "Firestore save failed; falling back to local storage", saveErr)
                        saveLocally(
                            title = payload.title,
                            subject = payload.subject,
                            sourceType = sourceType,
                            difficulty = difficulty,
                            tashkeelEnabled = tashkeelEnabled,
                            timerMinutes = effectiveTimer,
                            questions = payload.questions,
                        )
                    }
                } else {
                    saveLocally(
                        title = payload.title,
                        subject = payload.subject,
                        sourceType = sourceType,
                        difficulty = difficulty,
                        tashkeelEnabled = tashkeelEnabled,
                        timerMinutes = effectiveTimer,
                        questions = payload.questions,
                    )
                }

                _generationState.value = GenerationUiState.Idle
                startQuizSession(quizToPlay, playMode)
            }
        }
    }

    private fun saveLocally(
        title: String,
        subject: String,
        sourceType: SourceType,
        difficulty: Difficulty,
        tashkeelEnabled: Boolean,
        timerMinutes: Int,
        questions: List<QuizQuestion>,
    ): SavedQuiz {
        val saved = offlineStore.saveLocalQuiz(
            SavedQuiz(
                id = "local_${System.currentTimeMillis()}",
                userId = "local",
                title = title,
                subject = subject,
                sourceType = sourceType.name,
                difficulty = difficulty.name,
                tashkeelEnabled = tashkeelEnabled,
                questionCount = questions.size.toLong(),
                timerMinutes = timerMinutes.toLong(),
                questions = questions,
            )
        )
        _localQuizzes.value = offlineStore.getLocalQuizzes()
        return saved
    }

    fun generateRemediationQuiz() {
        val session = _activeSession.value ?: return
        val summary = session.completedSummary ?: return
        if (summary.missedQuestions.isEmpty()) return
        if (_remediationState.value is GenerationUiState.Generating) return

        viewModelScope.launch {
            _remediationState.value = GenerationUiState.Generating
            val res = aiRepository.generateRemediationQuiz(
                subject = session.quiz.subject,
                weakTopics = summary.weakTopics,
                missedQuestions = summary.missedQuestions,
                tashkeelEnabled = session.quiz.tashkeelEnabled,
            )
            res.onFailure { err ->
                _remediationState.value = GenerationUiState.Error(
                    err.message ?: "تعذر توليد التدريب الذكي حالياً."
                )
            }.onSuccess { payload ->
                val remediationQuiz = if (currentUserId != null) {
                    quizRepository.saveQuiz(
                        userId = currentUserId,
                        title = payload.title,
                        subject = payload.subject,
                        sourceType = SourceType.TEXT,
                        difficulty = Difficulty.MEDIUM,
                        tashkeelEnabled = session.quiz.tashkeelEnabled,
                        timerMinutes = 0,
                        questions = payload.questions,
                    ).getOrElse {
                        saveLocally(
                            title = payload.title,
                            subject = payload.subject,
                            sourceType = SourceType.TEXT,
                            difficulty = Difficulty.MEDIUM,
                            tashkeelEnabled = session.quiz.tashkeelEnabled,
                            timerMinutes = 0,
                            questions = payload.questions,
                        )
                    }
                } else {
                    saveLocally(
                        title = payload.title,
                        subject = payload.subject,
                        sourceType = SourceType.TEXT,
                        difficulty = Difficulty.MEDIUM,
                        tashkeelEnabled = session.quiz.tashkeelEnabled,
                        timerMinutes = 0,
                        questions = payload.questions,
                    )
                }
                _remediationState.value = GenerationUiState.Idle
                startQuizSession(remediationQuiz, PlayMode.STUDY)
            }
        }
    }

    fun startQuizSession(quiz: SavedQuiz, playMode: PlayMode, startVoiceMode: Boolean = false) {
        timerJob?.cancel()
        _remediationState.value = GenerationUiState.Idle
        _explainState.value = ExplainUiState.Idle
        val matchingShuffles = buildMatchingShuffles(quiz.questions)
        val totalSecs = if (playMode == PlayMode.EXAM && quiz.timerMinutes > 0L) {
            quiz.timerMinutes * 60L
        } else {
            0L
        }

        _activeSession.value = ActiveQuizSession(
            quiz = quiz,
            playMode = playMode,
            currentIndex = 0,
            shuffledMatchingOrder = matchingShuffles,
            remainingSeconds = totalSecs,
            totalTimerSeconds = totalSecs,
            elapsedSeconds = 0L,
            isVoiceMode = startVoiceMode,
        )
        startSessionTicker(hasCountdown = totalSecs > 0L)
    }

    fun toggleVoiceMode() {
        _activeSession.update { session ->
            if (session == null || session.completedSummary != null) session
            else session.copy(isVoiceMode = !session.isVoiceMode)
        }
    }

    fun requestSimpleExplanation(question: QuizQuestion) {
        val session = _activeSession.value
        val revealAnswer = session?.completedSummary != null ||
            (session?.playMode == PlayMode.STUDY && question.id in session.checkedQuestionIds)

        viewModelScope.launch {
            _explainState.value = ExplainUiState.Loading(question.prompt)
            val res = aiRepository.explainQuestionSimply(question, revealAnswer = revealAnswer)
            res.onSuccess { text ->
                _explainState.value = ExplainUiState.Ready(question.prompt, text)
            }.onFailure { err ->
                _explainState.value = ExplainUiState.Error(
                    question.prompt,
                    err.message ?: "تعذر تحميل الشرح حالياً. تأكد من اتصالك بالإنترنت."
                )
            }
        }
    }

    private fun buildMatchingShuffles(questions: List<QuizQuestion>): Map<String, List<Int>> {
        val map = mutableMapOf<String, List<Int>>()
        for (q in questions) {
            if (q.questionType == QuestionType.MATCHING && q.matchingRight.isNotEmpty()) {
                val indices = q.matchingRight.indices.toMutableList()
                if (indices.size > 1) {
                    indices.shuffle()
                    if (indices == q.matchingRight.indices.toList()) {
                        indices.add(indices.removeAt(0))
                    }
                }
                map[q.id] = indices
            }
        }
        return map
    }

    private fun startSessionTicker(hasCountdown: Boolean) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val session = _activeSession.value ?: break
                if (session.completedSummary != null || session.isSubmitting) break

                val nextElapsed = session.elapsedSeconds + 1L
                if (hasCountdown) {
                    val nextRemaining = (session.remainingSeconds - 1L).coerceAtLeast(0L)
                    _activeSession.update {
                        it?.copy(
                            elapsedSeconds = nextElapsed,
                            remainingSeconds = nextRemaining,
                        )
                    }
                    if (nextRemaining == 0L) {
                        finishQuiz(timedOut = true)
                        break
                    }
                } else {
                    _activeSession.update { it?.copy(elapsedSeconds = nextElapsed) }
                }
            }
        }
    }

    fun selectQuestionIndex(index: Int) {
        _activeSession.update { session ->
            if (session == null || session.completedSummary != null) session
            else session.copy(currentIndex = index.coerceIn(0, (session.quiz.questions.size - 1).coerceAtLeast(0)))
        }
    }

    fun updateAnswer(questionId: String, answer: UserAnswer) {
        _activeSession.update { session ->
            if (session == null || session.completedSummary != null) return@update session
            if (session.playMode == PlayMode.STUDY && questionId in session.checkedQuestionIds) {
                return@update session
            }
            session.copy(answers = session.answers + (questionId to answer))
        }
    }

    fun checkStudyQuestion(question: QuizQuestion) {
        val session = _activeSession.value ?: return
        if (session.playMode != PlayMode.STUDY) return
        if (question.id in session.checkedQuestionIds) return

        val answer = session.answers[question.id]
        if (question.questionType == QuestionType.SHORT_ESSAY) {
            val studentText = (answer as? UserAnswer.Text)?.text.orEmpty().trim()
            viewModelScope.launch {
                _activeSession.update { it?.copy(gradingQuestionId = question.id) }
                val gradeRes = aiRepository.gradeShortEssay(
                    questionPrompt = question.prompt,
                    modelAnswer = question.correctAnswer,
                    studentAnswer = studentText,
                )
                val result = gradeRes.fold(
                    onSuccess = { graded ->
                        QuestionResult(
                            questionId = question.id,
                            isCorrect = graded.isCorrect,
                            scoreFraction = graded.scorePercent / 100.0,
                            userDisplayAnswer = studentText.ifBlank { "لم تتم الإجابة" },
                            correctDisplayAnswer = question.correctAnswer,
                            aiFeedback = graded.feedback,
                        )
                    },
                    onFailure = {
                        val fallbackMatch = studentText.isNotBlank() &&
                            ArabicTextUtils.normalizeForComparison(studentText).length >= 4
                        QuestionResult(
                            questionId = question.id,
                            isCorrect = fallbackMatch,
                            scoreFraction = if (fallbackMatch) 0.7 else 0.0,
                            userDisplayAnswer = studentText.ifBlank { "لم تتم الإجابة" },
                            correctDisplayAnswer = question.correctAnswer,
                            aiFeedback = "تعذر الاتصال بالمصحح الآلي حالياً؛ قارن إجابتك بالإجابة النموذجية والشرح أدناه.",
                        )
                    }
                )
                _activeSession.update { current ->
                    current?.copy(
                        gradingQuestionId = null,
                        checkedQuestionIds = current.checkedQuestionIds + question.id,
                        studyEvaluations = current.studyEvaluations + (question.id to result),
                    )
                }
            }
        } else {
            val evaluated = ArabicTextUtils.evaluateObjectiveQuestion(question, answer)
            _activeSession.update { current ->
                current?.copy(
                    checkedQuestionIds = current.checkedQuestionIds + question.id,
                    studyEvaluations = current.studyEvaluations + (question.id to evaluated),
                )
            }
        }
    }

    fun finishQuiz(timedOut: Boolean = false) {
        val session = _activeSession.value ?: return
        if (session.isSubmitting || session.completedSummary != null) return

        timerJob?.cancel()
        viewModelScope.launch {
            _activeSession.update { it?.copy(isSubmitting = true) }

            val resultsMap = mutableMapOf<String, QuestionResult>()
            var totalScoreSum = 0.0
            var fullCorrectCount = 0

            for (question in session.quiz.questions) {
                val existingStudy = session.studyEvaluations[question.id]
                val evaluated = if (existingStudy != null) {
                    existingStudy
                } else if (question.questionType == QuestionType.SHORT_ESSAY) {
                    val studentText = (session.answers[question.id] as? UserAnswer.Text)?.text.orEmpty().trim()
                    if (studentText.isBlank()) {
                        QuestionResult(
                            questionId = question.id,
                            isCorrect = false,
                            scoreFraction = 0.0,
                            userDisplayAnswer = "لم تتم الإجابة",
                            correctDisplayAnswer = question.correctAnswer,
                            aiFeedback = "لم تتم كتابة إجابة لهذا السؤال.",
                        )
                    } else {
                        aiRepository.gradeShortEssay(
                            questionPrompt = question.prompt,
                            modelAnswer = question.correctAnswer,
                            studentAnswer = studentText,
                        ).fold(
                            onSuccess = { graded ->
                                QuestionResult(
                                    questionId = question.id,
                                    isCorrect = graded.isCorrect,
                                    scoreFraction = graded.scorePercent / 100.0,
                                    userDisplayAnswer = studentText,
                                    correctDisplayAnswer = question.correctAnswer,
                                    aiFeedback = graded.feedback,
                                )
                            },
                            onFailure = {
                                QuestionResult(
                                    questionId = question.id,
                                    isCorrect = false,
                                    scoreFraction = 0.5,
                                    userDisplayAnswer = studentText,
                                    correctDisplayAnswer = question.correctAnswer,
                                    aiFeedback = "قارن إجابتك بالإجابة النموذجية والشرح.",
                                )
                            }
                        )
                    }
                } else {
                    ArabicTextUtils.evaluateObjectiveQuestion(question, session.answers[question.id])
                }

                resultsMap[question.id] = evaluated
                totalScoreSum += evaluated.scoreFraction
                if (evaluated.isCorrect) fullCorrectCount++
            }

            val totalQuestions = session.quiz.questions.size.coerceAtLeast(1)
            val scorePercent = ((totalScoreSum / totalQuestions.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)

            val missedQuestions = session.quiz.questions.filter { q ->
                resultsMap[q.id]?.isCorrect != true
            }
            val weakTopics = missedQuestions
                .map { it.topic.trim().ifBlank { session.quiz.subject } }
                .distinct()

            val coinsEarned = (fullCorrectCount * 5) + when {
                scorePercent >= 80 -> 15
                scorePercent >= 50 -> 5
                else -> 0
            }
            val xpEarned = (fullCorrectCount * 20) + if (scorePercent >= 80) 30 else 10

            val summary = CompletedQuizSummary(
                scorePercent = scorePercent,
                correctCount = fullCorrectCount,
                totalQuestions = totalQuestions,
                results = resultsMap,
                timedOut = timedOut,
                elapsedSeconds = session.elapsedSeconds,
                coinsEarned = coinsEarned,
                xpEarned = xpEarned,
                weakTopics = weakTopics,
                missedQuestions = missedQuestions,
            )

            if (currentUserId != null) {
                val recordRes = quizRepository.recordAttemptAndUpdateQuiz(
                    userId = currentUserId,
                    quizId = session.quiz.id,
                    quizTitle = session.quiz.title,
                    subject = session.quiz.subject,
                    difficulty = session.quiz.difficultyEnum,
                    previousAttemptCount = session.quiz.attemptCount,
                    playMode = session.playMode,
                    scorePercent = scorePercent,
                    correctCount = fullCorrectCount,
                    totalQuestions = totalQuestions,
                    elapsedSeconds = session.elapsedSeconds,
                    timedOut = timedOut,
                )

                if (recordRes.isFailure) {
                    offlineStore.queuePendingAttempt(
                        PendingOfflineAttempt(
                            quizId = session.quiz.id,
                            quizTitle = session.quiz.title,
                            subject = session.quiz.subject,
                            playMode = session.playMode,
                            difficulty = session.quiz.difficultyEnum.name,
                            scorePercent = scorePercent,
                            correctCount = fullCorrectCount,
                            totalQuestions = totalQuestions,
                            elapsedSeconds = session.elapsedSeconds,
                            timedOut = timedOut,
                        )
                    )
                    _bannerMessage.value = "تم حفظ نتيجتك محلياً وستُرفع للسحابة عند عودة الإنترنت."
                } else {
                    quizRepository.awardXpAndCoins(
                        userId = currentUserId,
                        xpDelta = xpEarned.toLong(),
                        coinsDelta = coinsEarned.toLong(),
                        streakDelta = 1L,
                    )
                    if (session.quiz.shareCode.isNotBlank()) {
                        quizRepository.submitChallengeScore(
                            shareCode = session.quiz.shareCode,
                            userId = currentUserId,
                            displayName = currentUserDisplayName,
                            avatarId = userProfile.value.activeAvatar,
                            scorePercent = scorePercent,
                            correctCount = fullCorrectCount,
                            totalQuestions = totalQuestions,
                            elapsedSeconds = session.elapsedSeconds,
                        )
                    }
                }
            } else {
                // Local mode (no sign-in required)
                offlineStore.saveLocalAttempt(
                    QuizAttempt(
                        id = "att_${System.currentTimeMillis()}",
                        userId = "local",
                        quizId = session.quiz.id,
                        quizTitle = session.quiz.title,
                        subject = session.quiz.subject,
                        playMode = session.playMode.name,
                        difficulty = session.quiz.difficultyEnum.name,
                        scorePercent = scorePercent.toLong(),
                        correctCount = fullCorrectCount.toLong(),
                        totalQuestions = totalQuestions.toLong(),
                        elapsedSeconds = session.elapsedSeconds,
                        timedOut = timedOut,
                    )
                )
                _localAttempts.value = offlineStore.getLocalAttempts()

                if (session.quiz.id.isNotBlank()) {
                    offlineStore.updateLocalQuizScore(session.quiz.id, scorePercent)
                    _localQuizzes.value = offlineStore.getLocalQuizzes()
                }

                val cur = _localProfile.value
                val updatedProfile = cur.copy(
                    xp = (cur.xp + xpEarned).coerceIn(0L, 10_000_000L),
                    coins = (cur.coins + coinsEarned).coerceIn(0L, 10_000_000L),
                    streakCount = (cur.streakCount + 1L).coerceIn(0L, 100_000L),
                )
                offlineStore.saveLocalProfile(updatedProfile)
                _localProfile.value = updatedProfile
            }

            _activeSession.update { current ->
                current?.copy(
                    isSubmitting = false,
                    completedSummary = summary,
                )
            }
        }
    }

    fun exitQuizSession() {
        timerJob?.cancel()
        _explainState.value = ExplainUiState.Idle
        _remediationState.value = GenerationUiState.Idle
        _activeSession.value = null
    }

    fun toggleOfflineDownload(quiz: SavedQuiz) {
        val currentIds = _downloadedQuizIds.value
        if (quiz.id in currentIds) {
            offlineStore.removeOfflineQuiz(quiz.id)
            _bannerMessage.value = "تمت إزالة \"${quiz.title}\" من تنزيلات وضع بدون نت."
        } else {
            offlineStore.saveOfflineQuiz(quiz)
            _bannerMessage.value = "تم حفظ \"${quiz.title}\" للعب بدون نت في المواصلات!"
        }
        _downloadedQuizIds.value = offlineStore.getDownloadedIds()
        _offlineQuizzes.value = offlineStore.getDownloadedQuizzes()
    }

    fun shareQuiz(quiz: SavedQuiz) {
        if (currentUserId == null) {
            _shareEvent.value = ShareEvent.Text(title = quiz.title, questions = quiz.questions)
            return
        }
        viewModelScope.launch {
            val result = quizRepository.publishShareCode(
                userId = currentUserId,
                ownerName = currentUserDisplayName,
                quiz = quiz,
            )
            result.onSuccess { code ->
                val session = _activeSession.value
                if (session != null && session.quiz.id == quiz.id) {
                    _activeSession.update { current ->
                        current?.copy(quiz = current.quiz.copy(shareCode = code))
                    }
                    val summary = session.completedSummary
                    if (summary != null) {
                        quizRepository.submitChallengeScore(
                            shareCode = code,
                            userId = currentUserId,
                            displayName = currentUserDisplayName,
                            avatarId = userProfile.value.activeAvatar,
                            scorePercent = summary.scorePercent,
                            correctCount = summary.correctCount,
                            totalQuestions = summary.totalQuestions,
                            elapsedSeconds = summary.elapsedSeconds,
                        )
                    }
                }
                _shareEvent.value = ShareEvent.Link(title = quiz.title, shareCode = code)
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "تعذر إنشاء رابط المشاركة."
            }
        }
    }

    fun importAndOpenSharedQuiz(rawCodeOrUrl: String, playMode: PlayMode = PlayMode.EXAM) {
        if (currentUserId == null) {
            _importState.value = ImportUiState.Error(
                "لفتح رابط تحدي أونلاين، اربط حساب Google اختيارياً من تبويب \"تقدمي\"."
            )
            return
        }
        viewModelScope.launch {
            _importState.value = ImportUiState.Loading
            val fetchRes = quizRepository.fetchSharedQuiz(rawCodeOrUrl)
            fetchRes.onFailure { err ->
                _importState.value = ImportUiState.Error(
                    err.message ?: "لم يتم العثور على الاختبار بهذا الرابط أو الكود."
                )
            }.onSuccess { shared ->
                val importRes = quizRepository.importSharedQuiz(currentUserId, shared)
                val quizToOpen = importRes.getOrElse {
                    SavedQuiz(
                        id = "",
                        userId = currentUserId,
                        title = shared.title,
                        subject = shared.subject,
                        sourceType = SourceType.SHARED.name,
                        difficulty = shared.difficulty,
                        tashkeelEnabled = shared.tashkeelEnabled,
                        questionCount = shared.questionCount,
                        timerMinutes = shared.timerMinutes,
                        shareCode = shared.shareCode,
                        questions = shared.questions,
                    )
                }
                _importState.value = ImportUiState.Idle
                _bannerMessage.value = "تم استيراد تحدي \"${quizToOpen.title}\" — بالتوفيق!"
                startQuizSession(quizToOpen, playMode)
            }
        }
    }

    fun unlockOrEquipTheme(theme: AppThemeStyle) {
        val currentProfile = userProfile.value
        val alreadyUnlocked = theme.id in currentProfile.unlockedThemes
        if (currentUserId == null) {
            if (!alreadyUnlocked && currentProfile.coins < theme.costCoins) {
                _bannerMessage.value = "تحتاج إلى ${theme.costCoins} كوينز لفتح هذا اللون."
                return
            }
            val updated = currentProfile.copy(
                coins = if (alreadyUnlocked) currentProfile.coins else (currentProfile.coins - theme.costCoins).coerceAtLeast(0L),
                unlockedThemes = if (alreadyUnlocked) currentProfile.unlockedThemes else (currentProfile.unlockedThemes + theme.id).distinct(),
                activeTheme = theme.id,
            )
            offlineStore.saveLocalProfile(updated)
            _localProfile.value = updated
            _bannerMessage.value = if (alreadyUnlocked) {
                "تم تفعيل مظهر ${theme.labelAr}!"
            } else {
                "مبروك! فتحت وفعلت مظهر ${theme.labelAr}!"
            }
            return
        }

        viewModelScope.launch {
            val res = quizRepository.unlockOrEquipTheme(
                userId = currentUserId,
                themeId = theme.id,
                costCoins = theme.costCoins,
                currentProfile = currentProfile,
            )
            res.onSuccess {
                _bannerMessage.value = if (alreadyUnlocked) {
                    "تم تفعيل مظهر ${theme.labelAr}!"
                } else {
                    "مبروك! فتحت وفعلت مظهر ${theme.labelAr}!"
                }
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "تحتاج كوينز إضافية لفتح هذا المظهر."
            }
        }
    }

    fun unlockOrEquipAvatar(avatar: TutorAvatar) {
        val currentProfile = userProfile.value
        val alreadyUnlocked = avatar.id in currentProfile.unlockedAvatars
        if (currentUserId == null) {
            if (!alreadyUnlocked && currentProfile.coins < avatar.costCoins) {
                _bannerMessage.value = "تحتاج إلى ${avatar.costCoins} كوينز لفتح هذه الشخصية."
                return
            }
            val updated = currentProfile.copy(
                coins = if (alreadyUnlocked) currentProfile.coins else (currentProfile.coins - avatar.costCoins).coerceAtLeast(0L),
                unlockedAvatars = if (alreadyUnlocked) currentProfile.unlockedAvatars else (currentProfile.unlockedAvatars + avatar.id).distinct(),
                activeAvatar = avatar.id,
            )
            offlineStore.saveLocalProfile(updated)
            _localProfile.value = updated
            _bannerMessage.value = if (alreadyUnlocked) {
                "تم اختيار شخصية ${avatar.labelAr} ${avatar.emoji}"
            } else {
                "مبروك! فتحت شخصية ${avatar.labelAr} ${avatar.emoji}"
            }
            return
        }

        viewModelScope.launch {
            val res = quizRepository.unlockOrEquipAvatar(
                userId = currentUserId,
                avatarId = avatar.id,
                costCoins = avatar.costCoins,
                currentProfile = currentProfile,
            )
            res.onSuccess {
                _bannerMessage.value = if (alreadyUnlocked) {
                    "تم اختيار شخصية ${avatar.labelAr} ${avatar.emoji}"
                } else {
                    "مبروك! فتحت شخصية ${avatar.labelAr} ${avatar.emoji}"
                }
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "تحتاج كوينز إضافية لفتح هذه الشخصية."
            }
        }
    }

    fun deleteQuiz(quizId: String) {
        if (currentUserId == null) {
            offlineStore.deleteLocalQuiz(quizId)
            _localQuizzes.value = offlineStore.getLocalQuizzes()
            return
        }
        viewModelScope.launch {
            quizRepository.deleteQuiz(currentUserId, quizId).onFailure { err ->
                _bannerMessage.value = err.message ?: "تعذر حذف الاختبار."
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }

    private companion object {
        const val TAG = "QuizViewModel"
    }
}
