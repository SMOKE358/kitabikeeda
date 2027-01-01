package com.kitabikeeda.app.data.remote

import com.kitabikeeda.app.model.Book
import com.kitabikeeda.app.model.BookFormat
import com.kitabikeeda.app.model.DownloadOption
import com.kitabikeeda.app.model.SourceConfig
import com.kitabikeeda.app.model.SourcePage
import java.net.URLEncoder

/**
 * Standard Ebooks public-domain source backed by its public Atom feed
 * (new releases) and public catalog search page.
 * Users with a Patrons Circle account can also add the authenticated OPDS URL as a custom source.
 */
class StandardEbooksSource(override val config: SourceConfig) : BookSource {

    override suspend fun getPopular(pageUrl: String?): SourcePage {
        val url = pageUrl ?: config.baseUrl
        val xml = HttpClient.getString(url, accept = "application/atom+xml, application/xml")
        val feed = OpdsParser.parse(xml, config.id, url)
        return SourcePage(
            sourceId = config.id,
            books = feed.books,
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
            val baseFile = "${authorSlug}_${bookSlug}"
            val epubUrl = "https://standardebooks.org$path/downloads/$baseFile.epub"
            val coverUrl = "https://standardebooks.org$path/downloads/cover-thumbnail.jpg"
            val pageLink = "https://standardebooks.org$path"

            books.add(
                Book(
                    id = "${config.id}:$authorSlug/$bookSlug",
                    sourceId = config.id,
                    externalId = path,
                    title = title,
                    authors = listOf(author),
                    description = "Carefully formatted, proofread public-domain edition from Standard Ebooks.",
                    coverUrl = coverUrl,
                    subjects = listOf("Public Domain", "Standard Ebooks"),
                    language = "en",
                    webUrl = pageLink,
                    downloads = listOf(
                        DownloadOption(BookFormat.EPUB, epubUrl, "Compatible EPUB"),
                        DownloadOption(BookFormat.HTML, "$pageLink/text/single-page", "Single-page XHTML"),
                    ),
                    isPublicDomain = true,
                )
            )
            if (books.size >= 24) break
        }

        return SourcePage(sourceId = config.id, books = books, hasNextPage = false)
    }

    private fun String.toDisplayTitle(): String = split("-")
        .filter { it.isNotBlank() }
        .joinToString(" ") { part ->
            part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
}
