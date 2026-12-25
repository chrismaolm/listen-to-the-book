package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.AppIcons
import com.example.ui.icons.AppOutlinedIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.TtsPlaybackState
import com.example.data.local.ReaderPreferences
import com.example.model.Bookmark
import com.example.model.HighlightColor
import com.example.model.HighlightNote
import com.example.model.NightModePreference
import com.example.model.ParsedChapter
import com.example.model.ReaderThemeMode
import com.example.model.ReadingDisplayMode
import com.example.ui.components.FloatingVinylOrb
import com.example.ui.components.VinylOrbTheme
import com.example.ui.components.bouncyClickable
import com.example.ui.components.bouncyCombinedClickable
import com.example.ui.theme.HighlightAmberLight
import com.example.ui.theme.HighlightAmberNight
import com.example.ui.theme.HighlightRoseLight
import com.example.ui.theme.HighlightRoseNight
import com.example.ui.theme.HighlightSageLight
import com.example.ui.theme.HighlightSageNight
import com.example.ui.theme.HighlightSkyLight
import com.example.ui.theme.HighlightSkyNight
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.ReaderNightBg
import com.example.ui.theme.ReaderNightText
import com.example.ui.theme.ReaderPaperBg
import com.example.ui.theme.ReaderPaperText
import com.example.ui.theme.ReaderSepiaBg
import com.example.ui.theme.ReaderSepiaText
import com.example.viewmodel.ActiveReaderSession
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

private data class PageParagraphChunk(
    val chapterIndex: Int,
    val paragraphIndex: Int,
    val displayText: String,
    val fullParagraphText: String
)

