package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ExportManager
import com.example.core.ExportPayload
import com.example.domain.model.AccessResolution
import com.example.domain.model.AiModelTier
import com.example.domain.model.AiModelsPlatformConfig
import com.example.domain.model.ExportFormat
import com.example.domain.model.SearchCategory
import com.example.domain.model.SearchResultItem
import com.example.repository.AiAssistantMode
import com.example.repository.AiRepository
import com.example.repository.CodeLabRepository
import com.example.repository.SearchRepository
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AgentStepStatus {
    PENDING, RUNNING, DONE, FAILED
}

data class AgentStepProgress(
    val id: String,
    val title: String,
    val status: AgentStepStatus,
    val detail: String = ""
)

data class AiExportArtifact(
    val title: String,
    val format: ExportFormat,
    val uri: Uri,
    val payload: ExportPayload
)

data class AiCodeLabArtifact(
    val projectId: Long,
    val projectName: String,
    val fileName: String
)

data class AiChatBubble(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val mode: AiAssistantMode,
    val tier: AiModelTier = AiModelTier.THAWRA_FREE,
    val attachedImage: Bitmap? = null,
    val attachedDocName: String? = null,
    val generatedImage: Bitmap? = null,
    val citedSources: List<SearchResultItem> = emptyList(),
    val exportArtifact: AiExportArtifact? = null,
    val codeLabArtifact: AiCodeLabArtifact? = null,
    val stepsExecuted: List<AgentStepProgress> = emptyList()
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data class Loading(val steps: List<AgentStepProgress> = emptyList()) : AiUiState
    data class Streaming(val partialText: String, val steps: List<AgentStepProgress> = emptyList()) : AiUiState
    data class Error(val message: String) : AiUiState
}

data class PendingAttachment(
    val imageBitmap: Bitmap? = null,
    val docName: String? = null,
    val docText: String? = null,
    val pdfPageBitmaps: List<Bitmap> = emptyList()
)

