package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.example.model.ParsedChapter
import kotlinx.coroutines.flow.Flow

private const val PARAGRAPH_SEPARATOR = "\u001E"

@Entity(tableName = "local_books")
data class LocalBookEntity(
    @PrimaryKey val bookId: String,
    val ownerId: String,
    val title: String,
    val author: String,
    val format: String,
    val coverPath: String?,
    val fileHash: String,
    val totalChapters: Int,
    val currentChapterIndex: Int = 0,
    val currentParagraphIndex: Int = 0,
    val progressPercent: Double = 0.0,
    val currentChapterTitle: String = "",
    val createdAtMillis: Long,
    val updatedAtMillis: Long = createdAtMillis
)

@Entity(
    tableName = "local_chapters",
    primaryKeys = ["bookId", "chapterIndex"]
)
data class LocalChapterEntity(
    val bookId: String,
    val chapterIndex: Int,
    val title: String,
    val paragraphsEncoded: String
) {
    fun toParsedChapter(): ParsedChapter {
        val list = if (paragraphsEncoded.isEmpty()) {
            emptyList()
        } else {
            paragraphsEncoded.split(PARAGRAPH_SEPARATOR).filter { it.isNotBlank() }
        }
        return ParsedChapter(
            index = chapterIndex,
            title = title,
            paragraphs = list
        )
    }

    companion object {
        fun fromParsed(bookId: String, chapter: ParsedChapter): LocalChapterEntity {
            val cleaned = chapter.paragraphs
                .map { it.replace(PARAGRAPH_SEPARATOR, " ").trim() }
                .filter { it.isNotEmpty() }
            return LocalChapterEntity(
                bookId = bookId,
                chapterIndex = chapter.index,
                title = chapter.title,
                paragraphsEncoded = cleaned.joinToString(PARAGRAPH_SEPARATOR)
            )
        }
    }
}

@Entity(tableName = "local_bookmarks")
data class LocalBookmarkEntity(
    @PrimaryKey val bookmarkId: String,
    val ownerId: String,
    val bookId: String,
    val bookTitle: String,
    val chapterIndex: Int,
    val chapterTitle: String,
    val paragraphIndex: Int,
    val excerpt: String,
    val createdAtMillis: Long
)

