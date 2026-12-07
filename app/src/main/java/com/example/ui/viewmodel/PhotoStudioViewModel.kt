package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.repository.AiRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class StudioFilter(val titleAr: String, val titleEn: String) {
    ORIGINAL("أصلي", "Original"),
    SYRIAN_EMERALD("أخضر سوري", "Syrian Emerald"),
    WARM_BASALT("بازلت دافئ", "Warm Basalt"),
    CRIMSON_ACCENT("تباين قرمزي", "Crimson Tone"),
    MONOCHROME("أبيض وأسود", "Monochrome"),
    VINTAGE("تراثي", "Heritage")
}

enum class CropAspect(val titleAr: String, val ratio: Float?) {
    FREE("حر", null),
    SQUARE("1:1", 1f),
    CLASSIC("4:3", 4f / 3f),
    WIDE("16:9", 16f / 9f)
}

data class StudioState(
    val sourceBitmap: Bitmap? = null,
    val previewBitmap: Bitmap? = null,
    val selectedFilter: StudioFilter = StudioFilter.ORIGINAL,
    val cropAspect: CropAspect = CropAspect.FREE,
    val brightness: Float = 0f,     // -100..100
    val contrast: Float = 1f,       // 0.5..1.8
    val overlayText: String = "",
    val overlayColorHex: Int = AndroidColor.WHITE,
    val scalePercent: Int = 100,    // 25..100
    val isGeneratingAi: Boolean = false,
    val aiError: String? = null,
    val statusMessage: String? = null
)

