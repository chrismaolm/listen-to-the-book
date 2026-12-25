package com.example.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.model.ParsedChapter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

data class TtsPlaybackState(
    val isEngineReady: Boolean = false,
    val isPlaying: Boolean = false,
    val activeBookId: String? = null,
    val activeBookTitle: String = "",
    val currentChapterIndex: Int = 0,
    val currentChapterTitle: String = "",
    val currentParagraphIndex: Int = 0,
    val totalChapters: Int = 0,
    val progressPercent: Float = 0f,
    val speechRate: Float = 1.0f,
    val sleepTimerRemainingMinutes: Int? = null,
    val errorMessage: String? = null
)

class TtsPlaybackController(
    context: Context,
    private val onProgressTick: (bookId: String, chapterIdx: Int, paragraphIdx: Int, chapterTitle: String, totalChapters: Int) -> Unit
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(TtsPlaybackState())
    val state: StateFlow<TtsPlaybackState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var chapters: List<ParsedChapter> = emptyList()
    private var currentUtteranceId: String? = null
    private var currentParagraphChunks: List<String> = emptyList()
    private var currentChunkIndex: Int = 0
    private var appliedLocale: Locale? = null
    private var appliedSpeechRate: Float? = null
    private var sleepTimerJob: Job? = null
    private var pendingSpeakAfterInit: (() -> Unit)? = null
    @Volatile
    private var isReleased: Boolean = false

    init {
        initEngine()
    }

    private fun initEngine() {
        tts = TextToSpeech(appContext) { status ->
            if (isReleased) {
                runCatching {
                    tts?.stop()
                    tts?.shutdown()
                }
                tts = null
                return@TextToSpeech
            }
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts
                if (engine != null) {
                    val zhResult = engine.setLanguage(Locale.SIMPLIFIED_CHINESE)
                    if (zhResult != TextToSpeech.LANG_MISSING_DATA && zhResult != TextToSpeech.LANG_NOT_SUPPORTED) {
                        appliedLocale = Locale.SIMPLIFIED_CHINESE
                    } else {
                        val fallback = Locale.getDefault()
                        engine.setLanguage(fallback)
                        appliedLocale = fallback
                    }
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) = Unit

                        override fun onDone(utteranceId: String?) {
                            scope.launch {
                                if (!isReleased &&
                                    isActiveController(this@TtsPlaybackController) &&
                                    utteranceId != null &&
                                    utteranceId == currentUtteranceId &&
                                    _state.value.isPlaying
                                ) {
                                    currentUtteranceId = null
                                    advanceAfterUtterance()
                                }
                            }
                        }

                        override fun onStop(utteranceId: String?, interrupted: Boolean) {
                            scope.launch {
                                if (utteranceId != null && utteranceId == currentUtteranceId) {
                                    currentUtteranceId = null
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            scope.launch {
                                if (!isReleased && utteranceId != null && utteranceId == currentUtteranceId) {
                                    currentUtteranceId = null
                                    _state.update {
                                        it.copy(
                                            isPlaying = false,
                                            errorMessage = "语音朗读引擎播放出错，请检查系统语音包设置。"
                                        )
                                    }
                                }
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            scope.launch {
                                if (!isReleased && utteranceId != null && utteranceId == currentUtteranceId) {
                                    currentUtteranceId = null
                                    _state.update {
                                        it.copy(
                                            isPlaying = false,
                                            errorMessage = "语音朗读中断 (错误码 $errorCode)"
                                        )
                                    }
                                }
                            }
                        }
                    })
                    _state.update { it.copy(isEngineReady = true, errorMessage = null) }
                    val pending = pendingSpeakAfterInit
                    pendingSpeakAfterInit = null
                    if (!isReleased && isActiveController(this@TtsPlaybackController)) {
                        pending?.invoke()
                    }
                }
            } else {
                pendingSpeakAfterInit = null
                _state.update {
                    it.copy(
                        isEngineReady = false,
                        isPlaying = false,
                        errorMessage = "当前设备暂未启用系统文字转语音 (TTS) 引擎。"
                    )
                }
            }
        }
    }

    fun loadBookAndPlay(
        bookId: String,
        bookTitle: String,
        bookChapters: List<ParsedChapter>,
        chapterIndex: Int,
        paragraphIndex: Int,
        speechRate: Float
    ) {
        if (isReleased || bookChapters.isEmpty()) return
        claimActiveController(this)
        stopEngineInternal()
        chapters = bookChapters
        val (safeChapter, safePara) = findFirstSpeakablePosition(
            bookChapters = bookChapters,
            startChapter = chapterIndex.coerceIn(0, bookChapters.lastIndex),
            startParagraph = paragraphIndex.coerceAtLeast(0)
        ) ?: (bookChapters.lastIndex to 0)

        _state.update {
            it.copy(
                activeBookId = bookId,
                activeBookTitle = bookTitle,
                currentChapterIndex = safeChapter,
                currentChapterTitle = bookChapters[safeChapter].title,
                currentParagraphIndex = safePara,
                totalChapters = bookChapters.size,
                progressPercent = computeProgress(bookChapters, safeChapter, safePara),
                speechRate = speechRate.coerceIn(0.5f, 2.5f),
                isPlaying = true,
                errorMessage = null
            )
        }
        onProgressTick(bookId, safeChapter, safePara, bookChapters[safeChapter].title, bookChapters.size)
        prepareAndSpeakCurrentParagraph()
    }

    fun syncBookContextWithoutPlaying(
        bookId: String,
        bookTitle: String,
        bookChapters: List<ParsedChapter>,
        chapterIndex: Int,
        paragraphIndex: Int,
        speechRate: Float
    ) {
        if (bookChapters.isEmpty()) return
        if (_state.value.isPlaying && _state.value.activeBookId == bookId) return
        chapters = bookChapters
        val safeChapter = chapterIndex.coerceIn(0, bookChapters.lastIndex)
        val paras = bookChapters[safeChapter].paragraphs
        val safePara = if (paras.isEmpty()) 0 else paragraphIndex.coerceIn(0, paras.lastIndex)
        currentParagraphChunks = emptyList()
        currentChunkIndex = 0
        _state.update {
            it.copy(
                activeBookId = bookId,
                activeBookTitle = bookTitle,
                currentChapterIndex = safeChapter,
                currentChapterTitle = bookChapters[safeChapter].title,
                currentParagraphIndex = safePara,
                totalChapters = bookChapters.size,
                progressPercent = computeProgress(bookChapters, safeChapter, safePara),
                speechRate = speechRate.coerceIn(0.5f, 2.5f)
            )
        }
    }

    fun pause() {
        pendingSpeakAfterInit = null
        stopEngineInternal()
        _state.update { it.copy(isPlaying = false) }
    }

    fun resume() {
        if (isReleased || chapters.isEmpty() || _state.value.activeBookId == null) return
        claimActiveController(this)
        stopEngineInternal()
        _state.update { it.copy(isPlaying = true, errorMessage = null) }
        prepareAndSpeakCurrentParagraph()
    }

    fun togglePlayPause() {
        if (_state.value.isPlaying) pause() else resume()
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.5f, 2.5f)
        _state.update { it.copy(speechRate = clamped) }
        appliedSpeechRate = null
        if (_state.value.isPlaying) {
            stopEngineInternal()
            speakCurrentChunkInternal()
        }
    }

    fun skipToParagraph(chapterIndex: Int, paragraphIndex: Int, autoPlay: Boolean = _state.value.isPlaying) {
        if (isReleased || chapters.isEmpty()) return
        if (autoPlay) claimActiveController(this)
        stopEngineInternal()
        val safeChapter = chapterIndex.coerceIn(0, chapters.lastIndex)
        val paras = chapters[safeChapter].paragraphs
        val safePara = if (paras.isEmpty()) 0 else paragraphIndex.coerceIn(0, paras.lastIndex)

        _state.update {
            it.copy(
                currentChapterIndex = safeChapter,
                currentChapterTitle = chapters[safeChapter].title,
                currentParagraphIndex = safePara,
                progressPercent = computeProgress(chapters, safeChapter, safePara),
                isPlaying = autoPlay,
                errorMessage = null
            )
        }
        val bookId = _state.value.activeBookId
        if (bookId != null) {
            onProgressTick(bookId, safeChapter, safePara, chapters[safeChapter].title, chapters.size)
        }
        if (autoPlay) {
            prepareAndSpeakCurrentParagraph()
        }
    }

    fun nextParagraph() {
        val current = _state.value
        if (chapters.isEmpty()) return
        val chIdx = current.currentChapterIndex
        val paras = chapters.getOrNull(chIdx)?.paragraphs.orEmpty()
        if (current.currentParagraphIndex + 1 < paras.size) {
            skipToParagraph(chIdx, current.currentParagraphIndex + 1)
        } else if (chIdx + 1 < chapters.size) {
            skipToParagraph(chIdx + 1, 0)
        }
    }

    fun previousParagraph() {
        val current = _state.value
        if (chapters.isEmpty()) return
        val chIdx = current.currentChapterIndex
        if (current.currentParagraphIndex > 0) {
            skipToParagraph(chIdx, current.currentParagraphIndex - 1)
        } else if (chIdx > 0) {
            val prevParas = chapters[chIdx - 1].paragraphs
            skipToParagraph(chIdx - 1, (prevParas.size - 1).coerceAtLeast(0))
        }
    }

    fun nextChapter() {
        val current = _state.value
        if (chapters.isEmpty()) return
        if (current.currentChapterIndex + 1 < chapters.size) {
            skipToParagraph(current.currentChapterIndex + 1, 0)
        }
    }

    fun previousChapter() {
        val current = _state.value
        if (chapters.isEmpty()) return
        if (current.currentChapterIndex > 0) {
            skipToParagraph(current.currentChapterIndex - 1, 0)
        }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingMinutes = null) }
            return
        }
        _state.update { it.copy(sleepTimerRemainingMinutes = minutes) }
        sleepTimerJob = scope.launch {
            var remaining = minutes
            while (remaining > 0) {
                delay(60_000L)
                remaining -= 1
                _state.update { it.copy(sleepTimerRemainingMinutes = if (remaining > 0) remaining else null) }
            }
            pause()
        }
    }

    fun stopAndClearIfBookMatches(bookId: String?) {
        if (bookId == null || _state.value.activeBookId == bookId) {
            pendingSpeakAfterInit = null
            stopEngineInternal()
            sleepTimerJob?.cancel()
            chapters = emptyList()
            _state.value = TtsPlaybackState(
                isEngineReady = _state.value.isEngineReady,
                speechRate = _state.value.speechRate
            )
        }
    }

    private fun stopEngineInternal() {
        pendingSpeakAfterInit = null
        currentUtteranceId = null
        currentParagraphChunks = emptyList()
        currentChunkIndex = 0
        tts?.stop()
    }

    private fun pauseFromExternalTakeover() {
        pendingSpeakAfterInit = null
        sleepTimerJob?.cancel()
        stopEngineInternal()
        _state.update { it.copy(isPlaying = false) }
    }

    private fun advanceAfterUtterance() {
        if (!_state.value.isPlaying) return
        if (currentChunkIndex + 1 < currentParagraphChunks.size) {
            currentChunkIndex += 1
            speakCurrentChunkInternal()
        } else {
            advanceToNextParagraph()
        }
    }

    private fun advanceToNextParagraph() {
        if (chapters.isEmpty() || !_state.value.isPlaying) {
            pause()
            return
        }
        val stateSnap = _state.value
        val curCh = stateSnap.currentChapterIndex
        val curPara = stateSnap.currentParagraphIndex
        val nextPos = findNextSpeakablePosition(chapters, curCh, curPara)
        if (nextPos == null) {
            pause()
            return
        }

        val (nextCh, nextPara) = nextPos
        val nextChapter = chapters[nextCh]
        _state.update {
            it.copy(
                currentChapterIndex = nextCh,
                currentChapterTitle = nextChapter.title,
                currentParagraphIndex = nextPara,
                progressPercent = computeProgress(chapters, nextCh, nextPara)
            )
        }
        stateSnap.activeBookId?.let { id ->
            onProgressTick(id, nextCh, nextPara, nextChapter.title, chapters.size)
        }
        prepareAndSpeakCurrentParagraph()
    }

    private fun prepareAndSpeakCurrentParagraph() {
        if (!_state.value.isPlaying) return
        val st = _state.value
        val rawText = chapters.getOrNull(st.currentChapterIndex)
            ?.paragraphs
            ?.getOrNull(st.currentParagraphIndex)

        if (rawText.isNullOrBlank() || !isSpeakableText(rawText)) {
            advanceToNextParagraph()
            return
        }

        currentParagraphChunks = splitIntoSpeakableChunks(rawText)
        currentChunkIndex = 0
        if (currentParagraphChunks.isEmpty()) {
            advanceToNextParagraph()
            return
        }
        speakCurrentChunkInternal()
    }

    private fun speakCurrentChunkInternal() {
        if (isReleased || !_state.value.isPlaying || !isActiveController(this)) return
        val engine = tts
        val st = _state.value
        if (engine == null || !st.isEngineReady) {
            pendingSpeakAfterInit = {
                if (_state.value.isPlaying) {
                    if (currentParagraphChunks.isEmpty()) {
                        prepareAndSpeakCurrentParagraph()
                    } else {
                        speakCurrentChunkInternal()
                    }
                }
            }
            return
        }

        val chunkText = currentParagraphChunks.getOrNull(currentChunkIndex)
        if (chunkText.isNullOrBlank()) {
            advanceAfterUtterance()
            return
        }

        val hasCjk = chunkText.any { ch -> Character.UnicodeScript.of(ch.code) == Character.UnicodeScript.HAN }
        val targetLocale = if (hasCjk) Locale.SIMPLIFIED_CHINESE else Locale.US
        if (appliedLocale != targetLocale) {
            val availability = engine.isLanguageAvailable(targetLocale)
            if (availability >= TextToSpeech.LANG_AVAILABLE) {
                engine.language = targetLocale
                appliedLocale = targetLocale
            } else if (appliedLocale == null) {
                val fallback = Locale.getDefault()
                engine.language = fallback
                appliedLocale = fallback
            }
        }

        if (appliedSpeechRate != st.speechRate) {
            engine.setSpeechRate(st.speechRate)
            appliedSpeechRate = st.speechRate
        }

        val uttId = UUID.randomUUID().toString()
        currentUtteranceId = uttId
        val result = engine.speak(chunkText, TextToSpeech.QUEUE_FLUSH, null, uttId)
        if (result == TextToSpeech.ERROR) {
            currentUtteranceId = null
            _state.update {
                it.copy(
                    isPlaying = false,
                    errorMessage = "语音朗读引擎未能启动，请检查系统 TTS 设置。"
                )
            }
        }
    }

    private fun findFirstSpeakablePosition(
        bookChapters: List<ParsedChapter>,
        startChapter: Int,
        startParagraph: Int
    ): Pair<Int, Int>? {
        if (bookChapters.isEmpty()) return null
        var ch = startChapter.coerceIn(0, bookChapters.lastIndex)
        var para = startParagraph.coerceAtLeast(0)
        while (ch < bookChapters.size) {
            val paras = bookChapters[ch].paragraphs
            while (para < paras.size) {
                if (isSpeakableText(paras[para])) {
                    return ch to para
                }
                para++
            }
            ch++
            para = 0
        }
        return null
    }

    private fun findNextSpeakablePosition(
        bookChapters: List<ParsedChapter>,
        currentChapter: Int,
        currentParagraph: Int
    ): Pair<Int, Int>? {
        val currentParas = bookChapters.getOrNull(currentChapter)?.paragraphs.orEmpty()
        return if (currentParagraph + 1 < currentParas.size) {
            findFirstSpeakablePosition(bookChapters, currentChapter, currentParagraph + 1)
        } else if (currentChapter + 1 < bookChapters.size) {
            findFirstSpeakablePosition(bookChapters, currentChapter + 1, 0)
        } else {
            null
        }
    }

    private fun isSpeakableText(text: String): Boolean =
        text.any { it.isLetterOrDigit() }

    private fun splitIntoSpeakableChunks(text: String, maxChunkLen: Int = 340): List<String> {
        val normalized = text.trim()
        if (normalized.isEmpty()) return emptyList()
        if (normalized.length <= maxChunkLen) return listOf(normalized)

        val sentenceDelimiters = setOf('。', '！', '？', '；', '.', '!', '?', ';', '\n')
        val chunks = mutableListOf<String>()
        var start = 0
        while (start < normalized.length) {
            val remaining = normalized.length - start
            if (remaining <= maxChunkLen) {
                val tail = normalized.substring(start).trim()
                if (tail.isNotEmpty() && isSpeakableText(tail)) chunks.add(tail)
                break
            }
            val limitEnd = (start + maxChunkLen).coerceAtMost(normalized.length)
            var splitPos = -1
            for (i in limitEnd - 1 downTo (start + maxChunkLen / 3).coerceAtLeast(start)) {
                if (normalized[i] in sentenceDelimiters) {
                    splitPos = i + 1
                    break
                }
            }
            if (splitPos <= start) {
                splitPos = limitEnd
            }
            val piece = normalized.substring(start, splitPos).trim()
            if (piece.isNotEmpty() && isSpeakableText(piece)) {
                chunks.add(piece)
            }
            start = splitPos
        }
        return chunks
    }

    private fun computeProgress(
        chapters: List<ParsedChapter>,
        chapterIndex: Int,
        paragraphIndex: Int
    ): Float {
        if (chapters.isEmpty()) return 0f
        val total = chapters.sumOf { it.paragraphs.size.coerceAtLeast(1) }.coerceAtLeast(1)
        var done = 0
        for (i in 0 until chapterIndex.coerceIn(0, chapters.size)) {
            done += chapters[i].paragraphs.size.coerceAtLeast(1)
        }
        val curCount = chapters.getOrNull(chapterIndex)?.paragraphs?.size ?: 1
        done += paragraphIndex.coerceIn(0, (curCount - 1).coerceAtLeast(0)) + 1
        return (done.toFloat() / total).coerceIn(0f, 1f)
    }

    fun release() {
        isReleased = true
        clearActiveController(this)
        pendingSpeakAfterInit = null
        sleepTimerJob?.cancel()
        stopEngineInternal()
        tts?.shutdown()
        tts = null
    }

    companion object {
        private val lock = Any()
        private var activeController: TtsPlaybackController? = null

        private fun claimActiveController(controller: TtsPlaybackController) {
            val previous: TtsPlaybackController?
            synchronized(lock) {
                previous = activeController
                activeController = controller
            }
            if (previous != null && previous !== controller) {
                previous.pauseFromExternalTakeover()
            }
        }

        private fun isActiveController(controller: TtsPlaybackController): Boolean {
            synchronized(lock) {
                return activeController === controller
            }
        }

        private fun clearActiveController(controller: TtsPlaybackController) {
            synchronized(lock) {
                if (activeController === controller) {
                    activeController = null
                }
            }
        }
    }
}
