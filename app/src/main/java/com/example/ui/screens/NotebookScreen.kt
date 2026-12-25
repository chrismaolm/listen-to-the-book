package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Search
import com.example.ui.icons.AppIcons
import com.example.ui.icons.AppOutlinedIcons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.BookItem
import com.example.model.Bookmark
import com.example.model.HighlightColor
import com.example.model.HighlightNote
import com.example.model.PERSONAL_NOTE_BOOK_ID
import com.example.model.UiState
import com.example.ui.components.BookCoverArt
import com.example.ui.components.bouncyClickable
import com.example.ui.theme.LoraFontFamily

private data class BookNotebookGroup(
    val bookId: String,
    val bookTitle: String,
    val author: String,
    val format: String,
    val coverPath: String?,
    val notes: List<HighlightNote>,
    val bookmarks: List<Bookmark>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotebookScreen(
    booksState: UiState<List<BookItem>>,
    notesState: UiState<List<HighlightNote>>,
    bookmarksState: UiState<List<Bookmark>>,
    onJumpToBookPosition: (bookId: String, chapterIndex: Int, paragraphIndex: Int) -> Unit,
    onListenFromBookPosition: (bookId: String, chapterIndex: Int, paragraphIndex: Int) -> Unit,
    onCreatePersonalNote: (title: String, content: String) -> Unit,
    onUpdateNote: (HighlightNote, String, HighlightColor, String?) -> Unit,
    onDeleteNote: (String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedBookId by remember { mutableStateOf<String?>(null) }
    var showPersonalNotes by remember { mutableStateOf(false) }
    var showCreatePersonalDialog by remember { mutableStateOf(false) }
    var selectedDetailTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<HighlightNote?>(null) }
    var pendingDeleteNote by remember { mutableStateOf<HighlightNote?>(null) }
    var pendingDeleteBookmark by remember { mutableStateOf<Bookmark?>(null) }

    if (selectedBookId != null || showPersonalNotes) {
        BackHandler {
            selectedBookId = null
            showPersonalNotes = false
        }
    }

    val books = (booksState as? UiState.Success)?.data.orEmpty()
    val allNotes = (notesState as? UiState.Success)?.data.orEmpty()
    val allBookmarks = (bookmarksState as? UiState.Success)?.data.orEmpty()

    val personalNotes = remember(allNotes) {
        allNotes.filter { it.bookId == PERSONAL_NOTE_BOOK_ID }
    }
    val bookOnlyNotes = remember(allNotes) {
        allNotes.filter { it.bookId != PERSONAL_NOTE_BOOK_ID }
    }

    val bookGroups = remember(books, bookOnlyNotes, allBookmarks) {
        val bookMap = books.associateBy { it.sync.id }
        val ids = (bookOnlyNotes.map { it.bookId } + allBookmarks.map { it.bookId }).distinct()
        ids.map { id ->
            val bookMeta = bookMap[id]
            val bookNotes = bookOnlyNotes.filter { it.bookId == id }
            val bookBookmarks = allBookmarks.filter { it.bookId == id }
            val fallbackTitle = bookNotes.firstOrNull()?.bookTitle
                ?: bookBookmarks.firstOrNull()?.bookTitle
                ?: "未知书籍"
            BookNotebookGroup(
                bookId = id,
                bookTitle = bookMeta?.sync?.title ?: fallbackTitle,
                author = bookMeta?.sync?.author.orEmpty(),
                format = bookMeta?.sync?.format ?: "TXT",
                coverPath = bookMeta?.localCoverPath,
                notes = bookNotes,
                bookmarks = bookBookmarks
            )
        }
    }

    val activeBookGroup = remember(bookGroups, selectedBookId) {
        selectedBookId?.let { id -> bookGroups.firstOrNull { it.bookId == id } }
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            navigationIcon = {
                if (activeBookGroup != null || showPersonalNotes) {
                    IconButton(
                        onClick = {
                            selectedBookId = null
                            showPersonalNotes = false
                        },
                        modifier = Modifier.testTag("notebook_back_to_books")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
            },
            title = {
                Text(
                    text = when {
                        showPersonalNotes -> "个人笔记"
                        activeBookGroup != null -> activeBookGroup.bookTitle
                        else -> stringResource(R.string.nav_notebook)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            actions = {
                if (activeBookGroup == null) {
                    IconButton(
                        onClick = { showCreatePersonalDialog = true },
                        modifier = Modifier.testTag("create_personal_note_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "写个人笔记"
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent
            )
        )

        // Immersive borderless search bar integrated cleanly into header
        TextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            placeholder = {
                Text(
                    text = when {
                        showPersonalNotes -> "搜索个人笔记…"
                        activeBookGroup != null -> "在本书笔记中搜索…"
                        else -> "搜索书籍、摘录或笔记…"
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("notebook_search_input")
        )

        if (notesState is UiState.Loading || bookmarksState is UiState.Loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Column
        }

        val q = searchQuery.trim().lowercase()

        if (showPersonalNotes) {
            val filteredPersonal = remember(personalNotes, q) {
                if (q.isEmpty()) personalNotes
                else personalNotes.filter {
                    it.highlightedText.lowercase().contains(q) ||
                        it.noteContent.lowercase().contains(q)
                }
            }
            if (filteredPersonal.isEmpty()) {
                EmptyNotebookPlaceholder(title = "暂无个人笔记")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredPersonal, key = { it.id }) { note ->
                        MinimalNoteCard(
                            note = note,
                            onJump = { editingNote = note },
                            onEdit = { editingNote = note },
                            onDelete = { pendingDeleteNote = note }
                        )
                    }
                }
            }
        } else if (activeBookGroup != null) {
            // Left and right centered tabs across screen width with a slim indicator bar
            TabRow(
                selectedTabIndex = selectedDetailTab,
                containerColor = Color.Transparent,
                divider = {},
                indicator = { tabPositions ->
                    if (selectedDetailTab in tabPositions.indices) {
                        Box(
                            modifier = Modifier
                                .tabIndicatorOffset(tabPositions[selectedDetailTab])
                                .wrapContentWidth(Alignment.CenterHorizontally)
                                .width(22.dp)
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
            ) {
                Tab(
                    selected = selectedDetailTab == 0,
                    onClick = { selectedDetailTab = 0 },
                    text = {
                        Text(
                            text = "笔记 ${activeBookGroup.notes.size}",
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    modifier = Modifier.testTag("notebook_tab_notes")
                )
                Tab(
                    selected = selectedDetailTab == 1,
                    onClick = { selectedDetailTab = 1 },
                    text = {
                        Text(
                            text = "书签 ${activeBookGroup.bookmarks.size}",
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    modifier = Modifier.testTag("notebook_tab_bookmarks")
                )
            }

            if (selectedDetailTab == 0) {
                val filteredNotes = remember(activeBookGroup.notes, q) {
                    if (q.isEmpty()) activeBookGroup.notes
                    else activeBookGroup.notes.filter {
                        it.highlightedText.lowercase().contains(q) ||
                            it.noteContent.lowercase().contains(q) ||
                            it.chapterTitle.lowercase().contains(q)
                    }
                }
                if (filteredNotes.isEmpty()) {
                    EmptyNotebookPlaceholder(title = "暂无笔记")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredNotes, key = { it.id }) { note ->
                            MinimalNoteCard(
                                note = note,
                                onJump = {
                                    onJumpToBookPosition(
                                        note.bookId,
                                        note.chapterIndex.toInt(),
                                        note.paragraphIndex.toInt()
                                    )
                                },
                                onEdit = { editingNote = note },
                                onDelete = { pendingDeleteNote = note }
                            )
                        }
                    }
                }
            } else {
                val filteredBookmarks = remember(activeBookGroup.bookmarks, q) {
                    if (q.isEmpty()) activeBookGroup.bookmarks
                    else activeBookGroup.bookmarks.filter {
                        it.chapterTitle.lowercase().contains(q) ||
                            it.excerpt.lowercase().contains(q)
                    }
                }
                if (filteredBookmarks.isEmpty()) {
                    EmptyNotebookPlaceholder(title = "暂无书签")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredBookmarks, key = { it.id }) { bm ->
                            MinimalBookmarkCard(
                                bookmark = bm,
                                onJump = {
                                    onJumpToBookPosition(
                                        bm.bookId,
                                        bm.chapterIndex.toInt(),
                                        bm.paragraphIndex.toInt()
                                    )
                                },
                                onListen = {
                                    onListenFromBookPosition(
                                        bm.bookId,
                                        bm.chapterIndex.toInt(),
                                        bm.paragraphIndex.toInt()
                                    )
                                },
                                onDelete = { pendingDeleteBookmark = bm }
                            )
                        }
                    }
                }
            }
        } else if (q.isNotEmpty()) {
            // Search across all personal notes & book notes
            val matchedNotes = remember(allNotes, q) {
                allNotes.filter {
                    it.bookTitle.lowercase().contains(q) ||
                        it.highlightedText.lowercase().contains(q) ||
                        it.noteContent.lowercase().contains(q)
                }
            }
            if (matchedNotes.isEmpty()) {
                EmptyNotebookPlaceholder(title = "未找到相关笔记")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(matchedNotes, key = { it.id }) { note ->
                        MinimalNoteCard(
                            note = note,
                            showBookTitle = true,
                            onJump = {
                                if (note.bookId == PERSONAL_NOTE_BOOK_ID) {
                                    editingNote = note
                                } else {
                                    onJumpToBookPosition(
                                        note.bookId,
                                        note.chapterIndex.toInt(),
                                        note.paragraphIndex.toInt()
                                    )
                                }
                            },
                            onEdit = { editingNote = note },
                            onDelete = { pendingDeleteNote = note }
                        )
                    }
                }
            }
        } else {
            // Standalone Personal Notes category + Book-classified notebook index
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "personal_notes_category") {
                    val itemShape = RoundedCornerShape(16.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bouncyClickable(
                                shape = itemShape,
                                backgroundColor = MaterialTheme.colorScheme.surface,
                                shadowElevation = 3.dp,
                                pressedScale = 0.99f,
                                onClick = { showPersonalNotes = true }
                            )
                            .testTag("notebook_personal_category")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                ),
                                modifier = Modifier
                                    .width(48.dp)
                                    .height(66.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .width(6.dp)
                                            .height(66.dp)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.24f))
                                    )
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(66.dp)
                                            .padding(horizontal = 5.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "个人笔记",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(20.dp)
                                                    .height(2.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.34f))
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .width(14.dp)
                                                    .height(2.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.24f))
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "个人笔记",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${personalNotes.size} 条随笔",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (bookGroups.isEmpty() && personalNotes.isEmpty()) {
                    item(key = "empty_books_hint") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp)
                        ) {
                            EmptyNotebookPlaceholder(title = "暂无读书笔记")
                        }
                    }
                } else {
                    items(bookGroups, key = { it.bookId }) { group ->
                        val itemShape = RoundedCornerShape(16.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bouncyClickable(
                                    shape = itemShape,
                                    backgroundColor = MaterialTheme.colorScheme.surface,
                                    shadowElevation = 3.dp,
                                    pressedScale = 0.99f,
                                    onClick = {
                                        selectedBookId = group.bookId
                                        selectedDetailTab = if (group.notes.isEmpty() && group.bookmarks.isNotEmpty()) 1 else 0
                                    }
                                )
                                .testTag("notebook_book_${group.bookId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BookCoverArt(
                                    title = group.bookTitle,
                                    author = group.author,
                                    format = group.format,
                                    localCoverPath = group.coverPath,
                                    showFormatBadge = false,
                                    modifier = Modifier
                                        .width(48.dp)
                                        .height(66.dp)
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = group.bookTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${group.notes.size} 条笔记 · ${group.bookmarks.size} 个书签",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePersonalDialog) {
        var newTitle by remember { mutableStateOf("") }
        var newContent by remember { mutableStateOf("") }
        Dialog(
            onDismissRequest = { showCreatePersonalDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.background,
                shadowElevation = 14.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 560.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    Text(
                        text = "新建个人笔记",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(Modifier.height(14.dp))
                    TextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        placeholder = {
                            Text(
                                text = "笔记标题（选填）",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("personal_note_title_input")
                    )
                    Spacer(Modifier.height(12.dp))
                    TextField(
                        value = newContent,
                        onValueChange = { newContent = it },
                        placeholder = {
                            Text(
                                text = "写下想法或随笔…",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        },
                        minLines = 6,
                        maxLines = 12,
                        shape = RoundedCornerShape(16.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("personal_note_content_input")
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = {
                            onCreatePersonalNote(newTitle, newContent)
                            showCreatePersonalDialog = false
                            showPersonalNotes = true
                        },
                        enabled = newTitle.isNotBlank() || newContent.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("personal_note_save_button")
                    ) {
                        Text("保存笔记")
                    }
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = { showCreatePersonalDialog = false },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    editingNote?.let { target ->
        val isPersonal = target.bookId == PERSONAL_NOTE_BOOK_ID
        var titleText by remember(target) { mutableStateOf(target.highlightedText) }
        var text by remember(target) { mutableStateOf(target.noteContent) }
        val currentColor = HighlightColor.fromRaw(target.highlightColor)
        Dialog(
            onDismissRequest = { editingNote = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.background,
                shadowElevation = 14.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 560.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    Text(
                        text = "编辑笔记",
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (!isPersonal && target.chapterTitle.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = target.chapterTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isPersonal) {
                        Spacer(Modifier.height(14.dp))
                        TextField(
                            value = titleText,
                            onValueChange = { titleText = it },
                            placeholder = {
                                Text(
                                    text = "笔记标题",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (target.highlightedText.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = target.highlightedText,
                                fontFamily = LoraFontFamily,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    TextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = {
                            Text(
                                text = "写下想法或批注",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        },
                        minLines = 6,
                        maxLines = 12,
                        shape = RoundedCornerShape(16.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notebook_edit_note_input")
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = {
                            onUpdateNote(target, text, currentColor, if (isPersonal) titleText else null)
                            editingNote = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("notebook_save_note_button")
                    ) {
                        Text("保存笔记")
                    }
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = { editingNote = null },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("notebook_cancel_edit_button")
                    ) {
                        Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    pendingDeleteNote?.let { target ->
        CompactDeleteConfirmDialog(
            title = "删除笔记",
            message = "确定删除这条笔记吗？",
            containerColor = MaterialTheme.colorScheme.background,
            textColor = MaterialTheme.colorScheme.onSurface,
            confirmTestTag = "confirm_delete_note_button",
            onConfirm = {
                onDeleteNote(target.id)
                pendingDeleteNote = null
            },
            onDismiss = { pendingDeleteNote = null }
        )
    }

    pendingDeleteBookmark?.let { target ->
        CompactDeleteConfirmDialog(
            title = "删除书签",
            message = "确定删除这个书签吗？",
            containerColor = MaterialTheme.colorScheme.background,
            textColor = MaterialTheme.colorScheme.onSurface,
            confirmTestTag = "confirm_delete_bookmark_button",
            onConfirm = {
                onDeleteBookmark(target.id)
                pendingDeleteBookmark = null
            },
            onDismiss = { pendingDeleteBookmark = null }
        )
    }
}

@Composable
private fun MinimalNoteCard(
    note: HighlightNote,
    showBookTitle: Boolean = false,
    onJump: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isPersonal = note.bookId == PERSONAL_NOTE_BOOK_ID
    val headerTitle = if (isPersonal) {
        val baseTitle = note.highlightedText.ifBlank { "未命名随笔" }
        if (showBookTitle) "个人笔记 · $baseTitle" else baseTitle
    } else {
        val chapterOrBook = note.chapterTitle.ifBlank { note.bookTitle }
        if (showBookTitle) "《${note.bookTitle}》 · $chapterOrBook" else chapterOrBook
    }

    val cardShape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .bouncyClickable(
                shape = cardShape,
                backgroundColor = MaterialTheme.colorScheme.surface,
                shadowElevation = 3.dp,
                pressedScale = 0.99f,
                onClick = onJump
            )
            .testTag("note_card_${note.id}")
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "编辑", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            AppIcons.DeleteOutline,
                            contentDescription = "删除",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            if (isPersonal) {
                if (note.noteContent.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = note.noteContent,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 16.sp,
                            lineHeight = 25.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                if (note.highlightedText.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = note.highlightedText,
                            fontFamily = LoraFontFamily,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 15.5.sp,
                                lineHeight = 24.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.84f),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
                if (note.noteContent.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = note.noteContent,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 16.sp,
                            lineHeight = 25.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun MinimalBookmarkCard(
    bookmark: Bookmark,
    onJump: () -> Unit,
    onListen: () -> Unit,
    onDelete: () -> Unit
) {
    val cardShape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .bouncyClickable(
                shape = cardShape,
                backgroundColor = MaterialTheme.colorScheme.surface,
                shadowElevation = 3.dp,
                pressedScale = 0.99f,
                onClick = onJump
            )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = AppIcons.Bookmark,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bookmark.chapterTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = bookmark.excerpt.ifBlank { "第 ${bookmark.paragraphIndex + 1} 段" },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onListen) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = "从书签处朗读",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    AppIcons.DeleteOutline,
                    contentDescription = "删除书签",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyNotebookPlaceholder(
    title: String
) {
    val infiniteTransition = rememberInfiniteTransition(label = "empty_notebook_anim")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_offset"
    )
    val haloScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_scale"
    )
    val haloAlpha by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(96.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .graphicsLayer {
                        scaleX = haloScale
                        scaleY = haloScale
                    }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = haloAlpha))
            )
            Icon(
                imageVector = AppOutlinedIcons.EditNoteOutlined,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                modifier = Modifier
                    .size(42.dp)
                    .graphicsLayer { translationY = floatOffset }
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
