package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.model.QuestionResult
import com.example.model.QuestionType
import com.example.model.QuizQuestion
import com.example.model.UserAnswer
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

data class PdfAttachment(
    val uri: Uri,
    val displayName: String,
    val pageCount: Int,
    val sizeBytes: Long,
    val previewBitmap: Bitmap?,
)

object ArabicTextUtils {
    private val diacriticsRegex = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]")
    private val whitespaceRegex = Regex("\\s+")

    fun normalizeForComparison(input: String): String {
        return input
            .trim()
            .replace(diacriticsRegex, "")
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
            .replace("ٱ", "ا")
            .replace("ة", "ه")
            .replace("ى", "ي")
            .replace("ؤ", "و")
            .replace("ئ", "ي")
            .replace("ـ", "")
            .replace(Regex("[.,،؛:!؟\"'()\\[\\]{}]"), "")
            .replace(whitespaceRegex, " ")
            .lowercase()
            .trim()
    }

    fun evaluateObjectiveQuestion(
        question: QuizQuestion,
        answer: UserAnswer?,
    ): QuestionResult {
        return when (question.questionType) {
            QuestionType.MCQ -> {
                val chosen = (answer as? UserAnswer.Choice)?.selected.orEmpty()
                val correct = question.correctAnswer
                val isMatch = chosen.isNotBlank() &&
                    normalizeForComparison(chosen) == normalizeForComparison(correct)
                QuestionResult(
                    questionId = question.id,
                    isCorrect = isMatch,
                    scoreFraction = if (isMatch) 1.0 else 0.0,
                    userDisplayAnswer = chosen.ifBlank { "لم تتم الإجابة" },
                    correctDisplayAnswer = correct,
                )
            }

            QuestionType.TRUE_FALSE -> {
                val chosenBool = (answer as? UserAnswer.TrueFalse)?.value
                val expectedBool = question.correctAnswer.trim().lowercase() in listOf("true", "صح", "صحيح", "1")
                val isMatch = chosenBool != null && chosenBool == expectedBool
                QuestionResult(
                    questionId = question.id,
                    isCorrect = isMatch,
                    scoreFraction = if (isMatch) 1.0 else 0.0,
                    userDisplayAnswer = when (chosenBool) {
                        true -> "صح"
                        false -> "غلط"
                        null -> "لم تتم الإجابة"
                    },
                    correctDisplayAnswer = if (expectedBool) "صح" else "غلط",
                )
            }

            QuestionType.FILL_BLANK -> {
                val typed = (answer as? UserAnswer.Text)?.text.orEmpty().trim()
                val normTyped = normalizeForComparison(typed)
                val validPool = (listOf(question.correctAnswer) + question.acceptedAnswers)
                    .filter { it.isNotBlank() }
                    .map { normalizeForComparison(it) }
                val isMatch = normTyped.isNotBlank() && validPool.any { it == normTyped }
                QuestionResult(
                    questionId = question.id,
                    isCorrect = isMatch,
                    scoreFraction = if (isMatch) 1.0 else 0.0,
                    userDisplayAnswer = typed.ifBlank { "لم تتم الإجابة" },
                    correctDisplayAnswer = question.correctAnswer,
                )
            }

            QuestionType.MATCHING -> {
                val pairs = (answer as? UserAnswer.Matching)?.pairs.orEmpty()
                val totalPairs = question.matchingLeft.size.coerceAtLeast(1)
                var correctPairs = 0
                for (i in question.matchingLeft.indices) {
                    if (pairs[i] == i) {
                        correctPairs++
                    }
                }
                val fraction = correctPairs.toDouble() / totalPairs.toDouble()
                val userSummary = if (pairs.isEmpty()) {
                    "لم تتم الإجابة"
                } else {
                    question.matchingLeft.mapIndexed { idx, left ->
                        val chosenRight = pairs[idx]?.let { rIdx -> question.matchingRight.getOrNull(rIdx) } ?: "—"
                        "$left ← $chosenRight"
                    }.joinToString(" | ")
                }
                val correctSummary = question.matchingLeft.mapIndexed { idx, left ->
                    val right = question.matchingRight.getOrNull(idx).orEmpty()
                    "$left ← $right"
                }.joinToString(" | ")
                QuestionResult(
                    questionId = question.id,
                    isCorrect = correctPairs == totalPairs,
                    scoreFraction = fraction,
                    userDisplayAnswer = userSummary,
                    correctDisplayAnswer = correctSummary,
                )
            }

            QuestionType.SHORT_ESSAY -> {
                val typed = (answer as? UserAnswer.Text)?.text.orEmpty().trim()
                QuestionResult(
                    questionId = question.id,
                    isCorrect = false,
                    scoreFraction = 0.0,
                    userDisplayAnswer = typed.ifBlank { "لم تتم الإجابة" },
                    correctDisplayAnswer = question.correctAnswer,
                )
            }
        }
    }

    fun extractShareCode(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return ""
        val afterSlash = trimmed.substringAfterLast("/", trimmed)
        return afterSlash.substringBefore("?").trim()
    }

    fun buildShareLink(shareCode: String): String = "https://ekhtiberni.app/quiz/$shareCode"

    fun formatDurationMmSs(totalSeconds: Long): String {
        val clamped = totalSeconds.coerceAtLeast(0L)
        val mins = clamped / 60
        val secs = clamped % 60
        return "%02d:%02d".format(mins, secs)
    }

    fun shareQuizIntent(context: Context, title: String, shareCode: String) {
        val link = buildShareLink(shareCode)
        val shareText = """
            جرّب هذا الاختبار التفاعلي على تطبيق اختبرني:
            "$title"
            
            افتح الرابط التالي أو أدخل كود الاختبار داخل التطبيق:
            الرابط: $link
            كود الاختبار: $shareCode
        """.trimIndent()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "اختبار: $title")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة الاختبار عبر"))
    }

    fun shareQuizTextIntent(context: Context, title: String, questions: List<QuizQuestion>) {
        val formattedQuestions = questions.take(20).mapIndexed { idx, q ->
            val opts = if (q.options.isNotEmpty()) {
                "\n" + q.options.mapIndexed { oIdx, o -> "  ${oIdx + 1}) $o" }.joinToString("\n")
            } else ""
            "${idx + 1}. ${q.prompt}$opts"
        }.joinToString("\n\n")
        val shareText = """
            اختبار من تطبيق اختبرني: "$title"
            
            $formattedQuestions
        """.trimIndent()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "اختبار: $title")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة الاختبار عبر"))
    }
}

