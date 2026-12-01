package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.ChallengeEntry
import com.example.model.PlayMode
import com.example.model.SavedQuiz
import com.example.ui.theme.CorrectGreen
import com.example.ui.theme.CorrectGreenContainer
import com.example.ui.theme.TutorAvatar
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.theme.WrongRed
import com.example.ui.theme.WrongRedContainer
import com.example.util.ArabicTextUtils
import com.example.viewmodel.CompletedQuizSummary
import com.example.viewmodel.GenerationUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizResultScreen(
    quiz: SavedQuiz,
    playMode: PlayMode,
    summary: CompletedQuizSummary,
    currentUserId: String = "",
    isOfflineOnly: Boolean = false,
    remediationState: GenerationUiState = GenerationUiState.Idle,
    challengeLeaderboard: List<ChallengeEntry> = emptyList(),
    onStartRemediation: () -> Unit = {},
    onRetry: (PlayMode) -> Unit,
    onShareQuiz: () -> Unit,
    onDone: () -> Unit,
) {
    BackHandler {
        onDone()
    }

    val scoreColor = when {
        summary.scorePercent >= 80 -> CorrectGreen
        summary.scorePercent >= 50 -> WarningAmber
        else -> WrongRed
    }
    val encouragement = when {
        summary.scorePercent >= 90 -> "أداء استثنائي! إتقان رائع للمادة."
        summary.scorePercent >= 75 -> "أحسنت! مستوى ممتاز وتقدم واضح."
        summary.scorePercent >= 50 -> "جيد! راجع الشروحات أو اطلب تدريباً ذكياً على أخطائك."
        else -> "بداية جيدة للتعلّم! اقرأ شرح كل سؤال ودع التطبيق يدربك على نقط ضعفك."
    }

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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onDone,
                    modifier = Modifier.testTag("close_result_button"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "العودة")
                }
                Text(
                    text = "نتيجة الاختبار",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                if (!isOfflineOnly) {
                    OutlinedButton(
                        onClick = onShareQuiz,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("result_share_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (currentUserId.isBlank()) "مشاركة" else "تحدي بلينك")
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (summary.timedOut) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = WarningAmberContainer,
                                    modifier = Modifier.padding(bottom = 12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Rounded.TimerOff,
                                            contentDescription = null,
                                            tint = WarningAmber,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "انتهى وقت الامتحان وتم التسليم تلقائياً",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = WarningAmber,
                                        )
                                    }
                                }
                            }

                            val trackColor = MaterialTheme.colorScheme.surfaceVariant
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(144.dp),
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeWidth = 14.dp.toPx()
                                    drawArc(
                                        color = trackColor,
                                        startAngle = -90f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                                    )
                                    drawArc(
                                        color = scoreColor,
                                        startAngle = -90f,
                                        sweepAngle = (summary.scorePercent / 100f) * 360f,
                                        useCenter = false,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${summary.scorePercent}%",
                                        style = MaterialTheme.typography.displaySmall,
                                        color = scoreColor,
                                    )
                                    Text(
                                        text = "${summary.correctCount} من ${summary.totalQuestions}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = quiz.title,
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = encouragement,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "${playMode.labelAr} • الوقت المستغرق: ${ArabicTextUtils.formatDurationMmSs(summary.elapsedSeconds)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )

                            if (summary.xpEarned > 0 || summary.coinsEarned > 0) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        Text(
                                            text = "⚡ +${summary.xpEarned} XP",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                    ) {
                                        Text(
                                            text = "🪙 +${summary.coinsEarned} كوينز",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { onRetry(PlayMode.STUDY) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("وضع المذاكرة")
                                }
                                Button(
                                    onClick = { onRetry(PlayMode.EXAM) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("إعادة الامتحان")
                                }
                            }
                        }
                    }
                }

                // Adaptive AI Tutor Remediation Card
                if (!isOfflineOnly && summary.missedQuestions.isNotEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("adaptive_remediation_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Psychology,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "المدرب الذكي — ركّز على نقط ضعفك",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = "لاحظت أخطاء في هذه الجزئيات؛ أستطيع إنشاء تدريب إضافي مخصص لها حتى تتقنها تماماً:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (summary.weakTopics.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        summary.weakTopics.forEach { topic ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                            ) {
                                                Text(
                                                    text = topic,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                if (remediationState is GenerationUiState.Error) {
                                    Text(
                                        text = remediationState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WrongRed,
                                    )
                                }
                                Button(
                                    onClick = onStartRemediation,
                                    enabled = remediationState !is GenerationUiState.Generating,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("start_remediation_button"),
                                ) {
                                    if (remediationState is GenerationUiState.Generating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp,
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("جاري تجهيز التدريب الذكي...")
                                    } else {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("تدريب ذكي على نقط ضعفك (٥ أسئلة)")
                                    }
                                }
                            }
                        }
                    }
                }

                // Friend Challenge Leaderboard Card
                if (!isOfflineOnly) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("challenge_leaderboard_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.EmojiEvents,
                                            contentDescription = null,
                                            tint = WarningAmber,
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "تحدي الأصدقاء وجدول الترتيب",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    if (quiz.shareCode.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                        ) {
                                            Text(
                                                text = quiz.shareCode,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }

                                if (quiz.shareCode.isBlank()) {
                                    Text(
                                        text = if (currentUserId.isBlank()) {
                                            "شارك أسئلة هذا الاختبار مباشرة مع أصدقائك، أو اربط حساب Google من تبويب \"تقدمي\" للمنافسة في جدول الترتيب المباشر."
                                        } else {
                                            "ابعت رابط هذا الاختبار لأصدقائك وتنافسوا على أعلى درجة وأسرع وقت!"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedButton(
                                        onClick = onShareQuiz,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("start_challenge_share_button"),
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            if (currentUserId.isBlank()) "مشاركة الاختبار مع صديق"
                                            else "تحدَّ صديقك باللينك الآن"
                                        )
                                    }
                                } else if (challengeLeaderboard.isEmpty()) {
                                    Text(
                                        text = "أنت أول متسابق! شارك الكود (${quiz.shareCode}) مع أصدقائك ليظهر ترتيبكم هنا لحظياً.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    challengeLeaderboard.forEachIndexed { index, entry ->
                                        val isMe = entry.userId == currentUserId
                                        val avatarEmoji = TutorAvatar.fromId(entry.avatarId).emoji
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isMe) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = when (index) {
                                                        0 -> "🥇"
                                                        1 -> "🥈"
                                                        2 -> "🥉"
                                                        else -> "#${index + 1}"
                                                    },
                                                    style = MaterialTheme.typography.titleMedium,
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(text = avatarEmoji, style = MaterialTheme.typography.titleMedium)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = if (isMe) "${entry.displayName} (أنت)" else entry.displayName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    Text(
                                                        text = "الوقت: ${ArabicTextUtils.formatDurationMmSs(entry.elapsedSeconds)}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Text(
                                                    text = "${entry.scorePercent}%",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "مراجعة الأسئلة والشرح التفصيلي",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                itemsIndexed(quiz.questions) { idx, question ->
                    val qResult = summary.results[question.id]
                    val isRight = qResult?.isCorrect == true

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "السؤال ${idx + 1} • ${question.questionType.labelAr}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isRight) CorrectGreenContainer else WrongRedContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = if (isRight) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
                                            contentDescription = null,
                                            tint = if (isRight) CorrectGreen else WrongRed,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isRight) "صحيح" else "بحاجة لمراجعة",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isRight) CorrectGreen else WrongRed,
                                        )
                                    }
                                }
                            }

                            Text(
                                text = question.prompt,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )

                            if (qResult != null) {
                                Text(
                                    text = "إجابتك: ${qResult.userDisplayAnswer}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isRight) CorrectGreen else WrongRed,
                                )
                                if (!isRight) {
                                    Text(
                                        text = "الإجابة الصحيحة: ${qResult.correctDisplayAnswer}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CorrectGreen,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                if (!qResult.aiFeedback.isNullOrBlank()) {
                                    Text(
                                        text = "تقييم الذكاء الاصطناعي: ${qResult.aiFeedback}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }

                            ExplanationBox(
                                isCorrect = isRight,
                                explanation = question.explanation,
                            )
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
