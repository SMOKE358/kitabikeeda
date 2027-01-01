package com.kitabikeeda.app

import com.kitabikeeda.app.data.reader.PagePaginator
import com.kitabikeeda.app.model.Chapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PagePaginatorTest {

    @Test
    fun paginatesLongChapterWithoutLosingAnyWords() {
        val p1 = List(30) { "Morning sunlight crept warmly over the bookshelf and wooden desk." }.joinToString(" ")
        val p2 = "A fresh cup of chai sat beside the open hardcover volume."
        val chapter = Chapter(index = 0, title = "Chapter I", paragraphs = listOf(p1, p2))

        val capacity = PagePaginator.PageCapacity(charsPerLine = 38, linesPerPage = 16)
        val pages = PagePaginator.paginate(chapter, capacity)

        assertTrue("Expected multiple pages", pages.size >= 3)
        assertTrue(pages.first().isChapterStart)
        assertTrue(pages.first().blocks.first().isFirstParagraphOfChapter)
        assertFalse(pages[1].isChapterStart)

        val reconstructed = pages.flatMap { it.blocks }.joinToString(" ") { it.text }
            .replace(Regex("\\s+"), " ").trim()
        val original = chapter.paragraphs.joinToString(" ")
            .replace(Regex("\\s+"), " ").trim()
        assertEquals(original, reconstructed)

        pages.forEachIndexed { idx, page ->
            assertEquals(idx, page.pageIndex)
            assertEquals(pages.size, page.totalPagesInChapter)
        }
    }

    @Test
    fun handlesEmptyChapterGracefully() {
        val chapter = Chapter(index = 2, title = "Blank Page", paragraphs = emptyList())
        val pages = PagePaginator.paginate(chapter, PagePaginator.PageCapacity(34, 18))
        assertEquals(1, pages.size)
        assertEquals(2, pages[0].chapterIndex)
        assertTrue(pages[0].isChapterStart)
    }
}