object MediaUtils {
    private const val MAX_IMAGE_DIM = 1400
    private const val MAX_PDF_INLINE_BYTES = 12 * 1024 * 1024L

    fun createCameraImageUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera_images").apply { mkdirs() }
        val file = File(dir, "book_page_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }

    fun loadScaledBitmap(context: Context, uri: Uri, maxDim: Int = MAX_IMAGE_DIM): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) return null

            var sampleSize = 1
            while (max(origW / sampleSize, origH / sampleSize) > maxDim * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val rotated = rotateBitmapIfNeeded(context, uri, rawBitmap)
            val maxSide = max(rotated.width, rotated.height)
            if (maxSide <= maxDim) return rotated

            val scale = maxDim.toFloat() / maxSide.toFloat()
            val targetW = (rotated.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (rotated.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(rotated, targetW, targetH, true).also {
                if (it !== rotated) rotated.recycle()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun rotateBitmapIfNeeded(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        return try {
            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees == 0f) {
                bitmap
            } else {
                val matrix = Matrix().apply { postRotate(degrees) }
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
                    if (it !== bitmap) bitmap.recycle()
                }
            }
        } catch (_: Exception) {
            bitmap
        }
    }

    fun inspectPdf(context: Context, uri: Uri): PdfAttachment? {
        return try {
            var displayName = "document.pdf"
            var sizeBytes = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }

            var pageCount = 0
            var preview: Bitmap? = null
            val pfd: ParcelFileDescriptor? = context.contentResolver.openFileDescriptor(uri, "r")
            pfd?.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    pageCount = renderer.pageCount
                    if (pageCount > 0) {
                        renderer.openPage(0).use { page ->
                            val targetW = 600
                            val targetH = ((page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)) * targetW)
                                .roundToInt()
                                .coerceIn(200, 900)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(android.graphics.Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            preview = bmp
                        }
                    }
                }
            }

            PdfAttachment(
                uri = uri,
                displayName = displayName,
                pageCount = pageCount,
                sizeBytes = sizeBytes,
                previewBitmap = preview,
            )
        } catch (_: Exception) {
            null
        }
    }

    fun readPdfBytesIfSmall(context: Context, uri: Uri): ByteArray? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = input.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_PDF_INLINE_BYTES) return null
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            }
        } catch (_: Exception) {
            null
        }
    }

    fun renderPdfPagesAsBitmaps(context: Context, uri: Uri, maxPages: Int = 8): List<Bitmap> {
        val result = mutableListOf<Bitmap>()
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val count = renderer.pageCount.coerceAtMost(maxPages)
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val targetW = 1100
                            val targetH = ((page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)) * targetW)
                                .roundToInt()
                                .coerceIn(400, 1600)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(android.graphics.Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            result.add(bmp)
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Best effort
        }
        return result
    }
}