class PhotoStudioViewModel(
    private val aiRepository: AiRepository = AiRepository()
) : ViewModel() {

    private val _state = MutableStateFlow(StudioState())
    val state: StateFlow<StudioState> = _state.asStateFlow()

    fun loadFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val opts = BitmapFactory.Options().apply { inMutable = true }
                    val decoded = BitmapFactory.decodeStream(stream, null, opts)
                    decoded?.let { downscaleIfNeeded(it, 1600) }
                }
            }
            if (bitmap != null) {
                _state.value = StudioState(sourceBitmap = bitmap, previewBitmap = bitmap)
            } else {
                _state.value = _state.value.copy(aiError = "تعذر قراءة الصورة المختارة")
            }
        }
    }

    fun loadFromDrawable(context: Context, resId: Int) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                val decoded = BitmapFactory.decodeResource(context.resources, resId)
                decoded?.let { downscaleIfNeeded(it, 1400) }
            }
            if (bitmap != null) {
                _state.value = StudioState(sourceBitmap = bitmap, previewBitmap = bitmap)
            }
        }
    }

    fun setFilter(filter: StudioFilter) {
        _state.value = _state.value.copy(selectedFilter = filter)
        recomputePreview()
    }

    fun setCropAspect(aspect: CropAspect) {
        _state.value = _state.value.copy(cropAspect = aspect)
        recomputePreview()
    }

    fun setBrightness(value: Float) {
        _state.value = _state.value.copy(brightness = value)
        recomputePreview()
    }

    fun setContrast(value: Float) {
        _state.value = _state.value.copy(contrast = value)
        recomputePreview()
    }

    fun setOverlayText(text: String) {
        _state.value = _state.value.copy(overlayText = text)
        recomputePreview()
    }

    fun setOverlayColor(colorInt: Int) {
        _state.value = _state.value.copy(overlayColorHex = colorInt)
        recomputePreview()
    }

    fun setScalePercent(percent: Int) {
        _state.value = _state.value.copy(scalePercent = percent.coerceIn(25, 100))
        recomputePreview()
    }

    fun resetEdits() {
        val src = _state.value.sourceBitmap ?: return
        _state.value = StudioState(sourceBitmap = src, previewBitmap = src)
    }

    fun generateWithAi(prompt: String, useCurrentAsReference: Boolean, isArabic: Boolean) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _state.value = _state.value.copy(isGeneratingAi = true, aiError = null)
            val reference = if (useCurrentAsReference) _state.value.previewBitmap else null
            val result = aiRepository.generateStudioImage(clean, reference)
            result.onSuccess { generated ->
                _state.value = StudioState(
                    sourceBitmap = generated,
                    previewBitmap = generated,
                    isGeneratingAi = false,
                    statusMessage = if (isArabic) "تم توليد الصورة بالذكاء الاصطناعي بنجاح" else "AI image generated"
                )
            }
            result.onFailure { err ->
                _state.value = _state.value.copy(
                    isGeneratingAi = false,
                    aiError = aiRepository.formatFriendlyAiError(err, isArabic)
                )
            }
        }
    }

    suspend fun savePreviewToUri(context: Context, uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = _state.value.previewBitmap ?: error("لا توجد صورة للحفظ")
            val out = context.contentResolver.openOutputStream(uri) ?: error("تعذر فتح مسار الحفظ")
            out.use { stream ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            Unit
        }
    }

    fun sharePreview(context: Context) {
        val bmp = _state.value.previewBitmap ?: return
        viewModelScope.launch {
            val uri = withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "studio").apply { mkdirs() }
                val file = File(dir, "thawra_studio_${System.currentTimeMillis()}.png")
                file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "مشاركة الصورة"))
        }
    }

    fun clearMessages() {
        _state.value = _state.value.copy(aiError = null, statusMessage = null)
    }

    private fun recomputePreview() {
        val current = _state.value
        val src = current.sourceBitmap ?: return
        viewModelScope.launch {
            val processed = withContext(Dispatchers.Default) {
                applyEdits(src, current)
            }
            _state.value = _state.value.copy(previewBitmap = processed)
        }
    }

    private fun applyEdits(src: Bitmap, state: StudioState): Bitmap {
        // 1. Crop aspect
        val ratio = state.cropAspect.ratio
        val cropped = if (ratio != null) {
            val srcRatio = src.width.toFloat() / src.height.toFloat()
            val targetW: Int
            val targetH: Int
            if (srcRatio > ratio) {
                targetH = src.height
                targetW = (src.height * ratio).toInt().coerceAtLeast(1)
            } else {
                targetW = src.width
                targetH = (src.width / ratio).toInt().coerceAtLeast(1)
            }
            val x = ((src.width - targetW) / 2).coerceAtLeast(0)
            val y = ((src.height - targetH) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(src, x, y, targetW, targetH)
        } else {
            src
        }

        // 2. Resize scale
        val scaledW = ((cropped.width * state.scalePercent) / 100).coerceAtLeast(64)
        val scaledH = ((cropped.height * state.scalePercent) / 100).coerceAtLeast(64)
        val working = if (scaledW != cropped.width || scaledH != cropped.height) {
            Bitmap.createScaledBitmap(cropped, scaledW, scaledH, true)
        } else {
            cropped.copy(Bitmap.Config.ARGB_8888, true)
        }

        val out = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // 3. ColorMatrix (Contrast + Brightness + Filter)
        val cm = ColorMatrix()
        val c = state.contrast
        val t = (1f - c) * 128f + state.brightness
        cm.set(
            floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )

        val filterMatrix = when (state.selectedFilter) {
            StudioFilter.ORIGINAL -> null
            StudioFilter.MONOCHROME -> ColorMatrix().apply { setSaturation(0f) }
            StudioFilter.SYRIAN_EMERALD -> ColorMatrix(
                floatArrayOf(
                    0.85f, 0f, 0f, 0f, 0f,
                    0f, 1.15f, 0f, 0f, 8f,
                    0f, 0f, 0.90f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            StudioFilter.WARM_BASALT -> ColorMatrix(
                floatArrayOf(
                    1.15f, 0f, 0f, 0f, 12f,
                    0f, 1.05f, 0f, 0f, 4f,
                    0f, 0f, 0.85f, 0f, -8f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            StudioFilter.CRIMSON_ACCENT -> ColorMatrix(
                floatArrayOf(
                    1.20f, 0f, 0f, 0f, 10f,
                    0f, 0.92f, 0f, 0f, 0f,
                    0f, 0f, 0.95f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            StudioFilter.VINTAGE -> ColorMatrix(
                floatArrayOf(
                    0.9f, 0.25f, 0.1f, 0f, 10f,
                    0.15f, 0.85f, 0.1f, 0f, 6f,
                    0.05f, 0.15f, 0.65f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
        if (filterMatrix != null) {
            cm.postConcat(filterMatrix)
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(working, 0f, 0f, paint)

        // 4. Text overlay
        if (state.overlayText.isNotBlank()) {
            val textSize = (out.width * 0.065f).coerceIn(24f, 96f)
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.argb(180, 0, 0, 0)
                this.textSize = textSize
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = state.overlayColorHex
                this.textSize = textSize
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            val x = out.width / 2f
            val y = out.height - textSize * 0.9f
            canvas.drawText(state.overlayText, x + 2f, y + 2f, shadowPaint)
            canvas.drawText(state.overlayText, x, y, textPaint)
        }
        return out
    }

    private fun downscaleIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        return Bitmap.createScaledBitmap(bitmap, (w * ratio).toInt(), (h * ratio).toInt(), true)
    }
}
