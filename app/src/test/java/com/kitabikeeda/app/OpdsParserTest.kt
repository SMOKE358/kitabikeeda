package com.kitabikeeda.app

import com.kitabikeeda.app.data.remote.OpdsParser
import com.kitabikeeda.app.model.BookFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpdsParserTest {

    @Test
    fun parsesOpdsAcquisitionAndPaginationAndSkipsNavEntries() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom"
                  xmlns:media="http://search.yahoo.com/mrss/">
              <title>Test OPDS Catalog</title>
              <link rel="next" href="/page/2.opds" type="application/atom+xml;profile=opds-catalog"/>
              <entry>
                <id>nav-popular</id>
                <title>Popular</title>
                <link rel="subsection" href="/popular.opds" type="application/atom+xml;profile=opds-catalog"/>
              </entry>
              <entry>
                <id>https://example.org/ebooks/pride</id>
                <title>Pride and Prejudice</title>
                <author><name>Jane Austen</name></author>
                <summary><![CDATA[<p>A classic novel of manners.</p>]]></summary>
                <category term="fiction" label="Classic Fiction"/>
                <media:thumbnail url="/covers/pride.jpg"/>
                <link rel="enclosure" href="/downloads/pride.epub" type="application/epub+zip" title="Recommended EPUB"/>
                <link rel="enclosure" href="/downloads/pride.txt" type="text/plain; charset=utf-8"/>
                <link rel="alternate" href="/ebooks/pride" type="text/html"/>
              </entry>
            </feed>
        """.trimIndent()

        val feed = OpdsParser.parse(xml, sourceId = "test_opds", feedUrl = "https://example.org/opds/index.xml")

        assertEquals("https://example.org/page/2.opds", feed.nextPageUrl)
        assertEquals(1, feed.books.size)

        val book = feed.books.first()
        assertEquals("Pride and Prejudice", book.title)
        assertEquals(listOf("Jane Austen"), book.authors)
        assertEquals("A classic novel of manners.", book.description)
        assertEquals("https://example.org/covers/pride.jpg", book.coverUrl)
        assertEquals(listOf("Classic Fiction"), book.subjects)
        assertEquals("https://example.org/ebooks/pride", book.webUrl)
        assertNotNull(book.downloads.firstOrNull { it.format == BookFormat.EPUB })
        assertTrue(book.downloads.any { it.format == BookFormat.TXT && it.url == "https://example.org/downloads/pride.txt" })
    }
}
