package com.example.data.parser

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.text.HtmlCompat
import com.example.model.BookFormat
import com.example.model.ParsedBook
import com.example.model.ParsedChapter
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import java.util.zip.ZipFile

object EbookParser {

    private val CHAPTER_HEADING_REGEX = Regex(
        """^\s*(第[零一二三四五六七八九十百千万两0-9]{1,7}[章节回卷集部篇话].*|Chapter\s+[0-9IVXLC]+.*|CHAPTER\s+[0-9IVXLC]+.*|序章|序言|楔子|前言|引子|尾声|后记|番外.*)\s*$"""
    )

    suspend fun parseFromUri(context: Context, uri: Uri): ParsedBook = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(context, uri) ?: "imported_book"
        val tempFile = File.createTempFile("import_src_", ".tmp", context.cacheDir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val header = ByteArray(8)
            var headerLen = 0
            var totalBytes = 0L

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        if (headerLen < header.size) {
                            val toCopy = minOf(read, header.size - headerLen)
                            System.arraycopy(buffer, 0, header, headerLen, toCopy)
                            headerLen += toCopy
                        }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                        totalBytes += read
                    }
                }
            } ?: throw IllegalStateException("无法读取所选文件，请确认文件权限或路径有效。")

            if (totalBytes <= 0L) {
                throw IllegalStateException("所选电子书文件为空。")
            }

            val fileHash = digest.digest().joinToString("") { "%02x".format(it) }
            val isZipMagic = headerLen >= 4 &&
                header[0] == 0x50.toByte() &&
                header[1] == 0x4B.toByte() &&
                header[2] == 0x03.toByte() &&
                header[3] == 0x04.toByte()
            val isPdfMagic = headerLen >= 4 &&
                header[0] == 0x25.toByte() &&
                header[1] == 0x50.toByte() &&
                header[2] == 0x44.toByte() &&
                header[3] == 0x46.toByte()
            val isOle2Magic = headerLen >= 8 &&
                header[0] == 0xD0.toByte() &&
                header[1] == 0xCF.toByte() &&
                header[2] == 0x11.toByte() &&
                header[3] == 0xE0.toByte() &&
                header[4] == 0xA1.toByte() &&
                header[5] == 0xB1.toByte() &&
                header[6] == 0x1A.toByte() &&
                header[7] == 0xE1.toByte()

            val lowerName = displayName.lowercase()
            val mimeType = context.contentResolver.getType(uri).orEmpty().lowercase()

            when {
                isPdfMagic || lowerName.endsWith(".pdf") || mimeType == "application/pdf" -> {
                    parsePdfFile(context, tempFile, displayName, fileHash)
                }
                isZipMagic -> {
                    val isDocx = lowerName.endsWith(".docx") ||
                        mimeType.contains("wordprocessingml") ||
                        zipFileContainsEntry(tempFile, "word/document.xml")
                    if (isDocx) {
                        parseDocxFile(tempFile, displayName, fileHash)
                    } else {
                        parseEpubFile(tempFile, displayName, fileHash)
                    }
                }
                isOle2Magic || lowerName.endsWith(".doc") || mimeType == "application/msword" -> {
                    parseLegacyDocBytes(tempFile.readBytes(), displayName, fileHash)
                }
                lowerName.endsWith(".md") ||
                    lowerName.endsWith(".markdown") ||
                    mimeType.contains("markdown") -> {
                    parseMarkdownBytes(tempFile.readBytes(), displayName, fileHash)
                }
                else -> {
                    parseTxtBytes(tempFile.readBytes(), displayName, fileHash)
                }
            }
        } finally {
            tempFile.delete()
        }
    }

    private fun parseEpubFile(
        epubFile: File,
        displayName: String,
        fileHash: String
    ): ParsedBook {
        ZipFile(epubFile).use { zip ->
            val opfPath = findOpfPath(zip)
                val opfBaseDir = opfPath.substringBeforeLast('/', "")
                val opfEntry = zip.getEntry(opfPath)
                    ?: throw IllegalStateException("无效的 EPUB 结构：缺少 OPF 文件。")

                val opfBytes = zip.getInputStream(opfEntry).use { it.readBytes() }
                val opfData = parseOpf(opfBytes)

                // Extract cover image
                val coverHref = resolveCoverHref(opfData)
                val coverBytes = coverHref?.let { href ->
                    val entryPath = resolveZipPath(opfBaseDir, href)
                    findZipEntryCaseInsensitive(zip, entryPath)?.let { entry ->
                        zip.getInputStream(entry).use { it.readBytes() }
                    }
                }

                // Extract TOC titles from NCX or NAV
                val tocMap = buildTocTitleMap(zip, opfBaseDir, opfData)

                // Read spine chapters
                val chapters = mutableListOf<ParsedChapter>()
                var chapterCounter = 0
                for (itemId in opfData.spineItemIds) {
                    val manifestItem = opfData.manifest[itemId] ?: continue
                    if (!manifestItem.mediaType.contains("html", ignoreCase = true) &&
                        !manifestItem.href.endsWith(".xhtml", ignoreCase = true) &&
                        !manifestItem.href.endsWith(".html", ignoreCase = true) &&
                        !manifestItem.href.endsWith(".htm", ignoreCase = true)
                    ) {
                        continue
                    }
                    val fullHref = resolveZipPath(opfBaseDir, manifestItem.href)
                    val entry = findZipEntryCaseInsensitive(zip, fullHref) ?: continue
                    val html = zip.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) }
                    val extracted = extractHtmlParagraphsAndHeading(html)
                    if (extracted.paragraphs.isEmpty()) continue

                    val tocTitle = tocMap[normalizeHref(fullHref)]
                        ?: tocMap[normalizeHref(manifestItem.href)]
                    val finalTitle = tocTitle?.takeIf { it.isNotBlank() }
                        ?: extracted.heading?.takeIf { it.isNotBlank() }
                        ?: "第 ${chapterCounter + 1} 章"

                    chapters.add(
                        ParsedChapter(
                            index = chapterCounter,
                            title = finalTitle.take(200),
                            paragraphs = extracted.paragraphs
                        )
                    )
                    chapterCounter++
                }

                if (chapters.isEmpty()) {
                    throw IllegalStateException("未能从该 EPUB 中解析出有效正文内容。")
                }

                val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { "未命名电子书" }
            return ParsedBook(
                title = opfData.title.ifBlank { fallbackTitle }.take(200),
                author = opfData.author.ifBlank { "未知作者" }.take(120),
                format = BookFormat.EPUB,
                coverBytes = coverBytes,
                chapters = chapters,
                fileHash = fileHash
            )
        }
    }

    private fun parseTxtBytes(
        bytes: ByteArray,
        displayName: String,
        fileHash: String
    ): ParsedBook {
        val decoded = decodeTextSmart(bytes)
        val lines = decoded.replace("\r\n", "\n").replace("\r", "\n").split('\n')

        val rawChapters = mutableListOf<Pair<String, MutableList<String>>>()
        var currentTitle = "正文"
        var currentParagraphs = mutableListOf<String>()

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.length <= 60 && CHAPTER_HEADING_REGEX.matches(trimmed)) {
                if (currentParagraphs.isNotEmpty()) {
                    rawChapters.add(currentTitle to currentParagraphs)
                }
                currentTitle = trimmed
                currentParagraphs = mutableListOf()
            } else {
                currentParagraphs.add(trimmed)
            }
        }
        if (currentParagraphs.isNotEmpty()) {
            rawChapters.add(currentTitle to currentParagraphs)
        }

        val finalChapters = if (rawChapters.size == 1 && rawChapters.first().second.sumOf { it.length } > 3500) {
            splitLargeChapterIntoSections(rawChapters.first().second)
        } else {
            rawChapters.mapIndexed { idx, (title, paras) ->
                ParsedChapter(
                    index = idx,
                    title = title.take(200),
                    paragraphs = paras
                )
            }
        }

        if (finalChapters.isEmpty()) {
            throw IllegalStateException("文本文件内未检测到可朗读的正文内容。")
        }

        val cleanTitle = displayName.substringBeforeLast('.').ifBlank { "未命名文本" }.take(200)
        return ParsedBook(
            title = cleanTitle,
            author = "本地 TXT 导入",
            format = BookFormat.TXT,
            coverBytes = null,
            chapters = finalChapters,
            fileHash = fileHash
        )
    }

    private fun parseMarkdownBytes(
        bytes: ByteArray,
        displayName: String,
        fileHash: String
    ): ParsedBook {
        val decoded = decodeTextSmart(bytes)
        val lines = decoded.replace("\r\n", "\n").replace("\r", "\n").split('\n')

        val rawChapters = mutableListOf<Pair<String, MutableList<String>>>()
        var currentTitle = "正文"
        var currentParagraphs = mutableListOf<String>()
        var docTitle: String? = null
        var inCodeBlock = false
        val mdHeadingRegex = Regex("""^\s{0,3}(#{1,6})\s+(.+?)\s*#*\s*$""")

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("```")) {
                inCodeBlock = !inCodeBlock
                continue
            }
            if (trimmed.isEmpty()) continue

            if (!inCodeBlock) {
                val headingMatch = mdHeadingRegex.find(trimmed)
                if (headingMatch != null) {
                    val level = headingMatch.groupValues[1].length
                    val headingText = cleanMarkdownInline(headingMatch.groupValues[2]).trim()
                    if (headingText.isNotEmpty()) {
                        if (level == 1 && docTitle == null && currentParagraphs.isEmpty() && rawChapters.isEmpty()) {
                            docTitle = headingText
                            currentTitle = headingText
                            continue
                        }
                        if (level <= 2 || CHAPTER_HEADING_REGEX.matches(headingText)) {
                            if (currentParagraphs.isNotEmpty()) {
                                rawChapters.add(currentTitle to currentParagraphs)
                            }
                            currentTitle = headingText
                            currentParagraphs = mutableListOf()
                            continue
                        } else {
                            currentParagraphs.add(headingText)
                            continue
                        }
                    }
                }
            }

            if (trimmed.matches(Regex("""^[-*_]{3,}$"""))) continue
            val cleaned = if (inCodeBlock) trimmed else cleanMarkdownInline(trimmed)
            if (cleaned.isNotEmpty()) {
                if (cleaned.length <= 60 && CHAPTER_HEADING_REGEX.matches(cleaned)) {
                    if (currentParagraphs.isNotEmpty()) {
                        rawChapters.add(currentTitle to currentParagraphs)
                    }
                    currentTitle = cleaned
                    currentParagraphs = mutableListOf()
                } else {
                    currentParagraphs.add(cleaned)
                }
            }
        }
        if (currentParagraphs.isNotEmpty()) {
            rawChapters.add(currentTitle to currentParagraphs)
        }

        val finalChapters = if (rawChapters.size == 1 && rawChapters.first().second.sumOf { it.length } > 3500) {
            splitLargeChapterIntoSections(rawChapters.first().second)
        } else {
            rawChapters.mapIndexed { idx, (title, paras) ->
                ParsedChapter(index = idx, title = title.take(200), paragraphs = paras)
            }
        }

        if (finalChapters.isEmpty()) {
            throw IllegalStateException("Markdown 文件内未检测到有效正文内容。")
        }

        val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { "未命名笔记" }
        return ParsedBook(
            title = (docTitle ?: fallbackTitle).take(200),
            author = "本地 MD 导入",
            format = BookFormat.MD,
            coverBytes = null,
            chapters = finalChapters,
            fileHash = fileHash
        )
    }

    private fun cleanMarkdownInline(line: String): String {
        return line
            .replace(Regex("""^\s*>\s?"""), "")
            .replace(Regex("""^\s*[-*+]\s+\[[xX ]\]\s+"""), "")
            .replace(Regex("""^\s*[-*+]\s+"""), "")
            .replace(Regex("""!\[([^\]]*)\]\([^)]+\)"""), "$1")
            .replace(Regex("""\[([^\]]+)\]\([^)]+\)"""), "$1")
            .replace(Regex("""`([^`]+)`"""), "$1")
            .replace(Regex("""\*\*([^*]+)\*\*"""), "$1")
            .replace(Regex("""__([^_]+)__"""), "$1")
            .replace(Regex("""\*([^*]+)\*"""), "$1")
            .replace(Regex("""_([^_]+)_"""), "$1")
            .replace(Regex("""~~([^~]+)~~"""), "$1")
            .trim()
    }

    private fun parsePdfFile(
        context: Context,
        pdfFile: File,
        displayName: String,
        fileHash: String
    ): ParsedBook {
        PDFBoxResourceLoader.init(context.applicationContext)
        val document = try {
            PDDocument.load(pdfFile, MemoryUsageSetting.setupTempFileOnly())
        } catch (_: NoClassDefFoundError) {
            throw IllegalStateException("该 PDF 文档已加密，暂不支持导入。")
        }
        document.use { doc ->
            if (doc.isEncrypted) {
                throw IllegalStateException("该 PDF 文档已加密，暂不支持导入。")
            }
            val totalPages = doc.numberOfPages
            if (totalPages <= 0) {
                throw IllegalStateException("未能从该 PDF 中读取到页面内容。")
            }

            val metaTitle = doc.documentInformation?.title?.trim().orEmpty()
            val metaAuthor = doc.documentInformation?.author?.trim().orEmpty()
            val stripper = PDFTextStripper().apply {
                sortByPosition = true
            }

            val allParagraphs = mutableListOf<String>()
            for (page in 1..totalPages) {
                stripper.startPage = page
                stripper.endPage = page
                val pageText = try {
                    stripper.getText(doc).orEmpty()
                } catch (_: Exception) {
                    ""
                }
                allParagraphs.addAll(splitPdfPageIntoParagraphs(pageText))
            }

            val chapters = buildChaptersFromParagraphs(allParagraphs)
            if (chapters.isEmpty()) {
                throw IllegalStateException("未能从该 PDF 中提取出可阅读的文字内容（可能是扫描图片版 PDF）。")
            }

            val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { "未命名 PDF" }
            return ParsedBook(
                title = metaTitle.ifBlank { fallbackTitle }.take(200),
                author = metaAuthor.ifBlank { "本地 PDF 导入" }.take(120),
                format = BookFormat.PDF,
                coverBytes = null,
                chapters = chapters,
                fileHash = fileHash
            )
        }
    }

    private fun splitPdfPageIntoParagraphs(rawPage: String): List<String> {
        val normalized = rawPage.replace("\r\n", "\n").replace("\r", "\n").trim()
        if (normalized.isEmpty()) return emptyList()

        val result = mutableListOf<String>()
        val buffer = StringBuilder()

        fun flushBuffer() {
            val text = buffer.toString().replace(Regex("\\s+"), " ").trim()
            if (text.isNotEmpty()) result.add(text)
            buffer.clear()
        }

        for (rawLine in normalized.split('\n')) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                flushBuffer()
                continue
            }
            // Skip isolated page numbers like "12" or "- 12 -"
            if (line.matches(Regex("""^[-—]?\s*\d{1,5}\s*[-—]?$"""))) {
                continue
            }
            if (line.length <= 60 && CHAPTER_HEADING_REGEX.matches(line)) {
                flushBuffer()
                result.add(line)
                continue
            }
            if (buffer.isNotEmpty()) {
                val lastChar = buffer.last()
                val needsSpace = lastChar.code in 33..126 && line.first().code in 33..126
                if (needsSpace) buffer.append(' ')
            }
            buffer.append(line)
            val endsSentence = line.endsWith("。") || line.endsWith("！") || line.endsWith("？") ||
                line.endsWith("”") || line.endsWith(".") || line.endsWith("!") || line.endsWith("?")
            if (endsSentence && buffer.length >= 45) {
                flushBuffer()
            }
        }
        flushBuffer()
        return result
    }

    private fun parseDocxFile(
        docxFile: File,
        displayName: String,
        fileHash: String
    ): ParsedBook {
        ZipFile(docxFile).use { zip ->
            val docEntry = findZipEntryCaseInsensitive(zip, "word/document.xml")
                ?: throw IllegalStateException("无效的 Word (.docx) 文件结构。")

            var metaTitle = ""
            var metaAuthor = ""
            findZipEntryCaseInsensitive(zip, "docProps/core.xml")?.let { coreEntry ->
                val coreBytes = zip.getInputStream(coreEntry).use { it.readBytes() }
                val (t, a) = parseDocxCoreMetadata(coreBytes)
                metaTitle = t
                metaAuthor = a
            }

            val docBytes = zip.getInputStream(docEntry).use { it.readBytes() }
            val rawParagraphs = parseDocxDocumentXml(docBytes)
            val chapters = buildChaptersFromTaggedParagraphs(rawParagraphs)
            if (chapters.isEmpty()) {
                throw IllegalStateException("未能从该 Word 文档中读取到正文内容。")
            }

            val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { "未命名文档" }
            return ParsedBook(
                title = metaTitle.ifBlank { fallbackTitle }.take(200),
                author = metaAuthor.ifBlank { "本地 Word 导入" }.take(120),
                format = BookFormat.WORD,
                coverBytes = null,
                chapters = chapters,
                fileHash = fileHash
            )
        }
    }

    private fun parseDocxCoreMetadata(coreBytes: ByteArray): Pair<String, String> {
        var title = ""
        var author = ""
        try {
            val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
            parser.setInput(InputStreamReader(ByteArrayInputStream(coreBytes), Charsets.UTF_8))
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name.lowercase()) {
                        "title" -> if (title.isBlank()) title = safeNextText(parser).trim()
                        "creator" -> if (author.isBlank()) author = safeNextText(parser).trim()
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
            // Optional metadata
        }
        return title to author
    }

    private fun parseDocxDocumentXml(docBytes: ByteArray): List<Pair<String, Boolean>> {
        val result = mutableListOf<Pair<String, Boolean>>()
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
        parser.setInput(InputStreamReader(ByteArrayInputStream(docBytes), Charsets.UTF_8))

        var inParagraph = false
        var isHeading = false
        val currentText = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.lowercase()) {
                        "p" -> {
                            inParagraph = true
                            isHeading = false
                            currentText.clear()
                        }
                        "pstyle" -> if (inParagraph) {
                            val styleVal = (0 until parser.attributeCount)
                                .firstOrNull { parser.getAttributeName(it).equals("val", ignoreCase = true) }
                                ?.let { parser.getAttributeValue(it) }
                                .orEmpty()
                            if (styleVal.contains("heading", ignoreCase = true) ||
                                styleVal.contains("title", ignoreCase = true) ||
                                styleVal.startsWith("1") ||
                                styleVal.startsWith("2")
                            ) {
                                isHeading = true
                            }
                        }
                        "t", "deltext", "instrtext" -> if (inParagraph && parser.name.equals("t", ignoreCase = true)) {
                            currentText.append(safeNextText(parser))
                        }
                        "tab" -> if (inParagraph) currentText.append("  ")
                        "br", "cr" -> if (inParagraph) currentText.append('\n')
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("p", ignoreCase = true) && inParagraph) {
                        val cleaned = currentText.toString()
                            .split('\n')
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                        for (line in cleaned) {
                            result.add(line to isHeading)
                        }
                        inParagraph = false
                        currentText.clear()
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseLegacyDocBytes(
        bytes: ByteArray,
        displayName: String,
        fileHash: String
    ): ParsedBook {
        val prefix = String(bytes, 0, minOf(bytes.size, 64), Charsets.ISO_8859_1).trimStart()
        val rawParagraphs: List<String> = when {
            prefix.startsWith("{\\rtf", ignoreCase = true) -> {
                extractTextFromRtf(bytes)
            }
            prefix.startsWith("<html", ignoreCase = true) ||
                prefix.startsWith("<!doctype", ignoreCase = true) ||
                prefix.startsWith("<?xml", ignoreCase = true) -> {
                extractHtmlParagraphsAndHeading(decodeTextSmart(bytes)).paragraphs
            }
            else -> {
                extractTextFromOle2Doc(bytes)
            }
        }

        val chapters = buildChaptersFromParagraphs(rawParagraphs)
        if (chapters.isEmpty()) {
            throw IllegalStateException("未能从该 Word (.doc) 文档中提取出正文内容，建议另存为 .docx 后再导入。")
        }

        val cleanTitle = displayName.substringBeforeLast('.').ifBlank { "未命名文档" }.take(200)
        return ParsedBook(
            title = cleanTitle,
            author = "本地 Word 导入",
            format = BookFormat.WORD,
            coverBytes = null,
            chapters = chapters,
            fileHash = fileHash
        )
    }

    private fun extractTextFromRtf(bytes: ByteArray): List<String> {
        val raw = String(bytes, Charsets.ISO_8859_1)
        val plain = raw
            .replace(Regex("""\\par\b"""), "\n")
            .replace(Regex("""\\line\b"""), "\n")
            .replace(Regex("""\\'[0-9a-fA-F]{2}"""), "")
            .replace(Regex("""\\[a-zA-Z]+-?\d*\s?"""), "")
            .replace("{", "")
            .replace("}", "")
        return plain.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun extractTextFromOle2Doc(bytes: ByteArray): List<String> {
        if (bytes.size < 512) return emptyList()
        try {
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val sectorShift = buf.getShort(30).toInt() and 0xFFFF
            val sectorSize = 1 shl sectorShift
            if (sectorSize < 512 || sectorSize > 8192) return emptyList()

            val firstDirSector = buf.getInt(48)
            val fatSectors = mutableListOf<Int>()
            for (i in 0 until 109) {
                val sec = buf.getInt(76 + i * 4)
                if (sec >= 0) fatSectors.add(sec)
            }
            if (fatSectors.isEmpty()) return emptyList()

            val fat = IntArray(fatSectors.size * (sectorSize / 4))
            var fatIdx = 0
            for (sec in fatSectors) {
                val offset = (sec + 1) * sectorSize
                if (offset + sectorSize > bytes.size) break
                for (j in 0 until sectorSize / 4) {
                    fat[fatIdx++] = buf.getInt(offset + j * 4)
                }
            }

            fun readStream(startSector: Int, maxSize: Int): ByteArray {
                val out = ArrayList<Byte>()
                var cur = startSector
                var steps = 0
                while (cur >= 0 && cur < fat.size && steps < 65535) {
                    val off = (cur + 1) * sectorSize
                    if (off >= bytes.size) break
                    val len = minOf(sectorSize, bytes.size - off)
                    for (k in 0 until len) out.add(bytes[off + k])
                    if (maxSize > 0 && out.size >= maxSize) break
                    cur = fat[cur]
                    steps++
                }
                val arr = out.toByteArray()
                return if (maxSize in 1 until arr.size) arr.copyOf(maxSize) else arr
            }

            val dirBytes = readStream(firstDirSector, -1)
            val entryCount = dirBytes.size / 128
            var wordDocStart = -1
            var wordDocSize = 0
            var table0Start = -1
            var table0Size = 0
            var table1Start = -1
            var table1Size = 0

            val dirBuf = ByteBuffer.wrap(dirBytes).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until entryCount) {
                val base = i * 128
                val nameLen = dirBuf.getShort(base + 64).toInt() and 0xFFFF
                if (nameLen < 2 || nameLen > 64) continue
                val name = String(dirBytes, base, nameLen - 2, Charsets.UTF_16LE)
                val startSec = dirBuf.getInt(base + 116)
                val streamSize = dirBuf.getInt(base + 120)
                when (name) {
                    "WordDocument" -> { wordDocStart = startSec; wordDocSize = streamSize }
                    "0Table" -> { table0Start = startSec; table0Size = streamSize }
                    "1Table" -> { table1Start = startSec; table1Size = streamSize }
                }
            }

            if (wordDocStart < 0 || wordDocSize < 430) return emptyList()
            val wordDoc = readStream(wordDocStart, wordDocSize)
            val wBuf = ByteBuffer.wrap(wordDoc).order(ByteOrder.LITTLE_ENDIAN)
            val flags = wBuf.getShort(10).toInt() and 0xFFFF
            val useTable1 = (flags and 0x0200) != 0
            val tableStart = if (useTable1) table1Start else table0Start
            val tableSize = if (useTable1) table1Size else table0Size

            if (tableStart >= 0 && tableSize > 0) {
                val tableStream = readStream(tableStart, tableSize)
                val fcClx = wBuf.getInt(418)
                val lcbClx = wBuf.getInt(422)
                if (fcClx >= 0 && lcbClx > 4 && fcClx + lcbClx <= tableStream.size) {
                    val extracted = parseWordClxPieces(wordDoc, tableStream, fcClx, lcbClx)
                    if (extracted.isNotBlank()) {
                        return extracted
                            .replace('\u0007', '\n')
                            .replace('\u000B', '\n')
                            .replace('\u000C', '\n')
                            .replace('\r', '\n')
                            .split('\n')
                            .map { it.replace(Regex("[\\x00-\\x08\\x0E-\\x1F]"), "").trim() }
                            .filter { it.isNotEmpty() }
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through cleanly
        }
        return emptyList()
    }

    private fun parseWordClxPieces(
        wordDoc: ByteArray,
        tableStream: ByteArray,
        fcClx: Int,
        lcbClx: Int
    ): String {
        val tBuf = ByteBuffer.wrap(tableStream).order(ByteOrder.LITTLE_ENDIAN)
        var pos = fcClx
        val end = fcClx + lcbClx
        while (pos < end && tableStream[pos] == 0x01.toByte()) {
            if (pos + 3 > end) return ""
            val cbGrpprl = tBuf.getShort(pos + 1).toInt() and 0xFFFF
            pos += 3 + cbGrpprl
        }
        if (pos >= end || tableStream[pos] != 0x02.toByte() || pos + 5 > end) return ""
        val lcb = tBuf.getInt(pos + 1)
        pos += 5
        if (lcb <= 4 || pos + lcb > tableStream.size) return ""

        val n = (lcb - 4) / 12
        val cps = IntArray(n + 1)
        for (i in 0..n) {
            cps[i] = tBuf.getInt(pos + i * 4)
        }
        val pcdBase = pos + (n + 1) * 4
        val sb = StringBuilder()
        val cp1252 = try { Charset.forName("windows-1252") } catch (_: Exception) { Charsets.ISO_8859_1 }

        for (i in 0 until n) {
            val cpLen = cps[i + 1] - cps[i]
            if (cpLen <= 0) continue
            val fcRaw = tBuf.getInt(pcdBase + i * 8 + 2)
            val isCompressed = (fcRaw and 0x40000000) != 0
            val fc = fcRaw and 0x3FFFFFFF
            if (isCompressed) {
                val byteStart = fc / 2
                val byteLen = minOf(cpLen, (wordDoc.size - byteStart).coerceAtLeast(0))
                if (byteStart in 0 until wordDoc.size && byteLen > 0) {
                    sb.append(String(wordDoc, byteStart, byteLen, cp1252))
                }
            } else {
                val byteStart = fc
                val byteLen = minOf(cpLen * 2, (wordDoc.size - byteStart).coerceAtLeast(0))
                if (byteStart in 0 until wordDoc.size && byteLen >= 2) {
                    sb.append(String(wordDoc, byteStart, byteLen - (byteLen % 2), Charsets.UTF_16LE))
                }
            }
        }
        return sb.toString()
    }

    private fun buildChaptersFromParagraphs(paragraphs: List<String>): List<ParsedChapter> {
        return buildChaptersFromTaggedParagraphs(paragraphs.map { it to false })
    }

    private fun buildChaptersFromTaggedParagraphs(
        tagged: List<Pair<String, Boolean>>
    ): List<ParsedChapter> {
        if (tagged.isEmpty()) return emptyList()
        val rawChapters = mutableListOf<Pair<String, MutableList<String>>>()
        var currentTitle = "正文"
        var currentParagraphs = mutableListOf<String>()

        for ((text, isExplicitHeading) in tagged) {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) continue
            val isHeading = isExplicitHeading || (trimmed.length <= 60 && CHAPTER_HEADING_REGEX.matches(trimmed))
            if (isHeading) {
                if (currentParagraphs.isNotEmpty()) {
                    rawChapters.add(currentTitle to currentParagraphs)
                }
                currentTitle = trimmed
                currentParagraphs = mutableListOf()
            } else {
                currentParagraphs.add(trimmed)
            }
        }
        if (currentParagraphs.isNotEmpty()) {
            rawChapters.add(currentTitle to currentParagraphs)
        }

        if (rawChapters.isEmpty()) return emptyList()
        return if (rawChapters.size == 1 && rawChapters.first().second.sumOf { it.length } > 3500) {
            splitLargeChapterIntoSections(rawChapters.first().second)
        } else {
            rawChapters.mapIndexed { idx, (title, paras) ->
                ParsedChapter(index = idx, title = title.take(200), paragraphs = paras)
            }
        }
    }

    private fun zipFileContainsEntry(zipFile: File, entryName: String): Boolean {
        return try {
            ZipFile(zipFile).use { zip ->
                findZipEntryCaseInsensitive(zip, entryName) != null
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun splitLargeChapterIntoSections(paragraphs: List<String>): List<ParsedChapter> {
        val result = mutableListOf<ParsedChapter>()
        var buffer = mutableListOf<String>()
        var charCount = 0
        var sectionIndex = 0
        for (p in paragraphs) {
            buffer.add(p)
            charCount += p.length
            if (charCount >= 2200) {
                result.add(
                    ParsedChapter(
                        index = sectionIndex,
                        title = "第 ${sectionIndex + 1} 节",
                        paragraphs = buffer
                    )
                )
                sectionIndex++
                buffer = mutableListOf()
                charCount = 0
            }
        }
        if (buffer.isNotEmpty()) {
            result.add(
                ParsedChapter(
                    index = sectionIndex,
                    title = "第 ${sectionIndex + 1} 节",
                    paragraphs = buffer
                )
            )
        }
        return result
    }

    private fun decodeTextSmart(bytes: ByteArray): String {
        // Check UTF-8 BOM
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        // Check UTF-16 BOM
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }

        val utf8Decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            utf8Decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Exception) {
            try {
                String(bytes, Charset.forName("GB18030"))
            } catch (_: Exception) {
                String(bytes, Charsets.UTF_8)
            }
        }
    }

    private data class ManifestItem(
        val id: String,
        val href: String,
        val mediaType: String,
        val properties: String
    )

    private data class OpfData(
        val title: String,
        val author: String,
        val coverMetaId: String?,
        val ncxId: String?,
        val manifest: Map<String, ManifestItem>,
        val spineItemIds: List<String>
    )

    private fun findOpfPath(zip: ZipFile): String {
        val containerEntry = zip.getEntry("META-INF/container.xml")
        if (containerEntry != null) {
            val containerBytes = zip.getInputStream(containerEntry).use { it.readBytes() }
            val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
            parser.setInput(InputStreamReader(ByteArrayInputStream(containerBytes)))
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "rootfile") {
                    val fullPath = parser.getAttributeValue(null, "full-path")
                    if (!fullPath.isNullOrBlank()) return fullPath
                }
                event = parser.next()
            }
        }
        val opfFallback = zip.entries().asSequence().firstOrNull {
            it.name.endsWith(".opf", ignoreCase = true)
        }?.name
        return opfFallback ?: throw IllegalStateException("找不到 EPUB 内容索引 (container.xml / .opf)。")
    }

    private fun parseOpf(opfBytes: ByteArray): OpfData {
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
        parser.setInput(InputStreamReader(ByteArrayInputStream(opfBytes)))

        var title = ""
        var author = ""
        var coverMetaId: String? = null
        var ncxId: String? = null
        val manifest = linkedMapOf<String, ManifestItem>()
        val spine = mutableListOf<String>()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name.lowercase()) {
                    "title" -> {
                        val text = safeNextText(parser).trim()
                        if (title.isBlank() && text.isNotBlank()) title = text
                    }
                    "creator" -> {
                        val text = safeNextText(parser).trim()
                        if (author.isBlank() && text.isNotBlank()) author = text
                    }
                    "meta" -> {
                        val nameAttr = parser.getAttributeValue(null, "name")
                        val contentAttr = parser.getAttributeValue(null, "content")
                        if (nameAttr.equals("cover", ignoreCase = true) && !contentAttr.isNullOrBlank()) {
                            coverMetaId = contentAttr
                        }
                    }
                    "item" -> {
                        val id = parser.getAttributeValue(null, "id").orEmpty()
                        val href = parser.getAttributeValue(null, "href").orEmpty()
                        val mediaType = parser.getAttributeValue(null, "media-type").orEmpty()
                        val properties = parser.getAttributeValue(null, "properties").orEmpty()
                        if (id.isNotBlank() && href.isNotBlank()) {
                            manifest[id] = ManifestItem(id, decodeHref(href), mediaType, properties)
                        }
                    }
                    "spine" -> {
                        val toc = parser.getAttributeValue(null, "toc")
                        if (!toc.isNullOrBlank()) ncxId = toc
                    }
                    "itemref" -> {
                        val idref = parser.getAttributeValue(null, "idref")
                        if (!idref.isNullOrBlank()) spine.add(idref)
                    }
                }
            }
            event = parser.next()
        }

        return OpfData(
            title = title,
            author = author,
            coverMetaId = coverMetaId,
            ncxId = ncxId,
            manifest = manifest,
            spineItemIds = spine
        )
    }

    private fun resolveCoverHref(opf: OpfData): String? {
        opf.coverMetaId?.let { id ->
            opf.manifest[id]?.let { item ->
                if (item.mediaType.startsWith("image/", ignoreCase = true)) {
                    return item.href
                }
            }
        }
        opf.manifest.values.firstOrNull {
            it.properties.contains("cover-image", ignoreCase = true)
        }?.let { return it.href }

        opf.manifest.values.firstOrNull {
            it.mediaType.startsWith("image/", ignoreCase = true) &&
                (it.id.contains("cover", ignoreCase = true) || it.href.contains("cover", ignoreCase = true))
        }?.let { return it.href }

        return null
    }

    private fun buildTocTitleMap(
        zip: ZipFile,
        opfBaseDir: String,
        opf: OpfData
    ): Map<String, String> {
        val result = mutableMapOf<String, String>()
        // Try NCX first
        val ncxItem = opf.ncxId?.let { opf.manifest[it] }
            ?: opf.manifest.values.firstOrNull { it.mediaType.contains("ncx", ignoreCase = true) }

        if (ncxItem != null) {
            val ncxFullPath = resolveZipPath(opfBaseDir, ncxItem.href)
            val ncxDir = ncxFullPath.substringBeforeLast('/', "")
            val entry = findZipEntryCaseInsensitive(zip, ncxFullPath)
            if (entry != null) {
                val ncxBytes = zip.getInputStream(entry).use { it.readBytes() }
                parseNcxTitles(ncxBytes, ncxDir, result)
            }
        }

        // Also check EPUB3 nav document if result is empty
        if (result.isEmpty()) {
            val navItem = opf.manifest.values.firstOrNull {
                it.properties.contains("nav", ignoreCase = true)
            }
            if (navItem != null) {
                val navFullPath = resolveZipPath(opfBaseDir, navItem.href)
                val navDir = navFullPath.substringBeforeLast('/', "")
                val entry = findZipEntryCaseInsensitive(zip, navFullPath)
                if (entry != null) {
                    val html = zip.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) }
                    val anchorRegex = Regex("""<a\s+[^>]*href=["']([^"']+)["'][^>]*>(.*?)</a>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    anchorRegex.findAll(html).forEach { match ->
                        val hrefRaw = decodeHref(match.groupValues[1])
                        val resolved = resolveZipPath(navDir, hrefRaw)
                        val label = stripHtmlTags(match.groupValues[2]).trim()
                        if (label.isNotBlank()) {
                            result.putIfAbsent(normalizeHref(resolved), label)
                        }
                    }
                }
            }
        }
        return result
    }

    private fun parseNcxTitles(ncxBytes: ByteArray, ncxDir: String, out: MutableMap<String, String>) {
        try {
            val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
            parser.setInput(InputStreamReader(ByteArrayInputStream(ncxBytes)))
            var currentLabel: String? = null
            var inNavLabel = false
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name.lowercase()) {
                            "navlabel" -> inNavLabel = true
                            "text" -> if (inNavLabel) currentLabel = safeNextText(parser).trim()
                            "content" -> {
                                val src = parser.getAttributeValue(null, "src")
                                if (!src.isNullOrBlank() && !currentLabel.isNullOrBlank()) {
                                    val resolved = resolveZipPath(ncxDir, decodeHref(src))
                                    out.putIfAbsent(normalizeHref(resolved), currentLabel!!)
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name.equals("navLabel", ignoreCase = true)) {
                            inNavLabel = false
                        } else if (parser.name.equals("navPoint", ignoreCase = true)) {
                            currentLabel = null
                        }
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
            // Fallback to inline heading extraction
        }
    }

    private data class ExtractedHtml(
        val heading: String?,
        val paragraphs: List<String>
    )

    private fun extractHtmlParagraphsAndHeading(html: String): ExtractedHtml {
        val withoutHead = html
            .replace(Regex("(?is)<head[^>]*>.*?</head>"), " ")
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
            .replace(Regex("(?is)<style[^>]*>.*?</style>"), " ")

        val headingMatch = Regex("(?is)<h[1-3][^>]*>(.*?)</h[1-3]>").find(withoutHead)
        val heading = headingMatch?.let { stripHtmlTags(it.groupValues[1]).trim() }?.takeIf { it.isNotBlank() }

        val semanticRegex = Regex("(?is)<(p|h[1-6]|li|blockquote)[^>]*>(.*?)</\\1>")
        val semanticBlocks = semanticRegex.findAll(withoutHead)
            .map { stripHtmlTags(it.groupValues[2]) }
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotEmpty() }
            .toList()

        val rawBlocks = if (semanticBlocks.isNotEmpty()) {
            semanticBlocks
        } else {
            val divRegex = Regex("(?is)<div[^>]*>(.*?)</div>")
            divRegex.findAll(withoutHead)
                .map { stripHtmlTags(it.groupValues[1]) }
                .flatMap { it.split('\n').asSequence() }
                .map { it.replace(Regex("\\s+"), " ").trim() }
                .filter { it.isNotEmpty() }
                .toList()
        }

        val paragraphs = if (rawBlocks.isNotEmpty()) {
            val distinct = mutableListOf<String>()
            for (block in rawBlocks) {
                val last = distinct.lastOrNull()
                if (last == null || block != last) {
                    distinct.add(block)
                }
            }
            distinct
        } else {
            stripHtmlTags(withoutHead)
                .split('\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }

        return ExtractedHtml(heading = heading, paragraphs = paragraphs)
    }

    private fun stripHtmlTags(input: String): String {
        val withBreaks = input
            .replace(Regex("(?is)<br\\s*/?>"), "\n")
            .replace(Regex("(?is)</(p|div|li|h[1-6])>"), "\n")
        return HtmlCompat.fromHtml(withBreaks, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
    }

    private fun safeNextText(parser: XmlPullParser): String {
        return try {
            parser.nextText()
        } catch (_: Exception) {
            ""
        }
    }

    private fun resolveZipPath(baseDir: String, relativePath: String): String {
        val cleanRel = relativePath.substringBefore('#').trimStart('/')
        if (baseDir.isBlank()) return cleanRel
        val combined = "$baseDir/$cleanRel".split('/')
        val stack = ArrayDeque<String>()
        for (part in combined) {
            when (part) {
                "", "." -> Unit
                ".." -> if (stack.isNotEmpty()) stack.removeLast()
                else -> stack.addLast(part)
            }
        }
        return stack.joinToString("/")
    }

    private fun normalizeHref(href: String): String =
        href.substringBefore('#').trimStart('/').lowercase()

    private fun decodeHref(href: String): String {
        return try {
            URLDecoder.decode(href, "UTF-8")
        } catch (_: Exception) {
            href
        }
    }

    private fun findZipEntryCaseInsensitive(zip: ZipFile, path: String): java.util.zip.ZipEntry? {
        zip.getEntry(path)?.let { return it }
        val target = path.lowercase()
        return zip.entries().asSequence().firstOrNull { it.name.lowercase() == target }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
