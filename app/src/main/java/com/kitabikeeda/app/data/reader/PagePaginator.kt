package com.kitabikeeda.app.data.reader

import com.kitabikeeda.app.model.Chapter
import com.kitabikeeda.app.model.PageBlock
import com.kitabikeeda.app.model.ReaderPage
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Pure-JVM deterministic chapter-to-page paginator for book-style horizontal reading.
 * Estimates lines conservatively so text never clips off the bottom edge of a page
 * while still filling pages generously like a printed paperback.
 */
object PagePaginator {

    data class PageCapacity(
        val charsPerLine: Int,
        val linesPerPage: Int,
    )

    fun estimateCapacity(
        contentWidthDp: Float,
        contentHeightDp: Float,
        fontSizeSp: Float,
        lineHeightMultiplier: Float,
        fontWidthFactor: Float = 0.54f, // conservative average glyph width for serif/sans
    ): PageCapacity {
        val avgCharWidth = (fontSizeSp * fontWidthFactor).coerceAtLeast(6f)
        val lineHeightDp = (fontSizeSp * lineHeightMultiplier).coerceAtLeast(16f)
        val charsPerLine = floor(contentWidthDp / avgCharWidth).toInt().coerceIn(20, 90)
        // Reserve slight breathing room so pages never clip on devices with larger font scale
        val linesPerPage = floor((contentHeightDp * 0.90f) / lineHeightDp).toInt().coerceIn(6, 60)
        return PageCapacity(charsPerLine = charsPerLine, linesPerPage = linesPerPage)
    }

    fun paginate(chapter: Chapter, capacity: PageCapacity): List<ReaderPage> {
        if (chapter.paragraphs.isEmpty()) {
            return listOf(
                ReaderPage(
                    pageIndex = 0,
                    totalPagesInChapter = 1,
                    chapterIndex = chapter.index,
                    chapterTitle = chapter.title,
                    isChapterStart = true,
                    blocks = emptyList(),
                    wordCount = 0,
                )
            )
        }

        val charsPerLine = capacity.charsPerLine.coerceAtLeast(18)
        val maxLines = capacity.linesPerPage.coerceAtLeast(6)
        // Chapter heading ornament occupies roughly 4 lines on page 1
        val titleLineCost = 4

        val rawPages = mutableListOf<List<PageBlock>>()
        var currentBlocks = mutableListOf<PageBlock>()
        var usedLines = titleLineCost
        var isFirstPage = true

        fun commitPage() {
            if (currentBlocks.isNotEmpty() || isFirstPage) {
                rawPages.add(currentBlocks.toList())
                currentBlocks = mutableListOf()
                usedLines = 0
                isFirstPage = false
            }
        }

        for ((pIdx, rawParagraph) in chapter.paragraphs.withIndex()) {
            val paragraph = rawParagraph.trim()
            if (paragraph.isBlank()) continue

            var remaining = paragraph
            var isContinuation = false

            while (remaining.isNotEmpty()) {
                val paraLines = estimateLines(remaining, charsPerLine)
                val gapCost = if (currentBlocks.isEmpty()) 0.0 else 0.55
                val availableLines = (maxLines - usedLines - gapCost)

                if (paraLines <= availableLines) {
                    currentBlocks.add(
                        PageBlock(
                            text = remaining,
                            isFirstParagraphOfChapter = (pIdx == 0 && !isContinuation),
                            isContinuation = isContinuation,
                        )
                    )
                    usedLines += ceil(paraLines + gapCost).toInt()
                    remaining = ""
                } else if (availableLines >= 2.5) {
                    // Split gracefully at a word boundary so pages feel full & balanced
                    val approxChars = (availableLines * charsPerLine * 0.92f).toInt().coerceAtLeast(40)
                    val splitIndex = findWordSplit(remaining, approxChars)
                    if (splitIndex > 0 && splitIndex < remaining.length) {
                        val head = remaining.substring(0, splitIndex).trimEnd()
                        val tail = remaining.substring(splitIndex).trimStart()
                        if (head.isNotEmpty()) {
                            currentBlocks.add(
                                PageBlock(
                                    text = head,
                                    isFirstParagraphOfChapter = (pIdx == 0 && !isContinuation),
                                    isContinuation = isContinuation,
                                )
                            )
                            isContinuation = true
                            remaining = tail
                            commitPage()
                            continue
                        }
                    }
                    commitPage()
                } else {
                    if (currentBlocks.isNotEmpty()) {
                        commitPage()
                    } else {
                        // Force progress even on extremely cramped viewports
                        val forcedChars = (maxLines * charsPerLine).coerceAtLeast(60)
                        val splitIndex = findWordSplit(remaining, forcedChars)
                        val cut = if (splitIndex in 1 until remaining.length) splitIndex else remaining.length
                        val head = remaining.substring(0, cut).trim()
                        remaining = remaining.substring(cut).trimStart()
                        currentBlocks.add(
                            PageBlock(
                                text = head,
                                isFirstParagraphOfChapter = (pIdx == 0 && !isContinuation),
                                isContinuation = isContinuation,
                            )
                        )
                        isContinuation = true
                        commitPage()
                    }
                }
            }
        }

        if (currentBlocks.isNotEmpty()) {
            rawPages.add(currentBlocks.toList())
        }

        if (rawPages.isEmpty()) {
            rawPages.add(emptyList())
        }

        val total = rawPages.size
        return rawPages.mapIndexed { idx, blocks ->
            ReaderPage(
                pageIndex = idx,
                totalPagesInChapter = total,
                chapterIndex = chapter.index,
                chapterTitle = chapter.title,
                isChapterStart = idx == 0,
                blocks = blocks,
                wordCount = blocks.sumOf { b ->
                    b.text.split(Regex("\\s+")).count { it.isNotBlank() }
                },
            )
        }
    }

    private fun estimateLines(text: String, charsPerLine: Int): Double {
        if (text.isEmpty()) return 0.0
        // Slight word-wrap overhead (+7%) matches real serif line breaks closely
        return (text.length * 1.07) / charsPerLine.toDouble()
    }

    private fun findWordSplit(text: String, targetIndex: Int): Int {
        if (targetIndex >= text.length) return text.length
        val safe = targetIndex.coerceIn(1, text.length - 1)
        val backSpace = text.lastIndexOf(' ', startIndex = safe)
        if (backSpace > safe / 2) return backSpace
        // Prefer breaking nicely after sentence punctuation if available
        val sentence = text.lastIndexOfAny(charArrayOf('.', '!', '?'), startIndex = safe)
        if (sentence > safe / 2 && sentence + 1 < text.length) return sentence + 1
        return safe
    }
}
