package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.PlayMode
import com.example.model.SavedQuiz
import com.example.ui.theme.CorrectGreen
import com.example.ui.theme.WrongRed
import com.example.viewmodel.ImportUiState
import com.example.viewmodel.UiState

private enum class LibraryFilter(val labelAr: String) {
    ALL("كل الاختبارات"),
    OFFLINE("محمّل بدون نت"),
}

@Composable
fun LibraryScreen(
    quizzesState: UiState<List<SavedQuiz>>,
    offlineQuizzes: List<SavedQuiz> = emptyList(),
    downloadedQuizIds: Set<String> = emptySet(),
    importState: ImportUiState,
    onClearImportState: () -> Unit,
    onStartQuiz: (SavedQuiz, PlayMode) -> Unit,
    onToggleOfflineDownload: (SavedQuiz) -> Unit = {},
    onShareQuiz: (SavedQuiz) -> Unit,
    onDeleteQuiz: (String) -> Unit,
    onImportSharedQuiz: (String) -> Unit,
) {
    var showImportDialog by remember { mutableStateOf(false) }
    var importInput by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(LibraryFilter.ALL) }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = {
                showImportDialog = false
                onClearImportState()
            },
            title = { Text("فتح تحدي أو اختبار مشترك") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "الصق رابط التحدي الذي وصلك من صديقك أو أدخل الكود مباشرة (مثال: EKH...):",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = importInput,
                        onValueChange = { importInput = it },
                        label = { Text("الرابط أو الكود") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_code_input"),
                    )
                    if (importState is ImportUiState.Error) {
                        Text(
                            text = importState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = WrongRed,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (importInput.isNotBlank()) {
                            onImportSharedQuiz(importInput)
                        }
                    },
                    enabled = importState !is ImportUiState.Loading && importInput.isNotBlank(),
                ) {
                    if (importState is ImportUiState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("ابدأ التحدي")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showImportDialog = false
                    onClearImportState()
                }) {
                    Text("إلغاء")
                }
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "وصلك تحدي من صديق؟",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "افتح الاختبار باللينك أو الكود وادخل جدول الترتيب.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { showImportDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("open_import_dialog_button"),
                    ) {
                        Text("تحدي")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = activeFilter == LibraryFilter.ALL,
                    onClick = { activeFilter = LibraryFilter.ALL },
                    label = { Text(LibraryFilter.ALL.labelAr) },
                    modifier = Modifier.testTag("library_filter_all"),
                )
                FilterChip(
                    selected = activeFilter == LibraryFilter.OFFLINE,
                    onClick = { activeFilter = LibraryFilter.OFFLINE },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsBus,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text("${LibraryFilter.OFFLINE.labelAr} (${offlineQuizzes.size})") },
                    modifier = Modifier.testTag("library_filter_offline"),
                )
            }
        }

        if (activeFilter == LibraryFilter.OFFLINE) {
            if (offlineQuizzes.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDownload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp),
                            )
                            Text(
                                text = "لا توجد اختبارات محمّلة بعد",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "اضغط على أيقونة التحميل السحابي بجانب أي اختبار لحفظه وتشغيله في المواصلات بدون نت.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                items(offlineQuizzes, key = { "offline_${it.id}" }) { quiz ->
                    SavedQuizCard(
                        quiz = quiz,
                        isDownloaded = true,
                        onStartStudy = { onStartQuiz(quiz, PlayMode.STUDY) },
                        onStartExam = { onStartQuiz(quiz, PlayMode.EXAM) },
                        onToggleOfflineDownload = { onToggleOfflineDownload(quiz) },
                        onShare = { onShareQuiz(quiz) },
                        onDelete = { onToggleOfflineDownload(quiz) },
                    )
                }
            }
        } else {
            when (quizzesState) {
                is UiState.Loading -> {
                    if (offlineQuizzes.isNotEmpty()) {
                        items(offlineQuizzes, key = { "loading_offline_${it.id}" }) { quiz ->
                            SavedQuizCard(
                                quiz = quiz,
                                isDownloaded = true,
                                onStartStudy = { onStartQuiz(quiz, PlayMode.STUDY) },
                                onStartExam = { onStartQuiz(quiz, PlayMode.EXAM) },
                                onToggleOfflineDownload = { onToggleOfflineDownload(quiz) },
                                onShare = { onShareQuiz(quiz) },
                                onDelete = { onDeleteQuiz(quiz.id) },
                            )
                        }
                    } else {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = quizzesState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                    if (offlineQuizzes.isNotEmpty()) {
                        items(offlineQuizzes, key = { "fallback_${it.id}" }) { quiz ->
                            SavedQuizCard(
                                quiz = quiz,
                                isDownloaded = true,
                                onStartStudy = { onStartQuiz(quiz, PlayMode.STUDY) },
                                onStartExam = { onStartQuiz(quiz, PlayMode.EXAM) },
                                onToggleOfflineDownload = { onToggleOfflineDownload(quiz) },
                                onShare = { onShareQuiz(quiz) },
                                onDelete = { onDeleteQuiz(quiz.id) },
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    val quizzes = quizzesState.data
                    if (quizzes.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_empty_library),
                                        contentDescription = "مكتبة فارغة",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(170.dp)
                                            .clip(RoundedCornerShape(16.dp)),
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = "مكتبتك بانتظار أول اختبار!",
                                        style = MaterialTheme.typography.titleLarge,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "انتقل إلى تبويب \"إنشاء\" لتحويل أي نص أو صورة كتاب أو ملف PDF إلى اختبار تفاعلي محفوظ هنا.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    } else {
                        items(quizzes, key = { it.id }) { quiz ->
                            SavedQuizCard(
                                quiz = quiz,
                                isDownloaded = quiz.id in downloadedQuizIds,
                                onStartStudy = { onStartQuiz(quiz, PlayMode.STUDY) },
                                onStartExam = { onStartQuiz(quiz, PlayMode.EXAM) },
                                onToggleOfflineDownload = { onToggleOfflineDownload(quiz) },
                                onShare = { onShareQuiz(quiz) },
                                onDelete = { onDeleteQuiz(quiz.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedQuizCard(
    quiz: SavedQuiz,
    isDownloaded: Boolean,
    onStartStudy: () -> Unit,
    onStartExam: () -> Unit,
    onToggleOfflineDownload: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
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
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = quiz.subject.ifBlank { quiz.sourceTypeEnum.labelAr },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = quiz.difficultyEnum.labelAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    if (quiz.attemptCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = "آخر درجة: ${quiz.lastScorePercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = CorrectGreen,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                Row {
                    IconButton(
                        onClick = onToggleOfflineDownload,
                        modifier = Modifier.testTag("offline_download_button_${quiz.id}"),
                    ) {
                        Icon(
                            imageVector = if (isDownloaded) Icons.Rounded.CloudDone else Icons.Rounded.CloudDownload,
                            contentDescription = if (isDownloaded) "محمّل بدون نت" else "تحميل لوضع بدون نت",
                            tint = if (isDownloaded) CorrectGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onShare) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = "مشاركة وتحدي بلينك",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "حذف الاختبار",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Text(
                text = quiz.title,
                style = MaterialTheme.typography.titleLarge,
            )

            Text(
                text = "${quiz.questions.size} أسئلة • ${if (quiz.timerMinutes > 0) "مؤقت ${quiz.timerMinutes} دقيقة" else "بدون مؤقت"}${if (isDownloaded) " • متاح بدون نت" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onStartStudy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("مذاكرة")
                }
                Button(
                    onClick = onStartExam,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("امتحان")
                }
            }
        }
    }
}
