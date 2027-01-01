package com.kitabikeeda.app.data.reader

import com.kitabikeeda.app.model.BookFormat
import com.kitabikeeda.app.model.Chapter
import com.kitabikeeda.app.model.ParsedBook
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.StringReader
import java.net.URI
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Pure-JVM EPUB parser extracting ordered spine chapters and readable paragraphs.
 */
object EpubParser {

    fun parseFile(file: File, bookId: String, fallbackTitle: String, fallbackAuthor: String): ParsedBook {
        file.inputStream().use { return parseStream(it, bookId, fallbackTitle, fallbackAuthor) }
    }

    fun parseBytes(bytes: ByteArray, bookId: String, fallbackTitle: String, fallbackAuthor: String): ParsedBook {
        return parseStream(ByteArrayInputStream(bytes), bookId, fallbackTitle, fallbackAuthor)
    }

    fun parseStream(input: InputStream, bookId: String, fallbackTitle: String, fallbackAuthor: String): ParsedBook {
        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val key = normalizeZipPath(entry.name)
                    val out = ByteArrayOutputStream()
                    zip.copyTo(out)
                    entries[key] = out.toByteArray()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val containerXml = entries["meta-inf/container.xml"]?.toString(Charsets.UTF_8)
        val opfPath = containerXml?.let { extractOpfPath(it) }?.let { normalizeZipPath(it) }
        val opfContent = opfPath?.let { entries[it]?.toString(Charsets.UTF_8) }

        var title = fallbackTitle
        var author = fallbackAuthor
        val orderedContentPaths = mutableListOf<String>()

        if (opfPath != null && opfContent != null) {
            val opfInfo = parseOpf(opfContent, opfPath)
            if (opfInfo.title.isNotBlank()) title = opfInfo.title
            if (opfInfo.author.isNotBlank()) author = opfInfo.author
            orderedContentPaths.addAll(opfInfo.spinePaths.map { normalizeZipPath(it) })
        }

        if (orderedContentPaths.isEmpty()) {
            orderedContentPaths.addAll(
                entries.keys.filter {
                    val lower = it.lowercase()
                    (lower.endsWith(".xhtml") || lower.endsWith(".html") || lower.endsWith(".htm")) &&
                        !lower.contains("nav.") && !lower.contains("toc.")
                }.sorted()
            )
        }

        val chapters = mutableListOf<Chapter>()
        var chapterIdx = 0
        for (path in orderedContentPaths) {
            val htmlBytes = entries[path] ?: continue
            val html = htmlBytes.toString(Charsets.UTF_8)
            val extracted = extractChapterText(html)
            if (extracted.paragraphs.isEmpty()) continue
            val totalChars = extracted.paragraphs.sumOf { it.length }
            // Skip tiny cover-only/copyright stubs when there are multiple chapters
            if (totalChars < 20 && orderedContentPaths.size > 2) continue

            chapters.add(
                Chapter(
                    index = chapterIdx++,
                    title = extracted.title.ifBlank { "Chapter ${chapterIdx}" },
                    paragraphs = extracted.paragraphs,
                )
            )
        }

        if (chapters.isEmpty()) {
            chapters.add(
                Chapter(
                    index = 0,
                    title = fallbackTitle,
                    paragraphs = listOf("This EPUB did not contain readable text chapters. Try opening the web version or downloading Plain Text if available."),
                )
            )
        }

        return ParsedBook(
            bookId = bookId,
            title = title,
            author = author,
            format = BookFormat.EPUB,
            chapters = chapters,
        )
    }

    private data class OpfInfo(
        val title: String,
        val author: String,
        val spinePaths: List<String>,
    )

    private fun extractOpfPath(containerXml: String): String? {
        return runCatching {
            val doc = safeDocumentBuilder().parse(InputSource(StringReader(containerXml)))
            val nodes = doc.getElementsByTagName("rootfile")
            if (nodes.length > 0) (nodes.item(0) as? Element)?.getAttribute("full-path") else null
        }.getOrNull()
    }

