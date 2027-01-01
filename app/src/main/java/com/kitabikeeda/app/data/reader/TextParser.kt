package com.kitabikeeda.app.data.reader

import com.kitabikeeda.app.model.BookFormat
import com.kitabikeeda.app.model.Chapter
import com.kitabikeeda.app.model.ParsedBook
import java.io.File

/**
 * Splits plain-text books (including Project Gutenberg files) into readable chapters.
 */
object TextParser {

    private val startMarker = Regex("""\*\*\*\s*START OF (THE|THIS) PROJECT GUTENBERG EBOOK.*?\*\*\*""", RegexOption.IGNORE_CASE)
    private val endMarker = Regex("""\*\*\*\s*END OF (THE|THIS) PROJECT GUTENBERG EBOOK.*?\*\*\*""", RegexOption.IGNORE_CASE)
    private val chapterHeading = Regex(
        """^(CHAPTER|Chapter|BOOK|Book|PART|Part|LETTER|Letter|ACT|Act)\s+([IVXLCDM]+|\d+)([.:\-\s].*)?$"""
    )

    fun parseFile(file: File, bookId: String, title: String, author: String): ParsedBook =
        parseString(file.readText(Charsets.UTF_8), bookId, title, author)

    fun parseString(rawText: String, bookId: String, title: String, author: String): ParsedBook {
        var text = rawText.replace("\r\n", "\n").replace("\r", "\n")

        startMarker.find(text)?.let { m -> text = text.substring(m.range.last + 1) }
        endMarker.find(text)?.let { m -> text = text.substring(0, m.range.first) }

        val rawParagraphs = text
            .split(Regex("\n\\s*\n+"))
            .map { block -> block.replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotBlank() }

        val chapters = mutableListOf<Chapter>()
        var currentTitle = title
        val buffer = mutableListOf<String>()

        fun flush() {
            if (buffer.isNotEmpty()) {
                chapters.add(
                    Chapter(
                        index = chapters.size,
                        title = currentTitle.take(100),
                        paragraphs = buffer.toList(),
                    )
                )
                buffer.clear()
            }
        }

        for (para in rawParagraphs) {
            if (para.length < 90 && chapterHeading.matches(para)) {
                flush()
                currentTitle = para
            } else {
                buffer.add(para)
                // Keep very long chapter-less texts comfortable to scroll
                if (buffer.size >= 85) {
                    flush()
                    currentTitle = "Section ${chapters.size + 1}"
                }
            }
        }
        flush()

        if (chapters.isEmpty()) {
            chapters.add(
                Chapter(
                    index = 0,
                    title = title,
                    paragraphs = listOf("No readable text was found in this file."),
                )
            )
        }

        return ParsedBook(
            bookId = bookId,
            title = title,
            author = author,
            format = BookFormat.TXT,
            chapters = chapters,
        )
    }
}
