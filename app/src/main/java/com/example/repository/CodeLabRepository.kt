package com.example.repository

import com.example.data.local.CodeFileEntity
import com.example.data.local.CodeLabDao
import com.example.data.local.CodeProjectEntity
import com.example.domain.model.CodeLanguage
import kotlinx.coroutines.flow.Flow

class CodeLabRepository(private val dao: CodeLabDao) {

    val projects: Flow<List<CodeProjectEntity>> = dao.observeProjects()

    fun filesForProject(projectId: Long): Flow<List<CodeFileEntity>> =
        dao.observeFilesForProject(projectId)

    suspend fun ensureStarterProject() {
        if (dao.projectCount() == 0) {
            val projectId = dao.insertProject(
                CodeProjectEntity(
                    name = "مشروع تورة AI الأول",
                    description = "قالب جاهز بلغات HTML و Python و Kotlin"
                )
            )
            dao.insertFile(
                CodeFileEntity(
                    projectId = projectId,
                    fileName = "index.html",
                    languageName = CodeLanguage.HTML.name,
                    content = """<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
  <meta charset="UTF-8" />
  <style>
    body { font-family: sans-serif; background: #0D1110; color: #FFFFFF; padding: 24px; }
    .card { border-top: 6px solid #007A3D; background: #1E2622; padding: 20px; border-radius: 16px; }
    h1 { color: #149E57; margin-top: 0; }
    .stars { color: #CE1126; font-size: 24px; letter-spacing: 8px; }
  </style>
</head>
<body>
  <div class="card">
    <div class="stars">★ ★ ★</div>
    <h1>مرحباً بك في مختبر تورة AI</h1>
    <p>هذه معاينة حية لملف HTML و CSS محلي بالكامل.</p>
  </div>
</body>
</html>"""
                )
            )
            dao.insertFile(
                CodeFileEntity(
                    projectId = projectId,
                    fileName = "main.py",
                    languageName = CodeLanguage.PYTHON.name,
                    content = """# تورة AI Code Lab - Python
governorates = ["درعا", "دمشق", "حلب", "حمص", "حماة", "اللاذقية"]

for idx, city in enumerate(governorates, start=1):
    print(f"{idx}. {city} - سوريا")
"""
                )
            )
            dao.insertFile(
                CodeFileEntity(
                    projectId = projectId,
                    fileName = "Main.kt",
                    languageName = CodeLanguage.KOTLIN.name,
                    content = """package com.thawraplus.sample

data class SyrianLandmark(val city: String, val monument: String)

fun main() {
    val bosra = SyrianLandmark("درعا", "مدرج بصرى الشام الأثري")
    println("تورة AI: ${'$'}{bosra.city} - ${'$'}{bosra.monument}")
}
"""
                )
            )
        }
    }

    suspend fun createProject(name: String, description: String): Long {
        val projectId = dao.insertProject(
            CodeProjectEntity(
                name = name.trim().ifBlank { "مشروع جديد" },
                description = description.trim()
            )
        )
        dao.insertFile(
            CodeFileEntity(
                projectId = projectId,
                fileName = "index.html",
                languageName = CodeLanguage.HTML.name,
                content = "<h2 dir=\"rtl\">مشروع $name</h2>"
            )
        )
        return projectId
    }

    suspend fun deleteProject(projectId: Long) = dao.deleteProject(projectId)

    suspend fun createFile(projectId: Long, fileName: String, language: CodeLanguage, initialContent: String = ""): Long {
        val normalizedName = if (fileName.contains('.')) fileName.trim() else "${fileName.trim()}.${language.extension}"
        return dao.insertFile(
            CodeFileEntity(
                projectId = projectId,
                fileName = normalizedName.ifBlank { "script.${language.extension}" },
                languageName = language.name,
                content = initialContent
            )
        )
    }

    suspend fun saveFile(file: CodeFileEntity, newContent: String) {
        dao.updateFile(
            file.copy(
                content = newContent,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteFile(fileId: Long) = dao.deleteFile(fileId)
}
