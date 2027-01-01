package com.kitabikeeda.app.model

enum class ReaderTheme(
    val label: String,
    val backgroundHex: Long,
    val textHex: Long,
    val mutedHex: Long,
    val accentHex: Long,
    val chromeHex: Long,
    val dividerHex: Long,
) {
    PAPER("Paper", 0xFFFBF7F0, 0xFF241C16, 0xFF7D6D60, 0xFFB55634, 0xFFF3ECE1, 0xFFE6DCCE),
    SEPIA("Sepia", 0xFFF2E5CE, 0xFF38271B, 0xFF7B634C, 0xFF9E4B2B, 0xFFE8D8BC, 0xFFD9C5A5),
    SAGE("Sage", 0xFFE8EFE6, 0xFF202B22, 0xFF5E7060, 0xFF476B4B, 0xFFDBE5D8, 0xFFC7D5C4),
    DUSK("Dusk", 0xFF292522, 0xFFE4DBD0, 0xFFA19588, 0xFFD98E66, 0xFF211E1B, 0xFF3C3530),
    NIGHT("Night", 0xFF12100E, 0xFFD2C9BC, 0xFF887D72, 0xFFCF845D, 0xFF1A1714, 0xFF2B2622),
}

enum class ReaderFontFamily(val label: String) {
    SERIF("Serif"),
    SANS("Sans"),
    MONO("Mono"),
}

enum class ReaderPageMode(val label: String) {
    PAGED("Paged"),
    SCROLL("Scroll"),
}

data class ReaderSettings(
    val theme: ReaderTheme = ReaderTheme.SEPIA,
    val fontSizeSp: Float = 18.5f,
    val lineHeightMultiplier: Float = 1.6f,
    val horizontalPaddingDp: Int = 24,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.SERIF,
    val justifyText: Boolean = true,
    val pageMode: ReaderPageMode = ReaderPageMode.PAGED,
    val firstLineIndent: Boolean = true,
    val dropCap: Boolean = true,
    val showRunningHeader: Boolean = true,
    val brightnessOverride: Float? = null, // null = system brightness
)

data class Chapter(
    val index: Int,
    val title: String,
    val paragraphs: List<String>,
) {
    val wordCount: Int
        get() = paragraphs.sumOf { it.split(Regex("\\s+")).count { w -> w.isNotBlank() } }

    val readingMinutes: Int
        get() = (wordCount / 220.0).let { if (it < 1.0) 1 else Math.round(it).toInt() }
}

data class PageBlock(
    val text: String,
    val isFirstParagraphOfChapter: Boolean = false,
    val isContinuation: Boolean = false,
)

data class ReaderPage(
    val pageIndex: Int,
    val totalPagesInChapter: Int,
    val chapterIndex: Int,
    val chapterTitle: String,
    val isChapterStart: Boolean,
    val blocks: List<PageBlock>,
    val wordCount: Int,
)

data class ParsedBook(
    val bookId: String,
    val title: String,
    val author: String,
    val format: BookFormat,
    val chapters: List<Chapter>,
)

data class Bookmark(
    val id: Long = 0L,
    val bookId: String,
    val chapterIndex: Int,
    val chapterTitle: String,
    val scrollRatio: Float,
    val snippet: String,
    val createdAt: Long = System.currentTimeMillis(),
)