class AiViewModel(
    application: Application,
    private val aiRepository: AiRepository = AiRepository(),
    private val searchRepository: SearchRepository? = null,
    private val codeLabRepository: CodeLabRepository? = null
) : AndroidViewModel(application) {

    private val _selectedTier = MutableStateFlow(AiModelTier.THAWRA_FREE)
    val selectedTier: StateFlow<AiModelTier> = _selectedTier.asStateFlow()

    private val _mode = MutableStateFlow(AiAssistantMode.CHAT)
    val mode: StateFlow<AiAssistantMode> = _mode.asStateFlow()

    private val _webSearchEnabled = MutableStateFlow(false)
    val webSearchEnabled: StateFlow<Boolean> = _webSearchEnabled.asStateFlow()

    private val _pendingAttachment = MutableStateFlow(PendingAttachment())
    val pendingAttachment: StateFlow<PendingAttachment> = _pendingAttachment.asStateFlow()

    private val _messages = MutableStateFlow<List<AiChatBubble>>(emptyList())
    val messages: StateFlow<List<AiChatBubble>> = _messages.asStateFlow()

    private val _uiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val uiState: StateFlow<AiUiState> = _uiState.asStateFlow()

    private val _dailyUsageByTier = MutableStateFlow<Map<AiModelTier, Int>>(emptyMap())
    val dailyUsageByTier: StateFlow<Map<AiModelTier, Int>> = _dailyUsageByTier.asStateFlow()

    private var usageDateKey: String = todayKey()

    // Separate conversation history per tier so each model stays context-coherent
    private val historiesByTier = mutableMapOf<AiModelTier, MutableList<Content>>()

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun resetDailyUsageIfNewDay() {
        val today = todayKey()
        if (today != usageDateKey) {
            usageDateKey = today
            _dailyUsageByTier.value = emptyMap()
        }
    }

    fun selectTier(
        tier: AiModelTier,
        access: AccessResolution,
        aiConfig: AiModelsPlatformConfig
    ): Boolean {
        if (!access.canUseTier(tier, aiConfig)) {
            return false
        }
        _selectedTier.value = tier
        if (tier == AiModelTier.THAWRA_FREE) {
            _webSearchEnabled.value = false
            _pendingAttachment.value = PendingAttachment()
        }
        return true
    }

    fun selectMode(mode: AiAssistantMode) {
        _mode.value = mode
    }

    fun setWebSearchEnabled(enabled: Boolean) {
        if (_selectedTier.value != AiModelTier.THAWRA_FREE) {
            _webSearchEnabled.value = enabled
        }
    }

    fun clearAttachment() {
        _pendingAttachment.value = PendingAttachment()
    }

    fun attachImageFromUri(uri: Uri, isArabic: Boolean) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeStream(stream, null, opts)
                        val maxSide = maxOf(opts.outWidth, opts.outHeight).coerceAtLeast(1)
                        val sample = (maxSide / 1280).coerceAtLeast(1)
                        getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream2 ->
                            BitmapFactory.decodeStream(
                                stream2,
                                null,
                                BitmapFactory.Options().apply { inSampleSize = sample }
                            )
                        }
                    }
                }.getOrNull()
            }
            if (bmp != null) {
                _pendingAttachment.value = _pendingAttachment.value.copy(imageBitmap = bmp)
            } else {
                _uiState.value = AiUiState.Error(
                    if (isArabic) "تعذر قراءة الصورة المحددة." else "Failed to decode selected image."
                )
            }
        }
    }

    fun attachDocumentFromUri(uri: Uri, isArabic: Boolean) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = app.contentResolver
                    val mime = resolver.getType(uri).orEmpty().lowercase()
                    val name = queryFileName(uri) ?: "document"
                    if (mime == "application/pdf" || name.endsWith(".pdf", ignoreCase = true)) {
                        val pages = renderPdfPages(uri, maxPages = 3)
                        Triple(name, null as String?, pages)
                    } else {
                        val text = resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                            it.readText().take(36_000)
                        }.orEmpty()
                        Triple(name, text, emptyList<Bitmap>())
                    }
                }
            }
            result.onSuccess { (name, text, pdfPages) ->
                if (pdfPages.isNotEmpty() || !text.isNullOrBlank()) {
                    _pendingAttachment.value = _pendingAttachment.value.copy(
                        docName = name,
                        docText = text,
                        pdfPageBitmaps = pdfPages
                    )
                } else {
                    _uiState.value = AiUiState.Error(
                        if (isArabic) "الملف المحدد فارغ أو غير مدعوم للقراءة المباشرة."
                        else "Selected file is empty or unreadable."
                    )
                }
            }.onFailure {
                _uiState.value = AiUiState.Error(
                    if (isArabic) "تعذر قراءة المستند المرفق." else "Could not read attached document."
                )
            }
        }
    }

    private fun queryFileName(uri: Uri): String? {
        val resolver = getApplication<Application>().contentResolver
        return resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: uri.lastPathSegment
    }

    private fun renderPdfPages(uri: Uri, maxPages: Int): List<Bitmap> {
        val resolver = getApplication<Application>().contentResolver
        val pfd = resolver.openFileDescriptor(uri, "r") ?: return emptyList()
        return pfd.use { fd ->
            PdfRenderer(fd).use { renderer ->
                val count = minOf(renderer.pageCount, maxPages)
                buildList {
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val scale = 2
                            val bmp = Bitmap.createBitmap(
                                (page.width * scale).coerceAtMost(1400),
                                (page.height * scale).coerceAtMost(1900),
                                Bitmap.Config.ARGB_8888
                            )
                            val canvas = Canvas(bmp)
                            canvas.drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            add(bmp)
                        }
                    }
                }
            }
        }
    }

    fun sendPrompt(
        rawInput: String,
        isArabic: Boolean,
        access: AccessResolution,
        aiConfig: AiModelsPlatformConfig,
        onRequireSubscription: () -> Unit
    ) {
        val cleanInput = rawInput.trim()
        if (cleanInput.isEmpty()) return

        var tier = _selectedTier.value
        if (!aiConfig.isTierEnabled(tier)) {
            _uiState.value = AiUiState.Error(
                if (isArabic) "النموذج ${tier.titleAr} متوقف حاليًا للصيانة من قِبل المطوّر."
                else "${tier.titleEn} is currently disabled by developer maintenance."
            )
            return
        }

        if (!access.canUseTier(tier, aiConfig)) {
            // Re-enforce server-verified tier lock: switch safely to free or prompt subscription
            _selectedTier.value = AiModelTier.THAWRA_FREE
            onRequireSubscription()
            return
        }

        resetDailyUsageIfNewDay()
        val currentCount = _dailyUsageByTier.value[tier] ?: 0
        val limit = aiConfig.dailyLimitFor(tier)
        if (!access.isDeveloper && currentCount >= limit) {
            _uiState.value = AiUiState.Error(
                if (isArabic) "وصلت إلى الحد اليومي لنموذج ${tier.titleAr} ($limit طلبات/يوم)."
                else "Daily quota reached for ${tier.titleEn} ($limit requests/day)."
            )
            return
        }

        val attachment = _pendingAttachment.value
        _pendingAttachment.value = PendingAttachment()

        val currentMode = _mode.value
        val prefix = if (isArabic) currentMode.promptPrefixAr else currentMode.promptPrefixEn
        val useWebSearch = (tier != AiModelTier.THAWRA_FREE) && _webSearchEnabled.value

        val userBubble = AiChatBubble(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = cleanInput,
            mode = currentMode,
            tier = tier,
            attachedImage = attachment.imageBitmap,
            attachedDocName = attachment.docName
        )
        _messages.value = _messages.value + userBubble

        viewModelScope.launch {
            try {
                val steps = mutableListOf<AgentStepProgress>()
                fun publishSteps(partialText: String? = null) {
                    _uiState.value = if (partialText == null) {
                        AiUiState.Loading(steps.toList())
                    } else {
                        AiUiState.Streaming(partialText, steps.toList())
                    }
                }

                fun upsertStep(id: String, title: String, status: AgentStepStatus, detail: String = "") {
                    val idx = steps.indexOfFirst { it.id == id }
                    val item = AgentStepProgress(id, title, status, detail)
                    if (idx >= 0) steps[idx] = item else steps.add(item)
                }

                var citedSources = emptyList<SearchResultItem>()
                var generatedImage: Bitmap? = null
                var exportArtifact: AiExportArtifact? = null
                var codeLabArtifact: AiCodeLabArtifact? = null
                var plusPlanNotes = ""

                if (tier == AiModelTier.THAWRA_PLUS) {
                    upsertStep(
                        "plan",
                        if (isArabic) "تحليل المهمة وتحديد الأدوات" else "Planning task & tools",
                        AgentStepStatus.RUNNING
                    )
                    publishSteps()

                    val plan = aiRepository.planPlusAgenticTask(
                        userPrompt = cleanInput,
                        hasAttachedImage = attachment.imageBitmap != null,
                        hasAttachedDoc = !attachment.docText.isNullOrBlank() || attachment.pdfPageBitmaps.isNotEmpty(),
                        config = aiConfig
                    )
                    upsertStep(
                        "plan",
                        if (isArabic) "تحليل المهمة وتحديد الأدوات" else "Planning task & tools",
                        AgentStepStatus.DONE
                    )
                    publishSteps()

                    // 1. Live Web Search if requested or toggled
                    if ((useWebSearch || plan.needsWebSearch) && searchRepository != null) {
                        upsertStep(
                            "search",
                            if (isArabic) "البحث المباشر في الإنترنت" else "Live Web Search",
                            AgentStepStatus.RUNNING
                        )
                        publishSteps()
                        val searchQuery = plan.searchQuery.ifBlank { cleanInput }
                        val searchRes = searchRepository.search(searchQuery, SearchCategory.ALL, isArabic)
                        if (searchRes.isSuccess) {
                            citedSources = searchRes.getOrDefault(emptyList()).take(6)
                            upsertStep(
                                "search",
                                if (isArabic) "البحث المباشر في الإنترنت" else "Live Web Search",
                                AgentStepStatus.DONE,
                                detail = if (isArabic) "${citedSources.size} مصادر" else "${citedSources.size} sources"
                            )
                        } else {
                            upsertStep(
                                "search",
                                if (isArabic) "البحث المباشر في الإنترنت" else "Live Web Search",
                                AgentStepStatus.FAILED,
                                detail = searchRes.exceptionOrNull()?.localizedMessage ?: "Offline"
                            )
                        }
                        publishSteps()
                    }

                    // 2. Real AI Image Creation / Editing
                    if (plan.needsImageGeneration) {
                        upsertStep(
                            "image",
                            if (isArabic) "توليد / تعديل الصورة بالذكاء" else "Generating AI image",
                            AgentStepStatus.RUNNING
                        )
                        publishSteps()
                        val imgRes = aiRepository.generateStudioImage(
                            prompt = plan.imagePrompt.ifBlank { cleanInput },
                            sourceBitmap = attachment.imageBitmap
                        )
                        if (imgRes.isSuccess) {
                            generatedImage = imgRes.getOrNull()
                            upsertStep(
                                "image",
                                if (isArabic) "توليد / تعديل الصورة بالذكاء" else "Generating AI image",
                                AgentStepStatus.DONE
                            )
                            plusPlanNotes += "\n[تم توليد وإرفاق الصورة بنجاح عبر gemini-nano-banana-2.1]"
                        } else {
                            upsertStep(
                                "image",
                                if (isArabic) "توليد / تعديل الصورة بالذكاء" else "Generating AI image",
                                AgentStepStatus.FAILED,
                                detail = imgRes.exceptionOrNull()?.localizedMessage.orEmpty()
                            )
                            plusPlanNotes += "\n[تعذر توليد الصورة: ${imgRes.exceptionOrNull()?.localizedMessage ?: "خطأ"}]"
                        }
                        publishSteps()
                    }

                    // 3. Real CodeLab Project Creation
                    if (plan.needsCodeProject && plan.codeContent.isNotBlank() && codeLabRepository != null) {
                        upsertStep(
                            "code",
                            if (isArabic) "حفظ المشروع البرمجي في مختبر الكود" else "Saving CodeLab project",
                            AgentStepStatus.RUNNING
                        )
                        publishSteps()
                        runCatching {
                            val projId = codeLabRepository.createProject(
                                name = plan.projectName.ifBlank { "مشروع THAWRA PLUS" },
                                description = "تم إنشاؤه بواسطة THAWRA PLUS"
                            )
                            codeLabRepository.createFile(
                                projectId = projId,
                                fileName = plan.fileName.ifBlank { "main.${plan.language.extension}" },
                                language = plan.language,
                                initialContent = plan.codeContent
                            )
                            codeLabArtifact = AiCodeLabArtifact(
                                projectId = projId,
                                projectName = plan.projectName.ifBlank { "مشروع THAWRA PLUS" },
                                fileName = plan.fileName.ifBlank { "main.${plan.language.extension}" }
                            )
                        }.onSuccess {
                            upsertStep(
                                "code",
                                if (isArabic) "حفظ المشروع البرمجي في مختبر الكود" else "Saving CodeLab project",
                                AgentStepStatus.DONE,
                                detail = codeLabArtifact?.fileName.orEmpty()
                            )
                            plusPlanNotes += "\n[تم حفظ المشروع '${codeLabArtifact?.projectName}' وملف '${codeLabArtifact?.fileName}' في CodeLab]"
                        }.onFailure { err ->
                            upsertStep(
                                "code",
                                if (isArabic) "حفظ المشروع البرمجي في مختبر الكود" else "Saving CodeLab project",
                                AgentStepStatus.FAILED,
                                detail = err.localizedMessage.orEmpty()
                            )
                        }
                        publishSteps()
                    }

                    // 4. Real Document Export (PDF / Word / HTML)
                    if (plan.needsDocumentExport && plan.exportBody.isNotBlank()) {
                        upsertStep(
                            "export",
                            if (isArabic) "توليد ملف ${plan.exportFormat.label}" else "Generating ${plan.exportFormat.label} file",
                            AgentStepStatus.RUNNING
                        )
                        publishSteps()
                        val payload = ExportPayload(
                            title = plan.exportTitle.ifBlank { "مستند تورة AI" },
                            sourceSection = "تورة AI",
                            body = plan.exportBody,
                            isRtl = isArabic,
                            metadata = mapOf("Model" to "THAWRA PLUS")
                        )
                        val expRes = ExportManager.createShareableFile(
                            context = getApplication(),
                            format = plan.exportFormat,
                            payload = payload
                        )
                        expRes.onSuccess { uri ->
                            exportArtifact = AiExportArtifact(
                                title = payload.title,
                                format = plan.exportFormat,
                                uri = uri,
                                payload = payload
                            )
                            upsertStep(
                                "export",
                                if (isArabic) "توليد ملف ${plan.exportFormat.label}" else "Generating ${plan.exportFormat.label} file",
                                AgentStepStatus.DONE,
                                detail = "${payload.title}.${plan.exportFormat.extension}"
                            )
                            plusPlanNotes += "\n[تم إنشاء ملف ${plan.exportFormat.label} جاهز للحفظ والمشاركة]"
                        }.onFailure { err ->
                            upsertStep(
                                "export",
                                if (isArabic) "توليد ملف ${plan.exportFormat.label}" else "Generating ${plan.exportFormat.label} file",
                                AgentStepStatus.FAILED,
                                detail = err.localizedMessage.orEmpty()
                            )
                        }
                        publishSteps()
                    }
                } else if (tier == AiModelTier.THAWRA_PRO && useWebSearch && searchRepository != null) {
                    upsertStep(
                        "search",
                        if (isArabic) "البحث الحي والمقارنة" else "Live Web Search",
                        AgentStepStatus.RUNNING
                    )
                    publishSteps()
                    val searchRes = searchRepository.search(cleanInput, SearchCategory.ALL, isArabic)
                    if (searchRes.isSuccess) {
                        citedSources = searchRes.getOrDefault(emptyList()).take(6)
                        upsertStep(
                            "search",
                            if (isArabic) "البحث الحي والمقارنة" else "Live Web Search",
                            AgentStepStatus.DONE,
                            detail = "${citedSources.size}"
                        )
                    } else {
                        upsertStep(
                            "search",
                            if (isArabic) "البحث الحي والمقارنة" else "Live Web Search",
                            AgentStepStatus.FAILED
                        )
                    }
                    publishSteps()
                }

                // Compose final prompt with document text & web snippets
                val enrichedPrompt = buildString {
                    append(prefix)
                    append(cleanInput)
                    if (!attachment.docText.isNullOrBlank()) {
                        appendLine("\n\n--- محتوى المستند المرفق (${attachment.docName ?: "ملف"}) ---")
                        appendLine(attachment.docText)
                    }
                    if (citedSources.isNotEmpty()) {
                        appendLine("\n\n--- نتائج البحث المباشر للتحقق والمقارنة ---")
                        citedSources.forEachIndexed { idx, src ->
                            appendLine("${idx + 1}. ${src.title} (${src.sourceName}): ${src.snippet} | ${src.url}")
                        }
                    }
                    if (plusPlanNotes.isNotBlank()) {
                        appendLine("\n\n--- نتائج تنفيذ أدوات النظام الفعلية (لا تذكر تنفيذ خطوات لم تُنجز) ---")
                        appendLine(plusPlanNotes)
                    }
                }

                val attachedBitmaps = buildList {
                    attachment.imageBitmap?.let { add(it) }
                    addAll(attachment.pdfPageBitmaps)
                }

                if (steps.isNotEmpty()) {
                    upsertStep(
                        "answer",
                        if (isArabic) "صياغة الإجابة النهائية" else "Synthesizing response",
                        AgentStepStatus.RUNNING
                    )
                    publishSteps()
                } else {
                    _uiState.value = AiUiState.Loading()
                }

                val tierHistory = historiesByTier.getOrPut(tier) { mutableListOf() }
                var finalReply = ""
                aiRepository.streamTierChatReply(
                    tier = tier,
                    config = aiConfig,
                    history = tierHistory.toList(),
                    userPrompt = enrichedPrompt,
                    attachedImages = attachedBitmaps
                ).collect { accumulated ->
                    finalReply = accumulated
                    _uiState.value = AiUiState.Streaming(accumulated, steps.toList())
                }

                if (steps.isNotEmpty()) {
                    upsertStep(
                        "answer",
                        if (isArabic) "صياغة الإجابة النهائية" else "Synthesizing response",
                        AgentStepStatus.DONE
                    )
                }

                if (finalReply.isNotBlank()) {
                    tierHistory.add(content("user") { text(enrichedPrompt.take(8000)) })
                    tierHistory.add(content("model") { text(finalReply) })
                    if (tierHistory.size > 24) {
                        while (tierHistory.size > 20) tierHistory.removeAt(0)
                    }

                    val updatedUsage = _dailyUsageByTier.value.toMutableMap()
                    updatedUsage[tier] = (updatedUsage[tier] ?: 0) + 1
                    _dailyUsageByTier.value = updatedUsage

                    val modelBubble = AiChatBubble(
                        id = "m_${System.currentTimeMillis()}",
                        isUser = false,
                        text = finalReply,
                        mode = currentMode,
                        tier = tier,
                        generatedImage = generatedImage,
                        citedSources = citedSources,
                        exportArtifact = exportArtifact,
                        codeLabArtifact = codeLabArtifact,
                        stepsExecuted = steps.toList()
                    )
                    _messages.value = _messages.value + modelBubble
                    _uiState.value = AiUiState.Idle
                } else {
                    _uiState.value = AiUiState.Error(
                        if (isArabic) "لم يتم استلام استجابة من النموذج." else "Empty response from AI."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AiViewModel", "AI chat error on tier ${tier.name}", e)
                _uiState.value = AiUiState.Error(aiRepository.formatFriendlyAiError(e, isArabic))
            }
        }
    }

    fun clearConversation() {
        historiesByTier.clear()
        _pendingAttachment.value = PendingAttachment()
        _messages.value = emptyList()
        _uiState.value = AiUiState.Idle
    }

    fun buildExportBody(): String =
        _messages.value.joinToString("\n\n") { bubble ->
            val role = if (bubble.isUser) "المستخدم:" else "${bubble.tier.titleAr}:"
            "$role\n${bubble.text}"
        }
}
