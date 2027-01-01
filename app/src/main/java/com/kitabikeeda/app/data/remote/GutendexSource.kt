package com.kitabikeeda.app.data.remote

import com.kitabikeeda.app.model.Book
import com.kitabikeeda.app.model.BookFormat
import com.kitabikeeda.app.model.DownloadOption
import com.kitabikeeda.app.model.SourceConfig
import com.kitabikeeda.app.model.SourcePage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URLEncoder

class GutendexSource(override val config: SourceConfig) : BookSource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun getPopular(pageUrl: String?): SourcePage {
        val url = pageUrl ?: config.baseUrl
        return fetch(url)
    }

    override suspend fun search(query: String, pageUrl: String?): SourcePage {
        val url = pageUrl ?: run {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val sep = if (config.baseUrl.contains("?")) "&" else "?"
            "${config.baseUrl}${sep}search=$encoded"
        }
        return fetch(url)
    }

    private suspend fun fetch(url: String): SourcePage {
        val raw = HttpClient.getString(url, accept = "application/json")
        val parsed = json.decodeFromString<GutendexResponse>(raw)
        val books = parsed.results.map { dto ->
            val downloads = buildList {
                dto.formats.entries.firstOrNull { it.key.startsWith("application/epub+zip") }
                    ?.value?.let { add(DownloadOption(BookFormat.EPUB, it, "EPUB")) }
                dto.formats.entries.firstOrNull { it.key.startsWith("text/plain") }
                    ?.value?.let { add(DownloadOption(BookFormat.TXT, it, "Plain Text")) }
                dto.formats.entries.firstOrNull { it.key.startsWith("text/html") }
                    ?.value?.let { add(DownloadOption(BookFormat.HTML, it, "Read HTML")) }
            }
            val cover = dto.formats.entries.firstOrNull { it.key.startsWith("image/") }?.value
            val summary = dto.summaries.firstOrNull().orEmpty().ifBlank {
                if (dto.subjects.isNotEmpty()) "Subjects: ${dto.subjects.take(4).joinToString(" • ")}"
                else "Public-domain edition from Project Gutenberg."
            }
            Book(
                id = "${config.id}:${dto.id}",
                sourceId = config.id,
                externalId = dto.id.toString(),
                title = dto.title.trim(),
                authors = dto.authors.map { formatAuthor(it.name) },
                description = summary,
                coverUrl = cover?.replace("http://", "https://"),
                subjects = dto.subjects.take(8),
                language = dto.languages.firstOrNull() ?: "en",
                downloadCount = dto.downloadCount,
                webUrl = "https://www.gutenberg.org/ebooks/${dto.id}",
                downloads = downloads,
                isPublicDomain = true,
            )
        }
        return SourcePage(
            sourceId = config.id,
            books = books,
            hasNextPage = !parsed.next.isNullOrBlank(),
            nextPageUrl = parsed.next,
        )
    }

    private fun formatAuthor(raw: String): String {
        val parts = raw.split(",").map { it.trim() }
        return if (parts.size == 2 && parts[1].isNotEmpty()) "${parts[1]} ${parts[0]}" else raw.trim()
    }

    @Serializable
    private data class GutendexResponse(
        val count: Int = 0,
        val next: String? = null,
        val results: List<GutendexBook> = emptyList(),
    )

    @Serializable
    private data class GutendexBook(
        val id: Int,
        val title: String = "Untitled",
        val authors: List<GutendexAuthor> = emptyList(),
        val subjects: List<String> = emptyList(),
        val summaries: List<String> = emptyList(),
        val languages: List<String> = emptyList(),
        @SerialName("download_count") val downloadCount: Int = 0,
        val formats: Map<String, String> = emptyMap(),
    )

    @Serializable
    private data class GutendexAuthor(
        val name: String = "Unknown Author",
    )
}
