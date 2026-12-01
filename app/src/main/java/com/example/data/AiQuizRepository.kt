package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.Difficulty
import com.example.model.EssayGradeResult
import com.example.model.GeneratedQuizPayload
import com.example.model.QuestionType
import com.example.model.QuizQuestion
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class AiQuizRepository {
    private val quizResponseSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "A concise, descriptive Arabic title for this quiz (max 8 words)"),
            "subject" to Schema.string(description = "Short Arabic subject category name (1-2 words, e.g., لغة عربية, علوم, تاريخ, جغرافيا, أحياء, فيزياء, رياضيات, برمجة)"),
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "type" to Schema.enumeration(
                            values = QuestionType.entries.map { it.name },
                            description = "Question type enum",
                        ),
                        "topic" to Schema.string(description = "Specific sub-topic or concept tested by this question (2-4 Arabic words)"),
                        "prompt" to Schema.string(description = "Question prompt in natural Arabic. For FILL_BLANK, include ______ where the missing word belongs."),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 Arabic options for MCQ; empty array for other types.",
                        ),
                        "correctAnswer" to Schema.string(description = "For MCQ: exact matching option string. For TRUE_FALSE: strictly 'true' or 'false'. For FILL_BLANK: exact expected word/phrase. For SHORT_ESSAY: concise model answer. For MATCHING: empty string."),
                        "acceptedAnswers" to Schema.array(
                            items = Schema.string(),
                            description = "Alternative valid short answers for FILL_BLANK (empty array for other types).",
                        ),
                        "matchingLeft" to Schema.array(
                            items = Schema.string(),
                            description = "For MATCHING: 3 to 4 items in column A; empty array for other types.",
                        ),
                        "matchingRight" to Schema.array(
                            items = Schema.string(),
                            description = "For MATCHING: 3 to 4 matching items in column B aligned 1-to-1 by index with matchingLeft; empty array for other types.",
                        ),
                        "explanation" to Schema.string(description = "Clear pedagogical Arabic explanation of why this answer is right and how it connects to the study material."),
                    ),
                ),
                description = "List of generated Arabic quiz questions",
            ),
        ),
    )

    private val essayGradeSchema = Schema.obj(
        properties = mapOf(
            "scorePercent" to Schema.integer(description = "Score from 0 to 100"),
            "isCorrect" to Schema.boolean(description = "True if scorePercent >= 60"),
            "feedback" to Schema.string(description = "Constructive Arabic explanation comparing the student's answer with the model answer"),
        ),
    )

    private val quizGeneratorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizResponseSchema
                temperature = 0.45f
            },
        )
    }

    private val essayGraderModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = essayGradeSchema
                temperature = 0.2f
            },
        )
    }

    private val friendlyTutorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.55f
            },
        )
    }

    suspend fun generateQuiz(
        sourceText: String,
        images: List<Bitmap>,
        pdfBytes: ByteArray?,
        questionCount: Int,
        difficulty: Difficulty,
        selectedTypes: Set<QuestionType>,
        tashkeelEnabled: Boolean,
    ): Result<GeneratedQuizPayload> {
        return try {
            val activeTypes = if (selectedTypes.isEmpty()) QuestionType.entries.toSet() else selectedTypes
            val typesInstruction = activeTypes.joinToString(", ") { "${it.name} (${it.labelAr})" }
            val difficultyInstruction = when (difficulty) {
                Difficulty.EASY -> "سهل: ركّز على المفاهيم المباشرة والحقائق الواضحة."
                Difficulty.MEDIUM -> "متوسط: اجمع بين الفهم والاستيعاب والربط بين الأفكار."
                Difficulty.HARD -> "صعب: ركّز على الاستنتاج العميق والتحليل والتمييز الدقيق."
            }
            val tashkeelInstruction = if (tashkeelEnabled) {
                "اضبط الكلمات والمصطلحات المهمة وأواخر الكلمات بالتشكيل العربي الصحيح (الفتحة والضمة والكسرة والشدة والسكون) بشكل واضح وسليم لغوياً، خاصة في أسئلة اللغة والنصوص التعليمية."
            } else {
                "اكتب الأسئلة بالعربية الفصحى السليمة الواضحة بدون تكثيف التشكيل إلا عند الضرورة لمنع اللبس."
            }

            val systemInstructions = """
                أنت خبير تربوي ومعلّم لغة عربية متخصص في إعداد الاختبارات التعليمية الاحترافية.
                المطلوب: توليد اختبار تفاعلي باللغة العربية الفصحى السليمة مباشرةً من المحتوى المرفق (نص أو صور صفحات كتاب أو ملف PDF).

                قواعد صارمة:
                1. اللغة والأسلوب: اكتب أسئلة عربية أصيلة وطبيعية تماماً — يُمنع منعاً باتاً الترجمة الحرفية الركيكة من الإنجليزية. $tashkeelInstruction
                2. التصنيف: حدد اسم المادة/المجال في حقل subject (كلمة أو كلمتين مثل: لغة عربية، علوم، تاريخ، جغرافيا، برمجة)، وحدد لكل سؤال حقل topic يصف المفهوم الفرعي بدقة.
                3. عدد الأسئلة: أنشئ بالضبط $questionCount أسئلة (لا أقل ولا أكثر) تغطي أهم أفكار المحتوى.
                4. مستوى الصعوبة: $difficultyInstruction
                5. أنواع الأسئلة المسموح بها فقط: $typesInstruction. وزّع الأسئلة بتوازن على الأنواع المختارة.
                6. مواصفات كل نوع:
                   - MCQ: ضع 4 خيارات دقيقة في options واجعل correctAnswer مطابقاً تماماً لأحد الخيارات الأربعة.
                   - TRUE_FALSE: اجعل correctAnswer يساوي "true" أو "false" فقط.
                   - FILL_BLANK: ضع الرمز ______ داخل نص السؤال (prompt) مكان الكلمة المفقودة، وضع الإجابة الدقيقة في correctAnswer وإجابات بديلة مقبولة في acceptedAnswers.
                   - MATCHING: ضع 3 إلى 4 عناصر في matchingLeft وما يقابلها بالترتيب الصحيح في matchingRight (بنفس الطول والترتيب، 0 يقابل 0، وهكذا).
                   - SHORT_ESSAY: اطرح سؤالاً مقالياً قصيراً يتطلب إجابة في سطر أو سطرين وضع الإجابة النموذجية في correctAnswer.
                7. شرح الإجابة (explanation): لكل سؤال بدون استثناء، اكتب شرحاً تعليمياً واضحاً ومبسطاً يوضح "لماذا هذه الإجابة صحيحة" استناداً إلى المحتوى حتى يفهم الطالب المعلومة ولا يحفظها فقط.
                8. إذا كانت الصورة أو الملف يحتوي على نص عربي أو أجنبي، استخرج الأفكار العلمية منه وصُغ الاختبار بالعربية الفصحى السليمة.
            """.trimIndent()

            val response = withTimeout(60_000L) {
                quizGeneratorModel.generateContent(
                    content {
                        text(systemInstructions)
                        if (sourceText.isNotBlank()) {
                            text("المحتوى النصي للدراسة:\n$sourceText")
                        }
                        images.forEach { bmp ->
                            image(bmp)
                        }
                        if (pdfBytes != null) {
                            inlineData(pdfBytes, "application/pdf")
                        }
                    }
                )
            }

            val jsonText = response.text
                ?: return Result.failure(IllegalStateException("لم يُرجِع النموذج أي بيانات. حاول مرة أخرى."))

            val parsed = parseGeneratedQuizJson(jsonText)
            if (parsed.questions.isEmpty()) {
                Result.failure(IllegalStateException("تعذر استخراج أسئلة من المحتوى المقدم. تأكد من وضوح النص أو الصورة."))
            } else {
                Result.success(parsed)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Quiz generation timed out", e)
            Result.failure(IllegalStateException("انتهى وقت التوليد (60 ثانية). جرّب تقليل عدد الأسئلة أو حجم الملف."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Quiz generation failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "حدث خطأ أثناء إنشاء الاختبار."))
        }
    }

    suspend fun generateRemediationQuiz(
        subject: String,
        weakTopics: List<String>,
        missedQuestions: List<QuizQuestion>,
        tashkeelEnabled: Boolean,
    ): Result<GeneratedQuizPayload> {
        return try {
            val topicsText = weakTopics.distinct().joinToString("، ").ifBlank { subject }
            val missedDetails = missedQuestions.take(6).joinToString("\n") { q ->
                "- الموضوع: ${q.topic} | السؤال الذي أخطأ فيه الطالب: ${q.prompt} | الإجابة الصحيحة: ${q.correctAnswer}"
            }
            val tashkeelInstruction = if (tashkeelEnabled) {
                "استخدم التشكيل العربي الواضح على الكلمات المهمة."
            } else {
                "اكتب بعربية فصحى سلسة وواضحة."
            }

            val prompt = """
                أنت مدرس خصوصي ذكي وصبور. أخطأ الطالب في الأسئلة التالية ضمن مادة ($subject)، وتحديداً في موضوعات: ($topicsText).
                الأسئلة التي أخطأ فيها:
                $missedDetails

                المطلوب: أنشئ تدريباً علاجياً ذكياً مكوّناً من 5 أسئلة جديدة ومتدرجة تركز حصرياً على هذه المفاهيم الضعيفة لدى الطالب، بصياغات وزوايا مختلفة حتى يتقنها تماماً ولا يكرر نفس الخطأ.
                نوّع بين MCQ و TRUE_FALSE و FILL_BLANK و SHORT_ESSAY.
                $tashkeelInstruction
                اكتب شرحاً مبسطاً وعميقاً في حقل explanation لكل سؤال، وضع subject = "$subject".
            """.trimIndent()

            val response = withTimeout(60_000L) {
                quizGeneratorModel.generateContent(prompt)
            }
            val jsonText = response.text ?: throw IllegalStateException("استجابة فارغة")
            val parsed = parseGeneratedQuizJson(jsonText)
            if (parsed.questions.isEmpty()) {
                Result.failure(IllegalStateException("تعذر توليد أسئلة التدريب الذكي."))
            } else {
                Result.success(
                    parsed.copy(
                        title = "تدريب ذكي: $topicsText".take(100),
                        subject = subject.ifBlank { parsed.subject },
                    )
                )
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("انتهى وقت توليد التدريب الذكي."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Remediation generation failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "تعذر إنشاء التدريب الذكي."))
        }
    }

    suspend fun explainQuestionSimply(
        question: QuizQuestion,
        revealAnswer: Boolean,
    ): Result<String> {
        return try {
            val modeRule = if (revealAnswer) {
                "المستخدم قد رأى النتيجة بالفعل، لذا اشرح له الفكرة من الجذور ولماذا الإجابة (${question.correctAnswer}) هي الصحيحة بمثال بسيط من الحياة."
            } else {
                "المستخدم ما زال يفكر في السؤال! اشرح له معنى السؤال والمفهوم العلمي وراءه بطريقة سهلة جداً وكأنك صديقه تشرح له، وأعطه تلميحاً ذكياً يساعده على الاستنتاج، لكن لا تكشف الإجابة النهائية مباشرة!"
            }

            val prompt = """
                اشرح هذا السؤال للطالب بأسلوب عربي ودود وبسيط جداً (وكأنك صديق مقرب يشرح له ببساطة دون تعقيد أكاديمي):
                السؤال: ${question.prompt}
                ${if (question.options.isNotEmpty()) "الخيارات: ${question.options.joinToString(" | ")}" else ""}
                الموضوع: ${question.topic}
                $modeRule
                اجعل الشرح مختصراً ومرتباً في 3 إلى 5 سطور واضحة.
            """.trimIndent()

            val response = withTimeout(35_000L) {
                friendlyTutorModel.generateContent(prompt)
            }
            val text = response.text?.trim()
            if (text.isNullOrBlank()) {
                Result.failure(IllegalStateException("لم يتمكن المساعد من توليد الشرح حالياً."))
            } else {
                Result.success(text)
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("انتهت مهلة الشرح. حاول مجدداً."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Simple explanation failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "تعذر تحميل الشرح."))
        }
    }

    suspend fun gradeShortEssay(
        questionPrompt: String,
        modelAnswer: String,
        studentAnswer: String,
    ): Result<EssayGradeResult> {
        if (studentAnswer.isBlank()) {
            return Result.success(
                EssayGradeResult(
                    scorePercent = 0,
                    isCorrect = false,
                    feedback = "لم تقم بكتابة إجابة لهذا السؤال. الإجابة النموذجية: $modelAnswer",
                )
            )
        }
        return try {
            val prompt = """
                قيّم إجابة الطالب التالية على سؤال مقالي قصير باللغة العربية بموضوعية وتشجيع:
                السؤال: $questionPrompt
                الإجابة النموذجية: $modelAnswer
                إجابة الطالب: $studentAnswer

                أعطِ نسبة مئوية من 0 إلى 100 (scorePercent)، واجعل isCorrect = true إذا كانت النسبة 60 فأكثر، واكتب تعليقاً تعليمياً واضحاً بالعربية يشرح ما أصاب فيه الطالب وما فاته.
            """.trimIndent()

            val response = withTimeout(30_000L) {
                essayGraderModel.generateContent(prompt)
            }
            val jsonText = response.text ?: throw IllegalStateException("استجابة فارغة من المصحح")
            val json = JSONObject(jsonText)
            val score = json.optInt("scorePercent", 0).coerceIn(0, 100)
            val isCorrect = json.optBoolean("isCorrect", score >= 60)
            val feedback = json.optString("feedback", "")
            Result.success(
                EssayGradeResult(
                    scorePercent = score,
                    isCorrect = isCorrect,
                    feedback = feedback.ifBlank { "تم التقييم بناءً على مدى مطابقة المعنى للإجابة النموذجية." },
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Essay grading failed", e)
            Result.failure(e)
        }
    }

    private fun parseGeneratedQuizJson(jsonText: String): GeneratedQuizPayload {
        val root = JSONObject(jsonText)
        val title = root.optString("title", "اختبار ذكي").trim().ifBlank { "اختبار ذكي" }.take(110)
        val subject = root.optString("subject", "عام").trim().ifBlank { "عام" }.take(50)
        val questionsArray = root.optJSONArray("questions")
        val questions = mutableListOf<QuizQuestion>()

        if (questionsArray != null) {
            for (i in 0 until questionsArray.length()) {
                val obj = questionsArray.optJSONObject(i) ?: continue
                val typeRaw = obj.optString("type", QuestionType.MCQ.name)
                val qType = QuestionType.fromRaw(typeRaw)
                val topic = obj.optString("topic", subject).trim().ifBlank { subject }.take(70)
                val prompt = obj.optString("prompt", "").trim()
                if (prompt.isBlank()) continue

                val optionsArr = obj.optJSONArray("options")
                val options = mutableListOf<String>()
                if (optionsArr != null) {
                    for (j in 0 until optionsArr.length()) {
                        val opt = optionsArr.optString(j, "").trim()
                        if (opt.isNotBlank()) options.add(opt)
                    }
                }

                val acceptedArr = obj.optJSONArray("acceptedAnswers")
                val accepted = mutableListOf<String>()
                if (acceptedArr != null) {
                    for (j in 0 until acceptedArr.length()) {
                        val a = acceptedArr.optString(j, "").trim()
                        if (a.isNotBlank()) accepted.add(a)
                    }
                }

                val leftArr = obj.optJSONArray("matchingLeft")
                val rightArr = obj.optJSONArray("matchingRight")
                val left = mutableListOf<String>()
                val right = mutableListOf<String>()
                if (leftArr != null && rightArr != null) {
                    val pairCount = minOf(leftArr.length(), rightArr.length(), 6)
                    for (j in 0 until pairCount) {
                        val l = leftArr.optString(j, "").trim()
                        val r = rightArr.optString(j, "").trim()
                        if (l.isNotBlank() && r.isNotBlank()) {
                            left.add(l)
                            right.add(r)
                        }
                    }
                }

                var correctAnswer = obj.optString("correctAnswer", "").trim()
                if (qType == QuestionType.MCQ && options.isNotEmpty() && correctAnswer !in options) {
                    correctAnswer = options.first()
                }
                if (qType == QuestionType.TRUE_FALSE) {
                    val normalized = correctAnswer.lowercase()
                    correctAnswer = if (normalized in listOf("true", "صح", "صحيح", "1")) "true" else "false"
                }

                val explanation = obj.optString("explanation", "").trim()
                    .ifBlank { "راجع الفقرة الأساسية في المادة التعليمية للتأكد من الفكرة." }

                questions.add(
                    QuizQuestion(
                        id = "q_${i + 1}",
                        type = qType.name,
                        topic = topic,
                        prompt = prompt,
                        options = options,
                        correctAnswer = correctAnswer,
                        acceptedAnswers = accepted,
                        matchingLeft = left,
                        matchingRight = right,
                        explanation = explanation,
                    )
                )
            }
        }
        return GeneratedQuizPayload(title = title, subject = subject, questions = questions)
    }

    private companion object {
        const val TAG = "AiQuizRepository"
    }
}
