package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.QuizAttempt
import com.example.model.SavedQuiz
import com.example.model.UserProfileStats
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.CorrectGreen
import com.example.ui.theme.TutorAvatar
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WrongRed
import com.example.util.ArabicTextUtils
import com.example.viewmodel.UiState

@Composable
fun ProgressScreen(
    userName: String,
    userEmail: String,
    isSignedIn: Boolean = false,
    userProfile: UserProfileStats,
    quizzesState: UiState<List<SavedQuiz>>,
    attemptsState: UiState<List<QuizAttempt>>,
    onUnlockOrEquipTheme: (AppThemeStyle) -> Unit,
    onUnlockOrEquipAvatar: (TutorAvatar) -> Unit,
    onOptionalSignIn: () -> Unit = {},
    onSignOut: () -> Unit,
) {
    val savedCount = (quizzesState as? UiState.Success)?.data?.size ?: 0
    val attempts = (attemptsState as? UiState.Success)?.data.orEmpty()
    val avgScore = if (attempts.isEmpty()) 0 else attempts.map { it.scorePercent }.average().toInt()

    val activeAvatar = TutorAvatar.fromId(userProfile.activeAvatar)
    val level = (userProfile.xp / 100L) + 1L

    val subjectAverages = attempts
        .groupBy { it.subject.trim().ifBlank { "عام" } }
        .map { (subject, list) ->
            val avg = list.map { it.scorePercent }.average().toInt().coerceIn(0, 100)
            Triple(subject, avg, list.size)
        }
        .sortedBy { it.second }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Profile Header
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = activeAvatar.emoji,
                                style = MaterialTheme.typography.headlineMedium,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userName.ifBlank { "متعلم اختبرني" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${activeAvatar.labelAr} • المستوى $level",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (isSignedIn && userEmail.isNotBlank()) {
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else if (!isSignedIn) {
                                Text(
                                    text = "وضع محلي سريع (بدون تسجيل دخول)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (isSignedIn) {
                            OutlinedButton(
                                onClick = onSignOut,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("sign_out_button"),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = "تسجيل الخروج",
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("خروج")
                            }
                        } else {
                            OutlinedButton(
                                onClick = onOptionalSignIn,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("optional_google_sync_button"),
                            ) {
                                Text("مزامنة")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RewardPill(label = "الكوينز", value = "🪙 ${userProfile.coins}", modifier = Modifier.weight(1f))
                        RewardPill(label = "الخبرة", value = "⚡ ${userProfile.xp}", modifier = Modifier.weight(1f))
                        RewardPill(label = "السلسلة", value = "🔥 ${userProfile.streakCount}", modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Core Stats
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatCard(label = "اختبار محفوظ", value = "$savedCount", modifier = Modifier.weight(1f))
                StatCard(label = "محاولة مكتملة", value = "${attempts.size}", modifier = Modifier.weight(1f))
                StatCard(label = "متوسط الدرجة", value = "$avgScore%", modifier = Modifier.weight(1f))
            }
        }

        // Progress Map (خريطة تقدمك)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("progress_map_card"),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ShowChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "خريطة تقدمك ومستواك في المواد",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }

                    if (attempts.isEmpty()) {
                        Text(
                            text = "أكمل أول اختبار لترى رسم تطور درجاتك ونقاط قوتك وضعفك في كل مادة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val chronologicalScores = attempts
                            .take(10)
                            .reversed()
                            .map { it.scorePercent.toFloat().coerceIn(0f, 100f) }

                        ScoreTrendCanvasChart(scores = chronologicalScores)

                        val weakest = subjectAverages.firstOrNull()
                        if (weakest != null) {
                            val gapToExcellent = (90 - weakest.second).coerceAtLeast(0)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (gapToExcellent == 0) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = if (gapToExcellent == 0) {
                                        "ممتاز! وصلت لمستوى الإتقان (٩٠%+) في جميع موادك الحالية."
                                    } else {
                                        "نقطة تركيزك: مادة \"${weakest.first}\" (${weakest.second}%) — فاضلك $gapToExcellent% وتصل لمستوى ممتاز!"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        subjectAverages.forEach { (subject, avg, count) ->
                            val remainingTo90 = (90 - avg).coerceAtLeast(0)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "$subject ($count محاولات)",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                    Text(
                                        text = if (remainingTo90 == 0) "$avg% • ممتاز ⭐" else "$avg% (باقي $remainingTo90% للممتاز)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (avg >= 80) CorrectGreen else if (avg >= 55) WarningAmber else WrongRed,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { avg / 100f },
                                    color = if (avg >= 80) CorrectGreen else if (avg >= 55) WarningAmber else WrongRed,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Rewards Shop (شخصيات وألوان التطبيق)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rewards_shop_card"),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "متجر الجوائز والألوان",
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                        Text(
                            text = "🪙 ${userProfile.coins}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Text(
                        text = "الشخصيات التعليمية",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(TutorAvatar.entries) { avatar ->
                            val isUnlocked = avatar.id in userProfile.unlockedAvatars
                            val isEquipped = avatar.id == userProfile.activeAvatar
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isEquipped) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                },
                                border = if (isEquipped) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .width(126.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onUnlockOrEquipAvatar(avatar) }
                                    .testTag("avatar_item_${avatar.id}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(text = avatar.emoji, style = MaterialTheme.typography.headlineMedium)
                                    Text(
                                        text = avatar.labelAr,
                                        style = MaterialTheme.typography.labelMedium,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (isEquipped) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("مفعّل", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        } else if (isUnlocked) {
                                            Text("مفتوح • اختر", style = MaterialTheme.typography.labelSmall, color = CorrectGreen)
                                        } else {
                                            Icon(
                                                Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(13.dp),
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text("🪙 ${avatar.costCoins}", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ألوان وثيمات التطبيق",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(AppThemeStyle.entries) { theme ->
                            val isUnlocked = theme.id in userProfile.unlockedThemes
                            val isEquipped = theme.id == userProfile.activeTheme
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isEquipped) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                },
                                border = if (isEquipped) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .width(136.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onUnlockOrEquipTheme(theme) }
                                    .testTag("theme_item_${theme.id}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(theme.lightPrimary)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(theme.lightSecondary)
                                        )
                                    }
                                    Text(
                                        text = theme.labelAr,
                                        style = MaterialTheme.typography.labelMedium,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = when {
                                            isEquipped -> "مفعّل ✓"
                                            isUnlocked -> "مفتوح • تفعيل"
                                            else -> "🪙 ${theme.costCoins}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when {
                                            isEquipped -> MaterialTheme.colorScheme.primary
                                            isUnlocked -> CorrectGreen
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "سجل النتائج والمحاولات",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        when (attemptsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item {
                    Text(
                        text = attemptsState.message,
                        color = WrongRed,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            is UiState.Success -> {
                if (attempts.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "لم تكمل أي اختبار بعد. أنشئ اختباراً أو افتح اختباراً من مكتبتك لتظهر نتائجك هنا.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp),
                            )
                        }
                    }
                } else {
                    items(attempts, key = { it.id }) { attempt ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = attempt.quizTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = attempt.subject,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "• ${attempt.correctCount}/${attempt.totalQuestions}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Icon(
                                            Icons.Rounded.Timer,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = ArabicTextUtils.formatDurationMmSs(attempt.elapsedSeconds),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = "${attempt.scorePercent}%",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreTrendCanvasChart(scores: List<Float>) {
    val lineColor = MaterialTheme.colorScheme.primary
    val goalColor = CorrectGreen
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val pointCenterColor = MaterialTheme.colorScheme.surface

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "منحنى تطور آخر ${scores.size} اختبارات",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "الهدف: ٩٠% (ممتاز)",
                style = MaterialTheme.typography.labelSmall,
                color = goalColor,
            )
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 16.dp)
            ) {
                val w = size.width
                val h = size.height

                // Horizontal guide lines at 0%, 50%, 90%
                listOf(0.5f, 1.0f).forEach { frac ->
                    val y = h * (1f - frac)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                // 90% Target dashed threshold
                val goalY = h * (1f - 0.90f)
                drawLine(
                    color = goalColor.copy(alpha = 0.7f),
                    start = Offset(0f, goalY),
                    end = Offset(w, goalY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                )

                if (scores.size == 1) {
                    val y = h * (1f - (scores.first() / 100f))
                    drawCircle(color = lineColor, radius = 6.dp.toPx(), center = Offset(w / 2f, y))
                    drawCircle(color = pointCenterColor, radius = 2.5.dp.toPx(), center = Offset(w / 2f, y))
                } else {
                    val stepX = w / (scores.size - 1).coerceAtLeast(1)
                    val path = Path()
                    val points = scores.mapIndexed { idx, score ->
                        Offset(
                            x = idx * stepX,
                            y = h * (1f - (score / 100f)),
                        )
                    }
                    points.forEachIndexed { idx, pt ->
                        if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                    }
                    drawPath(
                        path = path,
                        color = lineColor,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                    )
                    points.forEach { pt ->
                        drawCircle(color = lineColor, radius = 5.dp.toPx(), center = pt)
                        drawCircle(color = pointCenterColor, radius = 2.dp.toPx(), center = pt)
                    }
                }
            }
        }
    }
}

@Composable
private fun RewardPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
