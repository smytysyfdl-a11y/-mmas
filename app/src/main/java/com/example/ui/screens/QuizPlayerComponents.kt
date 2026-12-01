package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.model.QuestionResult
import com.example.model.QuizQuestion
import com.example.model.UserAnswer
import com.example.ui.theme.CorrectGreen
import com.example.ui.theme.CorrectGreenContainer
import com.example.ui.theme.WrongRed
import com.example.ui.theme.WrongRedContainer

private val ArabicOptionLetters = listOf("أ", "ب", "ج", "د", "هـ", "و")
private val PairBadgeColors = listOf(
    Color(0xFF0D6E5C),
    Color(0xFFD97706),
    Color(0xFF2E5A88),
    Color(0xFF8B3A62),
    Color(0xFF4C6B22),
    Color(0xFF6D4C41),
)

@Composable
fun McqQuestionInput(
    question: QuizQuestion,
    selectedAnswer: String?,
    isLocked: Boolean,
    showFeedback: Boolean,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        question.options.forEachIndexed { idx, option ->
            val isSelected = selectedAnswer == option
            val isCorrectOption = option == question.correctAnswer
            val borderColor = when {
                showFeedback && isCorrectOption -> CorrectGreen
                showFeedback && isSelected && !isCorrectOption -> WrongRed
                isSelected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            }
            val bgColor = when {
                showFeedback && isCorrectOption -> CorrectGreenContainer.copy(alpha = 0.65f)
                showFeedback && isSelected && !isCorrectOption -> WrongRedContainer.copy(alpha = 0.65f)
                isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.surface
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = bgColor,
                border = BorderStroke(if (isSelected || (showFeedback && isCorrectOption)) 2.dp else 1.dp, borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = !isLocked) { onSelect(option) }
                    .testTag("mcq_option_$idx"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    showFeedback && isCorrectOption -> CorrectGreen
                                    showFeedback && isSelected && !isCorrectOption -> WrongRed
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = ArabicOptionLetters.getOrElse(idx) { "${idx + 1}" },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected || (showFeedback && isCorrectOption)) {
                                Color.White
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = option,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (showFeedback && isCorrectOption) {
                        Icon(Icons.Rounded.Check, contentDescription = "صحيح", tint = CorrectGreen)
                    } else if (showFeedback && isSelected) {
                        Icon(Icons.Rounded.Close, contentDescription = "خطأ", tint = WrongRed)
                    }
                }
            }
        }
    }
}

