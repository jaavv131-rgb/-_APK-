package com.example.domain.model

enum class CodeLanguage(
    val displayName: String,
    val extension: String,
    val supportsLiveHtmlPreview: Boolean
) {
    PYTHON("Python", "py", false),
    HTML("HTML", "html", true),
    CSS("CSS", "css", true),
    JAVASCRIPT("JavaScript", "js", true),
    KOTLIN("Kotlin", "kt", false);

    companion object {
        fun fromExtension(ext: String): CodeLanguage = when (ext.lowercase()) {
            "py" -> PYTHON
            "html", "htm" -> HTML
            "css" -> CSS
            "js" -> JAVASCRIPT
            "kt", "kts" -> KOTLIN
            else -> KOTLIN
        }

        fun fromName(name: String?): CodeLanguage =
            entries.firstOrNull { it.name == name } ?: KOTLIN
    }
}

enum class ExportFormat(val extension: String, val mimeType: String, val label: String) {
    PDF("pdf", "application/pdf", "PDF"),
    WORD("doc", "application/msword", "WORD"),
    HTML("html", "text/html", "HTML"),
    TXT("txt", "text/plain", "TXT"),
    JSON("json", "application/json", "JSON")
}
