package com.example.ui.studio

import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.LocalAppStrings
import com.example.ui.theme.SyrianBlack
import com.example.ui.theme.SyrianGreen
import com.example.ui.theme.SyrianRed
import com.example.ui.theme.SyrianWhite
import com.example.ui.viewmodel.CropAspect
import com.example.ui.viewmodel.PhotoStudioViewModel
import com.example.ui.viewmodel.StudioFilter
import kotlinx.coroutines.launch

@Composable
fun PhotoStudioScreen(viewModel: PhotoStudioViewModel) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val state by viewModel.state.collectAsStateWithLifecycle()

    var showAiDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (state.sourceBitmap == null) {
            viewModel.loadFromDrawable(context, R.drawable.img_bosra_theater)
        }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.loadFromUri(context, uri)
        }
    }

    val savePngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = viewModel.savePreviewToUri(context, uri)
                val msg = if (res.isSuccess) {
                    if (strings.isArabic) "تم حفظ الصورة بنجاح" else "Image saved"
                } else {
                    res.exceptionOrNull()?.localizedMessage ?: "Save failed"
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Palette, contentDescription = null, tint = SyrianGreen)
                Text(
                    text = if (strings.isArabic) "استوديو الصور" else "Photo Studio",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Row {
                IconButton(onClick = viewModel::resetEdits) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = "Reset")
                }
                IconButton(
                    onClick = { savePngLauncher.launch("thawra_studio_${System.currentTimeMillis()}.png") },
                    enabled = state.previewBitmap != null
                ) {
                    Icon(Icons.Filled.Save, contentDescription = "Save", tint = SyrianGreen)
                }
                IconButton(
                    onClick = { viewModel.sharePreview(context) },
                    enabled = state.previewBitmap != null
                ) {
                    Icon(Icons.Filled.Share, contentDescription = "Share")
                }
            }
        }

        // Preview Canvas
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SyrianBlack),
            modifier = Modifier.fillMaxWidth().height(260.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val bmp = state.previewBitmap
                if (state.isGeneratingAi) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = SyrianGreen)
                        Text(
                            text = if (strings.isArabic) "جارٍ توليد الصورة بالذكاء الاصطناعي..." else "Generating AI image (30-60s)...",
                            color = SyrianWhite
                        )
                    }
                } else if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Edited Photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(8.dp)
                    )
                }
            }
        }

        if (!state.aiError.isNullOrBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SyrianRed.copy(alpha = 0.12f)),
                border = BorderStroke(1.dp, SyrianRed),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(state.aiError.orEmpty(), color = SyrianRed, modifier = Modifier.weight(1f))
                    TextButton(onClick = viewModel::clearMessages) { Text("OK") }
                }
            }
        }

        // Source Buttons: Photo Picker + AI Generator
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier.weight(1f).height(48.dp).testTag("studio_pick_photo_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = SyrianGreen)
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text(if (strings.isArabic) "اختيار صورة" else "Pick Photo")
            }

            Button(
                onClick = { showAiDialog = true },
                modifier = Modifier.weight(1f).height(48.dp).testTag("studio_ai_generate_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen)
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = SyrianWhite)
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text(if (strings.isArabic) "توليد بالذكاء" else "AI Generate", color = SyrianWhite)
            }
        }

        // Crop Aspect Ratio
        Text(
            text = if (strings.isArabic) "قص الصورة (نسبة الأبعاد)" else "Crop Aspect Ratio",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CropAspect.entries.forEach { aspect ->
                FilterChip(
                    selected = state.cropAspect == aspect,
                    onClick = { viewModel.setCropAspect(aspect) },
                    label = { Text(aspect.titleAr) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SyrianGreen,
                        selectedLabelColor = SyrianWhite
                    )
                )
            }
        }

        // Filters
        Text(
            text = if (strings.isArabic) "الفلاتر" else "Filters",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StudioFilter.entries.forEach { filter ->
                FilterChip(
                    selected = state.selectedFilter == filter,
                    onClick = { viewModel.setFilter(filter) },
                    label = { Text(if (strings.isArabic) filter.titleAr else filter.titleEn) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SyrianGreen,
                        selectedLabelColor = SyrianWhite
                    )
                )
            }
        }

        // Resize, Brightness, Contrast Sliders
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (strings.isArabic) "تغيير الحجم: ${state.scalePercent}%" else "Resize Scale: ${state.scalePercent}%",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = state.scalePercent.toFloat(),
                    onValueChange = { viewModel.setScalePercent(it.toInt()) },
                    valueRange = 25f..100f,
                    colors = SliderDefaults.colors(thumbColor = SyrianGreen, activeTrackColor = SyrianGreen)
                )

                Text(
                    text = if (strings.isArabic) "السطوع: ${state.brightness.toInt()}" else "Brightness: ${state.brightness.toInt()}",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = state.brightness,
                    onValueChange = viewModel::setBrightness,
                    valueRange = -80f..80f,
                    colors = SliderDefaults.colors(thumbColor = SyrianGreen, activeTrackColor = SyrianGreen)
                )

                Text(
                    text = if (strings.isArabic) "التباين: ${"%.2f".format(state.contrast)}" else "Contrast: ${"%.2f".format(state.contrast)}",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = state.contrast,
                    onValueChange = viewModel::setContrast,
                    valueRange = 0.6f..1.8f,
                    colors = SliderDefaults.colors(thumbColor = SyrianRed, activeTrackColor = SyrianRed)
                )
            }
        }

        // Text Overlay
        OutlinedTextField(
            value = state.overlayText,
            onValueChange = viewModel::setOverlayText,
            label = { Text(if (strings.isArabic) "إضافة نص على الصورة" else "Add Text Overlay") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(if (strings.isArabic) "لون النص:" else "Text Color:", style = MaterialTheme.typography.labelLarge)
            val swatches = listOf(
                AndroidColor.WHITE to SyrianWhite,
                AndroidColor.parseColor("#007A3D") to SyrianGreen,
                AndroidColor.parseColor("#CE1126") to SyrianRed,
                AndroidColor.BLACK to SyrianBlack
            )
            swatches.forEach { (androidColor, composeColor) ->
                Surface(
                    shape = CircleShape,
                    color = composeColor,
                    border = BorderStroke(
                        width = if (state.overlayColorHex == androidColor) 3.dp else 1.dp,
                        color = if (state.overlayColorHex == androidColor) SyrianGreen else Color.Gray
                    ),
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { viewModel.setOverlayColor(androidColor) }
                ) {}
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showAiDialog) {
        var prompt by remember { mutableStateOf("") }
        var editExisting by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAiDialog = false },
            title = { Text(if (strings.isArabic) "مولد الصور بالذكاء الاصطناعي" else "AI Image Studio") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text(if (strings.isArabic) "صف الصورة أو التعديل المطلوب" else "Describe image or edit") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = editExisting, onCheckedChange = { editExisting = it })
                        Text(
                            text = if (strings.isArabic) "تعديل الصورة الحالية بالذكاء" else "Edit current photo",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAiDialog = false
                        viewModel.generateWithAi(prompt, editExisting, strings.isArabic)
                    }
                ) { Text(if (strings.isArabic) "توليد" else "Generate", color = SyrianGreen) }
            },
            dismissButton = {
                TextButton(onClick = { showAiDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}
