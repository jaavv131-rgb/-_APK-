package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "code_projects")
data class CodeProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "code_files",
    foreignKeys = [
        ForeignKey(
            entity = CodeProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class CodeFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val fileName: String,
    val languageName: String,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val queryText: String,
    val category: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "browser_history")
data class BrowserHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "browser_bookmarks", indices = [Index(value = ["url"], unique = true)])
data class BrowserBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface CodeLabDao {
    @Query("SELECT * FROM code_projects ORDER BY updatedAt DESC")
    fun observeProjects(): Flow<List<CodeProjectEntity>>

    @Query("SELECT * FROM code_files WHERE projectId = :projectId ORDER BY id ASC")
    fun observeFilesForProject(projectId: Long): Flow<List<CodeFileEntity>>

    @Query("SELECT COUNT(*) FROM code_projects")
    suspend fun projectCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: CodeProjectEntity): Long

    @Update
    suspend fun updateProject(project: CodeProjectEntity)

    @Query("DELETE FROM code_projects WHERE id = :projectId")
    suspend fun deleteProject(projectId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFile(file: CodeFileEntity): Long

    @Update
    suspend fun updateFile(file: CodeFileEntity)

    @Query("DELETE FROM code_files WHERE id = :fileId")
    suspend fun deleteFile(fileId: Long)
}

@Dao
interface SearchAndBrowserDao {
    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT 40")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSearchHistory(entry: SearchHistoryEntity): Long

    @Query("DELETE FROM search_history WHERE queryText = :queryText")
    suspend fun deleteSearchQuery(queryText: String)

    @Query("DELETE FROM search_history WHERE id = :id")
    suspend fun deleteSearchHistoryById(id: Long)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()

    @Query("SELECT * FROM browser_history ORDER BY visitedAt DESC LIMIT 100")
    fun observeBrowserHistory(): Flow<List<BrowserHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBrowserHistory(entry: BrowserHistoryEntity): Long

    @Query("DELETE FROM browser_history")
    suspend fun clearBrowserHistory()

    @Query("SELECT * FROM browser_bookmarks ORDER BY createdAt DESC")
    fun observeBookmarks(): Flow<List<BrowserBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BrowserBookmarkEntity): Long

    @Query("DELETE FROM browser_bookmarks WHERE url = :url")
    suspend fun deleteBookmarkByUrl(url: String)
}

@Database(
    entities = [
        CodeProjectEntity::class,
        CodeFileEntity::class,
        SearchHistoryEntity::class,
        BrowserHistoryEntity::class,
        BrowserBookmarkEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class CodeLabDatabase : RoomDatabase() {
    abstract fun codeLabDao(): CodeLabDao
    abstract fun searchAndBrowserDao(): SearchAndBrowserDao

    companion object {
        @Volatile
        private var INSTANCE: CodeLabDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `search_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `queryText` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `browser_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `visitedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `browser_bookmarks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_browser_bookmarks_url` ON `browser_bookmarks` (`url`)"
                )
            }
        }

        fun getInstance(context: Context): CodeLabDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    CodeLabDatabase::class.java,
                    "thawra_codelab.db"
                ).addMigrations(MIGRATION_1_2).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
