package com.kitabikeeda.app.data.remote

import com.kitabikeeda.app.model.Book
import com.kitabikeeda.app.model.BookFormat
import com.kitabikeeda.app.model.DownloadOption
import com.kitabikeeda.app.model.SourceConfig
import com.kitabikeeda.app.model.SourcePage
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import java.net.URI
import java.net.URLEncoder
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Pure-JVM OPDS 1.2 / Atom XML parser supporting acquisition links, enclosures,
 * covers/thumbnails, summaries, categories, and next-page pagination.
 */
object OpdsParser {
    data class ParsedFeed(
        val books: List<Book>,
        val nextPageUrl: String? = null,
        val searchUrlTemplate: String? = null,
    )

    fun parse(xml: String, sourceId: String, feedUrl: String): ParsedFeed {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isExpandEntityReferences = false
            runCatching {
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            }
            runCatching {
                setFeature("http://xml.org/sax/features/external-general-entities", false)
            }
            runCatching {
                setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            }
        }
        val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
        val root = doc.documentElement

        var nextPageUrl: String? = null
        var searchTemplate: String? = null

        val rootLinks = childElements(root, "link")
        for (link in rootLinks) {
            val rel = link.getAttribute("rel").lowercase()
            val href = resolveUrl(feedUrl, link.getAttribute("href")) ?: continue
            val type = link.getAttribute("type").lowercase()
            if (rel == "next" && nextPageUrl == null) {
                nextPageUrl = href
            } else if (rel == "search" && (type.contains("atom") || type.contains("opds"))) {
                searchTemplate = href
            }
        }

        val entries = childElements(root, "entry")
        val books = entries.mapNotNull { entry ->
            val rawId = childText(entry, "id").ifBlank { childText(entry, "title") }
            val title = childText(entry, "title").trim()
            if (title.isBlank()) return@mapNotNull null

            val authors = childElements(entry, "author")
                .mapNotNull { childText(it, "name").trim().takeIf { n -> n.isNotBlank() } }

            val summary = childText(entry, "summary")
                .ifBlank { childText(entry, "content") }
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()

            val subjects = childElements(entry, "category")
                .mapNotNull { cat ->
                    cat.getAttribute("label").ifBlank { cat.getAttribute("term") }.trim().takeIf { it.isNotBlank() }
                }
                .take(8)

            var coverUrl: String? = null
            var webUrl: String? = null
            val downloads = mutableListOf<DownloadOption>()

            // Support media:thumbnail used by Standard Ebooks Atom feeds
            val thumbnails = entry.getElementsByTagNameNS("*", "thumbnail")
            if (thumbnails.length > 0) {
                val el = thumbnails.item(0) as? Element
                coverUrl = resolveUrl(feedUrl, el?.getAttribute("url").orEmpty())
            }

            for (link in childElements(entry, "link")) {
                val rel = link.getAttribute("rel").lowercase()
                val type = link.getAttribute("type").lowercase()
                val href = resolveUrl(feedUrl, link.getAttribute("href")) ?: continue
                val linkTitle = link.getAttribute("title").trim()

                when {
                    rel.contains("image") || type.startsWith("image/") -> {
                        if (!href.startsWith("data:") && (coverUrl == null || rel.endsWith("/image"))) {
                            coverUrl = href
                        }
                    }
                    rel == "alternate" && type.contains("html") -> {
                        if (webUrl == null) webUrl = href
                    }
                    rel.contains("acquisition") || rel == "enclosure" -> {
                        when {
                            type.contains("epub+zip") && !type.contains("kepub") -> {
                                val label = if (linkTitle.isNotBlank()) linkTitle else "EPUB"
                                downloads.add(DownloadOption(BookFormat.EPUB, href, label))
                            }
                            type.startsWith("text/plain") -> {
                                downloads.add(DownloadOption(BookFormat.TXT, href, "Plain Text"))
                            }
                            type.contains("pdf") -> {
                                downloads.add(DownloadOption(BookFormat.PDF, href, "PDF"))
                            }
                            type.contains("xhtml") || type.contains("text/html") -> {
                                downloads.add(DownloadOption(BookFormat.HTML, href, "Read HTML"))
                            }
                        }
                    }
                }
            }

            // Skip navigation-only OPDS entries (like "Popular" / "Latest" subsections)
            if (downloads.isEmpty() && webUrl == null) {
                return@mapNotNull null
            }

            val externalId = rawId.hashCode().toUInt().toString(16)
            Book(
                id = "$sourceId:$externalId",
                sourceId = sourceId,
                externalId = rawId,
                title = title,
                authors = authors,
                description = summary.ifBlank { "Edition from OPDS catalog." },
                coverUrl = coverUrl?.replace("http://", "https://"),
                subjects = subjects,
                language = "en",
                webUrl = webUrl,
                downloads = downloads.distinctBy { "${it.format}:${it.url}" },
                isPublicDomain = true,
            )
        }

        return ParsedFeed(
            books = books,
            nextPageUrl = nextPageUrl,
            searchUrlTemplate = searchTemplate,
        )
    }

    private fun childElements(parent: Element, localName: String): List<Element> {
        val out = mutableListOf<Element>()
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType == Node.ELEMENT_NODE) {
                val el = node as Element
                val name = el.localName ?: el.tagName.substringAfter(":")
                if (name.equals(localName, ignoreCase = true)) {
                    out.add(el)
                }
            }
        }
        return out
    }

    private fun childText(parent: Element, localName: String): String {
        return childElements(parent, localName).firstOrNull()?.textContent.orEmpty()
    }

    private fun resolveUrl(baseUrl: String, href: String): String? {
        val trimmed = href.trim()
        if (trimmed.isBlank()) return null
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        if (trimmed.startsWith("data:")) return null
        return runCatching { URI(baseUrl).resolve(trimmed).toString() }.getOrNull()
    }
}

class OpdsSource(override val config: SourceConfig) : BookSource {

    override suspend fun getPopular(pageUrl: String?): SourcePage {
        val url = pageUrl ?: config.baseUrl
        val xml = HttpClient.getString(url, accept = "application/atom+xml, application/xml, text/xml")
        val feed = OpdsParser.parse(xml, config.id, url)
        return SourcePage(
            sourceId = config.id,
            books = feed.books,
            hasNextPage = !feed.nextPageUrl.isNullOrBlank(),
            nextPageUrl = feed.nextPageUrl,
        )
    }

    override suspend fun search(query: String, pageUrl: String?): SourcePage {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = pageUrl ?: when {
            config.baseUrl.contains("{searchTerms}") -> config.baseUrl.replace("{searchTerms}", encoded)
            config.baseUrl.contains("gutenberg.org/ebooks/search.opds") ->
                "https://www.gutenberg.org/ebooks/search.opds/?query=$encoded"
            else -> config.baseUrl
        }
        val xml = HttpClient.getString(url, accept = "application/atom+xml, application/xml, text/xml")
        val feed = OpdsParser.parse(xml, config.id, url)
        val books = if (url == config.baseUrl && query.isNotBlank()) {
            feed.books.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.authorText.contains(query, ignoreCase = true) ||
                    it.subjects.any { s -> s.contains(query, ignoreCase = true) }
            }
        } else feed.books

        return SourcePage(
            sourceId = config.id,
            books = books,
            hasNextPage = !feed.nextPageUrl.isNullOrBlank(),
            nextPageUrl = feed.nextPageUrl,
        )
    }
}
