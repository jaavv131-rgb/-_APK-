package com.example.ui.codelab

import android.provider.OpenableColumns
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ExportPayload
import com.example.core.LocalAppStrings
import com.example.domain.model.CodeLanguage
import com.example.ui.common.ExportBottomSheet
import com.example.ui.theme.BasaltGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SyrianBlack
import com.example.ui.theme.SyrianCharcoal
import com.example.ui.theme.SyrianGreen
import com.example.ui.theme.SyrianGreenLight
import com.example.ui.theme.SyrianRed
import com.example.ui.theme.SyrianRedLight
import com.example.ui.theme.SyrianWhite
import com.example.ui.viewmodel.CodeLabViewModel

@Composable
fun CodeLabScreen(viewModel: CodeLabViewModel) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val clipboard = LocalClipboardManager.current

    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val files by viewModel.files.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val selectedFileId by viewModel.selectedFileId.collectAsStateWithLifecycle()
    val editorText by viewModel.editorText.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    LaunchedEffect(projects, files) {
        viewModel.ensureSelection(projects, files)
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearStatus()
        }
    }

    val activeFile = remember(files, selectedFileId) { files.firstOrNull { it.id == selectedFileId } }
    val activeLanguage = remember(activeFile) { CodeLanguage.fromName(activeFile?.languageName) }

    var showNewProjectDialog by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showHtmlPreview by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            } ?: "imported.txt"
            if (content != null) {
                viewModel.importFile(name, content)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Toolbar
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Code, contentDescription = null, tint = SyrianGreen)
                        Text(
                            text = if (strings.isArabic) "مختبر البرمجة" else "Code Lab",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row {
                        IconButton(onClick = { showNewProjectDialog = true }) {
                            Icon(Icons.Filled.CreateNewFolder, contentDescription = "New Project")
                        }
                        IconButton(onClick = { showNewFileDialog = true }) {
                            Icon(Icons.Filled.Add, contentDescription = "New File")
                        }
                        IconButton(onClick = { importLauncher.launch(arrayOf("text/*", "*/*")) }) {
                            Icon(Icons.Filled.FileOpen, contentDescription = "Import")
                        }
                        IconButton(
                            onClick = {
                                activeFile?.let { viewModel.saveCurrentFile(it) }
                            },
                            enabled = activeFile != null
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = "Save", tint = SyrianGreen)
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(editorText))
                                Toast.makeText(context, if (strings.isArabic) "تم نسخ الكود" else "Code copied", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy")
                        }
                        IconButton(
                            onClick = { showExportSheet = true },
                            enabled = activeFile != null
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = "Export")
                        }
                    }
                }

                // Projects selector
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    projects.forEach { project ->
                        FilterChip(
                            selected = project.id == selectedProjectId,
                            onClick = { viewModel.selectProject(project.id) },
                            label = { Text(project.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SyrianGreen,
                                selectedLabelColor = SyrianWhite
                            )
                        )
                    }
                }

                // Files selector
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    files.forEach { file ->
                        FilterChip(
                            selected = file.id == selectedFileId,
                            onClick = {
                                showHtmlPreview = false
                                viewModel.selectFile(file)
                            },
                            label = { Text(file.fileName) },
                            trailingIcon = if (files.size > 1) {
                                {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Delete file",
                                        modifier = Modifier.size(16.dp).padding(0.dp)
                                    )
                                }
                            } else null
                        )
                    }
                }
            }
        }

        // Execution environment capability bar (NO FAKE RUN BUTTON)
        Surface(
            color = if (activeLanguage.supportsLiveHtmlPreview)
                SyrianGreen.copy(alpha = 0.12f)
            else
                MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (activeLanguage.supportsLiveHtmlPreview) Icons.Filled.Preview else Icons.Filled.Info,
                        contentDescription = null,
                        tint = if (activeLanguage.supportsLiveHtmlPreview) SyrianGreen else BasaltGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (activeLanguage.supportsLiveHtmlPreview) {
                            if (strings.isArabic) "بيئة معاينة محلية متاحة لـ ${activeLanguage.displayName}" else "Local preview ready for ${activeLanguage.displayName}"
                        } else {
                            if (strings.isArabic)
                                "${activeLanguage.displayName}: محرر ومشروع محفوظ (لا تتوفر بيئة تنفيذ محلية على الجهاز)"
                            else
                                "${activeLanguage.displayName}: Editor & project saved (no local device runtime)"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                if (activeLanguage.supportsLiveHtmlPreview) {
                    Button(
                        onClick = { showHtmlPreview = !showHtmlPreview },
                        colors = ButtonDefaults.buttonColors(containerColor = SyrianGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("codelab_html_preview_button")
                    ) {
                        Text(
                            text = if (showHtmlPreview) {
                                if (strings.isArabic) "العودة للمحرر" else "Code"
                            } else {
                                if (strings.isArabic) "معاينة حية" else "Live Preview"
                            },
                            color = SyrianWhite
                        )
                    }
                }
            }
        }

        // Editor or WebView Preview (always LTR for code)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (showHtmlPreview && activeLanguage.supportsLiveHtmlPreview) {
                val htmlContent = remember(editorText, activeLanguage) {
                    when (activeLanguage) {
                        CodeLanguage.HTML -> editorText
                        CodeLanguage.CSS -> "<html><head><style>$editorText</style></head><body><h1>CSS Preview</h1><div class='card'>تورة AI</div></body></html>"
                        CodeLanguage.JAVASCRIPT -> "<html><body><pre id='out'></pre><script>console.log=function(m){document.getElementById('out').innerText+=m+'\\n';};$editorText</script></body></html>"
                        else -> editorText
                    }
                }
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = (activeLanguage == CodeLanguage.JAVASCRIPT || activeLanguage == CodeLanguage.HTML)
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                        }
                    },
                    update = { webView ->
                        webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    SyntaxHighlightedCodeEditor(
                        code = editorText,
                        language = activeLanguage,
                        onCodeChange = viewModel::updateEditorText,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    if (showNewProjectDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewProjectDialog = false },
            title = { Text(if (strings.isArabic) "مشروع برمجي جديد" else "New Code Project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (strings.isArabic) "اسم المشروع" else "Project Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(if (strings.isArabic) "الوصف" else "Description") }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createProject(name, desc)
                        showNewProjectDialog = false
                    }
                ) { Text(if (strings.isArabic) "إنشاء" else "Create", color = SyrianGreen) }
            },
            dismissButton = {
                TextButton(onClick = { showNewProjectDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showNewFileDialog) {
        var fileName by remember { mutableStateOf("") }
        var chosenLang by remember { mutableStateOf(CodeLanguage.PYTHON) }
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text(if (strings.isArabic) "ملف جديد" else "New File") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = fileName,
                        onValueChange = { fileName = it },
                        label = { Text(if (strings.isArabic) "اسم الملف" else "File Name") },
                        singleLine = true
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CodeLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = lang == chosenLang,
                                onClick = { chosenLang = lang },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createFile(fileName, chosenLang)
                        showNewFileDialog = false
                    }
                ) { Text(if (strings.isArabic) "إضافة" else "Add", color = SyrianGreen) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showExportSheet && activeFile != null) {
        ExportBottomSheet(
            payload = ExportPayload(
                title = activeFile.fileName,
                sourceSection = "Code Lab (${activeLanguage.displayName})",
                body = editorText,
                isRtl = false
            ),
            onDismiss = { showExportSheet = false }
        )
    }
}

