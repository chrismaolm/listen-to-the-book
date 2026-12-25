package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val PERSONAL_NOTE_BOOK_ID = "personal_notes"

enum class BookFormat(val label: String) {
    EPUB("EPUB"),
    TXT("TXT"),
    MD("MD"),
    PDF("PDF"),
    WORD("WORD");

    companion object {
        fun fromRaw(raw: String): BookFormat =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TXT
    }
}

enum class HighlightColor(val labelZh: String) {
    AMBER("琥珀黄"),
    SAGE("翡翠绿"),
    SKY("晴空蓝"),
    ROSE("珊瑚粉");

    companion object {
        fun fromRaw(raw: String): HighlightColor =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AMBER
    }
}

enum class ReaderThemeMode(val labelZh: String) {
    PAPER("纸墨白"),
    SEPIA("羊皮纸"),
    NIGHT("夜间深墨")
}

enum class NightModePreference(val labelZh: String) {
    SYSTEM("跟随系统"),
    DAY("日间模式"),
    NIGHT("夜间模式")
}

enum class ReadingDisplayMode(val labelZh: String) {
    AUTO_SCROLL("自动滚动"),
    PAGE_TURN("自动翻页")
}

data class ParsedChapter(
    val index: Int,
    val title: String,
    val paragraphs: List<String>
)

data class ParsedBook(
    val title: String,
    val author: String,
    val format: BookFormat,
    val coverBytes: ByteArray?,
    val chapters: List<ParsedChapter>,
    val fileHash: String
)

@Keep
@IgnoreExtraProperties
data class BookSync(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val author: String = "",
    val format: String = BookFormat.TXT.name,
    val totalChapters: Long = 1L,
    val currentChapterIndex: Long = 0L,
    val currentParagraphIndex: Long = 0L,
    val progressPercent: Double = 0.0,
    val currentChapterTitle: String = "",
    val hasCover: Boolean = false,
    val fileHash: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Bookmark(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookId: String = "",
    val bookTitle: String = "",
    val chapterIndex: Long = 0L,
    val chapterTitle: String = "",
    val paragraphIndex: Long = 0L,
    val excerpt: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HighlightNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookId: String = "",
    val bookTitle: String = "",
    val chapterIndex: Long = 0L,
    val chapterTitle: String = "",
    val paragraphIndex: Long = 0L,
    val highlightedText: String = "",
    val noteContent: String = "",
    val highlightColor: String = HighlightColor.AMBER.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class BookItem(
    val sync: BookSync,
    val localCoverPath: String?,
    val localAvailable: Boolean,
    val localChapterCount: Int
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