private data class BookPageSlice(
    val chapterIndex: Int,
    val chapterTitle: String,
    val showChapterTitle: Boolean,
    val chunks: List<PageParagraphChunk>
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReaderScreen(
    session: ActiveReaderSession,
    prefs: ReaderPreferences,
    ttsState: TtsPlaybackState,
    bookBookmarks: List<Bookmark>,
    bookNotes: List<HighlightNote>,
    onClose: () -> Unit,
    onSelectChapter: (Int) -> Unit,
    onStartFromBeginning: () -> Unit,
    onJumpToPosition: (Int, Int, Boolean) -> Unit,
    onUpdatePosition: (Int, Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onPlayFromParagraph: (Int, Int) -> Unit,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onToggleBookmark: (Int, Int) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onSaveNote: (Int, Int, String, String, HighlightColor) -> Unit,
    onDeleteNote: (String) -> Unit,
    onSetTheme: (ReaderThemeMode) -> Unit,
    onSetFontSize: (Float) -> Unit,
    onSetLineHeight: (Float) -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onSetDisplayMode: (ReadingDisplayMode) -> Unit,
    onSetAutoScrollSpeed: (Float) -> Unit,
    onSetAutoTurnSeconds: (Int) -> Unit,
    onSetListeningMode: (Boolean) -> Unit
) {
    BackHandler { onClose() }

    val chapterIndex = session.currentChapterIndex.coerceIn(0, session.chapters.lastIndex)
    val currentChapter = session.chapters[chapterIndex]
    val isTtsActiveForThisBook = ttsState.activeBookId == session.bookId
    val isTtsPlayingThisBook = isTtsActiveForThisBook && ttsState.isPlaying
    val activeParagraph = if (session.isListeningMode && isTtsActiveForThisBook) {
        ttsState.currentParagraphIndex
    } else {
        session.currentParagraphIndex
    }

    val systemDark = isSystemInDarkTheme()
    val effectiveReaderTheme = if (
        prefs.nightMode == NightModePreference.SYSTEM &&
        systemDark &&
        prefs.readerTheme == ReaderThemeMode.PAPER
    ) {
        ReaderThemeMode.NIGHT
    } else {
        prefs.readerTheme
    }
    val isNightTheme = effectiveReaderTheme == ReaderThemeMode.NIGHT
    val readerBg = when (effectiveReaderTheme) {
        ReaderThemeMode.PAPER -> ReaderPaperBg
        ReaderThemeMode.SEPIA -> ReaderSepiaBg
        ReaderThemeMode.NIGHT -> ReaderNightBg
    }
    val readerTextColor = when (effectiveReaderTheme) {
        ReaderThemeMode.PAPER -> ReaderPaperText
        ReaderThemeMode.SEPIA -> ReaderSepiaText
        ReaderThemeMode.NIGHT -> ReaderNightText
    }

    val view = LocalView.current
    DisposableEffect(view, session.isListeningMode) {
        val window = (view.context as? Activity)?.window
        val controller = if (window != null) WindowCompat.getInsetsController(window, view) else null
        if (controller != null && !session.isListeningMode) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
        }
        onDispose {
            if (controller != null && !session.isListeningMode) {
                controller.show(WindowInsetsCompat.Type.statusBars())
            }
        }
    }

    var showTocSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var editingParagraphPair by remember { mutableStateOf<Triple<Int, Int, String>?>(null) }
    var chapterToastMessage by remember { mutableStateOf<String?>(null) }
    var showReadingTopBar by remember(session.bookId, session.isListeningMode) {
        mutableStateOf(false)
    }
    var silentPageProgress by remember(session.bookId) {
        mutableStateOf(session.progressPercent.coerceIn(0f, 1f))
    }

    LaunchedEffect(
        session.isListeningMode,
        showReadingTopBar,
        showTocSheet,
        showSettingsSheet,
        editingParagraphPair
    ) {
        if (!session.isListeningMode &&
            showReadingTopBar &&
            !showTocSheet &&
            !showSettingsSheet &&
            editingParagraphPair == null
        ) {
            delay(3000L)
            showReadingTopBar = false
        }
    }

    LaunchedEffect(chapterToastMessage) {
        if (chapterToastMessage != null) {
            delay(1800L)
            chapterToastMessage = null
        }
    }

    val notesByKey = remember(bookNotes) {
        bookNotes.associateBy { it.chapterIndex.toInt() to it.paragraphIndex.toInt() }
    }
    val bookmarkedKeys = remember(bookBookmarks) {
        bookBookmarks.map { it.chapterIndex.toInt() to it.paragraphIndex.toInt() }.toSet()
    }
    val isCurrentPositionBookmarked = (chapterIndex to activeParagraph) in bookmarkedKeys

    val liveProgress = if (session.isListeningMode) {
        (if (isTtsActiveForThisBook) ttsState.progressPercent else session.progressPercent).coerceIn(0f, 1f)
    } else {
        silentPageProgress.coerceIn(0f, 1f)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = readerBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (session.isListeningMode) Modifier.statusBarsPadding() else Modifier)
                .navigationBarsPadding()
        ) {
            if (session.isListeningMode) {
                ReaderTopBar(
                    title = session.title,
                    subtitle = "${if (isTtsPlayingThisBook) "朗读中" else "已暂停"} · ${currentChapter.title}",
                    readerTextColor = readerTextColor,
                    isCurrentPositionBookmarked = isCurrentPositionBookmarked,
                    onClose = onClose,
                    onToggleBookmark = { onToggleBookmark(chapterIndex, activeParagraph) },
                    onOpenToc = { showTocSheet = true },
                    onOpenSettings = { showSettingsSheet = true }
                )
            }

            if (!session.isListeningMode) {
                // =========================================================
                // SILENT READING MODE: Immersive Full-Screen Paging (no status bar / no progress bar)
                // Top-left chapter label & bottom-right page number in subtle light gray
                // =========================================================
                val cutoutTopDp = WindowInsets.displayCutout.asPaddingValues().calculateTopPadding()
                val headerLabelTopPadding = cutoutTopDp.coerceAtLeast(14.dp)
                val contentTopPadding = headerLabelTopPadding + 28.dp
                val contentBottomPadding = 38.dp
                val cornerMetaColor = readerTextColor.copy(alpha = if (isNightTheme) 0.40f else 0.42f)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            val swipeThresholdPx = 22.dp.toPx()
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var totalDx = 0f
                                var totalDy = 0f
                                var handled = false
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed || change.isConsumed) break
                                    val delta = change.positionChange()
                                    totalDx += delta.x
                                    totalDy += delta.y
                                    if (!handled &&
                                        abs(totalDy) > swipeThresholdPx &&
                                        abs(totalDy) > abs(totalDx) * 1.2f
                                    ) {
                                        showReadingTopBar = totalDy > 0f
                                        handled = true
                                        change.consume()
                                    }
                                }
                            }
                        }
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val bookPages = remember(
                            session.bookId,
                            session.chapters,
                            maxWidth,
                            maxHeight,
                            prefs.fontSizeSp,
                            prefs.lineHeightMultiplier,
                            contentTopPadding,
                            contentBottomPadding
                        ) {
                            paginateFullBookPages(
                                chapters = session.chapters,
                                widthDp = maxWidth.value,
                                heightDp = maxHeight.value,
                                fontSizeSp = prefs.fontSizeSp,
                                lineHeightMultiplier = prefs.lineHeightMultiplier,
                                topReservedDp = contentTopPadding.value,
                                bottomReservedDp = contentBottomPadding.value
                            )
                        }
                        val totalPages = bookPages.size.coerceAtLeast(1)

                        val initialBookPage = remember(session.bookId, bookPages.size) {
                            findBookPageIndex(bookPages, chapterIndex, session.currentParagraphIndex)
                        }
                        val pagerState = rememberPagerState(
                            initialPage = initialBookPage,
                            pageCount = { totalPages }
                        )

                        // Auto-hide top bar immediately when user starts swiping pages
                        LaunchedEffect(pagerState.isScrollInProgress) {
                            if (pagerState.isScrollInProgress && showReadingTopBar) {
                                showReadingTopBar = false
                            }
                        }

                        // Sync pager when chapter/paragraph is jumped from TOC, Bookmark, or Note
                        LaunchedEffect(session.currentChapterIndex, session.currentParagraphIndex, bookPages) {
                            val currentSlice = bookPages.getOrNull(pagerState.currentPage)
                            val alreadyShowingTarget = currentSlice?.chunks?.any {
                                it.chapterIndex == session.currentChapterIndex &&
                                    it.paragraphIndex == session.currentParagraphIndex
                            } == true
                            if (!alreadyShowingTarget) {
                                val targetPage = findBookPageIndex(
                                    pages = bookPages,
                                    targetChapter = session.currentChapterIndex,
                                    targetParagraph = session.currentParagraphIndex
                                )
                                if (targetPage in bookPages.indices) {
                                    pagerState.scrollToPage(targetPage)
                                }
                            }
                        }

                        // Update position silently on every page swipe
                        LaunchedEffect(pagerState.currentPage, bookPages) {
                            silentPageProgress = if (totalPages <= 1) {
                                1f
                            } else {
                                (pagerState.currentPage.toFloat() / (totalPages - 1)).coerceIn(0f, 1f)
                            }
                            val firstChunk = bookPages.getOrNull(pagerState.currentPage)?.chunks?.firstOrNull()
                            if (firstChunk != null) {
                                onUpdatePosition(firstChunk.chapterIndex, firstChunk.paragraphIndex)
                            }
                        }

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("reader_horizontal_pager")
                        ) { pageIdx ->
                            val slice = bookPages.getOrNull(pageIdx)
                            val pageOffset = ((pagerState.currentPage - pageIdx) + pagerState.currentPageOffsetFraction).absoluteValue
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val clamped = pageOffset.coerceIn(0f, 1f)
                                        alpha = 1f - (clamped * 0.35f)
                                    }
                            ) {
                                if (slice != null) {
                                    Text(
                                        text = "第 ${slice.chapterIndex + 1} 章",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 11.sp,
                                        color = cornerMetaColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(start = 20.dp, top = headerLabelTopPadding)
                                            .testTag("reader_chapter_number")
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = contentTopPadding,
                                            bottom = contentBottomPadding
                                        ),
                                    verticalArrangement = Arrangement.Top
                                ) {
                                    if (slice != null) {
                                        if (slice.showChapterTitle) {
                                            Text(
                                                text = slice.chapterTitle,
                                                fontFamily = LoraFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = (prefs.fontSizeSp + 3).sp,
                                                lineHeight = ((prefs.fontSizeSp + 3) * 1.3f).sp,
                                                color = readerTextColor,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                            )
                                        }
                                        slice.chunks.forEach { chunk ->
                                            ParagraphReadingBlock(
                                                text = chunk.displayText,
                                                fontSizeSp = prefs.fontSizeSp,
                                                lineHeightMultiplier = prefs.lineHeightMultiplier,
                                                textColor = readerTextColor,
                                                isSpoken = false,
                                                note = notesByKey[chunk.chapterIndex to chunk.paragraphIndex],
                                                isBookmarked = (chunk.chapterIndex to chunk.paragraphIndex) in bookmarkedKeys,
                                                isNightTheme = isNightTheme,
                                                compactPadding = true,
                                                onTap = {
                                                    editingParagraphPair = Triple(
                                                        chunk.chapterIndex,
                                                        chunk.paragraphIndex,
                                                        chunk.fullParagraphText
                                                    )
                                                }
                                            )
                                            Spacer(Modifier.height(4.dp))
                                        }
                                    }
                                }

                                Text(
                                    text = "${pageIdx + 1} / $totalPages",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 11.sp,
                                    color = cornerMetaColor,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 20.dp, bottom = 14.dp)
                                        .testTag("reader_page_number")
                                )
                            }
                        }
                    }

                    // Invisible top-edge tap zone to reveal/hide top bar without reflowing page text
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(contentTopPadding)
                            .align(Alignment.TopCenter)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                showReadingTopBar = !showReadingTopBar
                            }
                    )

                    // Invisible bottom-edge tap zone to reveal/hide top bar conveniently
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(contentBottomPadding)
                            .align(Alignment.BottomCenter)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                showReadingTopBar = !showReadingTopBar
                            }
                    )

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showReadingTopBar,
                        enter = fadeIn() + slideInVertically { -it },
                        exit = fadeOut() + slideOutVertically { -it },
                        modifier = Modifier.align(Alignment.TopCenter)
                    ) {
                        Surface(
                            color = readerBg,
                            shadowElevation = 4.dp,
                            tonalElevation = 0.dp
                        ) {
                            Box(modifier = Modifier.padding(top = cutoutTopDp.coerceAtLeast(8.dp))) {
                                ReaderTopBar(
                                    title = session.title,
                                    subtitle = currentChapter.title,
                                    readerTextColor = readerTextColor,
                                    isCurrentPositionBookmarked = isCurrentPositionBookmarked,
                                    onClose = onClose,
                                    onToggleBookmark = { onToggleBookmark(chapterIndex, activeParagraph) },
                                    onOpenToc = { showTocSheet = true },
                                    onOpenSettings = { showSettingsSheet = true }
                                )
                            }
                        }
                    }
                }
            } else {
                // =========================================================
                // LISTENING MODE: Auto-Scroll Follow + Floating Audio Player
                // =========================================================
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val listState = rememberLazyListState(
                        initialFirstVisibleItemIndex = if (activeParagraph <= 0) 0 else activeParagraph
                    )

                    LaunchedEffect(chapterIndex, activeParagraph, isTtsPlayingThisBook) {
                        val maxIdx = currentChapter.paragraphs.size
                        val targetItem = if (activeParagraph <= 0) {
                            0
                        } else {
                            activeParagraph.coerceIn(0, maxIdx)
                        }
                        if (isTtsPlayingThisBook) {
                            listState.animateScrollToItem(index = targetItem)
                        } else {
                            listState.scrollToItem(index = targetItem)
                        }
                    }

                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("reader_scroll_list")
                    ) {
                        item(key = "chapter_header_$chapterIndex") {
                            Text(
                                text = currentChapter.title,
                                fontFamily = LoraFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = (prefs.fontSizeSp + 4).sp,
                                lineHeight = ((prefs.fontSizeSp + 4) * 1.4f).sp,
                                color = readerTextColor,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }

                        itemsIndexed(
                            items = currentChapter.paragraphs,
                            key = { idx, _ -> "ch_${chapterIndex}_p_$idx" }
                        ) { idx, paragraph ->
                            val isSpoken = isTtsActiveForThisBook &&
                                ttsState.currentChapterIndex == chapterIndex &&
                                ttsState.currentParagraphIndex == idx
                            val note = notesByKey[chapterIndex to idx]
                            val isBookmarked = (chapterIndex to idx) in bookmarkedKeys

                            ParagraphReadingBlock(
                                text = paragraph,
                                fontSizeSp = prefs.fontSizeSp,
                                lineHeightMultiplier = prefs.lineHeightMultiplier,
                                textColor = readerTextColor,
                                isSpoken = isSpoken,
                                note = note,
                                isBookmarked = isBookmarked,
                                isNightTheme = isNightTheme,
                                onTap = {
                                    editingParagraphPair = Triple(chapterIndex, idx, paragraph)
                                }
                            )
                        }
                    }

                    // Chapter Switch Floating Pill Feedback
                    androidx.compose.animation.AnimatedVisibility(
                        visible = chapterToastMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 28.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isNightTheme) Color(0xFF28282E) else Color(0xFF1F2937),
                            shadowElevation = 6.dp
                        ) {
                            Text(
                                text = chapterToastMessage.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Floating Mini Vinyl Orb Audio Player
                    FloatingVinylOrb(
                        isPlaying = isTtsPlayingThisBook,
                        progress = liveProgress,
                        playbackRate = if (isTtsActiveForThisBook) ttsState.speechRate else prefs.speechRate,
                        theme = if (isNightTheme) VinylOrbTheme.NIGHT else VinylOrbTheme.PAPER,
                        coverUrl = session.localCoverPath,
                        bookTitle = session.title,
                        onTogglePlay = onTogglePlayPause,
                        anchorHorizontalMargin = 18.dp,
                        anchorBottomPadding = 20.dp,
                        anchorTopPadding = 16.dp,
                        testTag = "reader_floating_vinyl_orb"
                    )
                }
            }
        }
    }

    if (showTocSheet) {
        ReaderTocBookmarksSheet(
            chapters = session.chapters,
            currentChapterIndex = chapterIndex,
            bookmarks = bookBookmarks,
            notes = bookNotes,
            paperBgColor = readerBg,
            paperTextColor = readerTextColor,
            onSelectChapter = onSelectChapter,
            onStartFromBeginning = onStartFromBeginning,
            onJumpToPosition = { ch, para ->
                onJumpToPosition(ch, para, session.isListeningMode)
            },
            onPlayFromPosition = { ch, para ->
                onJumpToPosition(ch, para, true)
            },
            onDeleteBookmark = onDeleteBookmark,
            onDeleteNote = onDeleteNote,
            onDismiss = { showTocSheet = false }
        )
    }

    if (showSettingsSheet) {
        ReaderSettingsSheet(
            prefs = prefs,
            sleepTimerMinutes = ttsState.sleepTimerRemainingMinutes,
            isListeningMode = session.isListeningMode,
            paperBgColor = readerBg,
            paperTextColor = readerTextColor,
            onSetListeningMode = onSetListeningMode,
            onSetTheme = onSetTheme,
            onSetFontSize = onSetFontSize,
            onSetLineHeight = onSetLineHeight,
            onSetSpeechRate = onSetSpeechRate,
            onSetSleepTimer = onSetSleepTimer,
            onSetDisplayMode = onSetDisplayMode,
            onSetAutoScrollSpeed = onSetAutoScrollSpeed,
            onSetAutoTurnSeconds = onSetAutoTurnSeconds,
            onDismiss = { showSettingsSheet = false }
        )
    }

    editingParagraphPair?.let { (targetCh, paraIdx, paraText) ->
        HighlightNoteEditorSheet(
            paragraphText = paraText,
            existingNote = notesByKey[targetCh to paraIdx],
            isBookmarked = (targetCh to paraIdx) in bookmarkedKeys,
            isListeningMode = session.isListeningMode,
            paperBgColor = readerBg,
            paperTextColor = readerTextColor,
            onPlayFromHere = { onPlayFromParagraph(targetCh, paraIdx) },
            onToggleBookmark = { onToggleBookmark(targetCh, paraIdx) },
            onSaveNote = { content, color ->
                onSaveNote(targetCh, paraIdx, paraText, content, color)
            },
            onDeleteNote = notesByKey[targetCh to paraIdx]?.let { note ->
                { onDeleteNote(note.id) }
            },
            onDismiss = { editingParagraphPair = null }
        )
    }
}

