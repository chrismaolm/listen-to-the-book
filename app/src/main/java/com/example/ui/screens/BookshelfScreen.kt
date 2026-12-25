package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Search
import com.example.ui.icons.AppIcons
import com.example.ui.icons.AppOutlinedIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BookItem
import com.example.model.UiState
import com.example.ui.components.BookCoverArt
import com.example.ui.components.BookshelfIdleStage
import com.example.ui.components.bouncyClickable
import com.example.ui.components.bouncyCombinedClickable
import kotlin.math.roundToInt

private enum class HeroOpenMode {
    LISTEN,
    READ
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookshelfScreen(
    booksState: UiState<List<BookItem>>,
    isImporting: Boolean,
    onImportLocalBook: () -> Unit,
    onOpenBook: (BookItem, Boolean) -> Unit,
    onDeleteBook: (String) -> Unit,
    isDarkTheme: Boolean = false,
    isPlayingAudio: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var pendingDeleteBook by remember { mutableStateOf<BookItem?>(null) }
    var showAllBooksPage by remember { mutableStateOf(false) }
    var selectedHeroBookId by remember { mutableStateOf<String?>(null) }
    var activeHeroMode by remember { mutableStateOf<HeroOpenMode?>(null) }

    if (showAllBooksPage) {
        BackHandler { showAllBooksPage = false }
    }

    val totalBookCount = (booksState as? UiState.Success)?.data?.size ?: 0

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            navigationIcon = {
                if (showAllBooksPage) {
                    IconButton(
                        onClick = { showAllBooksPage = false },
                        modifier = Modifier.testTag("all_books_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
            },
            title = {
                if (showAllBooksPage) {
                    Text(
                        text = "全部书籍 ($totalBookCount)",
                        style = MaterialTheme.typography.headlineSmall
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.nav_bookshelf),
                            style = MaterialTheme.typography.headlineSmall
                        )
                        if (totalBookCount > 0) {
                            val pillShape = RoundedCornerShape(50)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .bouncyClickable(
                                        shape = pillShape,
                                        backgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        borderWidth = 0.75.dp,
                                        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                        pressedScale = 0.96f,
                                        onClick = { showAllBooksPage = true }
                                    )
                                    .testTag("all_books_header_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = AppOutlinedIcons.LibraryBooks,
                                        contentDescription = "全部书籍",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "$totalBookCount",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "查看全部书籍",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            actions = {
                IconButton(
                    onClick = {
                        showSearch = !showSearch
                        if (!showSearch) searchQuery = ""
                    },
                    modifier = Modifier.testTag("bookshelf_search_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "搜索书籍"
                    )
                }
                IconButton(
                    onClick = onImportLocalBook,
                    modifier = Modifier.testTag("top_import_book_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.action_import_book)
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent
            )
        )

        if (showSearch) {
            TextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("搜索书名或作者…") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("bookshelf_search_input")
            )
        }

        if (isImporting) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("正在导入电子书…", style = MaterialTheme.typography.bodyMedium)
            }
        }

        when (booksState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = booksState.message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = onImportLocalBook) {
                            Text(stringResource(R.string.action_import_book))
                        }
                    }
                }
            }
            is UiState.Success -> {
                val allBooks = booksState.data
                val filteredBooks = remember(allBooks, searchQuery) {
                    val q = searchQuery.trim().lowercase()
                    if (q.isEmpty()) allBooks
                    else allBooks.filter {
                        it.sync.title.lowercase().contains(q) ||
                            it.sync.author.lowercase().contains(q)
                    }
                }

                if (allBooks.isEmpty()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            EmptyBookshelfView(onImportLocalBook = onImportLocalBook)
                        }
                        BookshelfIdleStage(
                            isDarkTheme = isDarkTheme,
                            isPlayingAudio = isPlayingAudio,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                        )
                    }
                } else if (showAllBooksPage) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredBooks, key = { it.sync.id }) { book ->
                            BookshelfGridCard(
                                book = book,
                                coverHeight = null,
                                showFormatBadge = true,
                                isDarkTheme = isDarkTheme,
                                onOpenRead = { onOpenBook(book, false) },
                                onOpenListen = { onOpenBook(book, true) },
                                onRequestDelete = { pendingDeleteBook = book }
                            )
                        }
                    }
                } else {
                    val heroBook = remember(filteredBooks, selectedHeroBookId) {
                        filteredBooks.firstOrNull { it.sync.id == selectedHeroBookId }
                            ?: filteredBooks.firstOrNull()
                    }
                    val isCustomSelected = heroBook != null &&
                        selectedHeroBookId != null &&
                        heroBook.sync.id != filteredBooks.firstOrNull()?.sync?.id
                    val homeBooks = remember(filteredBooks) { filteredBooks.take(6) }
                    val showIdleStage = searchQuery.isBlank()
                    Column(modifier = Modifier.fillMaxSize()) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            val hasHero = heroBook != null && searchQuery.isBlank()
                            val colWidth = ((maxWidth - 28.dp - 20.dp) / 3f).coerceAtLeast(80.dp)
                            val rowCount = if (homeBooks.size > 3) 2 else 1
                            val reservedOverhead = if (hasHero) 184.dp else 20.dp
                            val rowGap = if (rowCount > 1) 12.dp else 0.dp
                            val maxCoverByHeight = (((maxHeight - reservedOverhead - rowGap) / rowCount) - 36.dp)
                                .coerceAtLeast(78.dp)
                            val naturalCoverHeight = colWidth / 0.72f
                            val adaptiveCoverHeight = minOf(naturalCoverHeight, maxCoverByHeight).coerceIn(78.dp, 210.dp)

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                contentPadding = PaddingValues(
                                    start = 14.dp,
                                    end = 14.dp,
                                    top = 8.dp,
                                    bottom = if (showIdleStage) 6.dp else 18.dp
                                ),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (heroBook != null && searchQuery.isBlank()) {
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        ContinueReadingHeroCard(
                                            book = heroBook,
                                            isCustomSelected = isCustomSelected,
                                            activeMode = activeHeroMode,
                                            isDarkTheme = isDarkTheme,
                                            onRead = {
                                                activeHeroMode = HeroOpenMode.READ
                                                onOpenBook(heroBook, false)
                                            },
                                            onListen = {
                                                activeHeroMode = HeroOpenMode.LISTEN
                                                onOpenBook(heroBook, true)
                                            },
                                            onRequestDelete = { pendingDeleteBook = heroBook }
                                        )
                                    }
                                }

                                items(homeBooks, key = { it.sync.id }) { book ->
                                    val isSelectedOnHome = hasHero && heroBook.sync.id == book.sync.id
                                    BookshelfGridCard(
                                        book = book,
                                        coverHeight = adaptiveCoverHeight,
                                        showFormatBadge = false,
                                        isSelected = isSelectedOnHome,
                                        isDarkTheme = isDarkTheme,
                                        onCardClick = {
                                            if (searchQuery.isBlank()) {
                                                if (selectedHeroBookId != book.sync.id) {
                                                    selectedHeroBookId = book.sync.id
                                                    activeHeroMode = null
                                                }
                                            } else {
                                                onOpenBook(book, false)
                                            }
                                        },
                                        onOpenRead = {
                                            if (selectedHeroBookId == book.sync.id || heroBook?.sync?.id == book.sync.id) {
                                                activeHeroMode = HeroOpenMode.READ
                                            }
                                            onOpenBook(book, false)
                                        },
                                        onOpenListen = {
                                            if (selectedHeroBookId == book.sync.id || heroBook?.sync?.id == book.sync.id) {
                                                activeHeroMode = HeroOpenMode.LISTEN
                                            }
                                            onOpenBook(book, true)
                                        },
                                        onRequestDelete = { pendingDeleteBook = book }
                                    )
                                }
                            }
                        }

                        if (showIdleStage) {
                            BookshelfIdleStage(
                                isDarkTheme = isDarkTheme,
                                isPlayingAudio = isPlayingAudio,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDeleteBook?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBook = null },
            containerColor = MaterialTheme.colorScheme.background,
            title = { Text("删除书籍") },
            text = {
                Text("确定要删除《${target.sync.title}》吗？该书的阅读进度、书签和笔记也将一并删除。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteBook(target.sync.id)
                        pendingDeleteBook = null
                    },
                    modifier = Modifier.testTag("confirm_delete_book_button")
                ) {
                    Text("确认删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteBook = null }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun EmptyBookshelfView(
    onImportLocalBook: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_bookshelf_empty),
            contentDescription = stringResource(R.string.cd_empty_bookshelf),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(18.dp))
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = "书架暂无书籍",
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "点击右上角「+」导入本地 EPUB、PDF、Word、TXT 或 MD 文件，随时开始阅读与语音听书。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onImportLocalBook,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White
            ),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 4.dp,
                pressedElevation = 1.dp
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("empty_import_book_button")
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_import_book))
        }
    }
}

