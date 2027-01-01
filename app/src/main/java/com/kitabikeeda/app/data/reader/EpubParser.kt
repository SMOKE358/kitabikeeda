package com.kitabikeeda.app.data.reader

import com.kitabikeeda.app.model.BookFormat
import com.kitabikeeda.app.model.Chapter
import com.kitabikeeda.app.model.ParsedBook
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.StringReader
import java.net.URI
import java.net.URLDecoder
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Pure-JVM EPUB parser extracting ordered spine chapters and readable paragraphs.
 * Splits oversized XHTML spine files into comfortable reading sections so LazyColumn
 * stays smooth on long classics like Project Gutenberg EPUB3 editions.
 */
object EpubParser {

    private const val MAX_PARAGRAPHS_PER_SECTION = 120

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
                    val lower = entry.name.lowercase()
                    // Only load XML/OPF/HTML content into memory (skip huge embedded images/fonts!)
                    if (lower.endsWith(".xml") ||
                        lower.endsWith(".opf") ||
                        lower.endsWith(".xhtml") ||
                        lower.endsWith(".html") ||
                        lower.endsWith(".htm")
                    ) {
                        val key = normalizeZipPath(entry.name)
                        val out = ByteArrayOutputStream()
                        zip.copyTo(out)
                        entries[key] = out.toByteArray()
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        if (entries.isEmpty()) {
            throw IllegalStateException("This file is not a readable EPUB archive.")
        }

        val containerXml = entries["meta-inf/container.xml"]?.toString(Charsets.UTF_8)
        val opfPath = containerXml?.let { extractOpfPath(it) }?.let { normalizeZipPath(it) }
            ?: entries.keys.firstOrNull { it.endsWith(".opf") }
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
                entries.keys.filter { key ->
                    (key.endsWith(".xhtml") || key.endsWith(".html") || key.endsWith(".htm")) &&
                        !isSkippableFile(key)
                }.sorted()
            )
        }

        val chapters = mutableListOf<Chapter>()
        for (rawPath in orderedContentPaths) {
            val path = if (entries.containsKey(rawPath)) rawPath else decodePath(rawPath)
            if (isSkippableFile(path)) continue
            val htmlBytes = entries[path] ?: continue
            val html = htmlBytes.toString(Charsets.UTF_8)
            val sections = extractSections(html, fallbackTitle = "Section ${chapters.size + 1}")
            for (section in sections) {
                val totalChars = section.paragraphs.sumOf { it.length }
                if (totalChars < 24 && orderedContentPaths.size > 2) continue
                chapters.add(
                    Chapter(
                        index = chapters.size,
                        title = section.title.ifBlank { "Chapter ${chapters.size + 1}" },
                        paragraphs = section.paragraphs,
                    )
                )
            }
        }

        if (chapters.isEmpty()) {
            throw IllegalStateException("No readable text chapters were found in this EPUB.")
        }

        return ParsedBook(
            bookId = bookId,
            title = title,
            author = author,
            format = BookFormat.EPUB,
            chapters = chapters,
        )
    }

    private fun isSkippableFile(path: String): Boolean {
        val name = path.substringAfterLast("/").lowercase()
        return name == "nav.xhtml" ||
            name == "toc.xhtml" ||
            name == "toc.html" ||
            name.startsWith("wrap0000") ||
            name == "cover.xhtml" ||
            name == "cover.html"
    }

    private data class OpfInfo(
        val title: String,
        val author: String,
        val spinePaths: List<String>,
    )

    private fun extractOpfPath(containerXml: String): String? {
        return runCatching {
            val doc = safeDocumentBuilder().parse(InputSource(StringReader(stripBom(containerXml))))
            val nsNodes = doc.getElementsByTagNameNS("*", "rootfile")
            val el = if (nsNodes.length > 0) {
                nsNodes.item(0) as? Element
            } else {
                val plain = doc.getElementsByTagName("rootfile")
                if (plain.length > 0) plain.item(0) as? Element else null
            }
            el?.getAttribute("full-path")?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: Regex("""full-path\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(containerXml)?.groupValues?.get(1)
    }

    private fun parseOpf(opfXml: String, opfPath: String): OpfInfo {
        val baseDir = opfPath.substringBeforeLast("/", missingDelimiterValue = "")
        return runCatching {
            val doc = safeDocumentBuilder().parse(InputSource(StringReader(stripBom(opfXml))))
            val title = firstTagText(doc, "title")
            val author = firstTagText(doc, "creator")

            val manifest = mutableMapOf<String, Pair<String, String>>()
            val items = doc.getElementsByTagNameNS("*", "item")
            for (i in 0 until items.length) {
                val el = items.item(i) as? Element ?: continue
                val id = el.getAttribute("id")
                val href = el.getAttribute("href")
                val mediaType = el.getAttribute("media-type")
                val properties = el.getAttribute("properties")
                if (properties.contains("nav", ignoreCase = true)) continue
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

    private fun firstTagText(doc: Document, localName: String): String {
        val list = doc.getElementsByTagNameNS("*", localName)
        return if (list.length > 0) list.item(0).textContent?.trim().orEmpty() else ""
    }

    private fun resolveRelative(baseDir: String, href: String): String {
        val cleanHref = href.substringBefore("#")
        return runCatching {
            val safeHref = cleanHref.replace(" ", "%20")
            if (baseDir.isBlank()) cleanHref
            else URI("file:///${baseDir.replace(" ", "%20")}/").resolve(safeHref).path.removePrefix("/")
        }.getOrDefault(if (baseDir.isBlank()) cleanHref else "$baseDir/$cleanHref")
    }

    private fun decodePath(path: String): String =
        runCatching { URLDecoder.decode(path, "UTF-8") }.getOrDefault(path).lowercase()

    private fun normalizeZipPath(path: String): String =
        runCatching { URLDecoder.decode(path, "UTF-8") }.getOrDefault(path)
            .replace("\\", "/")
            .trimStart('/')
            .lowercase()

    private fun stripBom(text: String): String =
        if (text.startsWith("\uFEFF")) text.substring(1) else text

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
        val sections = extractSections(rawHtml, fallbackTitle = "")
        return sections.firstOrNull() ?: ExtractedChapter("", emptyList())
    }

    internal fun extractSections(rawHtml: String, fallbackTitle: String): List<ExtractedChapter> {
        val body = Regex("<body[^>]*>([\\s\\S]*?)</body>", RegexOption.IGNORE_CASE)
            .find(rawHtml)?.groupValues?.get(1) ?: rawHtml

        val cleaned = body
            .replace(Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<svg[^>]*>[\\s\\S]*?</svg>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<!--[\\s\\S]*?-->"), "")

        // Inject section markers before major headings so big Gutenberg EPUB3 files split neatly
        val headingRegex = Regex("<h([1-2])[^>]*>([\\s\\S]*?)</h\\1>", RegexOption.IGNORE_CASE)
        val marked = headingRegex.replace(cleaned) { match ->
            val headingText = stripTagsAndDecode(match.groupValues[2]).replace(Regex("\\s+"), " ").trim()
            if (headingText.isNotBlank()) "\n\n[[KITABI_H]]$headingText\n\n" else "\n\n"
        }

        val withBreaks = marked
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</(p|div|h[1-6]|li|blockquote|section|tr)>", RegexOption.IGNORE_CASE), "\n\n")

        val plain = stripTagsAndDecode(withBreaks)
        val tokens = plain
            .split(Regex("\n\\s*\n+"))
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotBlank() }

        val sections = mutableListOf<ExtractedChapter>()
        var currentTitle = fallbackTitle
        val buffer = mutableListOf<String>()

        fun flush() {
            if (buffer.isNotEmpty()) {
                sections.add(
                    ExtractedChapter(
                        title = currentTitle.ifBlank { fallbackTitle }.take(100),
                        paragraphs = buffer.toList(),
                    )
                )
                buffer.clear()
            }
        }

        for (token in tokens) {
            if (token.startsWith("[[KITABI_H]]")) {
                val heading = token.removePrefix("[[KITABI_H]]").trim()
                if (buffer.isNotEmpty()) {
                    flush()
                }
                currentTitle = heading
            } else {
                buffer.add(token)
                if (buffer.size >= MAX_PARAGRAPHS_PER_SECTION) {
                    val title = currentTitle
                    flush()
                    currentTitle = if (title.isNotBlank()) "$title (cont.)" else fallbackTitle
                }
            }
        }
        flush()

        return sections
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
