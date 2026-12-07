package com.example.ui.common

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ExportManager
import com.example.core.ExportPayload
import com.example.core.LocalAppStrings
import com.example.domain.model.ExportFormat
import com.example.ui.theme.SyrianGreen
import com.example.ui.theme.SyrianWhite
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportBottomSheet(
    payload: ExportPayload,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var pendingFormat by remember { mutableStateOf(ExportFormat.PDF) }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = ExportManager.writeToUri(context, uri, pendingFormat, payload)
                val msg = if (res.isSuccess) {
                    if (strings.isArabic) "تم تصدير الملف بصيغة ${pendingFormat.label}" else "Exported as ${pendingFormat.label}"
                } else {
                    res.exceptionOrNull()?.localizedMessage ?: "Export failed"
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                onDismiss()
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.exportTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (strings.isArabic)
                    "اختر صيغة التصدير لحفظ الملف عبر نظام الملفات الرسمي أو مشاركته مباشرة مع دعم كامل للغة العربية (RTL)."
                else
                    "Choose export format to save via SAF or share directly with Arabic RTL support.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ExportFormat.entries.forEach { format ->
                val icon = when (format) {
                    ExportFormat.PDF -> Icons.Filled.PictureAsPdf
                    ExportFormat.HTML -> Icons.Filled.Code
                    ExportFormat.WORD, ExportFormat.TXT, ExportFormat.JSON -> Icons.Filled.Description
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            pendingFormat = format
                            val safeBase = payload.title.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").ifBlank { "thawra_export" }
                            saveDocumentLauncher.launch("$safeBase.${format.extension}")
                        },
                        modifier = Modifier.weight(1.4f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen)
                    ) {
                        Icon(icon, contentDescription = null, tint = SyrianWhite)
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text(
                            text = if (strings.isArabic) "حفظ ${format.label}" else "Save ${format.label}",
                            color = SyrianWhite
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val res = ExportManager.createShareableFile(context, format, payload)
                                res.onSuccess { uri ->
                                    ExportManager.launchShareIntent(context, uri, format, payload.title)
                                    onDismiss()
                                }
                                res.onFailure {
                                    Toast.makeText(context, it.localizedMessage ?: "Share failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(Modifier.padding(horizontal = 3.dp))
                        Text(if (strings.isArabic) "مشاركة" else "Share")
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
