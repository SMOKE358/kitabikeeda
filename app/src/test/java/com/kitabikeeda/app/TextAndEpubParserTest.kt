package com.kitabikeeda.app

import com.kitabikeeda.app.data.reader.EpubParser
import com.kitabikeeda.app.data.reader.TextParser
import com.kitabikeeda.app.model.BookFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class TextAndEpubParserTest {

    @Test
    fun textParserStripsGutenbergMarkersAndSplitsChapters() {
        val raw = """
            The Project Gutenberg eBook of Sample Story
            *** START OF THE PROJECT GUTENBERG EBOOK SAMPLE STORY ***

            CHAPTER I

            It was a bright, warm morning in Jaipur.

            Tea steamed gently on the desk beside a stack of old paperbacks.

            CHAPTER II

            By afternoon the rain had cooled the courtyard.

            *** END OF THE PROJECT GUTENBERG EBOOK SAMPLE STORY ***
            License footer that should not appear.
        """.trimIndent()

        val parsed = TextParser.parseString(raw, "gutendex:1", "Sample Story", "A. Reader")
        assertEquals(BookFormat.TXT, parsed.format)
        assertEquals(2, parsed.chapters.size)
        assertEquals("CHAPTER I", parsed.chapters[0].title)
        assertTrue(parsed.chapters[0].paragraphs.first().contains("Jaipur"))
        assertEquals("CHAPTER II", parsed.chapters[1].title)
        assertFalse(parsed.chapters[1].paragraphs.joinToString(" ").contains("License footer"))
    }

    @Test
    fun epubParserReadsContainerOpfSpineAndDecodesEntities() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.addEntry(
                "META-INF/container.xml",
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                  <rootfiles>
                    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
                  </rootfiles>
                </container>
                """.trimIndent()
            )
            zip.addEntry(
                "OEBPS/content.opf",
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <package xmlns="http://www.idpf.org/2007/opf" version="3.0">
                  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                    <dc:title>Bookworm Tales</dc:title>
                    <dc:creator>Kitab Author</dc:creator>
                  </metadata>
                  <manifest>
                    <item id="ch2" href="chapter2.xhtml" media-type="application/xhtml+xml"/>
                    <item id="ch1" href="chapter1.xhtml" media-type="application/xhtml+xml"/>
                  </manifest>
                  <spine>
                    <itemref idref="ch1"/>
                    <itemref idref="ch2"/>
                  </spine>
                </package>
                """.trimIndent()
            )
            zip.addEntry(
                "OEBPS/chapter1.xhtml",
                """<html><body><h1>Chapter One</h1><p>Coffee &amp; books &mdash; a cozy pair.</p></body></html>"""
            )
            zip.addEntry(
                "OEBPS/chapter2.xhtml",
                """<html><body><h1>Chapter Two</h1><p>Every reader collects worlds.</p></body></html>"""
            )
        }

        val parsed = EpubParser.parseBytes(baos.toByteArray(), "test:epub", "Fallback", "Fallback Author")
        assertEquals("Bookworm Tales", parsed.title)
        assertEquals("Kitab Author", parsed.author)
        assertEquals(2, parsed.chapters.size)
        assertEquals("Chapter One", parsed.chapters[0].title)
        assertTrue(parsed.chapters[0].paragraphs.any { it.contains("Coffee & books — a cozy pair.") })
        assertEquals("Chapter Two", parsed.chapters[1].title)
    }

    @Test
    fun epubParserSplitsMultiHeadingXhtmlAndSkipsToc() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.addEntry(
                "META-INF/container.xml",
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <container xmlns="urn:oasis:names:tc:opendocument:xmlns:container" version="1.0">
                  <rootfiles>
                    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
                  </rootfiles>
                </container>
                """.trimIndent()
            )
            zip.addEntry(
                "OEBPS/content.opf",
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <package xmlns="http://www.idpf.org/2007/opf" version="3.0">
                  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                    <dc:title>Multi Chapter EPUB3</dc:title>
                    <dc:creator>Test Author</dc:creator>
                  </metadata>
                  <manifest>
                    <item id="nav" href="toc.xhtml" media-type="application/xhtml+xml" properties="nav"/>
                    <item id="body" href="part1.xhtml" media-type="application/xhtml+xml"/>
                  </manifest>
                  <spine>
                    <itemref idref="nav"/>
                    <itemref idref="body"/>
                  </spine>
                </package>
                """.trimIndent()
            )
            zip.addEntry(
                "OEBPS/toc.xhtml",
                """<html><body><h1>Table of Contents</h1><p>Should be skipped.</p></body></html>"""
            )
            zip.addEntry(
                "OEBPS/part1.xhtml",
                """
                <html><body>
                  <h2>Chapter I</h2>
                  <p>It is a truth universally acknowledged that warm tea improves reading.</p>
                  <h2>Chapter II</h2>
                  <p>Mr. Bennet opened the library window as the evening breeze rolled in.</p>
                </body></html>
                """.trimIndent()
            )
        }

        val parsed = EpubParser.parseBytes(baos.toByteArray(), "gutenberg:1342", "Fallback", "Fallback")
        assertEquals(2, parsed.chapters.size)
        assertEquals("Chapter I", parsed.chapters[0].title)
        assertEquals("Chapter II", parsed.chapters[1].title)
    }

    private fun ZipOutputStream.addEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }
}
