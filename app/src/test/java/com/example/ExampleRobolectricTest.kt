package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.ExportManager
import com.example.core.ExportPayload
import com.example.data.local.CodeLabDatabase
import com.example.domain.model.CodeLanguage
import com.example.domain.model.ExportFormat
import com.example.repository.CodeLabRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: CodeLabDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, CodeLabDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun appResourcesReflectTawraAiIdentity() {
        assertEquals("تورة AI", context.getString(R.string.app_name))
        assertEquals("تورة AI", context.getString(R.string.app_name_ar))
    }

    @Test
    fun codeLabRepositoryCreatesAndPersistsProjectsAndFiles() = runTest {
        val repo = CodeLabRepository(db.codeLabDao())
        repo.ensureStarterProject()

        val projects = repo.projects.first()
        assertEquals(1, projects.size)
        val projectId = projects.first().id

        val initialFiles = repo.filesForProject(projectId).first()
        assertEquals(3, initialFiles.size)

        val newId = repo.createFile(projectId, "notes.py", CodeLanguage.PYTHON, "print('Syria')")
        val updatedFiles = repo.filesForProject(projectId).first()
        assertTrue(updatedFiles.any { it.id == newId && it.fileName == "notes.py" })
    }

    @Test
    fun exportManagerGeneratesTxtHtmlAndJsonWithArabicRtl() = runTest {
        val payload = ExportPayload(
            title = "اختبار تورة AI",
            sourceSection = "Unit Test",
            body = "مرحباً بكم في تطبيق تورة AI من درعا إلى كل سوريا.",
            isRtl = true,
            metadata = mapOf("lang" to "ar")
        )

        listOf(ExportFormat.TXT, ExportFormat.HTML, ExportFormat.WORD, ExportFormat.JSON).forEach { format ->
            val outFile = File(context.cacheDir, "test_export.${format.extension}")
            val result = ExportManager.writeToUri(context, Uri.fromFile(outFile), format, payload)
            assertTrue(
                "Export failed for ${format.name}: ${result.exceptionOrNull()?.stackTraceToString()}",
                result.isSuccess
            )
            val content = outFile.readText(Charsets.UTF_8)
            assertTrue("Missing Arabic title for ${format.name}", content.contains("اختبار تورة AI"))
            if (format == ExportFormat.HTML || format == ExportFormat.WORD) {
                assertTrue(content.contains("dir=\"rtl\""))
            }
        }
    }

    @Test
    fun searchAndBrowserDaoPersistsHistoryAndBookmarks() = runTest {
        val dao = db.searchAndBrowserDao()
        dao.insertSearchHistory(
            com.example.data.local.SearchHistoryEntity(
                queryText = "تورة AI",
                category = com.example.domain.model.SearchCategory.ALL.name
            )
        )
        val searchItems = dao.observeSearchHistory().first()
        assertEquals(1, searchItems.size)
        assertEquals("تورة AI", searchItems.first().queryText)

        dao.insertBookmark(
            com.example.data.local.BrowserBookmarkEntity(
                title = "Wikipedia Arabic",
                url = "https://ar.wikipedia.org"
            )
        )
        dao.insertBrowserHistory(
            com.example.data.local.BrowserHistoryEntity(
                title = "Wikipedia Arabic",
                url = "https://ar.wikipedia.org"
            )
        )
        assertEquals(1, dao.observeBookmarks().first().size)
        assertEquals(1, dao.observeBrowserHistory().first().size)

        dao.deleteBookmarkByUrl("https://ar.wikipedia.org")
        dao.clearBrowserHistory()
        dao.clearSearchHistory()
        assertTrue(dao.observeBookmarks().first().isEmpty())
        assertTrue(dao.observeBrowserHistory().first().isEmpty())
        assertTrue(dao.observeSearchHistory().first().isEmpty())
    }
}