@Entity(tableName = "local_notes")
data class LocalNoteEntity(
    @PrimaryKey val noteId: String,
    val ownerId: String,
    val bookId: String,
    val bookTitle: String,
    val chapterIndex: Int,
    val chapterTitle: String,
    val paragraphIndex: Int,
    val highlightedText: String,
    val noteContent: String,
    val highlightColor: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Dao
interface LocalBookDao {
    @Query("SELECT * FROM local_books WHERE ownerId = :ownerId ORDER BY updatedAtMillis DESC")
    fun observeBooksForOwner(ownerId: String): Flow<List<LocalBookEntity>>

    @Query("SELECT * FROM local_books WHERE ownerId = :ownerId ORDER BY updatedAtMillis DESC")
    suspend fun getBooksForOwner(ownerId: String): List<LocalBookEntity>

    @Query("SELECT * FROM local_books WHERE bookId = :bookId LIMIT 1")
    suspend fun getBookById(bookId: String): LocalBookEntity?

    @Query("SELECT * FROM local_chapters WHERE bookId = :bookId ORDER BY chapterIndex ASC")
    suspend fun getChaptersForBook(bookId: String): List<LocalChapterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: LocalBookEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapters(chapters: List<LocalChapterEntity>)

    @Query(
        "UPDATE local_books SET currentChapterIndex = :chapterIndex, " +
            "currentParagraphIndex = :paragraphIndex, progressPercent = :progressPercent, " +
            "currentChapterTitle = :chapterTitle, updatedAtMillis = :updatedAtMillis " +
            "WHERE bookId = :bookId"
    )
    suspend fun updateBookProgress(
        bookId: String,
        chapterIndex: Int,
        paragraphIndex: Int,
        progressPercent: Double,
        chapterTitle: String,
        updatedAtMillis: Long
    )

    @Query("DELETE FROM local_chapters WHERE bookId = :bookId")
    suspend fun deleteChaptersForBook(bookId: String)

    @Query("DELETE FROM local_books WHERE bookId = :bookId")
    suspend fun deleteBookById(bookId: String)

    // Bookmarks
    @Query("SELECT * FROM local_bookmarks WHERE ownerId = :ownerId ORDER BY createdAtMillis DESC")
    fun observeBookmarksForOwner(ownerId: String): Flow<List<LocalBookmarkEntity>>

    @Query("SELECT * FROM local_bookmarks WHERE ownerId = :ownerId")
    suspend fun getBookmarksForOwner(ownerId: String): List<LocalBookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: LocalBookmarkEntity)

    @Query("DELETE FROM local_bookmarks WHERE bookmarkId = :bookmarkId")
    suspend fun deleteBookmarkById(bookmarkId: String)

    @Query("DELETE FROM local_bookmarks WHERE bookId = :bookId")
    suspend fun deleteBookmarksForBook(bookId: String)

    // Notes
    @Query("SELECT * FROM local_notes WHERE ownerId = :ownerId ORDER BY updatedAtMillis DESC")
    fun observeNotesForOwner(ownerId: String): Flow<List<LocalNoteEntity>>

    @Query("SELECT * FROM local_notes WHERE ownerId = :ownerId")
    suspend fun getNotesForOwner(ownerId: String): List<LocalNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: LocalNoteEntity)

    @Query("DELETE FROM local_notes WHERE noteId = :noteId")
    suspend fun deleteNoteById(noteId: String)

    @Query("DELETE FROM local_notes WHERE bookId = :bookId")
    suspend fun deleteNotesForBook(bookId: String)

    // Clear all for owner
    @Query("DELETE FROM local_chapters WHERE bookId IN (SELECT bookId FROM local_books WHERE ownerId = :ownerId)")
    suspend fun deleteAllChaptersForOwner(ownerId: String)

    @Query("DELETE FROM local_books WHERE ownerId = :ownerId")
    suspend fun deleteAllBooksForOwner(ownerId: String)

    @Query("DELETE FROM local_bookmarks WHERE ownerId = :ownerId")
    suspend fun deleteAllBookmarksForOwner(ownerId: String)

    @Query("DELETE FROM local_notes WHERE ownerId = :ownerId")
    suspend fun deleteAllNotesForOwner(ownerId: String)

    @Transaction
    suspend fun upsertBookWithChapters(book: LocalBookEntity, chapters: List<LocalChapterEntity>) {
        insertBook(book)
        deleteChaptersForBook(book.bookId)
        insertChapters(chapters)
    }

    @Transaction
    suspend fun deleteBookCompletely(bookId: String) {
        deleteChaptersForBook(bookId)
        deleteBookmarksForBook(bookId)
        deleteNotesForBook(bookId)
        deleteBookById(bookId)
    }

    @Transaction
    suspend fun clearAllForOwner(ownerId: String) {
        deleteAllChaptersForOwner(ownerId)
        deleteAllBookmarksForOwner(ownerId)
        deleteAllNotesForOwner(ownerId)
        deleteAllBooksForOwner(ownerId)
    }
}

@Database(
    entities = [
        LocalBookEntity::class,
        LocalChapterEntity::class,
        LocalBookmarkEntity::class,
        LocalNoteEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ReaderDatabase : RoomDatabase() {
    abstract fun localBookDao(): LocalBookDao

    companion object {
        @Volatile
        private var INSTANCE: ReaderDatabase? = null

        fun getInstance(context: Context): ReaderDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ReaderDatabase::class.java,
                    "echo_reader_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also {
                    INSTANCE = it
                }
            }
        }
    }
}
