package com.kitabikeeda.app.model

enum class ReaderTheme(
    val label: String,
    val backgroundHex: Long,
    val textHex: Long,
    val mutedHex: Long,
    val accentHex: Long,
    val chromeHex: Long,
) {
    PAPER("Paper", 0xFFFBF8F3, 0xFF261E19, 0xFF7B6B5F, 0xFFB85D3B, 0xFFF3ECE1),
    SEPIA("Sepia", 0xFFF4E8D1, 0xFF3B2B1F, 0xFF7D654E, 0xFF9F4D2C, 0xFFE9DABF),
    DUSK("Dusk", 0xFF2B2826, 0xFFE6DED3, 0xFFA4988B, 0xFFD98E66, 0xFF23201E),
    NIGHT("Night", 0xFF141210, 0xFFD8D0C5, 0xFF8C8177, 0xFFCF845D, 0xFF1D1A17),
}

enum class ReaderFontFamily(val label: String) {
    SERIF("Serif"),
    SANS("Sans"),
    MONO("Mono"),
}

data class ReaderSettings(
    val theme: ReaderTheme = ReaderTheme.SEPIA,
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.55f,
    val horizontalPaddingDp: Int = 20,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.SERIF,
    val justifyText: Boolean = false,
)

data class Chapter(
    val index: Int,
    val title: String,
    val paragraphs: List<String>,
) {
    val wordCount: Int
        get() = paragraphs.sumOf { it.split(Regex("\\s+")).count { w -> w.isNotBlank() } }
}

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
