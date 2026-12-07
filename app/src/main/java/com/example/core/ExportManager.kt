package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.domain.model.ExportFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExportPayload(
    val title: String,
    val sourceSection: String,
    val body: String,
    val isRtl: Boolean = true,
    val metadata: Map<String, String> = emptyMap()
)

object ExportManager {

    suspend fun writeToUri(
        context: Context,
        uri: Uri,
        format: ExportFormat,
        payload: ExportPayload
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val out = context.contentResolver.openOutputStream(uri)
                ?: error("Unable to open destination file stream")
            out.use { stream ->
                writeFormatted(format, payload, stream)
            }
        }
    }

    suspend fun createShareableFile(
        context: Context,
        format: ExportFormat,
        payload: ExportPayload
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = payload.title
                .replace(Regex("[^\\p{L}\\p{N}_-]+"), "_")
                .trim('_')
                .ifBlank { "thawra_plus_export" }
            val file = File(exportDir, "${safeName}_${System.currentTimeMillis()}.${format.extension}")
            file.outputStream().use { stream ->
                writeFormatted(format, payload, stream)
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        }
    }

    fun launchShareIntent(context: Context, uri: Uri, format: ExportFormat, title: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, title))
    }

    private fun writeFormatted(
        format: ExportFormat,
        payload: ExportPayload,
        stream: OutputStream
    ) {
        when (format) {
            ExportFormat.TXT -> writeTxt(payload, stream)
            ExportFormat.JSON -> writeJson(payload, stream)
            ExportFormat.HTML -> writeHtml(payload, stream)
            ExportFormat.WORD -> writeWordDocument(payload, stream)
            ExportFormat.PDF -> writePdf(payload, stream)
        }
    }

    private fun timestampString(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

    private fun writeTxt(payload: ExportPayload, stream: OutputStream) {
        val builder = StringBuilder()
        builder.appendLine("تورة AI")
        builder.appendLine("====================================")
        builder.appendLine("${payload.title} (${payload.sourceSection})")
        builder.appendLine("Date: ${timestampString()}")
        payload.metadata.forEach { (k, v) -> builder.appendLine("$k: $v") }
        builder.appendLine("====================================")
        builder.appendLine()
        builder.append(payload.body)
        stream.write(builder.toString().toByteArray(Charsets.UTF_8))
    }

    private fun writeJson(payload: ExportPayload, stream: OutputStream) {
        val json = JSONObject().apply {
            put("app", "تورة AI")
            put("title", payload.title)
            put("section", payload.sourceSection)
            put("direction", if (payload.isRtl) "rtl" else "ltr")
            put("exportedAt", timestampString())
            put("metadata", JSONObject(payload.metadata))
            put("content", payload.body)
        }
        stream.write(json.toString(2).toByteArray(Charsets.UTF_8))
    }

    private fun writeHtml(payload: ExportPayload, stream: OutputStream) {
        val dir = if (payload.isRtl) "rtl" else "ltr"
        val escapedTitle = escapeHtml(payload.title)
        val escapedSection = escapeHtml(payload.sourceSection)
        val escapedBody = escapeHtml(payload.body).replace("\n", "<br/>\n")
        val metaHtml = payload.metadata.entries.joinToString("") { (k, v) ->
            "<span><strong>${escapeHtml(k)}:</strong> ${escapeHtml(v)}</span> "
        }
        val html = """
            <!DOCTYPE html>
            <html lang="${if (payload.isRtl) "ar" else "en"}" dir="$dir">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>$escapedTitle - تورة AI</title>
              <style>
                body { font-family: system-ui, -apple-system, sans-serif; margin: 0; background: #f6f8f6; color: #121815; }
                .flag { display: flex; height: 8px; }
                .g { flex:1; background:#007A3D; } .w { flex:1; background:#FFFFFF; } .r { flex:1; background:#CE1126; } .b { flex:1; background:#0D1110; }
                .container { max-width: 820px; margin: 24px auto; background: #ffffff; border-radius: 16px; padding: 28px; box-shadow: 0 6px 24px rgba(0,0,0,0.06); }
                h1 { color: #007A3D; margin-top: 0; }
                .meta { font-size: 13px; color: #4f5d55; margin-bottom: 18px; border-bottom: 1px solid #d9e2dc; padding-bottom: 12px; }
                .content { line-height: 1.8; font-size: 15px; white-space: pre-wrap; }
              </style>
            </head>
            <body>
              <div class="flag"><div class="g"></div><div class="w"></div><div class="r"></div><div class="b"></div></div>
              <div class="container">
                <h1>$escapedTitle</h1>
                <div class="meta">$escapedSection • ${timestampString()} • $metaHtml</div>
                <div class="content">$escapedBody</div>
              </div>
            </body>
            </html>
        """.trimIndent()
        stream.write(html.toByteArray(Charsets.UTF_8))
    }

    private fun writeWordDocument(payload: ExportPayload, stream: OutputStream) {
        val dir = if (payload.isRtl) "rtl" else "ltr"
        val align = if (payload.isRtl) "right" else "left"
        val escapedTitle = escapeHtml(payload.title)
        val escapedSection = escapeHtml(payload.sourceSection)
        val escapedBody = escapeHtml(payload.body).replace("\n", "<br/>\n")
        val metaHtml = payload.metadata.entries.joinToString(" • ") { (k, v) ->
            "<b>${escapeHtml(k)}:</b> ${escapeHtml(v)}"
        }
        // Word-compatible MHTML/HTML (.doc) with UTF-8 BOM & Office XML namespace so MS Word, Google Docs & WPS render Arabic RTL cleanly
        val wordDoc = """
            <html xmlns:o="urn:schemas-microsoft-com:office:office"
                  xmlns:w="urn:schemas-microsoft-com:office:word"
                  xmlns="http://www.w3.org/TR/REC-html40"
                  dir="$dir" lang="${if (payload.isRtl) "ar" else "en"}">
            <head>
              <meta http-equiv="Content-Type" content="text/html; charset=UTF-8" />
              <title>$escapedTitle</title>
              <style>
                body { font-family: 'Arial', 'Tahoma', sans-serif; direction: $dir; text-align: $align; color: #121815; line-height: 1.75; }
                .header { border-bottom: 4px solid #007A3D; padding-bottom: 10px; margin-bottom: 16px; }
                h1 { color: #007A3D; font-size: 20pt; margin: 0 0 6px 0; }
                .meta { color: #4F5D55; font-size: 10pt; }
                .content { font-size: 12pt; white-space: pre-wrap; }
              </style>
            </head>
            <body>
              <div class="header">
                <h1>$escapedTitle</h1>
                <div class="meta">تورة AI • $escapedSection • ${timestampString()}${if (metaHtml.isNotBlank()) " • $metaHtml" else ""}</div>
              </div>
              <div class="content">$escapedBody</div>
            </body>
            </html>
        """.trimIndent()
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        stream.write(bom)
        stream.write(wordDoc.toByteArray(Charsets.UTF_8))
    }

    private fun writePdf(payload: ExportPayload, stream: OutputStream) {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 44
        val contentWidth = pageWidth - margin * 2

        val pdfDocument = PdfDocument()
        try {
            val headerPaint = Paint().apply { color = AndroidColor.parseColor("#007A3D") }
            val redAccentPaint = Paint().apply { color = AndroidColor.parseColor("#CE1126") }
            val blackAccentPaint = Paint().apply { color = AndroidColor.parseColor("#0D1110") }

            val titlePaint = TextPaint().apply {
                color = AndroidColor.parseColor("#007A3D")
                textSize = 18f
                isAntiAlias = true
                isFakeBoldText = true
            }
            val metaPaint = TextPaint().apply {
                color = AndroidColor.parseColor("#4F5D55")
                textSize = 10f
                isAntiAlias = true
            }
            val bodyPaint = TextPaint().apply {
                color = AndroidColor.parseColor("#121815")
                textSize = 12f
                isAntiAlias = true
            }

            val fullText = buildString {
                appendLine(payload.body)
            }

            val alignment = if (payload.isRtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
            val staticLayout = StaticLayout.Builder
                .obtain(fullText, 0, fullText.length, bodyPaint, contentWidth)
                .setAlignment(alignment)
                .setLineSpacing(4f, 1.15f)
                .build()

            var pageIndex = 1
            var lineStart = 0
            val totalLines = staticLayout.lineCount.coerceAtLeast(1)

            while (lineStart < totalLines) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas: Canvas = page.canvas

                // Syrian flag top bar
                val stripeW = pageWidth / 3f
                canvas.drawRect(0f, 0f, stripeW, 8f, headerPaint)
                canvas.drawRect(stripeW, 0f, stripeW * 2f, 8f, redAccentPaint)
                canvas.drawRect(stripeW * 2f, 0f, pageWidth.toFloat(), 8f, blackAccentPaint)

                var yCursor = 34f
                if (pageIndex == 1) {
                    val titleLayout = StaticLayout.Builder
                        .obtain(payload.title, 0, payload.title.length, titlePaint, contentWidth)
                        .setAlignment(alignment)
                        .build()
                    canvas.save()
                    canvas.translate(margin.toFloat(), yCursor)
                    titleLayout.draw(canvas)
                    canvas.restore()
                    yCursor += titleLayout.height + 6f

                    val metaText = "تورة AI • ${payload.sourceSection} • ${timestampString()}"
                    val metaLayout = StaticLayout.Builder
                        .obtain(metaText, 0, metaText.length, metaPaint, contentWidth)
                        .setAlignment(alignment)
                        .build()
                    canvas.save()
                    canvas.translate(margin.toFloat(), yCursor)
                    metaLayout.draw(canvas)
                    canvas.restore()
                    yCursor += metaLayout.height + 16f
                }

                val availableHeight = pageHeight - yCursor - margin
                var lineEnd = lineStart
                val startTop = staticLayout.getLineTop(lineStart)
                while (lineEnd < totalLines && (staticLayout.getLineBottom(lineEnd) - startTop) <= availableHeight) {
                    lineEnd++
                }
                if (lineEnd == lineStart) {
                    lineEnd = (lineStart + 1).coerceAtMost(totalLines)
                }

                canvas.save()
                canvas.translate(margin.toFloat(), yCursor - startTop)
                canvas.clipRect(0f, startTop.toFloat(), contentWidth.toFloat(), staticLayout.getLineBottom(lineEnd - 1).toFloat())
                staticLayout.draw(canvas)
                canvas.restore()

                pdfDocument.finishPage(page)
                lineStart = lineEnd
                pageIndex++
            }

            pdfDocument.writeTo(stream)
        } finally {
            pdfDocument.close()
        }
    }

    private fun escapeHtml(input: String): String =
        input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
}
