package com.example.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.model.AiModelTier
import com.example.domain.model.AiModelsPlatformConfig
import com.example.domain.model.CodeLanguage
import com.example.domain.model.ExportFormat
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiRepository"
private const val PRIMARY_TIMEOUT_MS = 35_000L
private const val FALLBACK_TIMEOUT_MS = 40_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
    "billing",
    "tier"
)

enum class AiAssistantMode(
    val titleAr: String,
    val titleEn: String,
    val promptPrefixAr: String,
    val promptPrefixEn: String
) {
    CHAT(
        titleAr = "محادثة حرة",
        titleEn = "General Chat",
        promptPrefixAr = "",
        promptPrefixEn = ""
    ),
    QA(
        titleAr = "إجابة عن الأسئلة",
        titleEn = "Q&A",
        promptPrefixAr = "أجب بدقة ووضوح على السؤال التالي باللغة العربية:\n",
        promptPrefixEn = "Answer clearly and accurately:\n"
    ),
    SUMMARIZE(
        titleAr = "تلخيص النصوص",
        titleEn = "Summarize",
        promptPrefixAr = "لخّص النص التالي في نقاط واضحة ومرتبة:\n",
        promptPrefixEn = "Summarize the following text into clear bullet points:\n"
    ),
    WRITING(
        titleAr = "مساعدة الكتابة",
        titleEn = "Writing Helper",
        promptPrefixAr = "ساعدني في صياغة وتحسين النص التالي بأسلوب احترافي:\n",
        promptPrefixEn = "Help write and polish the following text professionally:\n"
    ),
    IDEAS(
        titleAr = "توليد الأفكار",
        titleEn = "Idea Generator",
        promptPrefixAr = "اقترح أفكارًا إبداعية وعملية حول الموضوع التالي:\n",
        promptPrefixEn = "Brainstorm creative and practical ideas about:\n"
    ),
    CODING(
        titleAr = "مساعدة برمجية",
        titleEn = "Coding Assistant",
        promptPrefixAr = "قدم حلاً برمجيًا واضحًا مع شرح موجز باللغة العربية للمسألة التالية:\n",
        promptPrefixEn = "Provide a clean code solution with concise explanation:\n"
    )
}

data class AgentTaskPlan(
    val needsWebSearch: Boolean = false,
    val searchQuery: String = "",
    val needsImageGeneration: Boolean = false,
    val imagePrompt: String = "",
    val needsCodeProject: Boolean = false,
    val projectName: String = "",
    val fileName: String = "",
    val language: CodeLanguage = CodeLanguage.HTML,
    val codeContent: String = "",
    val needsDocumentExport: Boolean = false,
    val exportTitle: String = "",
    val exportFormat: ExportFormat = ExportFormat.PDF,
    val exportBody: String = ""
)

class AiRepository {

    private fun systemInstructionForTier(tier: AiModelTier): Content = when (tier) {
        AiModelTier.THAWRA_FREE -> content {
            text(
                "أنت نموذج THAWRA المجاني الدائم داخل منصة تورة AI. " +
                    "تفهم العربية الفصحى واللهجة السورية بدقة، وتقدم إجابات سريعة ومنطقية في الأسئلة العامة، " +
                    "الترجمة، التلخيص، الكتابة، المساعدة الدراسية، حل المسائل الرياضية، والمساعدة البرمجية الأساسية."
            )
        }
        AiModelTier.THAWRA_PRO -> content {
            text(
                "أنت نموذج THAWRA PRO المتقدم داخل منصة تورة AI. " +
                    "تختص بالاستدلال والتحليل العميق، حل المشكلات المعقدة، كتابة الأكواد وتصحيحها، " +
                    "تحليل المستندات والصور، مقارنة المعلومات من مصادر الويب المرفقة، وكتابة المقالات والتقارير الطويلة بدقة عالية."
            )
        }
        AiModelTier.THAWRA_PLUS -> content {
            text(
                "أنت نموذج THAWRA PLUS الأعلى والأشمل داخل منصة تورة AI. " +
                    "تقدم أعلى مستوى من التحليل والتخطيط وتنفيذ المهام المركبة: البرمجة الكاملة، البحث والمقارنة، " +
                    "إنشاء التقارير والملفات بصيغ PDF وWord وHTML، وصياغة نتائج دقيقة تستند فقط إلى الأدوات التي نُفذت فعليًا."
            )
        }
    }