    private fun parseOpf(opfXml: String, opfPath: String): OpfInfo {
        val baseDir = opfPath.substringBeforeLast("/", missingDelimiterValue = "")
        return runCatching {
            val doc = safeDocumentBuilder().parse(InputSource(StringReader(opfXml)))
            val title = firstTagText(doc, "title")
            val author = firstTagText(doc, "creator")

            val manifest = mutableMapOf<String, Pair<String, String>>()
            val items = doc.getElementsByTagNameNS("*", "item")
            for (i in 0 until items.length) {
                val el = items.item(i) as? Element ?: continue
                val id = el.getAttribute("id")
                val href = el.getAttribute("href")
                val mediaType = el.getAttribute("media-type")
                if (id.isNotBlank() && href.isNotBlank()) {
                    val resolved = resolveRelative(baseDir, href)
                    manifest[id] = resolved to mediaType
                }
            }

            val spinePaths = mutableListOf<String>()
            val itemRefs = doc.getElementsByTagNameNS("*", "itemref")
            for (i in 0 until itemRefs.length) {
                val el = itemRefs.item(i) as? Element ?: continue
                val idRef = el.getAttribute("idref")
                val (href, mediaType) = manifest[idRef] ?: continue
                if (mediaType.contains("html", ignoreCase = true) ||
                    href.endsWith(".xhtml", true) ||
                    href.endsWith(".html", true) ||
                    href.endsWith(".htm", true)
                ) {
                    spinePaths.add(href)
                }
            }
            OpfInfo(title, author, spinePaths)
        }.getOrDefault(OpfInfo("", "", emptyList()))
    }

    private fun firstTagText(doc: org.w3c.dom.Document, localName: String): String {
        val list = doc.getElementsByTagNameNS("*", localName)
        return if (list.length > 0) list.item(0).textContent?.trim().orEmpty() else ""
    }

    private fun resolveRelative(baseDir: String, href: String): String {
        val cleanHref = href.substringBefore("#")
        return runCatching {
            if (baseDir.isBlank()) cleanHref
            else URI("file:///$baseDir/").resolve(cleanHref).path.removePrefix("/")
        }.getOrDefault(if (baseDir.isBlank()) cleanHref else "$baseDir/$cleanHref")
    }

    private fun normalizeZipPath(path: String): String =
        path.replace("\\", "/").trimStart('/').lowercase()

    private fun safeDocumentBuilder() = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        isExpandEntityReferences = false
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
    }.newDocumentBuilder()

    internal data class ExtractedChapter(val title: String, val paragraphs: List<String>)

    internal fun extractChapterText(rawHtml: String): ExtractedChapter {
        // Drop scripts, styles, and head section
        val body = Regex("<body[^>]*>([\\s\\S]*?)</body>", RegexOption.IGNORE_CASE)
            .find(rawHtml)?.groupValues?.get(1) ?: rawHtml

        val cleaned = body
            .replace(Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<svg[^>]*>[\\s\\S]*?</svg>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<!--[\\s\\S]*?-->"), "")

        val headingMatch = Regex("<h[1-3][^>]*>([\\s\\S]*?)</h[1-3]>", RegexOption.IGNORE_CASE).find(cleaned)
        val title = headingMatch?.groupValues?.get(1)?.let { stripTagsAndDecode(it) }?.trim().orEmpty()

        val withBreaks = cleaned
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</(p|div|h[1-6]|li|blockquote|section|tr)>", RegexOption.IGNORE_CASE), "\n\n")

        val plain = stripTagsAndDecode(withBreaks)
        val paragraphs = plain
            .split(Regex("\n\\s*\n+"))
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotBlank() }

        return ExtractedChapter(title = title.take(100), paragraphs = paragraphs)
    }

    private fun stripTagsAndDecode(input: String): String {
        return input
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&lsquo;", "‘")
            .replace("&rsquo;", "’")
            .replace("&ldquo;", "“")
            .replace("&rdquo;", "”")
            .replace("&hellip;", "…")
            .replace(Regex("&#(\\d+);")) { m ->
                m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
            }
            .replace(Regex("&#x([0-9a-fA-F]+);")) { m ->
                m.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: m.value
            }
    }
}