@Composable
private fun ReaderTopBar(
    title: String,
    subtitle: String,
    readerTextColor: Color,
    isCurrentPositionBookmarked: Boolean,
    onClose: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenToc: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onClose,
            modifier = Modifier.testTag("reader_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                tint = readerTextColor.copy(alpha = 0.72f)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = readerTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = readerTextColor.copy(alpha = 0.56f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onToggleBookmark,
            modifier = Modifier.testTag("reader_bookmark_button")
        ) {
            Icon(
                imageVector = if (isCurrentPositionBookmarked) AppIcons.Bookmark else AppOutlinedIcons.BookmarkBorder,
                contentDescription = stringResource(R.string.cd_bookmark),
                tint = if (isCurrentPositionBookmarked) MaterialTheme.colorScheme.primary else readerTextColor.copy(alpha = 0.72f)
            )
        }
        IconButton(
            onClick = onOpenToc,
            modifier = Modifier.testTag("reader_toc_button")
        ) {
            Icon(
                imageVector = AppIcons.FormatListBulleted,
                contentDescription = stringResource(R.string.cd_chapters),
                tint = readerTextColor.copy(alpha = 0.72f)
            )
        }
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.testTag("reader_settings_button")
        ) {
            Icon(
                imageVector = AppOutlinedIcons.Tune,
                contentDescription = stringResource(R.string.cd_reader_settings),
                tint = readerTextColor.copy(alpha = 0.72f)
            )
        }
    }
}

