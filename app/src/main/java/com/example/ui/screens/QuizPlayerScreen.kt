package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.PlayMode
import com.example.model.QuestionType
import com.example.model.QuizQuestion
import com.example.model.UserAnswer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.theme.WrongRed
import com.example.ui.theme.WrongRedContainer
import com.example.util.ArabicTextUtils
import com.example.viewmodel.ActiveQuizSession
import com.example.viewmodel.ExplainUiState

@Composable
fun QuizPlayerScreen(
    session: ActiveQuizSession,
    isListening: Boolean = false,
    voiceError: String? = null,
    explainState: ExplainUiState = ExplainUiState.Idle,
    isOfflineOnly: Boolean = false,
    onSelectIndex: (Int) -> Unit,
    onUpdateAnswer: (String, UserAnswer) -> Unit,
    onCheckStudyQuestion: (QuizQuestion) -> Unit,
    onToggleVoiceMode: () -> Unit = {},
    onSpeakQuestion: (QuizQuestion) -> Unit = {},
    onStartVoiceAnswer: (QuizQuestion) -> Unit = {},
    onStopVoiceAnswer: () -> Unit = {},
    onClearVoiceError: () -> Unit = {},
    onRequestExplain: (QuizQuestion) -> Unit = {},
    onDismissExplain: () -> Unit = {},
    onFinishQuiz: () -> Unit,
    onExitSession: () -> Unit,
) {
    val context = LocalContext.current
    var showExitConfirm by remember { mutableStateOf(false) }
    var permissionDeniedNote by remember { mutableStateOf<String?>(null) }

    val questions = session.quiz.questions
    val currentQuestion = questions.getOrNull(session.currentIndex)
    if (currentQuestion == null) {
        onExitSession()
        return
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = null
            onStartVoiceAnswer(currentQuestion)
        } else {
            permissionDeniedNote = "تحتاج ميزة الإجابة بالصوت إلى إذن الميكروفون."
        }
    }

    LaunchedEffect(session.currentIndex, session.isVoiceMode) {
        if (session.isVoiceMode) {
            onSpeakQuestion(currentQuestion)
        }
    }

    BackHandler {
        showExitConfirm = true
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("إنهاء الجلسة؟") },
            text = { Text("هل تريد الخروج من الاختبار الحالي والعودة إلى الشاشة الرئيسية؟") },
            confirmButton = {
                TextButton(onClick = {
                    showExitConfirm = false
                    onExitSession()
                }) {
                    Text("خروج", color = WrongRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("متابعة الاختبار")
                }
            },
        )
    }

    if (explainState !is ExplainUiState.Idle) {
        AlertDialog(
            onDismissRequest = onDismissExplain,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("اشرحلي يا اختبرني")
                }
            },
            text = {
                when (explainState) {
                    is ExplainUiState.Loading -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator()
                            Text("ثوانٍ.. أحضّر لك شرحاً مبسطاً كأنني أشرح لصديق!")
                        }
                    }

                    is ExplainUiState.Ready -> {
                        Text(
                            text = explainState.explanation,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }

                    is ExplainUiState.Error -> {
                        Text(
                            text = explainState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = WrongRed,
                        )
                    }

                    ExplainUiState.Idle -> Unit
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissExplain) {
                    Text("فهمت!")
                }
            },
        )
    }

    val isStudyMode = session.playMode == PlayMode.STUDY
    val isChecked = isStudyMode && currentQuestion.id in session.checkedQuestionIds
    val studyEval = session.studyEvaluations[currentQuestion.id]
    val isGradingThis = session.gradingQuestionId == currentQuestion.id
    val currentAnswer = session.answers[currentQuestion.id]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { showExitConfirm = true },
                    modifier = Modifier.testTag("close_quiz_button"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق الاختبار")
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.quiz.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                    )
                    Text(
                        text = "${session.playMode.labelAr} • سؤال ${session.currentIndex + 1} من ${questions.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Voice quiz mode toggle
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (session.isVoiceMode) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onToggleVoiceMode() }
                        .testTag("voice_mode_toggle"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = "تبديل الوضع الصوتي",
                            tint = if (session.isVoiceMode) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (session.isVoiceMode) "صوتي" else "صوت",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }

                if (session.totalTimerSeconds > 0L) {
                    Spacer(modifier = Modifier.width(6.dp))
                    val isLow = session.remainingSeconds <= 60L
                    val isUrgent = session.remainingSeconds <= 20L
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = when {
                            isUrgent -> WrongRedContainer
                            isLow -> WarningAmberContainer
                            else -> MaterialTheme.colorScheme.primaryContainer
                        },
                        modifier = Modifier.testTag("exam_timer_badge"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = "المؤقت",
                                tint = when {
                                    isUrgent -> WrongRed
                                    isLow -> WarningAmber
                                    else -> MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = ArabicTextUtils.formatDurationMmSs(session.remainingSeconds),
                                style = MaterialTheme.typography.labelLarge,
                                color = when {
                                    isUrgent -> WrongRed
                                    isLow -> WarningAmber
                                    else -> MaterialTheme.colorScheme.primary
                                },
                            )
                        }
                    }
                }
            }

            LinearProgressIndicator(
                progress = { (session.currentIndex + 1).toFloat() / questions.size.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp),
            )

            // Question navigator strip
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(questions) { idx, q ->
                    val answered = q.id in session.answers
                    val isCurrent = idx == session.currentIndex
                    Surface(
                        shape = CircleShape,
                        color = when {
                            isCurrent -> MaterialTheme.colorScheme.primary
                            answered -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { onSelectIndex(idx) },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
            }

            // Main Question Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Text(
                                        text = currentQuestion.questionType.labelAr,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                                Text(
                                    text = session.quiz.difficultyEnum.labelAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = { onSpeakQuestion(currentQuestion) },
                                    modifier = Modifier.testTag("speak_question_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VolumeUp,
                                        contentDescription = "نطق السؤال",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                if (!isOfflineOnly) {
                                    FilledTonalButton(
                                        onClick = { onRequestExplain(currentQuestion) },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("ask_explain_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lightbulb,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("اشرحلي", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }

                        Text(
                            text = currentQuestion.prompt,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        when (currentQuestion.questionType) {
                            QuestionType.MCQ -> McqQuestionInput(
                                question = currentQuestion,
                                selectedAnswer = (currentAnswer as? UserAnswer.Choice)?.selected,
                                isLocked = isChecked,
                                showFeedback = isChecked,
                                onSelect = { chosen ->
                                    onUpdateAnswer(currentQuestion.id, UserAnswer.Choice(chosen))
                                },
                            )

                            QuestionType.TRUE_FALSE -> TrueFalseQuestionInput(
                                question = currentQuestion,
                                selectedValue = (currentAnswer as? UserAnswer.TrueFalse)?.value,
                                isLocked = isChecked,
                                showFeedback = isChecked,
                                onSelect = { chosen ->
                                    onUpdateAnswer(currentQuestion.id, UserAnswer.TrueFalse(chosen))
                                },
                            )

                            QuestionType.FILL_BLANK -> FillBlankQuestionInput(
                                question = currentQuestion,
                                currentText = (currentAnswer as? UserAnswer.Text)?.text.orEmpty(),
                                isLocked = isChecked,
                                showFeedback = isChecked,
                                onTextChange = { text ->
                                    onUpdateAnswer(currentQuestion.id, UserAnswer.Text(text))
                                },
                            )

                            QuestionType.MATCHING -> MatchingQuestionInput(
                                question = currentQuestion,
                                shuffledRightIndices = session.shuffledMatchingOrder[currentQuestion.id]
                                    ?: currentQuestion.matchingRight.indices.toList(),
                                currentPairs = (currentAnswer as? UserAnswer.Matching)?.pairs.orEmpty(),
                                isLocked = isChecked,
                                showFeedback = isChecked,
                                onUpdatePairs = { pairs ->
                                    onUpdateAnswer(currentQuestion.id, UserAnswer.Matching(pairs))
                                },
                            )

                            QuestionType.SHORT_ESSAY -> ShortEssayQuestionInput(
                                question = currentQuestion,
                                currentText = (currentAnswer as? UserAnswer.Text)?.text.orEmpty(),
                                isLocked = isChecked || isGradingThis,
                                showFeedback = isChecked,
                                evaluation = studyEval,
                                onTextChange = { text ->
                                    onUpdateAnswer(currentQuestion.id, UserAnswer.Text(text))
                                },
                            )
                        }

                        // Voice answer control
                        if (!isChecked && currentQuestion.questionType != QuestionType.MATCHING) {
                            OutlinedButton(
                                onClick = {
                                    onClearVoiceError()
                                    if (isListening) {
                                        onStopVoiceAnswer()
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            onStartVoiceAnswer(currentQuestion)
                                        } else {
                                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = if (isListening) {
                                    ButtonDefaults.outlinedButtonColors(
                                        containerColor = WrongRedContainer,
                                        contentColor = WrongRed,
                                    )
                                } else {
                                    ButtonDefaults.outlinedButtonColors()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("voice_answer_button"),
                            ) {
                                Icon(
                                    imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = null,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isListening) "أسمعك الآن... اضغط للإيقاف" else "جاوب بصوتك",
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            val shownVoiceMsg = permissionDeniedNote ?: voiceError
                            if (!shownVoiceMsg.isNullOrBlank()) {
                                Text(
                                    text = shownVoiceMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WrongRed,
                                )
                            }
                        }
                    }
                }

                // Study mode immediate check button & explanation
                if (isStudyMode && !isChecked) {
                    Button(
                        onClick = { onCheckStudyQuestion(currentQuestion) },
                        enabled = !isGradingThis && currentAnswer != null,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("study_check_button"),
                    ) {
                        if (isGradingThis) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("جاري تقييم إجابتك بالذكاء الاصطناعي...")
                        } else {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("تحقق من الإجابة واعرض الشرح")
                        }
                    }
                }

                AnimatedVisibility(visible = isChecked) {
                    ExplanationBox(
                        isCorrect = studyEval?.isCorrect,
                        explanation = currentQuestion.explanation,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // Bottom Navigation Controls
            Surface(
                tonalElevation = 3.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { onSelectIndex(session.currentIndex - 1) },
                        enabled = session.currentIndex > 0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("السابق")
                    }

                    val isLast = session.currentIndex == questions.lastIndex
                    if (!isLast) {
                        Button(
                            onClick = { onSelectIndex(session.currentIndex + 1) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("next_question_button"),
                        ) {
                            Text("السؤال التالي")
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                        }
                    } else {
                        Button(
                            onClick = onFinishQuiz,
                            enabled = !session.isSubmitting,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("finish_quiz_button"),
                        ) {
                            if (session.isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جاري حساب النتيجة...")
                            } else {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isStudyMode) "إنهاء المذاكرة" else "تسليم الامتحان")
                            }
                        }
                    }
                }
            }
        }
    }
}