@Composable
fun TrueFalseQuestionInput(
    question: QuizQuestion,
    selectedValue: Boolean?,
    isLocked: Boolean,
    showFeedback: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    val expectedBool = question.correctAnswer.trim().lowercase() in listOf("true", "صح", "صحيح", "1")

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        listOf(true to "صح", false to "غلط").forEach { (value, label) ->
            val isSelected = selectedValue == value
            val isRightChoice = value == expectedBool
            val borderColor = when {
                showFeedback && isRightChoice -> CorrectGreen
                showFeedback && isSelected && !isRightChoice -> WrongRed
                isSelected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            }
            val bgColor = when {
                showFeedback && isRightChoice -> CorrectGreenContainer.copy(alpha = 0.7f)
                showFeedback && isSelected && !isRightChoice -> WrongRedContainer.copy(alpha = 0.7f)
                isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                else -> MaterialTheme.colorScheme.surface
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = bgColor,
                border = BorderStroke(if (isSelected || (showFeedback && isRightChoice)) 2.dp else 1.dp, borderColor),
                modifier = Modifier
                    .weight(1f)
                    .height(88.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(enabled = !isLocked) { onSelect(value) }
                    .testTag(if (value) "tf_true_button" else "tf_false_button"),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = if (value) Icons.Rounded.Check else Icons.Rounded.Close,
                        contentDescription = label,
                        tint = if (value) CorrectGreen else WrongRed,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
fun FillBlankQuestionInput(
    question: QuizQuestion,
    currentText: String,
    isLocked: Boolean,
    showFeedback: Boolean,
    onTextChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val annotatedPrompt = buildAnnotatedString {
            val parts = question.prompt.split("______")
            parts.forEachIndexed { idx, part ->
                append(part)
                if (idx < parts.lastIndex) {
                    withStyle(
                        SpanStyle(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    ) {
                        append(if (currentText.isNotBlank()) " [ $currentText ] " else " [ ______ ] ")
                    }
                }
            }
        }
        if (question.prompt.contains("______")) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = annotatedPrompt,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        OutlinedTextField(
            value = currentText,
            onValueChange = { if (!isLocked) onTextChange(it) },
            enabled = !isLocked,
            label = { Text("اكتب الكلمة أو العبارة المناسبة") },
            placeholder = { Text("أدخل إجابتك هنا...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("fill_blank_input"),
        )

        if (showFeedback) {
            Text(
                text = "الإجابة الصحيحة: ${question.correctAnswer}",
                style = MaterialTheme.typography.titleSmall,
                color = CorrectGreen,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun MatchingQuestionInput(
    question: QuizQuestion,
    shuffledRightIndices: List<Int>,
    currentPairs: Map<Int, Int>,
    isLocked: Boolean,
    showFeedback: Boolean,
    onUpdatePairs: (Map<Int, Int>) -> Unit,
) {
    var selectedLeftIdx by remember(question.id) { mutableStateOf<Int?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "اضغط على عنصر من العمود الأول ثم اختر ما يناسبه من العمود الثاني (اضغط على العنصر المرتبط لإلغاء الربط):",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Column A (Left prompts)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "العمود الأول",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                question.matchingLeft.forEachIndexed { leftIdx, leftText ->
                    val pairedRightIdx = currentPairs[leftIdx]
                    val isActiveSelection = selectedLeftIdx == leftIdx
                    val pairColor = PairBadgeColors[leftIdx % PairBadgeColors.size]
                    val isRightMatch = showFeedback && pairedRightIdx == leftIdx

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            showFeedback && isRightMatch -> CorrectGreenContainer.copy(alpha = 0.7f)
                            showFeedback && pairedRightIdx != null -> WrongRedContainer.copy(alpha = 0.7f)
                            isActiveSelection -> MaterialTheme.colorScheme.primaryContainer
                            pairedRightIdx != null -> pairColor.copy(alpha = 0.12f)
                            else -> MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (isActiveSelection || pairedRightIdx != null) 2.dp else 1.dp,
                            color = when {
                                showFeedback && isRightMatch -> CorrectGreen
                                showFeedback && pairedRightIdx != null -> WrongRed
                                isActiveSelection -> MaterialTheme.colorScheme.primary
                                pairedRightIdx != null -> pairColor
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !isLocked) {
                                if (pairedRightIdx != null && !isActiveSelection) {
                                    onUpdatePairs(currentPairs - leftIdx)
                                } else {
                                    selectedLeftIdx = if (isActiveSelection) null else leftIdx
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(pairColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${leftIdx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = leftText,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Column B (Shuffled matches)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "العمود الثاني",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                )
                shuffledRightIndices.forEach { originalRightIdx ->
                    val rightText = question.matchingRight.getOrNull(originalRightIdx).orEmpty()
                    val linkedLeftIdx = currentPairs.entries.firstOrNull { it.value == originalRightIdx }?.key
                    val pairColor = linkedLeftIdx?.let { PairBadgeColors[it % PairBadgeColors.size] }
                    val isRightMatch = showFeedback && linkedLeftIdx == originalRightIdx

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            showFeedback && isRightMatch -> CorrectGreenContainer.copy(alpha = 0.7f)
                            showFeedback && linkedLeftIdx != null -> WrongRedContainer.copy(alpha = 0.7f)
                            pairColor != null -> pairColor.copy(alpha = 0.12f)
                            else -> MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (pairColor != null) 2.dp else 1.dp,
                            color = when {
                                showFeedback && isRightMatch -> CorrectGreen
                                showFeedback && linkedLeftIdx != null -> WrongRed
                                pairColor != null -> pairColor
                                selectedLeftIdx != null -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !isLocked) {
                                val targetLeft = selectedLeftIdx
                                if (targetLeft != null) {
                                    // Remove any previous mapping to this right item, then map targetLeft -> originalRightIdx
                                    val cleaned = currentPairs.filterValues { it != originalRightIdx }
                                    onUpdatePairs(cleaned + (targetLeft to originalRightIdx))
                                    selectedLeftIdx = null
                                } else if (linkedLeftIdx != null) {
                                    onUpdatePairs(currentPairs - linkedLeftIdx)
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (linkedLeftIdx != null && pairColor != null) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(pairColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "${linkedLeftIdx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = rightText,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        if (showFeedback) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CorrectGreenContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "التوصيل الصحيح:",
                        style = MaterialTheme.typography.labelLarge,
                        color = CorrectGreen,
                    )
                    question.matchingLeft.forEachIndexed { idx, left ->
                        val right = question.matchingRight.getOrNull(idx).orEmpty()
                        Text(
                            text = "${idx + 1}. $left ← $right",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ShortEssayQuestionInput(
    question: QuizQuestion,
    currentText: String,
    isLocked: Boolean,
    showFeedback: Boolean,
    evaluation: QuestionResult?,
    onTextChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = currentText,
            onValueChange = { if (!isLocked) onTextChange(it) },
            enabled = !isLocked,
            label = { Text("إجابتك المقالية القصيرة") },
            placeholder = { Text("اكتب إجابتك في سطر أو سطرين...") },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("short_essay_input"),
        )

        if (showFeedback) {
            if (!evaluation?.aiFeedback.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (evaluation?.isCorrect == true) CorrectGreenContainer.copy(alpha = 0.65f)
                    else WrongRedContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "تقييم الذكاء الاصطناعي (${((evaluation?.scoreFraction ?: 0.0) * 100).toInt()}%):",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (evaluation?.isCorrect == true) CorrectGreen else WrongRed,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = evaluation?.aiFeedback.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "الإجابة النموذجية:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = question.correctAnswer,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@Composable
fun ExplanationBox(
    isCorrect: Boolean?,
    explanation: String,
    modifier: Modifier = Modifier,
) {
    val containerColor = when (isCorrect) {
        true -> CorrectGreenContainer.copy(alpha = 0.7f)
        false -> WrongRedContainer.copy(alpha = 0.7f)
        null -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
    }
    val accentColor = when (isCorrect) {
        true -> CorrectGreen
        false -> WrongRed
        null -> MaterialTheme.colorScheme.secondary
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Rounded.Lightbulb,
                contentDescription = "شرح الإجابة",
                tint = accentColor,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = when (isCorrect) {
                        true -> "إجابة صحيحة! ليه الإجابة دي صح؟"
                        false -> "إجابة خاطئة — ليه الإجابة الصح هي كده؟"
                        null -> "توضيح الإجابة:"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