@Composable
private fun ContinueReadingHeroCard(
    book: BookItem,
    isCustomSelected: Boolean,
    activeMode: HeroOpenMode?,
    isDarkTheme: Boolean = false,
    onRead: () -> Unit,
    onListen: () -> Unit,
    onRequestDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val percent = (book.sync.progressPercent.toFloat().coerceIn(0f, 1f) * 100).roundToInt().coerceIn(0, 100)
    val heroCorner = 20.dp
    val heroShape = RoundedCornerShape(heroCorner)
    val cardBgColor = if (isDarkTheme) {
        Color(0xFF1E293B).copy(alpha = 0.55f)
    } else {
        Color.White.copy(alpha = 0.78f)
    }
    val cardBorderColor = if (isDarkTheme) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.White.copy(alpha = 0.85f)
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // Cast a soft outer-only halo strictly OUTSIDE the rounded card so the translucent
                // frosted fill lets the warm paper texture shine cleanly through with zero shadow bleed.
                .drawBehind {
                    val cornerPx = heroCorner.toPx()
                    val cardPath = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = 0f,
                                top = 0f,
                                right = size.width,
                                bottom = size.height,
                                cornerRadius = CornerRadius(cornerPx, cornerPx)
                            )
                        )
                    }
                    val shadowColor = if (isDarkTheme) Color.Black else Color(0xFF3A3022)
                    val baseAlpha = if (isDarkTheme) 0.14f else 0.055f
                    clipPath(cardPath, clipOp = ClipOp.Difference) {
                        for (step in 1..4) {
                            val spread = (step * 1.4.dp.toPx())
                            val dy = step * 0.8.dp.toPx()
                            drawRoundRect(
                                color = shadowColor.copy(alpha = baseAlpha * (1f - step * 0.2f)),
                                topLeft = Offset(-spread, -spread * 0.5f + dy),
                                size = Size(size.width + spread * 2f, size.height + spread * 1.5f),
                                cornerRadius = CornerRadius(cornerPx + spread, cornerPx + spread)
                            )
                        }
                    }
                }
                .bouncyCombinedClickable(
                    shape = heroShape,
                    backgroundColor = cardBgColor,
                    borderWidth = 1.dp,
                    borderColor = cardBorderColor,
                    shadowElevation = 0.dp,
                    pressedScale = 0.99f,
                    onClick = { if (activeMode == HeroOpenMode.LISTEN) onListen() else onRead() },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuExpanded = true
                    }
                )
                .testTag("continue_reading_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BookCoverArt(
                    title = book.sync.title,
                    author = book.sync.author,
                    format = book.sync.format,
                    localCoverPath = book.localCoverPath,
                    showFormatBadge = false,
                    modifier = Modifier
                        .width(86.dp)
                        .fillMaxHeight()
                        .heightIn(min = 122.dp)
                )
                Spacer(Modifier.width(14.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (isCustomSelected) "当前选中 · $percent%" else "最近阅读 · $percent%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = book.sync.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = book.sync.currentChapterTitle.ifBlank { "第 ${book.sync.currentChapterIndex + 1} 章" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val activeColors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        val defaultWhiteColors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                        val activeBorder = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                        )
                        val defaultBorder = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                        )
                        val buttonElevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 1.dp,
                            pressedElevation = 0.dp
                        )
                        val isListenActive = activeMode == HeroOpenMode.LISTEN
                        val isReadActive = activeMode == HeroOpenMode.READ

                        Button(
                            onClick = onListen,
                            shape = RoundedCornerShape(12.dp),
                            colors = if (isListenActive) activeColors else defaultWhiteColors,
                            border = if (isListenActive) activeBorder else defaultBorder,
                            elevation = buttonElevation,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hero_listen_button")
                        ) {
                            Icon(AppIcons.Headphones, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("朗读")
                        }
                        Button(
                            onClick = onRead,
                            shape = RoundedCornerShape(12.dp),
                            colors = if (isReadActive) activeColors else defaultWhiteColors,
                            border = if (isReadActive) activeBorder else defaultBorder,
                            elevation = buttonElevation,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hero_read_button")
                        ) {
                            Icon(AppIcons.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("阅读")
                        }
                    }
                }
            }
        }
        BookActionDropdownMenu(
            expanded = menuExpanded,
            onDismiss = { menuExpanded = false },
            onOpenRead = onRead,
            onOpenListen = onListen,
            onRequestDelete = onRequestDelete
        )
    }
}

