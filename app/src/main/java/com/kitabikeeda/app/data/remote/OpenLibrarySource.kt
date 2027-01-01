package com.kitabikeeda.app.data.remote

import com.kitabikeeda.app.model.Book
import com.kitabikeeda.app.model.BookFormat
import com.kitabikeeda.app.model.DownloadOption
import com.kitabikeeda.app.model.SourceConfig
import com.kitabikeeda.app.model.SourcePage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.net.URLEncoder

class OpenLibrarySource(override val config: SourceConfig) : BookSource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun getPopular(pageUrl: String?): SourcePage {
        val url = pageUrl ?: "${config.baseUrl}/search.json?q=subject%3Aclassic+literature&ebook_access=public&has_fulltext=true&limit=20&fields=key,title,author_name,first_publish_year,cover_i,subject,language,ia,ebook_access,public_scan_b"
        return fetchSearch(url)
    }

    override suspend fun search(query: String, pageUrl: String?): SourcePage {
        val url = pageUrl ?: run {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            "${config.baseUrl}/search.json?q=$encoded&ebook_access=public&has_fulltext=true&limit=20&fields=key,title,author_name,first_publish_year,cover_i,subject,language,ia,ebook_access,public_scan_b"
        }
        return fetchSearch(url)
    }

    private suspend fun fetchSearch(url: String): SourcePage {
        val raw = HttpClient.getString(url, accept = "application/json")
        val response = json.decodeFromString<OlSearchResponse>(raw)
        val books = response.docs.mapNotNull { doc ->
            val workKey = doc.key ?: return@mapNotNull null
            val iaId = doc.ia.firstOrNull()
            val isPublic = doc.publicScanB == true || doc.ebookAccess == "public"
            val downloads = if (isPublic && !iaId.isNullOrBlank()) {
                listOf(
                    DownloadOption(BookFormat.EPUB, "https://archive.org/download/$iaId/$iaId.epub", "IA EPUB"),
                    DownloadOption(BookFormat.TXT, "https://archive.org/download/$iaId/${iaId}_djvu.txt", "IA Plain Text"),
                )
            } else emptyList()

            Book(
                id = "${config.id}:${workKey.removePrefix("/works/")}",
                sourceId = config.id,
                externalId = workKey,
                title = doc.title ?: "Untitled",
                authors = doc.authorName,
                description = if (isPublic) "Free public-domain edition indexed by Open Library." else "Preview/catalog record from Open Library.",
                coverUrl = doc.coverI?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" },
                subjects = doc.subject.take(6),
                language = doc.language.firstOrNull() ?: "en",
                publishYear = doc.firstPublishYear,
                webUrl = "https://openlibrary.org$workKey",
                downloads = downloads,
                isPublicDomain = isPublic,
            )
        }
        return SourcePage(sourceId = config.id, books = books, hasNextPage = false)
    }

    override suspend fun enrichBook(book: Book): Book {
        return runCatching {
            val workRaw = HttpClient.getString("${config.baseUrl}${book.externalId}.json", accept = "application/json")
            val work = json.decodeFromString<OlWorkDetail>(workRaw)
            val description = extractDescription(work.description).ifBlank { book.description }

            // If we have an IA download URL, verify exact file names via IA metadata
            val iaDownload = book.downloads.firstOrNull { it.url.contains("archive.org/download/") }
            val iaId = iaDownload?.url?.substringAfter("archive.org/download/")?.substringBefore("/")
            val resolvedDownloads = if (!iaId.isNullOrBlank()) {
                InternetArchiveSource.resolveDownloadOptions(iaId).ifEmpty { book.downloads }
            } else book.downloads

            book.copy(
                description = description,
                downloads = resolvedDownloads,
                subjects = work.subjects.take(8).ifEmpty { book.subjects },
            )
        }.getOrDefault(book)
    }

    private fun extractDescription(element: JsonElement?): String = when (element) {
        is JsonPrimitive -> element.content.trim()
        is JsonObject -> (element["value"] as? JsonPrimitive)?.content?.trim().orEmpty()
        else -> ""
    }

    @Serializable
    private data class OlSearchResponse(
        val docs: List<OlDoc> = emptyList(),
    )

    @Serializable
    private data class OlDoc(
        val key: String? = null,
        val title: String? = null,
        @SerialName("author_name") val authorName: List<String> = emptyList(),
        @SerialName("first_publish_year") val firstPublishYear: Int? = null,
        @SerialName("cover_i") val coverI: Long? = null,
        val subject: List<String> = emptyList(),
        val language: List<String> = emptyList(),
        val ia: List<String> = emptyList(),
        @SerialName("ebook_access") val ebookAccess: String? = null,
        @SerialName("public_scan_b") val publicScanB: Boolean? = null,
    )

    @Serializable
    private data class OlWorkDetail(
        val description: JsonElement? = null,
        val subjects: List<String> = emptyList(),
    )
}