@Composable
private fun SyntaxHighlightedCodeEditor(
    code: String,
    language: CodeLanguage,
    onCodeChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lineCount = remember(code) { code.count { it == '\n' } + 1 }
    val scrollState = rememberScrollState()

    Surface(color = SyrianBlack, modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(12.dp)
        ) {
            // Line numbers column
            Surface(
                color = SyrianCharcoal,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, SyrianWhite.copy(alpha = 0.08f))
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                    for (line in 1..lineCount) {
                        Text(
                            text = line.toString(),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = SyrianWhite.copy(alpha = 0.45f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            BasicTextField(
                value = code,
                onValueChange = onCodeChange,
                textStyle = TextStyle(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    color = SyrianWhite
                ),
                cursorBrush = SolidColor(SyrianGreenLight),
                visualTransformation = remember(language) { CodeSyntaxTransformation(language) },
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp)
                    .testTag("codelab_editor_field")
            )
        }
    }
}

private class CodeSyntaxTransformation(private val language: CodeLanguage) : VisualTransformation {
    private val keywords = setOf(
        "fun", "val", "var", "data", "class", "package", "import", "return", "if", "else", "for", "while",
        "def", "print", "in", "from", "as", "const", "let", "function", "true", "false", "null", "None"
    )

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val highlighted = buildAnnotatedString {
            append(raw)
            // Strings
            Regex("\"[^\"]*\"|'[^']*'").findAll(raw).forEach { match ->
                addStyle(SpanStyle(color = BasaltGold), match.range.first, match.range.last + 1)
            }
            // Comments
            Regex("(#|//)[^\\n]*").findAll(raw).forEach { match ->
                addStyle(SpanStyle(color = Color(0xFF7A8B82)), match.range.first, match.range.last + 1)
            }
            // HTML/XML tags
            if (language == CodeLanguage.HTML || language == CodeLanguage.CSS) {
                Regex("</?[a-zA-Z0-9_-]+[^>]*>").findAll(raw).forEach { match ->
                    addStyle(SpanStyle(color = SyrianRedLight), match.range.first, match.range.last + 1)
                }
            }
            // Keywords
            Regex("\\b[a-zA-Z_][a-zA-Z0-9_]*\\b").findAll(raw).forEach { match ->
                if (match.value in keywords) {
                    addStyle(
                        SpanStyle(color = SyrianGreenLight, fontWeight = FontWeight.SemiBold),
                        match.range.first,
                        match.range.last + 1
                    )
                }
            }
        }
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}
