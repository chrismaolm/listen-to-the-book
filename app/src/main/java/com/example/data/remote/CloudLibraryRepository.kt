package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.model.BookSync
import com.example.model.Bookmark
import com.example.model.HighlightColor
import com.example.model.HighlightNote
import com.example.model.ParsedBook
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudLibraryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("请先使用 Google 账号登录后再同步书架与笔记。")
    }

    fun observeBooks(userId: String): Flow<List<BookSync>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "登录账号已变更，拒绝跨账号读取。" }
        val path = "users/$uid/books"
        emitAll(
            db.collection("users").document(uid).collection("books")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BookSync::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBookmarks(userId: String): Flow<List<Bookmark>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "登录账号已变更，拒绝跨账号读取。" }
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Bookmark::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeNotes(userId: String): Flow<List<HighlightNote>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "登录账号已变更，拒绝跨账号读取。" }
        val path = "users/$uid/notes"
        emitAll(
            db.collection("users").document(uid).collection("notes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        HighlightNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertImportedBook(
        userId: String,
        bookId: String,
        parsed: ParsedBook,
        hasCover: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/books/$bookId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "登录账号已变更，拒绝写入。" }
            require(bookId.matches(Regex("^[a-zA-Z0-9_\\-]+$")) && bookId.length <= 128)
            val docRef = db.collection("users").document(uid).collection("books").document(bookId)
            docPath = docRef.path

            val existingSnap = docRef.get().await()
            val safeTitle = parsed.title.trim().take(200).ifBlank { "未命名电子书" }
            val safeAuthor = parsed.author.trim().take(120)
            val safeTotalChapters = parsed.chapters.size.coerceIn(1, 10000)
            val firstChapterTitle = parsed.chapters.firstOrNull()?.title?.trim()?.take(200).orEmpty()

            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "author" to safeAuthor,
                    "format" to parsed.format.name,
                    "totalChapters" to safeTotalChapters,
                    "currentChapterIndex" to 0,
                    "currentParagraphIndex" to 0,
                    "progressPercent" to 0.0,
                    "currentChapterTitle" to firstChapterTitle,
                    "hasCover" to hasCover,
                    "fileHash" to parsed.fileHash.take(128),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val prevChapter = (existingSnap.getLong("currentChapterIndex") ?: 0L).toInt()
                    .coerceIn(0, safeTotalChapters - 1)
                val prevParagraph = (existingSnap.getLong("currentParagraphIndex") ?: 0L).toInt()
                    .coerceIn(0, 100000)
                val prevProgress = (existingSnap.getDouble("progressPercent") ?: 0.0)
                    .coerceIn(0.0, 1.0)
                val chapterTitle = parsed.chapters.getOrNull(prevChapter)?.title?.trim()?.take(200)
                    ?: firstChapterTitle

                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "author" to safeAuthor,
                        "totalChapters" to safeTotalChapters,
                        "hasCover" to hasCover,
                        "currentChapterIndex" to prevChapter,
                        "currentParagraphIndex" to prevParagraph,
                        "progressPercent" to prevProgress,
                        "currentChapterTitle" to chapterTitle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncReadingProgress(
        userId: String,
        bookId: String,
        chapterIndex: Int,
        paragraphIndex: Int,
        totalChapters: Int,
        progressPercent: Double,
        chapterTitle: String
    ): Result<Unit> {
        val docPath = "users/$userId/books/$bookId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "登录账号已变更，拒绝写入。" }
            val safeChapter = chapterIndex.coerceIn(0, (totalChapters - 1).coerceAtLeast(0))
            val safePara = paragraphIndex.coerceIn(0, 100000)
            val safeProgress = progressPercent.coerceIn(0.0, 1.0)
            val safeTitle = chapterTitle.trim().take(200)

            db.collection("users").document(uid)
                .collection("books").document(bookId)
                .update(
                    mapOf(
                        "currentChapterIndex" to safeChapter,
                        "currentParagraphIndex" to safePara,
                        "progressPercent" to safeProgress,
                        "currentChapterTitle" to safeTitle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addBookmark(
        userId: String,
        bookId: String,
        bookTitle: String,
        chapterIndex: Int,
        chapterTitle: String,
        paragraphIndex: Int,
        excerpt: String
    ): Result<Unit> {
        val bookmarkId = "bm_${bookId}_${chapterIndex}_${paragraphIndex}".take(128)
        val docPath = "users/$userId/bookmarks/$bookmarkId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "登录账号已变更，拒绝写入。" }
            val docRef = db.collection("users").document(uid)
                .collection("bookmarks").document(bookmarkId)
            val payload = mapOf(
                "userId" to uid,
                "bookId" to bookId,
                "bookTitle" to bookTitle.trim().take(200).ifBlank { "未命名电子书" },
                "chapterIndex" to chapterIndex.coerceIn(0, 10000),
                "chapterTitle" to chapterTitle.trim().take(200),
                "paragraphIndex" to paragraphIndex.coerceIn(0, 100000),
                "excerpt" to excerpt.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBookmark(userId: String, bookmarkId: String): Result<Unit> {
        val docPath = "users/$userId/bookmarks/$bookmarkId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "登录账号已变更，拒绝删除。" }
            db.collection("users").document(uid)
                .collection("bookmarks").document(bookmarkId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveHighlightNote(
        userId: String,
        bookId: String,
        bookTitle: String,
        chapterIndex: Int,
        chapterTitle: String,
        paragraphIndex: Int,
        highlightedText: String,
        noteContent: String,
        highlightColor: HighlightColor,
        customNoteId: String? = null
    ): Result<Unit> {
        val noteId = (customNoteId?.takeIf { it.isNotBlank() }
            ?: "note_${bookId}_${chapterIndex}_${paragraphIndex}").take(128)
        val docPath = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "登录账号已变更，拒绝写入。" }
            val docRef = db.collection("users").document(uid)
                .collection("notes").document(noteId)
            val existing = docRef.get().await()

            val safeHighlight = highlightedText.trim().take(2000).ifBlank { "（摘录段落）" }
            val safeNote = noteContent.trim().take(2000)

            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "bookId" to bookId,
                    "bookTitle" to bookTitle.trim().take(200).ifBlank { "未命名电子书" },
                    "chapterIndex" to chapterIndex.coerceIn(0, 10000),
                    "chapterTitle" to chapterTitle.trim().take(200),
                    "paragraphIndex" to paragraphIndex.coerceIn(0, 100000),
                    "highlightedText" to safeHighlight,
                    "noteContent" to safeNote,
                    "highlightColor" to highlightColor.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "highlightedText" to safeHighlight,
                        "noteContent" to safeNote,
                        "highlightColor" to highlightColor.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteHighlightNote(userId: String, noteId: String): Result<Unit> {
        val docPath = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "登录账号已变更，拒绝删除。" }
            db.collection("users").document(uid)
                .collection("notes").document(noteId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBookAndRelatedCloudData(userId: String, bookId: String): Result<Unit> {
        val docPath = "users/$userId/books/$bookId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "登录账号已变更，拒绝删除。" }
            val userDoc = db.collection("users").document(uid)

            val bookmarks = userDoc.collection("bookmarks")
                .whereEqualTo("bookId", bookId).get().await()
            val notes = userDoc.collection("notes")
                .whereEqualTo("bookId", bookId).get().await()

            val refs = buildList {
                bookmarks.documents.forEach { add(it.reference) }
                notes.documents.forEach { add(it.reference) }
                add(userDoc.collection("books").document(bookId))
            }
            refs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserCloudData(userId: String): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "登录账号已变更，拒绝删除。" }
            val userDoc = db.collection("users").document(uid)

            val bookDocs = userDoc.collection("books").get().await().documents
            val bmDocs = userDoc.collection("bookmarks").get().await().documents
            val noteDocs = userDoc.collection("notes").get().await().documents

            val allRefs = (bookDocs + bmDocs + noteDocs).map { it.reference }
            allRefs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
