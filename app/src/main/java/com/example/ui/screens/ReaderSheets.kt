package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.AppIcons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ReaderPreferences
import com.example.model.Bookmark
import com.example.model.HighlightColor
import com.example.model.HighlightNote
import com.example.model.ParsedChapter
import com.example.model.ReaderThemeMode
import com.example.model.ReadingDisplayMode
import com.example.ui.components.bouncyClickable
import com.example.ui.theme.HighlightAmberAccent
import com.example.ui.theme.HighlightRoseAccent
import com.example.ui.theme.HighlightSageAccent
import com.example.ui.theme.HighlightSkyAccent
import com.example.ui.theme.ReaderNightBg
import com.example.ui.theme.ReaderPaperBg
import com.example.ui.theme.ReaderSepiaBg
import kotlin.math.roundToInt

@Composable
fun ReaderTocBookmarksSheet(
    chapters: List<ParsedChapter>,
    currentChapterIndex: Int,
    bookmarks: List<Bookmark>,
    notes: List<HighlightNote>,
    paperBgColor: Color,
    paperTextColor: Color,
    onSelectChapter: (Int) -> Unit,
    onStartFromBeginning: () -> Unit,
    onJumpToPosition: (Int, Int) -> Unit,
    onPlayFromPosition: (Int, Int) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var pendingDeleteNote by remember { mutableStateOf<HighlightNote?>(null) }
    var pendingDeleteBookmark by remember { mutableStateOf<Bookmark?>(null) }
    val tabs = listOf("章节 ${chapters.size}", "书签 ${bookmarks.size}", "笔记 ${notes.size}")
    val cardItemBg = paperTextColor.copy(alpha = 0.06f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = paperBgColor,
            shadowElevation = 14.dp,
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp)
                .heightIn(min = 320.dp, max = 560.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEachIndexed { idx, label ->
                        val selected = selectedTab == idx
                        val tabShape = RoundedCornerShape(12.dp)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .bouncyClickable(
                                    shape = tabShape,
                                    backgroundColor = if (selected) {
                                        lerp(paperBgColor, MaterialTheme.colorScheme.primary, 0.14f)
                                    } else {
                                        paperBgColor
                                    },
                                    borderWidth = if (selected) 1.dp else 0.dp,
                                    borderColor = if (selected) {
                                        lerp(paperBgColor, MaterialTheme.colorScheme.primary, 0.34f)
                                    } else {
                                        Color.Transparent
                                    },
                                    shadowElevation = if (selected) 2.dp else 1.dp,
                                    pressedScale = 0.96f,
                                    onClick = { selectedTab = idx }
                                )
                                .padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) paperTextColor else paperTextColor.copy(alpha = 0.68f)
                            )
                        }
                    }
                }

                when (selectedTab) {
                    0 -> {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            item(key = "start_from_beginning_row") {
                                val rowShape = RoundedCornerShape(14.dp)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 4.dp)
                                        .bouncyClickable(
                                            shape = rowShape,
                                            backgroundColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                            pressedScale = 0.985f,
                                            onClick = {
                                                onStartFromBeginning()
                                                onDismiss()
                                            }
                                        )
                                        .testTag("sheet_listen_from_beginning_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "从头开始朗读",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            itemsIndexed(chapters) { idx, chapter ->
                                val isCurrent = idx == currentChapterIndex
                                val rowShape = RoundedCornerShape(14.dp)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .bouncyClickable(
                                            shape = rowShape,
                                            backgroundColor = if (isCurrent) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            } else {
                                                Color.Transparent
                                            },
                                            pressedScale = 0.99f,
                                            onClick = {
                                                onSelectChapter(idx)
                                                onDismiss()
                                            }
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary
                                            else paperTextColor.copy(alpha = 0.55f),
                                            modifier = Modifier.width(30.dp)
                                        )
                                        Text(
                                            text = chapter.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary
                                            else paperTextColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isCurrent) {
                                            Text(
                                                text = "当前",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        if (bookmarks.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("暂无书签", color = paperTextColor.copy(alpha = 0.6f))
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(bookmarks, key = { it.id }) { bm ->
                                    val rowShape = RoundedCornerShape(14.dp)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .bouncyClickable(
                                                shape = rowShape,
                                                backgroundColor = cardItemBg,
                                                pressedScale = 0.99f,
                                                onClick = {
                                                    onJumpToPosition(bm.chapterIndex.toInt(), bm.paragraphIndex.toInt())
                                                    onDismiss()
                                                }
                                            )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = bm.chapterTitle.ifBlank { "第 ${bm.chapterIndex + 1} 章" },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = bm.excerpt.ifBlank { "第 ${bm.paragraphIndex + 1} 段" },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = paperTextColor,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    onPlayFromPosition(bm.chapterIndex.toInt(), bm.paragraphIndex.toInt())
                                                    onDismiss()
                                                },
                                                modifier = Modifier.testTag("bookmark_play_${bm.id}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.PlayArrow,
                                                    contentDescription = "从书签处朗读",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(onClick = { pendingDeleteBookmark = bm }) {
                                                Icon(
                                                    AppIcons.DeleteOutline,
                                                    contentDescription = "删除书签",
                                                    tint = paperTextColor.copy(alpha = 0.65f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        if (notes.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("暂无笔记", color = paperTextColor.copy(alpha = 0.6f))
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(notes, key = { it.id }) { note ->
                                    val rowShape = RoundedCornerShape(14.dp)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .bouncyClickable(
                                                shape = rowShape,
                                                backgroundColor = cardItemBg,
                                                pressedScale = 0.99f,
                                                onClick = {
                                                    onJumpToPosition(note.chapterIndex.toInt(), note.paragraphIndex.toInt())
                                                    onDismiss()
                                                }
                                            )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = note.chapterTitle,
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontSize = 16.sp,
                                                        lineHeight = 22.sp,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = paperTextColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                Text(
                                                    text = note.highlightedText,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontSize = 15.sp,
                                                        lineHeight = 23.sp
                                                    ),
                                                    color = paperTextColor.copy(alpha = 0.84f),
                                                    maxLines = 3,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (note.noteContent.isNotBlank()) {
                                                    Spacer(Modifier.height(6.dp))
                                                    Text(
                                                        text = note.noteContent,
                                                        style = MaterialTheme.typography.bodyLarge.copy(
                                                            fontSize = 15.5.sp,
                                                            lineHeight = 23.sp
                                                        ),
                                                        color = paperTextColor,
                                                        maxLines = 3,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            IconButton(onClick = { pendingDeleteNote = note }) {
                                                Icon(
                                                    AppIcons.DeleteOutline,
                                                    contentDescription = "删除笔记",
                                                    tint = paperTextColor.copy(alpha = 0.65f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteNote?.let { target ->
        CompactDeleteConfirmDialog(
            title = "删除笔记",
            message = "确定删除这条笔记吗？",
            containerColor = paperBgColor,
            textColor = paperTextColor,
            confirmTestTag = "confirm_delete_reader_note_button",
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
            containerColor = paperBgColor,
            textColor = paperTextColor,
            confirmTestTag = "confirm_delete_reader_bookmark_button",
            onConfirm = {
                onDeleteBookmark(target.id)
                pendingDeleteBookmark = null
            },
            onDismiss = { pendingDeleteBookmark = null }
        )
    }
}

@Composable
fun ReaderSettingsSheet(
    prefs: ReaderPreferences,
    sleepTimerMinutes: Int?,
    isListeningMode: Boolean,
    paperBgColor: Color,
    paperTextColor: Color,
    onSetListeningMode: (Boolean) -> Unit,
    onSetTheme: (ReaderThemeMode) -> Unit,
    onSetFontSize: (Float) -> Unit,
    onSetLineHeight: (Float) -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onSetDisplayMode: (ReadingDisplayMode) -> Unit,
    onSetAutoScrollSpeed: (Float) -> Unit,
    onSetAutoTurnSeconds: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var expandedSection by remember(isListeningMode) { mutableStateOf<String?>(null) }
    val dividerColor = paperTextColor.copy(alpha = 0.08f)
    val subtitleColor = paperTextColor.copy(alpha = 0.62f)
    val currentThemeSwatch = when (prefs.readerTheme) {
        ReaderThemeMode.PAPER -> ReaderPaperBg
        ReaderThemeMode.SEPIA -> ReaderSepiaBg
        ReaderThemeMode.NIGHT -> ReaderNightBg
    }
    val sleepLabel = when (sleepTimerMinutes) {
        null, 0 -> "关闭"
        else -> "${sleepTimerMinutes} 分钟"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = paperBgColor,
            shadowElevation = 14.dp,
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 460.dp)
                .wrapContentHeight()
                .heightIn(max = 560.dp)
                .animateContentSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 16.dp)
            ) {
                Text(
                    text = if (isListeningMode) "朗读设置" else "阅读设置",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = paperTextColor,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(10.dp))

                if (isListeningMode) {
                    // 1. Speech Rate (Expandable list + slider)
                    val rateExpanded = expandedSection == "rate"
                    ReaderSettingListRow(
                        title = "语速",
                        valueText = String.format("%.2fx", prefs.speechRate),
                        expanded = rateExpanded,
                        textColor = paperTextColor,
                        subtitleColor = subtitleColor,
                        onClick = { expandedSection = if (rateExpanded) null else "rate" }
                    )
                    if (rateExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        ) {
                            Slider(
                                value = prefs.speechRate,
                                onValueChange = onSetSpeechRate,
                                valueRange = 0.5f..2.5f,
                                modifier = Modifier.testTag("speech_rate_slider")
                            )
                            listOf(0.8f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { preset ->
                                val selected = kotlin.math.abs(prefs.speechRate - preset) < 0.05f
                                ReaderSettingOptionRow(
                                    label = "${preset}x",
                                    selected = selected,
                                    paperBgColor = paperBgColor,
                                    textColor = paperTextColor,
                                    onClick = { onSetSpeechRate(preset) }
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                    HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 20.dp))

                    // 2. Sleep Timer (Expandable radio list)
                    val timerExpanded = expandedSection == "timer"
                    ReaderSettingListRow(
                        title = "定时停止",
                        valueText = sleepLabel,
                        expanded = timerExpanded,
                        textColor = paperTextColor,
                        subtitleColor = subtitleColor,
                        onClick = { expandedSection = if (timerExpanded) null else "timer" }
                    )
                    if (timerExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 2.dp)
                        ) {
                            listOf(null to "关闭", 15 to "15 分钟", 30 to "30 分钟", 60 to "60 分钟").forEach { (mins, label) ->
                                ReaderSettingOptionRow(
                                    label = label,
                                    selected = sleepTimerMinutes == mins,
                                    paperBgColor = paperBgColor,
                                    textColor = paperTextColor,
                                    onClick = {
                                        onSetSleepTimer(mins)
                                        expandedSection = null
                                    }
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                    HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 20.dp))
                }

                // Paper Background (Expandable swatch list)
                val themeExpanded = expandedSection == "theme"
                ReaderSettingListRow(
                    title = "纸张背景",
                    valueText = prefs.readerTheme.labelZh,
                    leadingSwatch = currentThemeSwatch,
                    expanded = themeExpanded,
                    textColor = paperTextColor,
                    subtitleColor = subtitleColor,
                    onClick = { expandedSection = if (themeExpanded) null else "theme" }
                )
                if (themeExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 2.dp)
                    ) {
                        ReaderThemeMode.entries.forEach { mode ->
                            val swatch = when (mode) {
                                ReaderThemeMode.PAPER -> ReaderPaperBg
                                ReaderThemeMode.SEPIA -> ReaderSepiaBg
                                ReaderThemeMode.NIGHT -> ReaderNightBg
                            }
                            ReaderSettingOptionRow(
                                label = mode.labelZh,
                                selected = prefs.readerTheme == mode,
                                swatchColor = swatch,
                                paperBgColor = paperBgColor,
                                textColor = paperTextColor,
                                testTag = "reader_theme_${mode.name}",
                                onClick = {
                                    onSetTheme(mode)
                                    expandedSection = null
                                }
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
                HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 20.dp))

                // Font Size (Slider row)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "字号",
                            style = MaterialTheme.typography.bodyLarge,
                            color = paperTextColor
                        )
                        Text(
                            text = "${prefs.fontSizeSp.roundToInt()} sp",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = prefs.fontSizeSp,
                        onValueChange = onSetFontSize,
                        valueRange = 14f..28f
                    )
                }
                HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 20.dp))

                // Line Height (Slider row)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "行距",
                            style = MaterialTheme.typography.bodyLarge,
                            color = paperTextColor
                        )
                        Text(
                            text = String.format("%.2f", prefs.lineHeightMultiplier),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = prefs.lineHeightMultiplier,
                        onValueChange = onSetLineHeight,
                        valueRange = 1.3f..2.2f
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderSettingListRow(
    title: String,
    valueText: String,
    expanded: Boolean,
    textColor: Color,
    subtitleColor: Color,
    leadingSwatch: Color? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .bouncyClickable(
                shape = RoundedCornerShape(12.dp),
                pressedScale = 0.99f,
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = textColor
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (leadingSwatch != null) {
                Surface(
                    shape = CircleShape,
                    color = leadingSwatch,
                    border = BorderStroke(1.dp, textColor.copy(alpha = 0.22f)),
                    modifier = Modifier.size(16.dp)
                ) {}
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                color = subtitleColor
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (expanded) "收起" else "展开",
                tint = subtitleColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ReaderSettingOptionRow(
    label: String,
    selected: Boolean,
    paperBgColor: Color,
    textColor: Color,
    swatchColor: Color? = null,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val rowBg = if (selected) {
        lerp(paperBgColor, MaterialTheme.colorScheme.primary, 0.12f)
    } else {
        Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .bouncyClickable(
                shape = RoundedCornerShape(12.dp),
                backgroundColor = rowBg,
                pressedScale = 0.985f,
                onClick = onClick
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (swatchColor != null) {
                Surface(
                    shape = CircleShape,
                    color = swatchColor,
                    border = BorderStroke(1.dp, textColor.copy(alpha = 0.22f)),
                    modifier = Modifier.size(20.dp)
                ) {}
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.primary else textColor
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "已选中",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun MinimalChoicePill(
    label: String,
    selected: Boolean,
    paperBgColor: Color,
    paperTextColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillShape = RoundedCornerShape(12.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .bouncyClickable(
                shape = pillShape,
                backgroundColor = if (selected) {
                    lerp(paperBgColor, MaterialTheme.colorScheme.primary, 0.14f)
                } else {
                    paperBgColor
                },
                borderWidth = if (selected) 1.dp else 0.dp,
                borderColor = if (selected) {
                    lerp(paperBgColor, MaterialTheme.colorScheme.primary, 0.36f)
                } else {
                    Color.Transparent
                },
                shadowElevation = if (selected) 2.dp else 1.5.dp,
                pressedScale = 0.96f,
                onClick = onClick
            )
            .padding(vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = paperTextColor
        )
    }
}

@Composable
fun HighlightNoteEditorSheet(
    paragraphText: String,
    existingNote: HighlightNote?,
    isBookmarked: Boolean,
    isListeningMode: Boolean,
    paperBgColor: Color,
    paperTextColor: Color,
    onPlayFromHere: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSaveNote: (String, HighlightColor) -> Unit,
    onDeleteNote: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val defaultColor = remember(existingNote) {
        existingNote?.let { HighlightColor.fromRaw(it.highlightColor) } ?: HighlightColor.AMBER
    }
    var noteContent by remember(existingNote) {
        mutableStateOf(existingNote?.noteContent.orEmpty())
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = paperBgColor,
            shadowElevation = 14.dp,
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp)
            ) {
                Text(
                    text = "段落操作与笔记",
                    style = MaterialTheme.typography.titleMedium,
                    color = paperTextColor
                )
                Spacer(Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = paperTextColor.copy(alpha = 0.06f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = paragraphText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = paperTextColor,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))
                if (isListeningMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                onPlayFromHere()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp, pressedElevation = 1.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sheet_play_from_here_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("从此处朗读")
                        }
                        Button(
                            onClick = onToggleBookmark,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = paperBgColor,
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp, pressedElevation = 1.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sheet_toggle_bookmark_button")
                        ) {
                            Icon(AppIcons.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBookmarked) "已加书签" else "添加书签")
                        }
                    }
                } else {
                    Button(
                        onClick = onToggleBookmark,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = paperBgColor,
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp, pressedElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("sheet_toggle_bookmark_button")
                    ) {
                        Icon(AppIcons.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBookmarked) "已加书签" else "添加书签")
                    }
                }

                Spacer(Modifier.height(14.dp))
                TextField(
                    value = noteContent,
                    onValueChange = { noteContent = it },
                    placeholder = {
                        Text(
                            "写下想法或批注",
                            color = paperTextColor.copy(alpha = 0.5f)
                        )
                    },
                    minLines = 4,
                    maxLines = 8,
                    shape = RoundedCornerShape(14.dp),
                    colors = TextFieldDefaults.colors(
                        focusedTextColor = paperTextColor,
                        unfocusedTextColor = paperTextColor,
                        focusedContainerColor = paperTextColor.copy(alpha = 0.08f),
                        unfocusedContainerColor = paperTextColor.copy(alpha = 0.05f),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("highlight_note_input")
                )

                Spacer(Modifier.height(16.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = {
                            onSaveNote(noteContent, defaultColor)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp, pressedElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_highlight_button")
                    ) {
                        Text("保存笔记")
                    }
                    if (existingNote != null && onDeleteNote != null) {
                        Spacer(Modifier.height(6.dp))
                        TextButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("delete_highlight_button")
                        ) {
                            Text("删除笔记", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && onDeleteNote != null) {
        CompactDeleteConfirmDialog(
            title = "删除笔记",
            message = "确定删除这条笔记吗？",
            containerColor = paperBgColor,
            textColor = paperTextColor,
            confirmTestTag = "confirm_delete_highlight_button",
            onConfirm = {
                showDeleteConfirm = false
                onDeleteNote()
                onDismiss()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
internal fun CompactDeleteConfirmDialog(
    title: String,
    message: String,
    containerColor: Color,
    textColor: Color,
    confirmTestTag: String = "confirm_delete_button",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = containerColor,
            shadowElevation = 14.dp,
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .widthIn(max = 320.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onConfirm,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag(confirmTestTag)
                ) {
                    Text("确认删除", maxLines = 1)
                }
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "取消",
                        maxLines = 1,
                        color = textColor.copy(alpha = 0.65f)
                    )
                }
            }
        }
    }
}

fun highlightAccentFor(color: HighlightColor): Color = when (color) {
    HighlightColor.AMBER -> HighlightAmberAccent
    HighlightColor.SAGE -> HighlightSageAccent
    HighlightColor.SKY -> HighlightSkyAccent
    HighlightColor.ROSE -> HighlightRoseAccent
}