@Composable
private fun BookshelfGridCard(
    book: BookItem,
    coverHeight: Dp?,
    showFormatBadge: Boolean,
    isSelected: Boolean = false,
    isDarkTheme: Boolean = false,
    onCardClick: () -> Unit = {},
    onOpenRead: () -> Unit,
    onOpenListen: () -> Unit,
    onRequestDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val progress = book.sync.progressPercent.toFloat().coerceIn(0f, 1f)
    val percent = (progress * 100).roundToInt().coerceIn(0, 100)
    val haptics = LocalHapticFeedback.current
    val cardShape = RoundedCornerShape(14.dp)
    val coverShape = RoundedCornerShape(10.dp)
    val cardBgColor = if (isSelected) {
        lerp(
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.primaryContainer,
            0.8f
        )
    } else {
        MaterialTheme.colorScheme.surface
    }
    val cardBorderColor = if (isSelected) {
        lerp(
            cardBgColor,
            MaterialTheme.colorScheme.primary,
            0.42f
        )
    } else {
        Color.Transparent
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .bouncyCombinedClickable(
                    shape = cardShape,
                    backgroundColor = cardBgColor,
                    borderWidth = if (isSelected) 1.25.dp else 0.dp,
                    borderColor = cardBorderColor,
                    shadowElevation = if (isSelected) 3.dp else 2.dp,
                    pressedScale = 0.975f,
                    onClick = if (showFormatBadge) onOpenRead else onCardClick,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuExpanded = true
                    }
                )
                .testTag("book_card_${book.sync.id}")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp)
            ) {
                Box(
                    modifier = (if (coverHeight != null) {
                        Modifier
                            .fillMaxWidth()
                            .height(coverHeight)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.75f)
                    }).clip(coverShape)
                ) {
                    BookCoverArt(
                        title = book.sync.title,
                        author = book.sync.author,
                        format = book.sync.format,
                        localCoverPath = book.localCoverPath,
                        showFormatBadge = showFormatBadge,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (percent > 0) {
                        FlatBookProgressBadge(
                            percent = percent,
                            isDarkTheme = isDarkTheme,
                            modifier = Modifier
                                .align(if (showFormatBadge) Alignment.BottomStart else Alignment.BottomEnd)
                                .padding(6.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = book.sync.title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
                if (!book.localAvailable) {
                    Text(
                        text = "需重新导入",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
            }
        }
        BookActionDropdownMenu(
            expanded = menuExpanded,
            onDismiss = { menuExpanded = false },
            onOpenRead = onOpenRead,
            onOpenListen = onOpenListen,
            onRequestDelete = onRequestDelete
        )
    }
}

@Composable
private fun FlatBookProgressBadge(
    percent: Int,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val isFinished = percent >= 100
    val badgeShape = RoundedCornerShape(6.dp)
    val bgColor = when {
        isFinished && isDarkTheme -> Color(0xFF14532D).copy(alpha = 0.85f)
        isFinished -> Color(0xFFECFDF5).copy(alpha = 0.94f)
        isDarkTheme -> Color(0xFF0F172A).copy(alpha = 0.82f)
        else -> Color(0xFFFFFFFF).copy(alpha = 0.92f)
    }
    val textColor = when {
        isFinished && isDarkTheme -> Color(0xFFBBF7D0)
        isFinished -> Color(0xFF15803D)
        isDarkTheme -> Color(0xFFF8FAFC)
        else -> Color(0xFF0F172A)
    }
    val borderColor = if (isDarkTheme) {
        if (isFinished) Color(0xFF86EFAC).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.16f)
    } else {
        Color.Transparent
    }
    val shadowModifier = if (!isDarkTheme) {
        Modifier.shadow(
            elevation = 1.5.dp,
            shape = badgeShape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.12f),
            spotColor = Color.Black.copy(alpha = 0.12f)
        )
    } else {
        Modifier
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(shadowModifier)
            .clip(badgeShape)
            .background(bgColor, badgeShape)
            .then(
                if (isDarkTheme) {
                    Modifier.border(width = 0.5.dp, color = borderColor, shape = badgeShape)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 6.dp, vertical = 2.5.dp)
    ) {
        Text(
            text = if (isFinished) "已读" else "$percent%",
            style = TextStyle(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 10.sp,
                fontFeatureSettings = "tnum"
            ),
            color = textColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun BookActionDropdownMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onOpenRead: () -> Unit,
    onOpenListen: () -> Unit,
    onRequestDelete: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        DropdownMenuItem(
            text = { Text("打开阅读") },
            leadingIcon = { Icon(AppIcons.MenuBook, contentDescription = null) },
            onClick = {
                onDismiss()
                onOpenRead()
            }
        )
        DropdownMenuItem(
            text = { Text("语音听书") },
            leadingIcon = { Icon(AppIcons.Headphones, contentDescription = null) },
            onClick = {
                onDismiss()
                onOpenListen()
            }
        )
        DropdownMenuItem(
            text = { Text("删除书籍") },
            leadingIcon = {
                Icon(
                    AppIcons.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            onClick = {
                onDismiss()
                onRequestDelete()
            }
        )
    }
}
