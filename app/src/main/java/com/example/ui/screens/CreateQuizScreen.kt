package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Difficulty
import com.example.model.PlayMode
import com.example.model.QuestionType
import com.example.model.SourceType
import com.example.model.UserProfileStats
import com.example.ui.theme.TutorAvatar
import com.example.util.MediaUtils
import com.example.util.PdfAttachment
import com.example.viewmodel.GenerationUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class InputTab(val labelAr: String) {
    TEXT("نص"),
    IMAGES("صور وكاميرا"),
    PDF("ملف PDF"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateQuizScreen(
    generationState: GenerationUiState,
    userProfile: UserProfileStats = UserProfileStats(),
    onClearError: () -> Unit,
    onGenerateQuiz: (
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
    ) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(InputTab.TEXT) }
    var sourceText by remember { mutableStateOf("") }
    val selectedImages = remember { mutableStateListOf<Bitmap>() }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pdfAttachment by remember { mutableStateOf<PdfAttachment?>(null) }
    var isProcessingMedia by remember { mutableStateOf(false) }

    var difficulty by remember { mutableStateOf(Difficulty.MEDIUM) }
    var questionCount by remember { mutableIntStateOf(5) }
    var selectedTypes by remember { mutableStateOf(QuestionType.entries.toSet()) }
    var playMode by remember { mutableStateOf(PlayMode.STUDY) }
    var timerMinutes by remember { mutableIntStateOf(10) }
    var tashkeelEnabled by remember { mutableStateOf(true) }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            scope.launch {
                isProcessingMedia = true
                val bmp = withContext(Dispatchers.IO) { MediaUtils.loadScaledBitmap(context, uri) }
                if (bmp != null && selectedImages.size < 4) {
                    selectedImages.add(bmp)
                }
                isProcessingMedia = false
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isProcessingMedia = true
                val loaded = withContext(Dispatchers.IO) {
                    uris.take(4 - selectedImages.size).mapNotNull { MediaUtils.loadScaledBitmap(context, it) }
                }
                selectedImages.addAll(loaded)
                isProcessingMedia = false
            }
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingMedia = true
                val inspected = withContext(Dispatchers.IO) { MediaUtils.inspectPdf(context, uri) }
                if (inspected != null) {
                    pdfAttachment = inspected
                    localValidationError = null
                } else {
                    localValidationError = "تعذر قراءة ملف PDF المحدد."
                }
                isProcessingMedia = false
            }
        }
    }

    val isGenerating = generationState is GenerationUiState.Generating

    val activeAvatar = TutorAvatar.fromId(userProfile.activeAvatar)
    val level = (userProfile.xp / 100L) + 1L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Compact Rewards & Avatar Strip
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("create_rewards_strip"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = activeAvatar.emoji,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = activeAvatar.labelAr,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "المستوى $level",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "🪙 ${userProfile.coins}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "⚡ ${userProfile.xp} XP",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        // Hero Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_study),
                    contentDescription = "صمم اختبارك الذكي",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.86f),
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(18.dp),
                ) {
                    Text(
                        text = "أنشئ اختبارك بالذكاء الاصطناعي",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "أدخل نصاً أو صوّر صفحة كتاب أو ارفع PDF ليتم تحويله لاختبار عربي متكامل.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f),
                    )
                }
            }
        }

        // Source Selector
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            InputTab.entries.forEachIndexed { idx, tab ->
                SegmentedButton(
                    selected = selectedTab == tab,
                    onClick = {
                        selectedTab = tab
                        localValidationError = null
                    },
                    shape = SegmentedButtonDefaults.itemShape(idx, InputTab.entries.size),
                    icon = {
                        Icon(
                            imageVector = when (tab) {
                                InputTab.TEXT -> Icons.Rounded.Description
                                InputTab.IMAGES -> Icons.Rounded.Image
                                InputTab.PDF -> Icons.Rounded.PictureAsPdf
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                ) {
                    Text(tab.labelAr, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Source Input Body
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (selectedTab) {
                    InputTab.TEXT -> {
                        OutlinedTextField(
                            value = sourceText,
                            onValueChange = {
                                sourceText = it
                                localValidationError = null
                                onClearError()
                            },
                            label = { Text("الصق النص أو الملاحظات الدراسية هنا") },
                            placeholder = { Text("مثال: فقرة من كتاب العلوم، درس نحو، أو ملخص تاريخ...") },
                            minLines = 5,
                            maxLines = 9,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("source_text_input"),
                        )

                        Text(
                            text = "أو جرّب موضوعاً جاهزاً:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                "أركان الجملة الاسمية والفعلية" to "الجملة الاسمية تتكون من مبتدأ وخبر مرفوعين، مثل: العلمُ نورٌ. أما الجملة الفعلية فتبدأ بفعل ماضٍ أو مضارع أو أمر، ويتبعها الفاعل المرفوع وقد ينصب المفعول به إذا كان الفعل متعدياً.",
                                "المجموعة الشمسية" to "تتكون المجموعة الشمسية من الشمس وثمانية كواكب تدور حولها في مدارات إهليلجية. أقرب الكواكب إلى الشمس عطارد ثم الزهرة فالأرض ثم المريخ، وتسمى الكواكب الصخرية، تليها الكواكب العملاقة كالمشتري وزحل وأورانوس ونبتون.",
                                "الحضارة الأندلسية" to "شهدت الأندلس ازدهاراً علمياً وثقافياً كبيراً في قرطبة وغرناطة وطليطلة، حيث برع علماء مثل ابن رشد وابن حزم والزهراوي في الطب والفلسفة والفلك والعمارة، ونُقلت مؤلفاتهم إلى أوروبا.",
                            ).forEach { (chipTitle, sampleBody) ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            sourceText = sampleBody
                                            localValidationError = null
                                        },
                                ) {
                                    Text(
                                        text = chipTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }

                    InputTab.IMAGES -> {
                        Text(
                            text = "صوّر صفحة الكتاب أو اختر صوراً من معرض الصور (حتى ٤ صور):",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val uri = MediaUtils.createCameraImageUri(context)
                                    pendingCameraUri = uri
                                    takePictureLauncher.launch(uri)
                                },
                                enabled = selectedImages.size < 4 && !isProcessingMedia,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("camera_capture_button"),
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تصوير صفحة")
                            }
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = selectedImages.size < 4 && !isProcessingMedia,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("gallery_picker_button"),
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("من المعرض")
                            }
                        }

                        if (isProcessingMedia) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جاري تجهيز الصورة...", style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        if (selectedImages.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                itemsIndexed(selectedImages) { idx, bmp ->
                                    Box(modifier = Modifier.size(104.dp)) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "صفحة مرفقة ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(14.dp))
                                                .border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outline,
                                                    RoundedCornerShape(14.dp),
                                                ),
                                        )
                                        IconButton(
                                            onClick = { selectedImages.removeAt(idx) },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)),
                                        ) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "إزالة الصورة",
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    InputTab.PDF -> {
                        Text(
                            text = "ارفع ملف PDF (ملخص أو فصل كتاب) وسيقرأه الذكاء الاصطناعي ويصنع منه اختباراً:",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedButton(
                            onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                            enabled = !isProcessingMedia,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("pdf_picker_button"),
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (pdfAttachment == null) "اختيار ملف PDF" else "تغيير ملف PDF")
                        }

                        val currentPdf = pdfAttachment
                        if (currentPdf != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    currentPdf.previewBitmap?.let { preview ->
                                        Image(
                                            bitmap = preview.asImageBitmap(),
                                            contentDescription = "معاينة الصفحة الأولى",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(56.dp, 74.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = currentPdf.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                        )
                                        Text(
                                            text = "${currentPdf.pageCount} صفحات",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { pdfAttachment = null }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "إزالة الملف")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quiz Settings Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "إعدادات الاختبار",
                    style = MaterialTheme.typography.titleLarge,
                )

                // Difficulty
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "مستوى الصعوبة",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Difficulty.entries.forEach { level ->
                            FilterChip(
                                selected = difficulty == level,
                                onClick = { difficulty = level },
                                label = { Text(level.labelAr) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Question count
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "عدد الأسئلة",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(5, 10, 20).forEach { count ->
                            FilterChip(
                                selected = questionCount == count,
                                onClick = {
                                    questionCount = count
                                    timerMinutes = when (count) {
                                        5 -> 5
                                        10 -> 10
                                        else -> 20
                                    }
                                },
                                label = { Text("$count أسئلة") },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Question types
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "أنواع الأسئلة المطلوبة",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        QuestionType.entries.forEach { qType ->
                            val isSelected = qType in selectedTypes
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedTypes = if (isSelected && selectedTypes.size > 1) {
                                        selectedTypes - qType
                                    } else {
                                        selectedTypes + qType
                                    }
                                },
                                label = { Text(qType.labelAr) },
                            )
                        }
                    }
                }

                // Play Mode
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "وضع اللعب",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PlayMode.entries.forEach { mode ->
                            val active = playMode == mode
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (active) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { playMode = mode },
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = mode.labelAr,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = mode.subtitleAr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                // Exam Timer (for Exam mode)
                if (playMode == PlayMode.EXAM) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "مؤقت الامتحان (يقفل ويحسب الدرجة تلقائياً عند انتهاء الوقت)",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(0 to "بدون مؤقت", 5 to "٥ دقائق", 10 to "١٠ دقائق", 15 to "١٥ دقيقة", 30 to "٣٠ دقيقة")
                                .forEach { (mins, label) ->
                                    FilterChip(
                                        selected = timerMinutes == mins,
                                        onClick = { timerMinutes = mins },
                                        label = { Text(label) },
                                    )
                                }
                        }
                    }
                }

                // Arabic Tashkeel switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "دعم التشكيل العربي",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "ضبط الكلمات بالحركات (الفتحة والضمة والكسرة) لقراءة عربية دقيقة",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = tashkeelEnabled,
                        onCheckedChange = { tashkeelEnabled = it },
                        modifier = Modifier.testTag("tashkeel_switch"),
                    )
                }
            }
        }

        val activeError = localValidationError ?: (generationState as? GenerationUiState.Error)?.message
        if (activeError != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = activeError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }

        Button(
            onClick = {
                localValidationError = null
                onClearError()
                when (selectedTab) {
                    InputTab.TEXT -> {
                        if (sourceText.trim().length < 15) {
                            localValidationError = "اكتب أو الصق نصاً لا يقل عن جملتين لإنشاء اختبار مفيد."
                            return@Button
                        }
                        onGenerateQuiz(
                            sourceText.trim(),
                            emptyList(),
                            null,
                            SourceType.TEXT,
                            questionCount,
                            difficulty,
                            selectedTypes,
                            playMode,
                            timerMinutes,
                            tashkeelEnabled,
                        )
                    }

                    InputTab.IMAGES -> {
                        if (selectedImages.isEmpty()) {
                            localValidationError = "أضف صورة واحدة على الأقل من الكاميرا أو المعرض."
                            return@Button
                        }
                        onGenerateQuiz(
                            "",
                            selectedImages.toList(),
                            null,
                            SourceType.IMAGE,
                            questionCount,
                            difficulty,
                            selectedTypes,
                            playMode,
                            timerMinutes,
                            tashkeelEnabled,
                        )
                    }

                    InputTab.PDF -> {
                        val currentPdf = pdfAttachment
                        if (currentPdf == null) {
                            localValidationError = "اختر ملف PDF أولاً."
                            return@Button
                        }
                        scope.launch {
                            isProcessingMedia = true
                            val smallBytes = withContext(Dispatchers.IO) {
                                MediaUtils.readPdfBytesIfSmall(context, currentPdf.uri)
                            }
                            val fallbackPages = if (smallBytes == null) {
                                withContext(Dispatchers.IO) {
                                    MediaUtils.renderPdfPagesAsBitmaps(context, currentPdf.uri, maxPages = 8)
                                }
                            } else emptyList()
                            isProcessingMedia = false

                            if (smallBytes == null && fallbackPages.isEmpty()) {
                                localValidationError = "تعذر معالجة ملف PDF المحدد."
                                return@launch
                            }
                            onGenerateQuiz(
                                "",
                                fallbackPages,
                                smallBytes,
                                SourceType.PDF,
                                questionCount,
                                difficulty,
                                selectedTypes,
                                playMode,
                                timerMinutes,
                                tashkeelEnabled,
                            )
                        }
                    }
                }
            },
            enabled = !isGenerating && !isProcessingMedia,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("generate_quiz_button"),
        ) {
            if (isGenerating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.5.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "جاري توليد الاختبار بالذكاء الاصطناعي...",
                    style = MaterialTheme.typography.titleMedium,
                )
            } else {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "أنشئ الاختبار الآن",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
