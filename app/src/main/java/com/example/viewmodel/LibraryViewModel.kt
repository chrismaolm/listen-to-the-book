package com.example.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.TtsPlaybackController
import com.example.audio.TtsPlaybackState
import com.example.data.local.GUEST_OWNER_ID
import com.example.data.local.LocalLibraryManager
import com.example.data.local.PreferencesRepository
import com.example.data.local.ReaderPreferences
import com.example.data.parser.BundledClassics
import com.example.data.remote.CloudLibraryRepository
import com.example.model.BookItem
import com.example.model.BookSync
import com.example.model.Bookmark
import com.example.model.HighlightColor
import com.example.model.HighlightNote
import com.example.model.NightModePreference
import com.example.model.PERSONAL_NOTE_BOOK_ID
import com.example.model.ParsedChapter
import com.example.model.ReaderThemeMode
import com.example.model.ReadingDisplayMode
import com.example.model.UiState
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ActiveReaderSession(
    val bookId: String,
    val title: String,
    val author: String,
    val chapters: List<ParsedChapter>,
    val currentChapterIndex: Int,
    val currentParagraphIndex: Int,
    val progressPercent: Float = 0f,
    val isListeningMode: Boolean = false,
    val localCoverPath: String? = null
)

class LibraryViewModel(
    private val cloudRepo: CloudLibraryRepository,
    private val localManager: LocalLibraryManager,
    private val prefsRepo: PreferencesRepository,
    private val ttsController: TtsPlaybackController,
    private val currentUserId: String?
) : ViewModel() {

    private val ownerId: String = currentUserId?.takeIf { it.isNotBlank() } ?: GUEST_OWNER_ID
    private val isSignedIn: Boolean = !currentUserId.isNullOrBlank()

    val booksState: StateFlow<UiState<List<BookItem>>> = if (isSignedIn && currentUserId != null) {
        combine(
            cloudRepo.observeBooks(currentUserId),
            localManager.observeLocalBooks(currentUserId)
        ) { syncedList, localList ->
            val localMap = localList.associateBy { it.bookId }
            val cloudItems = syncedList.map { sync ->
                val local = localMap[sync.id]
                BookItem(
                    sync = sync,
                    localCoverPath = local?.coverPath,
                    localAvailable = local != null,
                    localChapterCount = local?.totalChapters ?: sync.totalChapters.toInt()
                )
            }
            val syncedIds = syncedList.mapTo(HashSet()) { it.id }
            val localOnlyItems = localList
                .filter { it.bookId !in syncedIds }
                .map { local ->
                    BookItem(
                        sync = BookSync(
                            id = local.bookId,
                            userId = currentUserId,
                            title = local.title,
                            author = local.author,
                            format = local.format,
                            totalChapters = local.totalChapters.toLong(),
                            currentChapterIndex = local.currentChapterIndex.toLong(),
                            currentParagraphIndex = local.currentParagraphIndex.toLong(),
                            progressPercent = local.progressPercent,
                            currentChapterTitle = local.currentChapterTitle,
                            hasCover = local.coverPath != null,
                            fileHash = local.fileHash,
                            createdAt = Timestamp(local.createdAtMillis / 1000L, 0),
                            updatedAt = Timestamp(local.updatedAtMillis / 1000L, 0)
                        ),
                        localCoverPath = local.coverPath,
                        localAvailable = true,
                        localChapterCount = local.totalChapters
                    )
                }
            localOnlyItems + cloudItems
        }
            .map<List<BookItem>, UiState<List<BookItem>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing books", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "加载书架失败"))
            }
    } else {
        localManager.observeLocalBooks(ownerId)
            .map<List<com.example.data.local.LocalBookEntity>, UiState<List<BookItem>>> { localList ->
                val items = localList.map { local ->
                    BookItem(
                        sync = BookSync(
                            id = local.bookId,
                            userId = ownerId,
                            title = local.title,
                            author = local.author,
                            format = local.format,
                            totalChapters = local.totalChapters.toLong(),
                            currentChapterIndex = local.currentChapterIndex.toLong(),
                            currentParagraphIndex = local.currentParagraphIndex.toLong(),
                            progressPercent = local.progressPercent,
                            currentChapterTitle = local.currentChapterTitle,
                            hasCover = local.coverPath != null,
                            fileHash = local.fileHash,
                            createdAt = Timestamp(local.createdAtMillis / 1000L, 0),
                            updatedAt = Timestamp(local.updatedAtMillis / 1000L, 0)
                        ),
                        localCoverPath = local.coverPath,
                        localAvailable = true,
                        localChapterCount = local.totalChapters
                    )
                }
                UiState.Success(items)
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(UiState.Error(error.localizedMessage ?: "读取本地书架失败"))
            }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading
    )

    val bookmarksState: StateFlow<UiState<List<Bookmark>>> = if (isSignedIn && currentUserId != null) {
        cloudRepo.observeBookmarks(currentUserId)
            .map<List<Bookmark>, UiState<List<Bookmark>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing bookmarks", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "加载书签失败"))
            }
    } else {
        localManager.observeLocalBookmarks(ownerId)
            .map<List<com.example.data.local.LocalBookmarkEntity>, UiState<List<Bookmark>>> { list ->
                UiState.Success(
                    list.map {
                        Bookmark(
                            id = it.bookmarkId,
                            userId = ownerId,
                            bookId = it.bookId,
                            bookTitle = it.bookTitle,
                            chapterIndex = it.chapterIndex.toLong(),
                            chapterTitle = it.chapterTitle,
                            paragraphIndex = it.paragraphIndex.toLong(),
                            excerpt = it.excerpt,
                            createdAt = Timestamp(it.createdAtMillis / 1000L, 0),
                            updatedAt = Timestamp(it.createdAtMillis / 1000L, 0)
                        )
                    }
                )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(UiState.Error(error.localizedMessage ?: "加载书签失败"))
            }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading
    )

    val notesState: StateFlow<UiState<List<HighlightNote>>> = if (isSignedIn && currentUserId != null) {
        cloudRepo.observeNotes(currentUserId)
            .map<List<HighlightNote>, UiState<List<HighlightNote>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing notes", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "加载笔记失败"))
            }
    } else {
        localManager.observeLocalNotes(ownerId)
            .map<List<com.example.data.local.LocalNoteEntity>, UiState<List<HighlightNote>>> { list ->
                UiState.Success(
                    list.map {
                        HighlightNote(
                            id = it.noteId,
                            userId = ownerId,
                            bookId = it.bookId,
                            bookTitle = it.bookTitle,
                            chapterIndex = it.chapterIndex.toLong(),
                            chapterTitle = it.chapterTitle,
                            paragraphIndex = it.paragraphIndex.toLong(),
                            highlightedText = it.highlightedText,
                            noteContent = it.noteContent,
                            highlightColor = it.highlightColor,
                            createdAt = Timestamp(it.createdAtMillis / 1000L, 0),
                            updatedAt = Timestamp(it.updatedAtMillis / 1000L, 0)
                        )
                    }
                )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(UiState.Error(error.localizedMessage ?: "加载笔记失败"))
            }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading
    )

    val prefsState: StateFlow<ReaderPreferences> = prefsRepo.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = ReaderPreferences()
        )

    val ttsState: StateFlow<TtsPlaybackState> = ttsController.state

    private val _activeReader = MutableStateFlow<ActiveReaderSession?>(null)
    val activeReader: StateFlow<ActiveReaderSession?> = _activeReader.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _showMiniPlayerOnHome = MutableStateFlow(false)
    val showMiniPlayerOnHome: StateFlow<Boolean> = _showMiniPlayerOnHome.asStateFlow()

    private var syncDebounceJob: Job? = null

    init {
        viewModelScope.launch {
            ttsState.collect { tts ->
                val session = _activeReader.value
                if (session != null && tts.activeBookId == session.bookId &&
                    (session.currentChapterIndex != tts.currentChapterIndex ||
                        session.currentParagraphIndex != tts.currentParagraphIndex)
                ) {
                    val ch = tts.currentChapterIndex.coerceIn(0, session.chapters.lastIndex)
                    val para = tts.currentParagraphIndex.coerceAtLeast(0)
                    _activeReader.value = session.copy(
                        currentChapterIndex = ch,
                        currentParagraphIndex = para,
                        progressPercent = calculateProgress(session.chapters, ch, para).toFloat()
                    )
                }
            }
        }
    }

    fun importBookFromUri(uri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            try {
                val parsed = localManager.parseUri(uri)
                val saved = localManager.saveBookLocally(ownerId, parsed)
                if (isSignedIn && currentUserId != null) {
                    val cloudRes = cloudRepo.upsertImportedBook(
                        userId = currentUserId,
                        bookId = saved.bookId,
                        parsed = parsed,
                        hasCover = saved.hasCover
                    )
                    if (cloudRes.isFailure) {
                        Log.w(TAG, "Cloud sync failed after local import", cloudRes.exceptionOrNull())
                    }
                }
                _statusMessage.value = "已导入《${parsed.title}》（${parsed.chapters.size} 章）"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "文件解析失败，请确认文件为有效 EPUB、PDF、Word、TXT 或 MD 格式。"
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun importBundledClassics() {
        viewModelScope.launch {
            _isImporting.value = true
            try {
                val classics = BundledClassics.getPublicDomainClassics()
                for (book in classics) {
                    val saved = localManager.saveBookLocally(ownerId, book)
                    if (isSignedIn && currentUserId != null) {
                        cloudRepo.upsertImportedBook(
                            userId = currentUserId,
                            bookId = saved.bookId,
                            parsed = book,
                            hasCover = saved.hasCover
                        )
                    }
                }
                _statusMessage.value = "已加入《道德经》《人间词话》"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "导入内置典籍失败"
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun openBook(
        bookItem: BookItem,
        targetChapterIndex: Int? = null,
        targetParagraphIndex: Int? = null,
        autoPlayTts: Boolean = false,
        listeningMode: Boolean = autoPlayTts
    ) {
        viewModelScope.launch {
            val chapters = localManager.loadChapters(bookItem.sync.id)
            if (chapters.isEmpty()) {
                _statusMessage.value = "请先点击右上角「+」导入本地原文件"
                return@launch
            }
            val startChapter = (targetChapterIndex ?: bookItem.sync.currentChapterIndex.toInt())
                .coerceIn(0, chapters.lastIndex)
            val paras = chapters[startChapter].paragraphs
            val startPara = (targetParagraphIndex ?: bookItem.sync.currentParagraphIndex.toInt())
                .coerceIn(0, (paras.size - 1).coerceAtLeast(0))

            _activeReader.value = ActiveReaderSession(
                bookId = bookItem.sync.id,
                title = bookItem.sync.title,
                author = bookItem.sync.author,
                chapters = chapters,
                currentChapterIndex = startChapter,
                currentParagraphIndex = startPara,
                progressPercent = calculateProgress(chapters, startChapter, startPara).toFloat(),
                isListeningMode = listeningMode,
                localCoverPath = bookItem.localCoverPath
            )

            if (autoPlayTts) {
                _showMiniPlayerOnHome.value = true
                ttsController.loadBookAndPlay(
                    bookId = bookItem.sync.id,
                    bookTitle = bookItem.sync.title,
                    bookChapters = chapters,
                    chapterIndex = startChapter,
                    paragraphIndex = startPara,
                    speechRate = prefsState.value.speechRate
                )
            } else if (listeningMode) {
                _showMiniPlayerOnHome.value = true
                ttsController.syncBookContextWithoutPlaying(
                    bookId = bookItem.sync.id,
                    bookTitle = bookItem.sync.title,
                    bookChapters = chapters,
                    chapterIndex = startChapter,
                    paragraphIndex = startPara,
                    speechRate = prefsState.value.speechRate
                )
            } else {
                _showMiniPlayerOnHome.value = false
                if (ttsState.value.isPlaying) {
                    ttsController.pause()
                }
            }
        }
    }

    fun openBookById(
        bookId: String,
        targetChapterIndex: Int? = null,
        targetParagraphIndex: Int? = null,
        autoPlayTts: Boolean = false,
        listeningMode: Boolean = autoPlayTts
    ) {
        val books = (booksState.value as? UiState.Success)?.data ?: return
        val match = books.firstOrNull { it.sync.id == bookId } ?: return
        openBook(match, targetChapterIndex, targetParagraphIndex, autoPlayTts, listeningMode)
    }

    fun setListeningMode(enabled: Boolean) {
        val session = _activeReader.value ?: return
        _showMiniPlayerOnHome.value = enabled
        if (session.isListeningMode == enabled) return
        _activeReader.value = session.copy(isListeningMode = enabled)
        if (enabled) {
            if (ttsState.value.activeBookId != session.bookId || !ttsState.value.isPlaying) {
                ttsController.loadBookAndPlay(
                    bookId = session.bookId,
                    bookTitle = session.title,
                    bookChapters = session.chapters,
                    chapterIndex = session.currentChapterIndex,
                    paragraphIndex = session.currentParagraphIndex,
                    speechRate = prefsState.value.speechRate
                )
            }
        } else {
            if (ttsState.value.activeBookId == session.bookId && ttsState.value.isPlaying) {
                ttsController.pause()
            }
        }
    }

    fun closeReader() {
        val session = _activeReader.value
        if (session != null) {
            flushSyncProgressNow(
                bookId = session.bookId,
                chapterIndex = session.currentChapterIndex,
                paragraphIndex = session.currentParagraphIndex,
                chapters = session.chapters
            )
        }
        _activeReader.value = null
    }

    fun selectChapter(chapterIndex: Int) {
        val session = _activeReader.value ?: return
        val safeChapter = chapterIndex.coerceIn(0, session.chapters.lastIndex)
        _activeReader.value = session.copy(
            currentChapterIndex = safeChapter,
            currentParagraphIndex = 0,
            progressPercent = calculateProgress(session.chapters, safeChapter, 0).toFloat()
        )
        if (session.isListeningMode) {
            _showMiniPlayerOnHome.value = true
            if (ttsState.value.activeBookId == session.bookId) {
                ttsController.skipToParagraph(safeChapter, 0, autoPlay = true)
            } else {
                ttsController.loadBookAndPlay(
                    bookId = session.bookId,
                    bookTitle = session.title,
                    bookChapters = session.chapters,
                    chapterIndex = safeChapter,
                    paragraphIndex = 0,
                    speechRate = prefsState.value.speechRate
                )
            }
        }
        scheduleProgressSync(session.bookId, safeChapter, 0, session.chapters)
    }

    fun startListeningFromBeginning() {
        val session = _activeReader.value ?: return
        _showMiniPlayerOnHome.value = true
        _activeReader.value = session.copy(
            currentChapterIndex = 0,
            currentParagraphIndex = 0,
            progressPercent = calculateProgress(session.chapters, 0, 0).toFloat(),
            isListeningMode = true
        )
        ttsController.loadBookAndPlay(
            bookId = session.bookId,
            bookTitle = session.title,
            bookChapters = session.chapters,
            chapterIndex = 0,
            paragraphIndex = 0,
            speechRate = prefsState.value.speechRate
        )
        scheduleProgressSync(session.bookId, 0, 0, session.chapters)
    }

    fun jumpToPosition(chapterIndex: Int, paragraphIndex: Int, playAudio: Boolean) {
        val session = _activeReader.value ?: return
        val safeChapter = chapterIndex.coerceIn(0, session.chapters.lastIndex)
        val paras = session.chapters[safeChapter].paragraphs
        val safePara = if (paras.isEmpty()) 0 else paragraphIndex.coerceIn(0, paras.lastIndex)

        val shouldListen = playAudio || session.isListeningMode
        _activeReader.value = session.copy(
            currentChapterIndex = safeChapter,
            currentParagraphIndex = safePara,
            progressPercent = calculateProgress(session.chapters, safeChapter, safePara).toFloat(),
            isListeningMode = shouldListen
        )
        if (shouldListen) {
            _showMiniPlayerOnHome.value = true
            ttsController.loadBookAndPlay(
                bookId = session.bookId,
                bookTitle = session.title,
                bookChapters = session.chapters,
                chapterIndex = safeChapter,
                paragraphIndex = safePara,
                speechRate = prefsState.value.speechRate
            )
        }
        scheduleProgressSync(session.bookId, safeChapter, safePara, session.chapters)
    }

    fun updateCurrentReadingPosition(chapterIndex: Int, paragraphIndex: Int) {
        val session = _activeReader.value ?: return
        val safeChapter = chapterIndex.coerceIn(0, session.chapters.lastIndex)
        val paras = session.chapters[safeChapter].paragraphs
        val safePara = if (paras.isEmpty()) 0 else paragraphIndex.coerceIn(0, paras.lastIndex)

        if (session.currentChapterIndex == safeChapter && session.currentParagraphIndex == safePara) return

        _activeReader.value = session.copy(
            currentChapterIndex = safeChapter,
            currentParagraphIndex = safePara,
            progressPercent = calculateProgress(session.chapters, safeChapter, safePara).toFloat()
        )
        scheduleProgressSync(session.bookId, safeChapter, safePara, session.chapters)
    }

    fun playFromParagraph(chapterIndex: Int, paragraphIndex: Int) {
        val session = _activeReader.value ?: return
        val safeChapter = chapterIndex.coerceIn(0, session.chapters.lastIndex)
        val paras = session.chapters[safeChapter].paragraphs
        val safePara = if (paras.isEmpty()) 0 else paragraphIndex.coerceIn(0, paras.lastIndex)

        _showMiniPlayerOnHome.value = true
        _activeReader.value = session.copy(
            currentChapterIndex = safeChapter,
            currentParagraphIndex = safePara,
            progressPercent = calculateProgress(session.chapters, safeChapter, safePara).toFloat(),
            isListeningMode = true
        )
        ttsController.loadBookAndPlay(
            bookId = session.bookId,
            bookTitle = session.title,
            bookChapters = session.chapters,
            chapterIndex = safeChapter,
            paragraphIndex = safePara,
            speechRate = prefsState.value.speechRate
        )
        scheduleProgressSync(session.bookId, safeChapter, safePara, session.chapters)
    }

    fun toggleTtsPlayPause() {
        val session = _activeReader.value
        val tts = ttsState.value
        if (session == null) {
            ttsController.togglePlayPause()
            return
        }
        if (tts.activeBookId == session.bookId && tts.isPlaying) {
            ttsController.pause()
        } else {
            _showMiniPlayerOnHome.value = true
            if (!session.isListeningMode) {
                _activeReader.value = session.copy(isListeningMode = true)
            }
            if (tts.activeBookId == session.bookId &&
                tts.currentChapterIndex == session.currentChapterIndex &&
                tts.currentParagraphIndex == session.currentParagraphIndex
            ) {
                ttsController.resume()
            } else {
                ttsController.loadBookAndPlay(
                    bookId = session.bookId,
                    bookTitle = session.title,
                    bookChapters = session.chapters,
                    chapterIndex = session.currentChapterIndex,
                    paragraphIndex = session.currentParagraphIndex,
                    speechRate = prefsState.value.speechRate
                )
            }
        }
    }

    fun closeMiniPlayer() {
        _showMiniPlayerOnHome.value = false
        ttsController.stopAndClearIfBookMatches(null)
    }

    fun previousChapter() {
        val session = _activeReader.value
        if (session != null) {
            if (session.currentChapterIndex > 0) {
                selectChapter(session.currentChapterIndex - 1)
            }
        } else {
            ttsController.previousChapter()
        }
    }

    fun nextChapter() {
        val session = _activeReader.value
        if (session != null) {
            if (session.currentChapterIndex + 1 < session.chapters.size) {
                selectChapter(session.currentChapterIndex + 1)
            }
        } else {
            ttsController.nextChapter()
        }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch {
            prefsRepo.setSpeechRate(rate)
            ttsController.setSpeechRate(rate)
        }
    }

    fun setSleepTimer(minutes: Int?) = ttsController.setSleepTimer(minutes)

    fun toggleBookmark(chapterIndex: Int, paragraphIndex: Int) {
        val session = _activeReader.value ?: return
        val existingBookmarks = (bookmarksState.value as? UiState.Success)?.data.orEmpty()
        val match = existingBookmarks.firstOrNull {
            it.bookId == session.bookId &&
                it.chapterIndex.toInt() == chapterIndex &&
                it.paragraphIndex.toInt() == paragraphIndex
        }
        viewModelScope.launch {
            if (match != null) {
                localManager.deleteLocalBookmark(match.id)
                if (isSignedIn && currentUserId != null) {
                    cloudRepo.deleteBookmark(currentUserId, match.id)
                }
                _statusMessage.value = "已移除书签"
            } else {
                val ch = session.chapters.getOrNull(chapterIndex) ?: return@launch
                val excerpt = ch.paragraphs.getOrNull(paragraphIndex).orEmpty()
                localManager.addLocalBookmark(
                    ownerId = ownerId,
                    bookId = session.bookId,
                    bookTitle = session.title,
                    chapterIndex = chapterIndex,
                    chapterTitle = ch.title,
                    paragraphIndex = paragraphIndex,
                    excerpt = excerpt
                )
                if (isSignedIn && currentUserId != null) {
                    cloudRepo.addBookmark(
                        userId = currentUserId,
                        bookId = session.bookId,
                        bookTitle = session.title,
                        chapterIndex = chapterIndex,
                        chapterTitle = ch.title,
                        paragraphIndex = paragraphIndex,
                        excerpt = excerpt
                    )
                }
                _statusMessage.value = "已添加书签"
            }
        }
    }

    fun saveHighlightNote(
        chapterIndex: Int,
        paragraphIndex: Int,
        highlightedText: String,
        noteContent: String,
        color: HighlightColor
    ) {
        val session = _activeReader.value ?: return
        val ch = session.chapters.getOrNull(chapterIndex) ?: return
        viewModelScope.launch {
            localManager.saveLocalNote(
                ownerId = ownerId,
                bookId = session.bookId,
                bookTitle = session.title,
                chapterIndex = chapterIndex,
                chapterTitle = ch.title,
                paragraphIndex = paragraphIndex,
                highlightedText = highlightedText,
                noteContent = noteContent,
                color = color
            )
            if (isSignedIn && currentUserId != null) {
                cloudRepo.saveHighlightNote(
                    userId = currentUserId,
                    bookId = session.bookId,
                    bookTitle = session.title,
                    chapterIndex = chapterIndex,
                    chapterTitle = ch.title,
                    paragraphIndex = paragraphIndex,
                    highlightedText = highlightedText,
                    noteContent = noteContent,
                    highlightColor = color
                )
            }
            _statusMessage.value = "已保存笔记"
        }
    }

    fun createPersonalNote(title: String, content: String) {
        val safeTitle = title.trim().ifBlank { "随手记" }.take(200)
        val safeContent = content.trim().take(2000)
        if (title.isBlank() && safeContent.isBlank()) return
        val noteId = "personal_${System.currentTimeMillis()}"
        viewModelScope.launch {
            localManager.saveLocalNote(
                ownerId = ownerId,
                bookId = PERSONAL_NOTE_BOOK_ID,
                bookTitle = "个人笔记",
                chapterIndex = 0,
                chapterTitle = "独立笔记",
                paragraphIndex = 0,
                highlightedText = safeTitle,
                noteContent = safeContent,
                color = HighlightColor.AMBER,
                customNoteId = noteId
            )
            if (isSignedIn && currentUserId != null) {
                cloudRepo.saveHighlightNote(
                    userId = currentUserId,
                    bookId = PERSONAL_NOTE_BOOK_ID,
                    bookTitle = "个人笔记",
                    chapterIndex = 0,
                    chapterTitle = "独立笔记",
                    paragraphIndex = 0,
                    highlightedText = safeTitle,
                    noteContent = safeContent,
                    highlightColor = HighlightColor.AMBER,
                    customNoteId = noteId
                )
            }
            _statusMessage.value = "已保存个人笔记"
        }
    }

    fun updateExistingNote(
        note: HighlightNote,
        newContent: String,
        newColor: HighlightColor,
        newHighlightedText: String? = null
    ) {
        val updatedHighlight = (newHighlightedText ?: note.highlightedText)
            .trim()
            .ifBlank { note.highlightedText.ifBlank { "随手记" } }
        viewModelScope.launch {
            localManager.saveLocalNote(
                ownerId = ownerId,
                bookId = note.bookId,
                bookTitle = note.bookTitle,
                chapterIndex = note.chapterIndex.toInt(),
                chapterTitle = note.chapterTitle,
                paragraphIndex = note.paragraphIndex.toInt(),
                highlightedText = updatedHighlight,
                noteContent = newContent,
                color = newColor,
                customNoteId = note.id
            )
            if (isSignedIn && currentUserId != null) {
                cloudRepo.saveHighlightNote(
                    userId = currentUserId,
                    bookId = note.bookId,
                    bookTitle = note.bookTitle,
                    chapterIndex = note.chapterIndex.toInt(),
                    chapterTitle = note.chapterTitle,
                    paragraphIndex = note.paragraphIndex.toInt(),
                    highlightedText = updatedHighlight,
                    noteContent = newContent,
                    highlightColor = newColor,
                    customNoteId = note.id
                )
            }
            _statusMessage.value = "已更新笔记"
        }
    }

    fun deleteBookmark(bookmarkId: String) {
        viewModelScope.launch {
            localManager.deleteLocalBookmark(bookmarkId)
            if (isSignedIn && currentUserId != null) {
                cloudRepo.deleteBookmark(currentUserId, bookmarkId)
            }
            _statusMessage.value = "已删除书签"
        }
    }

    fun deleteHighlightNote(noteId: String) {
        viewModelScope.launch {
            localManager.deleteLocalNote(noteId)
            if (isSignedIn && currentUserId != null) {
                cloudRepo.deleteHighlightNote(currentUserId, noteId)
            }
            _statusMessage.value = "已删除笔记"
        }
    }

    fun deleteBook(bookId: String) {
        viewModelScope.launch {
            ttsController.stopAndClearIfBookMatches(bookId)
            if (_activeReader.value?.bookId == bookId) {
                _activeReader.value = null
            }
            localManager.deleteLocalBook(bookId)
            if (isSignedIn && currentUserId != null) {
                cloudRepo.deleteBookAndRelatedCloudData(currentUserId, bookId)
            }
            _statusMessage.value = "已删除书籍"
        }
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            if (isSignedIn) {
                ttsController.stopAndClearIfBookMatches(null)
                _activeReader.value = null
                localManager.clearAllLocalForOwner(ownerId)
            } else {
                localManager.clearTempCacheOnly()
            }
            _statusMessage.value = "已清理本地缓存"
        }
    }

    fun deleteAllUserData() {
        viewModelScope.launch {
            ttsController.stopAndClearIfBookMatches(null)
            _activeReader.value = null
            localManager.clearAllLocalForOwner(ownerId)
            if (isSignedIn && currentUserId != null) {
                cloudRepo.deleteAllUserCloudData(currentUserId)
            }
            _statusMessage.value = "已清空全部数据"
        }
    }

    fun setNightMode(mode: NightModePreference) {
        viewModelScope.launch { prefsRepo.setNightMode(mode) }
    }

    fun setReaderTheme(theme: ReaderThemeMode) {
        viewModelScope.launch { prefsRepo.setReaderTheme(theme) }
    }

    fun setFontSize(sizeSp: Float) {
        viewModelScope.launch { prefsRepo.setFontSize(sizeSp) }
    }

    fun setLineHeight(multiplier: Float) {
        viewModelScope.launch { prefsRepo.setLineHeight(multiplier) }
    }

    fun setDisplayMode(mode: ReadingDisplayMode) {
        viewModelScope.launch { prefsRepo.setDisplayMode(mode) }
    }

    fun setAutoScrollSpeed(speed: Float) {
        viewModelScope.launch { prefsRepo.setAutoScrollSpeed(speed) }
    }

    fun setAutoTurnSeconds(seconds: Int) {
        viewModelScope.launch { prefsRepo.setAutoTurnSeconds(seconds) }
    }

    fun dismissStatusMessage() {
        _statusMessage.value = null
    }

    fun syncProgressFromTts(
        bookId: String,
        chapterIdx: Int,
        paragraphIdx: Int,
        chapterTitle: String,
        totalChapters: Int
    ) {
        val session = _activeReader.value
        val chapters = if (session?.bookId == bookId) session.chapters else null
        val progress = if (chapters != null) {
            calculateProgress(chapters, chapterIdx, paragraphIdx)
        } else {
            ((chapterIdx + 1).toDouble() / totalChapters.coerceAtLeast(1)).coerceIn(0.0, 1.0)
        }
        viewModelScope.launch {
            localManager.updateLocalProgress(
                bookId = bookId,
                chapterIndex = chapterIdx,
                paragraphIndex = paragraphIdx,
                progressPercent = progress,
                chapterTitle = chapterTitle
            )
            if (isSignedIn && currentUserId != null) {
                cloudRepo.syncReadingProgress(
                    userId = currentUserId,
                    bookId = bookId,
                    chapterIndex = chapterIdx,
                    paragraphIndex = paragraphIdx,
                    totalChapters = totalChapters,
                    progressPercent = progress,
                    chapterTitle = chapterTitle
                )
            }
        }
    }

    private fun scheduleProgressSync(
        bookId: String,
        chapterIndex: Int,
        paragraphIndex: Int,
        chapters: List<ParsedChapter>
    ) {
        syncDebounceJob?.cancel()
        syncDebounceJob = viewModelScope.launch {
            delay(800L)
            flushSyncProgressNow(bookId, chapterIndex, paragraphIndex, chapters)
        }
    }

    private fun flushSyncProgressNow(
        bookId: String,
        chapterIndex: Int,
        paragraphIndex: Int,
        chapters: List<ParsedChapter>
    ) {
        val chTitle = chapters.getOrNull(chapterIndex)?.title.orEmpty()
        val progress = calculateProgress(chapters, chapterIndex, paragraphIndex)
        viewModelScope.launch {
            localManager.updateLocalProgress(
                bookId = bookId,
                chapterIndex = chapterIndex,
                paragraphIndex = paragraphIndex,
                progressPercent = progress,
                chapterTitle = chTitle
            )
            if (isSignedIn && currentUserId != null) {
                cloudRepo.syncReadingProgress(
                    userId = currentUserId,
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    paragraphIndex = paragraphIndex,
                    totalChapters = chapters.size,
                    progressPercent = progress,
                    chapterTitle = chTitle
                )
            }
        }
    }

    private fun calculateProgress(
        chapters: List<ParsedChapter>,
        chapterIndex: Int,
        paragraphIndex: Int
    ): Double {
        if (chapters.isEmpty()) return 0.0
        val totalParagraphs = chapters.sumOf { it.paragraphs.size.coerceAtLeast(1) }.coerceAtLeast(1)
        var completedBefore = 0
        for (i in 0 until chapterIndex.coerceIn(0, chapters.size)) {
            completedBefore += chapters[i].paragraphs.size.coerceAtLeast(1)
        }
        val currentChCount = chapters.getOrNull(chapterIndex)?.paragraphs?.size ?: 1
        val currentOffset = paragraphIndex.coerceIn(0, (currentChCount - 1).coerceAtLeast(0)) + 1
        return ((completedBefore + currentOffset).toDouble() / totalParagraphs).coerceIn(0.0, 1.0)
    }

    override fun onCleared() {
        super.onCleared()
        ttsController.release()
    }

    private companion object {
        const val TAG = "LibraryVM"
    }
}
