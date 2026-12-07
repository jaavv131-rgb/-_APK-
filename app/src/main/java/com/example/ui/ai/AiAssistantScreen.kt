package com.example.ui.ai

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ExportManager
import com.example.core.ExportPayload
import com.example.core.LocalAppStrings
import com.example.domain.model.AccessResolution
import com.example.domain.model.AiModelTier
import com.example.domain.model.AiModelsPlatformConfig
import com.example.repository.AiAssistantMode
import com.example.ui.common.ExportBottomSheet
import com.example.ui.theme.BasaltGold
import com.example.ui.theme.SyrianGreen
import com.example.ui.theme.SyrianRed
import com.example.ui.theme.SyrianWhite
import com.example.ui.viewmodel.AgentStepProgress
import com.example.ui.viewmodel.AgentStepStatus
import com.example.ui.viewmodel.AiChatBubble
import com.example.ui.viewmodel.AiExportArtifact
import com.example.ui.viewmodel.AiUiState
import com.example.ui.viewmodel.AiViewModel
import com.example.ui.viewmodel.SubscriptionViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantScreen(
    viewModel: AiViewModel,
    subscriptionViewModel: SubscriptionViewModel,
    onOpenSubscriptions: () -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onOpenCodeLab: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val selectedTier by viewModel.selectedTier.collectAsStateWithLifecycle()
    val activeMode by viewModel.mode.collectAsStateWithLifecycle()
    val webSearchEnabled by viewModel.webSearchEnabled.collectAsStateWithLifecycle()
    val pendingAttachment by viewModel.pendingAttachment.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val access by subscriptionViewModel.accessResolution.collectAsStateWithLifecycle()
    val aiConfig by subscriptionViewModel.aiModelsConfig.collectAsStateWithLifecycle()

    var promptText by remember { mutableStateOf("") }
    var showExportSheet by remember { mutableStateOf(false) }
    var showModelPickerSheet by remember { mutableStateOf(false) }
    var activeExportArtifact by remember { mutableStateOf<AiExportArtifact?>(null) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                promptText = if (promptText.isBlank()) spoken else "$promptText $spoken"
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachImageFromUri(uri, strings.isArabic)
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.attachDocumentFromUri(uri, strings.isArabic)
        }
    }

    val artifactSaver = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val artifact = activeExportArtifact
        if (uri != null && artifact != null) {
            scope.launch {
                val res = ExportManager.writeToUri(context, uri, artifact.format, artifact.payload)
                Toast.makeText(
                    context,
                    if (res.isSuccess) "تم حفظ الملف بنجاح" else "تعذر الحفظ",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header + Prominent Model Selector
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = SyrianGreen)
                        Text(
                            text = if (strings.isArabic) "المساعد الذكي" else "AI Assistant",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tierColor(selectedTier).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, tierColor(selectedTier)),
                            modifier = Modifier
                                .testTag("ai_choose_model_button")
                                .clickable { showModelPickerSheet = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Tune,
                                    contentDescription = null,
                                    tint = tierColor(selectedTier),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${selectedTier.titleAr}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = tierColor(selectedTier)
                                )
                                Icon(
                                    Icons.Filled.ExpandMore,
                                    contentDescription = null,
                                    tint = tierColor(selectedTier),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { showExportSheet = true },
                            enabled = messages.isNotEmpty()
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = strings.exportTitle)
                        }
                        IconButton(
                            onClick = viewModel::clearConversation,
                            enabled = messages.isNotEmpty()
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear")
                        }
                    }
                }

                // Quick 3-Model Strip
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiModelTier.entries.forEach { tier ->
                        val unlocked = access.canUseTier(tier, aiConfig)
                        val isSelected = selectedTier == tier
                        val color = tierColor(tier)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) color else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, if (isSelected) color else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .testTag("model_chip_${tier.id.lowercase()}")
                                .clickable {
                                    if (!viewModel.selectTier(tier, access, aiConfig)) {
                                        if (!aiConfig.isTierEnabled(tier)) {
                                            Toast.makeText(context, "هذا النموذج متوقف مؤقتًا للصيانة.", Toast.LENGTH_SHORT).show()
                                        } else {
                                            onOpenSubscriptions()
                                        }
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!unlocked) {
                                    Icon(
                                        Icons.Filled.Lock,
                                        contentDescription = "Locked",
                                        tint = if (isSelected) SyrianWhite else SyrianRed,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = tier.titleAr,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) SyrianWhite else MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isSelected) SyrianWhite.copy(alpha = 0.22f) else color.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = if (strings.isArabic) tier.badgeAr else tier.badgeEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) SyrianWhite else color,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Mode chips
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiAssistantMode.entries.forEach { mode ->
                        val selected = mode == activeMode
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.selectMode(mode) },
                            label = {
                                Text(if (strings.isArabic) mode.titleAr else mode.titleEn)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SyrianGreen,
                                selectedLabelColor = SyrianWhite
                            )
                        )
                    }
                }

                // Live Trial / Subscription Mini-Banner if trial active or paid tier locked
                if (access.isInGlobalTrial && !access.hasActivePaidSubscription) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (strings.isArabic)
                            "التجربة المجانية الشاملة فعالة (${access.trialDaysRemaining} يوم متبقي) — جميع النماذج مفتوحة!"
                        else
                            "Launch Free Trial active (${access.trialDaysRemaining}d left) — all 3 tiers unlocked!",
                        style = MaterialTheme.typography.labelSmall,
                        color = SyrianGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Messages area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty() && uiState is AiUiState.Idle) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = tierColor(selectedTier),
                        modifier = Modifier.size(52.dp)
                    )
                    Text(
                        text = "${selectedTier.titleAr} • ${if (strings.isArabic) selectedTier.badgeAr else selectedTier.badgeEn}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (strings.isArabic) selectedTier.subtitleAr else selectedTier.subtitleEn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { showModelPickerSheet = true }) {
                        Icon(Icons.Filled.Tune, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (strings.isArabic) "مقارنة واختيار النموذج" else "Compare & Choose Model")
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(messages, key = { it.id }) { bubble ->
                        AiMessageBubbleCard(
                            bubble = bubble,
                            onCopy = {
                                clipboard.setText(AnnotatedString(bubble.text))
                                Toast.makeText(
                                    context,
                                    if (strings.isArabic) "تم النسخ" else "Copied",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            onOpenUrl = onOpenInBrowser,
                            onOpenCodeLab = onOpenCodeLab,
                            onSaveExportArtifact = { artifact ->
                                activeExportArtifact = artifact
                                val safeName = artifact.title.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").ifBlank { "thawra_doc" }
                                artifactSaver.launch("$safeName.${artifact.format.extension}")
                            },
                            onShareExportArtifact = { artifact ->
                                ExportManager.launchShareIntent(context, artifact.uri, artifact.format, artifact.title)
                            }
                        )
                    }

                    when (val state = uiState) {
                        is AiUiState.Loading -> {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (state.steps.isNotEmpty()) {
                                        AgentStepsCard(steps = state.steps)
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = tierColor(selectedTier),
                                            strokeWidth = 2.dp
                                        )
                                        Text(if (strings.isArabic) "يعمل نموذج ${selectedTier.titleAr}..." else "${selectedTier.titleEn} thinking...")
                                    }
                                }
                            }
                        }
                        is AiUiState.Streaming -> {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (state.steps.isNotEmpty()) {
                                        AgentStepsCard(steps = state.steps)
                                    }
                                    AiMessageBubbleCard(
                                        bubble = AiChatBubble(
                                            id = "streaming",
                                            isUser = false,
                                            text = state.partialText,
                                            mode = activeMode,
                                            tier = selectedTier
                                        ),
                                        onCopy = {},
                                        onOpenUrl = onOpenInBrowser,
                                        onOpenCodeLab = onOpenCodeLab,
                                        onSaveExportArtifact = {},
                                        onShareExportArtifact = {}
                                    )
                                }
                            }
                        }
                        is AiUiState.Error -> {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = SyrianRed.copy(alpha = 0.12f)),
                                    border = BorderStroke(1.dp, SyrianRed),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(
                                        text = state.message,
                                        color = SyrianRed,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }
                        is AiUiState.Idle -> Unit
                    }
                }
            }
        }

        // Multimodal Tools & Pending Attachment Bar (for PRO & PLUS)
        if (selectedTier != AiModelTier.THAWRA_FREE) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = webSearchEnabled,
                            onClick = { viewModel.setWebSearchEnabled(!webSearchEnabled) },
                            leadingIcon = { Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(if (strings.isArabic) "بحث الإنترنت" else "Web Search") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SyrianGreen,
                                selectedLabelColor = SyrianWhite
                            )
                        )
                        OutlinedButton(
                            onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (strings.isArabic) "صورة" else "Image", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                docPicker.launch(arrayOf("application/pdf", "text/*", "application/json"))
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (strings.isArabic) "ملف / PDF" else "File / PDF", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (pendingAttachment.imageBitmap != null || pendingAttachment.docName != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (pendingAttachment.imageBitmap != null) {
                                Surface(shape = RoundedCornerShape(8.dp), color = SyrianGreen.copy(alpha = 0.14f)) {
                                    Text(
                                        text = "صورة مرفقة",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SyrianGreen,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (pendingAttachment.docName != null) {
                                Surface(shape = RoundedCornerShape(8.dp), color = BasaltGold.copy(alpha = 0.16f)) {
                                    Text(
                                        text = pendingAttachment.docName ?: "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BasaltGold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            IconButton(onClick = viewModel::clearAttachment, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear Attachment", tint = SyrianRed, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // Composer
        Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (strings.isArabic) "ar-SY" else "en-US")
                        }
                        runCatching { speechLauncher.launch(intent) }.onFailure {
                            Toast.makeText(context, "Voice dictation unavailable", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = "Voice")
                }

                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    placeholder = {
                        Text(
                            if (strings.isArabic) "اسأل ${selectedTier.titleAr}..."
                            else "Ask ${selectedTier.titleEn}..."
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f).testTag("ai_prompt_input")
                )

                IconButton(
                    onClick = {
                        if (promptText.isNotBlank() && uiState !is AiUiState.Loading && uiState !is AiUiState.Streaming) {
                            viewModel.sendPrompt(
                                rawInput = promptText,
                                isArabic = strings.isArabic,
                                access = access,
                                aiConfig = aiConfig,
                                onRequireSubscription = onOpenSubscriptions
                            )
                            promptText = ""
                        }
                    },
                    modifier = Modifier.testTag("ai_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = SyrianGreen)
                }
            }
        }
    }

    if (showExportSheet) {
        ExportBottomSheet(
            payload = ExportPayload(
                title = if (strings.isArabic) "حوار المساعد الذكي" else "AI Assistant Session",
                sourceSection = selectedTier.titleAr,
                body = viewModel.buildExportBody(),
                isRtl = strings.isArabic
            ),
            onDismiss = { showExportSheet = false }
        )
    }

    if (showModelPickerSheet) {
        ModalBottomSheet(onDismissRequest = { showModelPickerSheet = false }) {
            ModelPickerBottomSheetContent(
                selectedTier = selectedTier,
                access = access,
                aiConfig = aiConfig,
                isArabic = strings.isArabic,
                onSelectTier = { tier ->
                    if (viewModel.selectTier(tier, access, aiConfig)) {
                        showModelPickerSheet = false
                    } else {
                        showModelPickerSheet = false
                        if (!aiConfig.isTierEnabled(tier)) {
                            Toast.makeText(context, "هذا النموذج متوقف مؤقتًا للصيانة.", Toast.LENGTH_SHORT).show()
                        } else {
                            onOpenSubscriptions()
                        }
                    }
                },
                onOpenSubscriptions = {
                    showModelPickerSheet = false
                    onOpenSubscriptions()
                }
            )
        }
    }
}

private fun tierColor(tier: AiModelTier): Color = when (tier) {
    AiModelTier.THAWRA_FREE -> SyrianGreen
    AiModelTier.THAWRA_PRO -> SyrianRed
    AiModelTier.THAWRA_PLUS -> BasaltGold
}

@Composable
private fun ModelPickerBottomSheetContent(
    selectedTier: AiModelTier,
    access: AccessResolution,
    aiConfig: AiModelsPlatformConfig,
    isArabic: Boolean,
    onSelectTier: (AiModelTier) -> Unit,
    onOpenSubscriptions: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isArabic) "اختيار نموذج الذكاء الاصطناعي" else "Select AI Model",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        AiModelTier.entries.forEach { tier ->
            val unlocked = access.canUseTier(tier, aiConfig)
            val isSelected = selectedTier == tier
            val color = tierColor(tier)

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) color.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.surfaceContainer
                ),
                border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) color else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheet_model_${tier.id.lowercase()}")
                    .clickable { onSelectTier(tier) }
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tier.titleAr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Surface(shape = RoundedCornerShape(999.dp), color = color.copy(alpha = 0.18f)) {
                                Text(
                                    text = if (isArabic) tier.badgeAr else tier.badgeEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = color,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (!unlocked) {
                            Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = SyrianRed)
                        } else if (isSelected) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = color)
                        }
                    }
                    Text(
                        text = if (isArabic) tier.subtitleAr else tier.subtitleEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "المحرك: ${aiConfig.modelIdFor(tier)} • الحد اليومي: ${aiConfig.dailyLimitFor(tier)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = color
                    )
                }
            }
        }

        if (!access.hasPaidModelsAccess) {
            Button(
                onClick = onOpenSubscriptions,
                colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Filled.WorkspacePremium, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isArabic) "اشترك الآن لفتح PRO و PLUS" else "Subscribe to unlock PRO & PLUS", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun AgentStepsCard(steps: List<AgentStepProgress>) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, BasaltGold.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "خطوات التنفيذ الفعلية (THAWRA PLUS)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = BasaltGold
            )
            steps.forEach { step ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (step.status) {
                        AgentStepStatus.PENDING -> Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        AgentStepStatus.RUNNING -> CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = BasaltGold)
                        AgentStepStatus.DONE -> Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = SyrianGreen)
                        AgentStepStatus.FAILED -> Icon(Icons.Filled.ErrorOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = SyrianRed)
                    }
                    Text(
                        text = if (step.detail.isNotBlank()) "${step.title} (${step.detail})" else step.title,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun AiMessageBubbleCard(
    bubble: AiChatBubble,
    onCopy: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenCodeLab: () -> Unit,
    onSaveExportArtifact: (AiExportArtifact) -> Unit,
    onShareExportArtifact: (AiExportArtifact) -> Unit
) {
    val tierTint = tierColor(bubble.tier)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (bubble.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (bubble.isUser) SyrianGreen else MaterialTheme.colorScheme.surfaceContainerHigh,
            border = if (bubble.isUser) null else BorderStroke(1.dp, tierTint.copy(alpha = 0.45f)),
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!bubble.isUser) {
                    Text(
                        text = bubble.tier.titleAr,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = tierTint
                    )
                }

                if (bubble.attachedImage != null) {
                    Image(
                        bitmap = bubble.attachedImage.asImageBitmap(),
                        contentDescription = "Attached Image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                if (!bubble.attachedDocName.isNullOrBlank()) {
                    Text(
                        text = "📎 ${bubble.attachedDocName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bubble.isUser) SyrianWhite.copy(alpha = 0.9f) else BasaltGold
                    )
                }

                if (bubble.stepsExecuted.isNotEmpty()) {
                    AgentStepsCard(steps = bubble.stepsExecuted)
                }

                Text(
                    text = bubble.text,
                    color = if (bubble.isUser) SyrianWhite else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium
                )

                if (bubble.generatedImage != null) {
                    Image(
                        bitmap = bubble.generatedImage.asImageBitmap(),
                        contentDescription = "Generated AI Image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }

                if (bubble.exportArtifact != null) {
                    val artifact = bubble.exportArtifact
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SyrianGreen.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, SyrianGreen)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Description, contentDescription = null, tint = SyrianGreen, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "${artifact.title}.${artifact.format.extension}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onSaveExportArtifact(artifact) }) {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("حفظ", style = MaterialTheme.typography.labelSmall)
                                }
                                Button(
                                    onClick = { onShareExportArtifact(artifact) },
                                    colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen, contentColor = SyrianWhite)
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("مشاركة", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                if (bubble.codeLabArtifact != null) {
                    val codeArt = bubble.codeLabArtifact
                    OutlinedButton(onClick = onOpenCodeLab, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Code, contentDescription = null, tint = SyrianGreen)
                        Spacer(Modifier.width(6.dp))
                        Text("فتح ${codeArt.fileName} في مختبر البرمجة")
                    }
                }

                if (bubble.citedSources.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "مصادر الويب المرجعية:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = SyrianGreen
                        )
                        bubble.citedSources.take(4).forEach { src ->
                            Text(
                                text = "• ${src.title} (${src.sourceName})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable { onOpenUrl(src.url) }
                            )
                        }
                    }
                }

                if (!bubble.isUser && bubble.id != "streaming") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        IconButton(onClick = onCopy, modifier = Modifier.size(28.dp)) {
                            Icon(
                                Icons.Filled.ContentCopy,
                                contentDescription = "Copy",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