@Composable
private fun MovingThumbProgressBar(
    progress: Float,
    percentInt: Int,
    isNightTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        label = "progressThumb"
    )
    var pillWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val trackWidthPx = with(density) { maxWidth.toPx() }
        val maxOffsetPx = (trackWidthPx - pillWidthPx).coerceAtLeast(0f)
        val thumbOffsetPx = (maxOffsetPx * animatedProgress).roundToInt()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(1.5.dp))
                .background(
                    if (isNightTheme) Color.White.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.primaryContainer
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedProgress)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (isNightTheme) Color(0xFF25252C) else Color.White,
            shadowElevation = 2.dp,
            modifier = Modifier
                .offset { IntOffset(thumbOffsetPx, 0) }
                .onSizeChanged { pillWidthPx = it.width }
        ) {
            Text(
                text = "$percentInt%",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ParagraphReadingBlock(
    text: String,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    textColor: Color,
    isSpoken: Boolean,
    note: HighlightNote?,
    isBookmarked: Boolean,
    isNightTheme: Boolean,
    compactPadding: Boolean = false,
    onTap: () -> Unit
) {
    val noteBg = note?.let {
        val c = HighlightColor.fromRaw(it.highlightColor)
        when (c) {
            HighlightColor.AMBER -> if (isNightTheme) HighlightAmberNight else HighlightAmberLight
            HighlightColor.SAGE -> if (isNightTheme) HighlightSageNight else HighlightSageLight
            HighlightColor.SKY -> if (isNightTheme) HighlightSkyNight else HighlightSkyLight
            HighlightColor.ROSE -> if (isNightTheme) HighlightRoseNight else HighlightRoseLight
        }
    }
    val spokenBg = if (isNightTheme) Color(0xFF1F2735) else Color(0xFFEFF6FF)
    val targetBg = when {
        isSpoken -> spokenBg
        noteBg != null -> noteBg
        else -> Color.Transparent
    }
    val animatedBg by animateColorAsState(targetValue = targetBg, label = "paraBg")

    val blockShape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .bouncyCombinedClickable(
                shape = blockShape,
                backgroundColor = animatedBg,
                pressedScale = 0.992f,
                onClick = onTap,
                onLongClick = onTap
            )
            .padding(
                horizontal = if (compactPadding) 4.dp else 8.dp,
                vertical = if (compactPadding) 2.dp else 5.dp
            )
    ) {
        if (isSpoken) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(22.dp)
                    .padding(top = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(Modifier.width(8.dp))
        } else if (note != null) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(22.dp)
                    .padding(top = 4.dp)
                    .clip(CircleShape)
                    .background(highlightAccentFor(HighlightColor.fromRaw(note.highlightColor)))
            )
            Spacer(Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = text,
                fontFamily = LoraFontFamily,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp * lineHeightMultiplier).sp,
                color = textColor
            )
            if (isBookmarked || (note != null && note.noteContent.isNotBlank())) {
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isBookmarked) {
                        Icon(
                            imageVector = AppIcons.Bookmark,
                            contentDescription = "书签",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (note != null && note.noteContent.isNotBlank()) {
                        Text(
                            text = "笔记：${note.noteContent}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun paginateFullBookPages(
    chapters: List<ParsedChapter>,
    widthDp: Float,
    heightDp: Float,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    topReservedDp: Float = 42f,
    bottomReservedDp: Float = 38f
): List<BookPageSlice> {
    if (chapters.isEmpty()) return emptyList()
    val usableWidth = (widthDp - 40f).coerceAtLeast(180f)
    val usableHeight = (heightDp - topReservedDp - bottomReservedDp - 6f).coerceAtLeast(220f)
    val charsPerLine = (usableWidth / (fontSizeSp * 0.96f)).toInt().coerceAtLeast(12)
    val lineHeightDp = fontSizeSp * lineHeightMultiplier
    val maxLinesPerPage = (usableHeight / lineHeightDp).toInt().coerceAtLeast(8)

    val allPages = mutableListOf<BookPageSlice>()

    chapters.forEachIndexed { chIdx, chapter ->
        var currentChunks = mutableListOf<PageParagraphChunk>()
        var showTitleOnThisPage = true
        var usedLines = 1.9f

        val paras = chapter.paragraphs.ifEmpty { listOf("（本章暂无正文）") }
        paras.forEachIndexed { paraIdx, fullPara ->
            var remaining = fullPara.trim()
            if (remaining.isEmpty()) return@forEachIndexed

            while (remaining.isNotEmpty()) {
                val availableLines = (maxLinesPerPage - usedLines).toInt()
                val neededLines = ((remaining.length + charsPerLine - 1) / charsPerLine).coerceAtLeast(1)

                if (neededLines <= availableLines) {
                    currentChunks.add(
                        PageParagraphChunk(
                            chapterIndex = chIdx,
                            paragraphIndex = paraIdx,
                            displayText = remaining,
                            fullParagraphText = fullPara
                        )
                    )
                    usedLines += neededLines + 0.35f
                    remaining = ""
                } else if (availableLines >= 2) {
                    val roughCut = (availableLines * charsPerLine).coerceIn(1, remaining.length - 1)
                    val splitAt = findCleanBreakIndex(remaining, roughCut)
                    val head = remaining.substring(0, splitAt).trimEnd()
                    val tail = remaining.substring(splitAt).trimStart()
                    if (head.isNotEmpty()) {
                        currentChunks.add(
                            PageParagraphChunk(
                                chapterIndex = chIdx,
                                paragraphIndex = paraIdx,
                                displayText = head,
                                fullParagraphText = fullPara
                            )
                        )
                    }
                    allPages.add(
                        BookPageSlice(
                            chapterIndex = chIdx,
                            chapterTitle = chapter.title,
                            showChapterTitle = showTitleOnThisPage,
                            chunks = currentChunks
                        )
                    )
                    currentChunks = mutableListOf()
                    showTitleOnThisPage = false
                    usedLines = 0f
                    remaining = tail.ifEmpty { "" }
                } else {
                    if (currentChunks.isNotEmpty() || showTitleOnThisPage) {
                        allPages.add(
                            BookPageSlice(
                                chapterIndex = chIdx,
                                chapterTitle = chapter.title,
                                showChapterTitle = showTitleOnThisPage,
                                chunks = currentChunks
                            )
                        )
                        currentChunks = mutableListOf()
                        showTitleOnThisPage = false
                        usedLines = 0f
                    } else {
                        val forcedCut = (maxLinesPerPage * charsPerLine).coerceIn(1, remaining.length)
                        currentChunks.add(
                            PageParagraphChunk(
                                chapterIndex = chIdx,
                                paragraphIndex = paraIdx,
                                displayText = remaining.substring(0, forcedCut),
                                fullParagraphText = fullPara
                            )
                        )
                        remaining = remaining.substring(forcedCut).trimStart()
                        allPages.add(
                            BookPageSlice(
                                chapterIndex = chIdx,
                                chapterTitle = chapter.title,
                                showChapterTitle = false,
                                chunks = currentChunks
                            )
                        )
                        currentChunks = mutableListOf()
                        usedLines = 0f
                    }
                }
            }
        }

        if (currentChunks.isNotEmpty() || showTitleOnThisPage) {
            allPages.add(
                BookPageSlice(
                    chapterIndex = chIdx,
                    chapterTitle = chapter.title,
                    showChapterTitle = showTitleOnThisPage,
                    chunks = currentChunks
                )
            )
        }
    }

    return allPages
}

private fun findCleanBreakIndex(text: String, maxTake: Int): Int {
    if (maxTake >= text.length) return text.length
    val minSearch = (maxTake * 0.72f).toInt().coerceAtLeast(1)
    val punctuations = setOf('。', '！', '？', '；', '，', '、', '.', '!', '?', ';', ',', '\n', ' ')
    for (i in maxTake downTo minSearch) {
        if (text[i - 1] in punctuations) return i
    }
    return maxTake.coerceAtLeast(1)
}

private fun findBookPageIndex(
    pages: List<BookPageSlice>,
    targetChapter: Int,
    targetParagraph: Int
): Int {
    if (pages.isEmpty()) return 0
    val exact = pages.indexOfFirst { slice ->
        slice.chunks.any { it.chapterIndex == targetChapter && it.paragraphIndex == targetParagraph }
    }
    if (exact >= 0) return exact
    val chapterStart = pages.indexOfFirst { it.chapterIndex == targetChapter }
    return if (chapterStart >= 0) chapterStart else 0
}
