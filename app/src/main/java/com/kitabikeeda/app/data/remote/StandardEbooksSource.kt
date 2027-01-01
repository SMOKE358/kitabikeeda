package com.kitabikeeda.app.data.remote

import com.kitabikeeda.app.model.Book
import com.kitabikeeda.app.model.BookFormat
import com.kitabikeeda.app.model.DownloadOption
import com.kitabikeeda.app.model.SourceConfig
import com.kitabikeeda.app.model.SourcePage
import java.net.URLEncoder

/**
 * Standard Ebooks public-domain catalog backed by its public Atom feed and search page.
 * Direct automated EPUB downloads are gated behind web verification by standardebooks.org,
 * so items open cleanly in the browser rather than failing inside the built-in reader.
 */
class StandardEbooksSource(override val config: SourceConfig) : BookSource {

    override suspend fun getPopular(pageUrl: String?): SourcePage {
        val url = pageUrl ?: config.baseUrl
        val xml = HttpClient.getString(url, accept = "application/atom+xml, application/xml")
        val feed = OpdsParser.parse(xml, config.id, url)
        return SourcePage(
            sourceId = config.id,
            books = feed.books.map { toWebCatalogBook(it) },
            hasNextPage = false,
        )
    }

    override suspend fun search(query: String, pageUrl: String?): SourcePage {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return getPopular()

        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val html = HttpClient.getString(
            "https://standardebooks.org/ebooks?query=$encoded",
            accept = "text/html"
        )
        val slugRegex = Regex("""href="(/ebooks/([a-z0-9-]+)/([a-z0-9-]+))"""")
        val seen = linkedSetOf<String>()
        val books = mutableListOf<Book>()

        for (match in slugRegex.findAll(html)) {
            val path = match.groupValues[1]
            val authorSlug = match.groupValues[2]
            val bookSlug = match.groupValues[3]
            if (!seen.add(path)) continue
            if (authorSlug == "collections" || authorSlug == "subjects") continue

            val title = bookSlug.toDisplayTitle()
            val author = authorSlug.toDisplayTitle()
            val coverUrl = "https://standardebooks.org$path/downloads/cover-thumbnail.jpg"
            val pageLink = "https://standardebooks.org$path"

            books.add(
                Book(
                    id = "${config.id}:$authorSlug/$bookSlug",
                    sourceId = config.id,
                    externalId = path,
                    title = title,
                    authors = listOf(author),
                    description = "Curated public-domain edition from Standard Ebooks. Tap Open on Web to read or download from standardebooks.org.",
                    coverUrl = coverUrl,
                    subjects = listOf("Public Domain", "Web Catalog"),
                    language = "en",
                    webUrl = pageLink,
                    downloads = listOf(
                        DownloadOption(BookFormat.HTML, "$pageLink/text/single-page", "Open Web Edition"),
                    ),
                    isPublicDomain = true,
                )
            )
            if (books.size >= 24) break
        }

        return SourcePage(sourceId = config.id, books = books, hasNextPage = false)
    }

    private fun toWebCatalogBook(book: Book): Book {
        val pageLink = book.webUrl ?: return book
        return book.copy(
            downloads = listOf(
                DownloadOption(BookFormat.HTML, "$pageLink/text/single-page", "Open Web Edition"),
            )
        )
    }

    private fun String.toDisplayTitle(): String = split("-")
        .filter { it.isNotBlank() }
        .joinToString(" ") { part ->
            part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
}
