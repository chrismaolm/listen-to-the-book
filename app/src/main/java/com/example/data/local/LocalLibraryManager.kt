package com.example.data.local

import android.content.Context
import android.net.Uri
import com.example.data.parser.EbookParser
import com.example.model.HighlightColor
import com.example.model.ParsedBook
import com.example.model.ParsedChapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

const val GUEST_OWNER_ID = "local_guest"

class LocalLibraryManager(
    context: Context,
    private val dao: LocalBookDao
) {
    private val appContext = context.applicationContext
    private val coversDir = File(appContext.filesDir, "book_covers").apply { mkdirs() }

    fun observeLocalBooks(ownerId: String): Flow<List<LocalBookEntity>> =
        dao.observeBooksForOwner(ownerId)

    fun observeLocalBookmarks(ownerId: String): Flow<List<LocalBookmarkEntity>> =
        dao.observeBookmarksForOwner(ownerId)

    fun observeLocalNotes(ownerId: String): Flow<List<LocalNoteEntity>> =
        dao.observeNotesForOwner(ownerId)

    suspend fun parseUri(uri: Uri): ParsedBook = EbookParser.parseFromUri(appContext, uri)

    suspend fun saveBookLocally(ownerId: String, parsed: ParsedBook): SavedLocalBook =
        withContext(Dispatchers.IO) {
            val bookId = "book_${parsed.fileHash.take(24)}"
            var coverPath: String? = null
            if (parsed.coverBytes != null && parsed.coverBytes.isNotEmpty()) {
                val coverFile = File(coversDir, "$bookId.jpg")
                coverFile.writeBytes(parsed.coverBytes)
                coverPath = coverFile.absolutePath
            }

            val existing = dao.getBookById(bookId)
            val now = System.currentTimeMillis()
            val safeTotal = parsed.chapters.size.coerceAtLeast(1)
            val prevChapter = (existing?.currentChapterIndex ?: 0).coerceIn(0, safeTotal - 1)
            val prevPara = (existing?.currentParagraphIndex ?: 0).coerceAtLeast(0)
            val prevProgress = existing?.progressPercent ?: 0.0
            val chapterTitle = parsed.chapters.getOrNull(prevChapter)?.title
                ?: parsed.chapters.firstOrNull()?.title.orEmpty()

            val entity = LocalBookEntity(
                bookId = bookId,
                ownerId = ownerId,
                title = parsed.title,
                author = parsed.author,
                format = parsed.format.name,
                coverPath = coverPath ?: existing?.coverPath,
                fileHash = parsed.fileHash,
                totalChapters = safeTotal,
                currentChapterIndex = prevChapter,
                currentParagraphIndex = prevPara,
                progressPercent = prevProgress,
                currentChapterTitle = chapterTitle,
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now
            )
            val chapterEntities = parsed.chapters.map { LocalChapterEntity.fromParsed(bookId, it) }
            dao.upsertBookWithChapters(entity, chapterEntities)

            SavedLocalBook(
                bookId = bookId,
                hasCover = entity.coverPath != null,
                coverPath = entity.coverPath
            )
        }

    suspend fun updateLocalProgress(
        bookId: String,
        chapterIndex: Int,
        paragraphIndex: Int,
        progressPercent: Double,
        chapterTitle: String
    ) = withContext(Dispatchers.IO) {
        dao.updateBookProgress(
            bookId = bookId,
            chapterIndex = chapterIndex,
            paragraphIndex = paragraphIndex,
            progressPercent = progressPercent.coerceIn(0.0, 1.0),
            chapterTitle = chapterTitle.take(200),
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    suspend fun addLocalBookmark(
        ownerId: String,
        bookId: String,
        bookTitle: String,
        chapterIndex: Int,
        chapterTitle: String,
        paragraphIndex: Int,
        excerpt: String
    ) = withContext(Dispatchers.IO) {
        val bookmarkId = "bm_${bookId}_${chapterIndex}_${paragraphIndex}".take(128)
        dao.insertBookmark(
            LocalBookmarkEntity(
                bookmarkId = bookmarkId,
                ownerId = ownerId,
                bookId = bookId,
                bookTitle = bookTitle,
                chapterIndex = chapterIndex,
                chapterTitle = chapterTitle,
                paragraphIndex = paragraphIndex,
                excerpt = excerpt.take(300),
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteLocalBookmark(bookmarkId: String) = withContext(Dispatchers.IO) {
        dao.deleteBookmarkById(bookmarkId)
    }

    suspend fun saveLocalNote(
        ownerId: String,
        bookId: String,
        bookTitle: String,
        chapterIndex: Int,
        chapterTitle: String,
        paragraphIndex: Int,
        highlightedText: String,
        noteContent: String,
        color: HighlightColor,
        customNoteId: String? = null
    ) = withContext(Dispatchers.IO) {
        val noteId = (customNoteId?.takeIf { it.isNotBlank() }
            ?: "note_${bookId}_${chapterIndex}_${paragraphIndex}").take(128)
        val now = System.currentTimeMillis()
        dao.insertNote(
            LocalNoteEntity(
                noteId = noteId,
                ownerId = ownerId,
                bookId = bookId,
                bookTitle = bookTitle,
                chapterIndex = chapterIndex,
                chapterTitle = chapterTitle,
                paragraphIndex = paragraphIndex,
                highlightedText = highlightedText.take(2000),
                noteContent = noteContent.take(2000),
                highlightColor = color.name,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
    }

    suspend fun deleteLocalNote(noteId: String) = withContext(Dispatchers.IO) {
        dao.deleteNoteById(noteId)
    }

    suspend fun loadChapters(bookId: String): List<ParsedChapter> = withContext(Dispatchers.IO) {
        dao.getChaptersForBook(bookId).map { it.toParsedChapter() }
    }

    suspend fun deleteLocalBook(bookId: String) = withContext(Dispatchers.IO) {
        val coverFile = File(coversDir, "$bookId.jpg")
        if (coverFile.exists()) coverFile.delete()
        dao.deleteBookCompletely(bookId)
    }

    suspend fun clearAllLocalForOwner(ownerId: String) = withContext(Dispatchers.IO) {
        dao.clearAllForOwner(ownerId)
        coversDir.listFiles()?.forEach { it.delete() }
    }

    suspend fun clearChaptersCacheOnly(ownerId: String) = withContext(Dispatchers.IO) {
        dao.deleteAllChaptersForOwner(ownerId)
    }

    suspend fun clearTempCacheOnly() = withContext(Dispatchers.IO) {
        appContext.cacheDir?.listFiles()?.forEach { it.deleteRecursively() }
    }
}

data class SavedLocalBook(
    val bookId: String,
    val hasCover: Boolean,
    val coverPath: String?
)