    private fun thinkingLevelForModel(modelId: String, tier: AiModelTier): ThinkingLevel {
        val id = modelId.lowercase()
        return when {
            id.contains("3.5-flash-lite") -> ThinkingLevel.MINIMAL
            id.contains("argon") -> ThinkingLevel.MEDIUM
            id.contains("hydrogen") || id.contains("3.8-flash") -> ThinkingLevel.LOW
            tier == AiModelTier.THAWRA_FREE -> ThinkingLevel.MINIMAL
            tier == AiModelTier.THAWRA_PLUS -> ThinkingLevel.MEDIUM
            else -> ThinkingLevel.LOW
        }
    }

    private fun createTextModel(
        modelId: String,
        tier: AiModelTier,
        levelOverride: ThinkingLevel? = null
    ): GenerativeModel {
        val level = levelOverride ?: thinkingLevelForModel(modelId, tier)
        return Firebase.ai.generativeModel(
            modelName = modelId,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemInstructionForTier(tier)
        )
    }

    private val imageGenModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || Regex("\\b403\\b").containsMatchIn(message)) {
                return false
            }
            if (NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) && "billing" !in message) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        val msg = e.message.orEmpty().lowercase()
        return TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
    }

    private suspend fun <T> runTieredCall(
        tier: AiModelTier,
        config: AiModelsPlatformConfig,
        block: suspend (GenerativeModel) -> T
    ): T {
        val primaryModelId = config.modelIdFor(tier)
        val primaryModel = createTextModel(primaryModelId, tier)
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $primaryModelId timed out; attempting fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model $primaryModelId transient failure; attempting fallback", e)
        }

        // Tier-appropriate fallback: PLUS -> PRO (hydrogen) -> lite; PRO -> lite; FREE -> hydrogen(LOW)
        val fallbackId = when (tier) {
            AiModelTier.THAWRA_PLUS -> if (primaryModelId != "gemini-4-hydrogen") "gemini-4-hydrogen" else "gemini-3.5-flash-lite"
            AiModelTier.THAWRA_PRO -> if (primaryModelId != "gemini-3.5-flash-lite") "gemini-3.5-flash-lite" else "gemini-4-hydrogen"
            AiModelTier.THAWRA_FREE -> if (primaryModelId != "gemini-3.5-flash-lite") "gemini-3.5-flash-lite" else "gemini-4-hydrogen"
        }
        val fallbackModel = createTextModel(fallbackId, tier)
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun streamTierChatReply(
        tier: AiModelTier,
        config: AiModelsPlatformConfig,
        history: List<Content>,
        userPrompt: String,
        attachedImages: List<Bitmap> = emptyList()
    ): Flow<String> = flow {
        val fullText = runTieredCall(tier, config) { model ->
            val chat = model.startChat(history = history)
            val userContent = content("user") {
                attachedImages.take(4).forEach { bmp -> image(bmp) }
                text(userPrompt)
            }
            val accumulated = StringBuilder()
            chat.sendMessageStream(userContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
            accumulated.toString()
        }
        if (fullText.isBlank()) {
            throw IllegalStateException("لم يُرجع المساعد استجابة. يرجى المحاولة مجددًا.")
        }
    }

    suspend fun planPlusAgenticTask(
        userPrompt: String,
        hasAttachedImage: Boolean,
        hasAttachedDoc: Boolean,
        config: AiModelsPlatformConfig
    ): AgentTaskPlan {
        return try {
            val planSchema = Schema.obj(
                mapOf(
                    "needsWebSearch" to Schema.boolean("True if current news, live facts, prices, or web verification are needed"),
                    "searchQuery" to Schema.string("Concise web search query in Arabic or English"),
                    "needsImageGeneration" to Schema.boolean("True ONLY if user explicitly asks to generate/draw/create/edit an image"),
                    "imagePrompt" to Schema.string("Detailed English prompt describing the image to generate or edit"),
                    "needsCodeProject" to Schema.boolean("True ONLY if user asks to build/save a code project or app/webpage script file"),
                    "projectName" to Schema.string("Short project name"),
                    "fileName" to Schema.string("Target filename with extension e.g. index.html or main.py"),
                    "language" to Schema.enumeration(listOf("HTML", "PYTHON", "KOTLIN", "CSS", "JAVASCRIPT")),
                    "codeContent" to Schema.string("Complete runnable code if needsCodeProject is true, otherwise empty"),
                    "needsDocumentExport" to Schema.boolean("True ONLY if user asks to create/export a PDF, Word, DOC, or HTML report/document file"),
                    "exportTitle" to Schema.string("Document title"),
                    "exportFormat" to Schema.enumeration(listOf("PDF", "WORD", "HTML")),
                    "exportBody" to Schema.string("Detailed document body text if needsDocumentExport is true")
                )
            )

            val plannerModel = Firebase.ai.generativeModel(
                modelName = config.modelIdFor(AiModelTier.THAWRA_PRO).ifBlank { "gemini-4-hydrogen" },
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = planSchema
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                }
            )

            val plannerPrompt = buildString {
                appendLine("Analyze this user request for تورة AI agentic tools.")
                appendLine("Set each boolean true ONLY when genuinely requested by the user:")
                appendLine("- needsWebSearch: live info, latest news, web comparison, or verifying current facts")
                appendLine("- needsImageGeneration: creating/designing/editing an image")
                appendLine("- needsCodeProject: saving a complete code project/file to CodeLab")
                appendLine("- needsDocumentExport: generating an exported PDF, Word (.doc), or HTML document file")
                appendLine("Context: hasAttachedImage=$hasAttachedImage, hasAttachedDoc=$hasAttachedDoc")
                appendLine("User request: $userPrompt")
            }

            val rawJson = withTimeout(20_000L) {
                plannerModel.generateContent(plannerPrompt).text.orEmpty()
            }
            if (rawJson.isBlank()) return AgentTaskPlan()
            val obj = JSONObject(rawJson)
            val langStr = obj.optString("language", "HTML")
            val formatStr = obj.optString("exportFormat", "PDF")
            AgentTaskPlan(
                needsWebSearch = obj.optBoolean("needsWebSearch", false),
                searchQuery = obj.optString("searchQuery", userPrompt).trim(),
                needsImageGeneration = obj.optBoolean("needsImageGeneration", false),
                imagePrompt = obj.optString("imagePrompt", userPrompt).trim(),
                needsCodeProject = obj.optBoolean("needsCodeProject", false),
                projectName = obj.optString("projectName", "مشروع تورة AI").trim(),
                fileName = obj.optString("fileName", "index.html").trim(),
                language = CodeLanguage.fromName(langStr),
                codeContent = obj.optString("codeContent", ""),
                needsDocumentExport = obj.optBoolean("needsDocumentExport", false),
                exportTitle = obj.optString("exportTitle", "تقرير تورة AI").trim(),
                exportFormat = ExportFormat.entries.firstOrNull { it.name == formatStr } ?: ExportFormat.PDF,
                exportBody = obj.optString("exportBody", "")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Agentic planner skipped due to error: ${e.message}")
            AgentTaskPlan()
        }
    }

    suspend fun generateStudioImage(
        prompt: String,
        sourceBitmap: Bitmap? = null
    ): Result<Bitmap> {
        return try {
            val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                val response = if (sourceBitmap != null) {
                    imageGenModel.generateContent(
                        content {
                            image(sourceBitmap)
                            text(prompt)
                        }
                    )
                } else {
                    imageGenModel.generateContent(prompt)
                }
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            }
            if (bitmap != null) {
                Result.success(bitmap)
            } else {
                Result.failure(IllegalStateException("لم يتم إرجاع صورة من خدمة التوليد."))
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("انتهت مهلة توليد الصورة (60 ثانية). تحقق من الاتصال وحاول مجددًا."))
        } catch (e: QuotaExceededException) {
            Result.failure(IllegalStateException("تم تجاوز حصة توليد الصور الحالية. يرجى المحاولة لاحقًا."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Studio image generation failed", e)
            Result.failure(e)
        }
    }

    fun formatFriendlyAiError(error: Throwable, isArabic: Boolean): String {
        val msg = error.message.orEmpty()
        return when {
            error is TimeoutCancellationException || error is RequestTimeoutException ->
                if (isArabic) "انتهت مهلة الاتصال بالخادم الذكي. تحقق من الإنترنت وحاول مجددًا."
                else "AI request timed out. Check your connection and try again."
            error is QuotaExceededException || msg.contains("429") || msg.contains("quota", ignoreCase = true) ->
                if (isArabic) "تم الوصول إلى حد الاستخدام المتاح حاليًا (Quota). يرجى المحاولة لاحقًا."
                else "AI usage quota exceeded. Please try again later."
            msg.contains("403") || msg.contains("app check", ignoreCase = true) ->
                if (isArabic) "تعذر التحقق من صلاحية الجلسة (App Check). تأكد من تفعيل Firebase App Check."
                else "App Check attestation failed (HTTP 403). Please verify Firebase App Check."
            msg.contains("network", ignoreCase = true) || msg.contains("unable to resolve host", ignoreCase = true) ->
                if (isArabic) "لا يوجد اتصال بالإنترنت. يرجى التحقق من الشبكة."
                else "No internet connection available. Please check your network."
            else ->
                error.localizedMessage ?: if (isArabic) "تعذر إتمام الطلب الذكي." else "AI request failed."
        }
    }
}
