package com.kitabikeeda.app.data.remote

import com.kitabikeeda.app.model.Book
import com.kitabikeeda.app.model.BookFormat
import com.kitabikeeda.app.model.DownloadOption
import com.kitabikeeda.app.model.SourceConfig
import com.kitabikeeda.app.model.SourcePage
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import java.net.URLEncoder

class InternetArchiveSource(override val config: SourceConfig) : BookSource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun getPopular(pageUrl: String?): SourcePage {
        val q = "mediatype:texts AND licenseurl:*publicdomain* AND format:EPUB AND NOT collection:sheetmusic"
        return queryArchive(q, sort = "downloads desc")
    }

    override suspend fun search(query: String, pageUrl: String?): SourcePage {
        val clean = query.trim().replace("\"", "")
        val q = "mediatype:texts AND licenseurl:*publicdomain* AND ($clean)"
        return queryArchive(q, sort = "downloads desc")
    }

    private suspend fun queryArchive(luceneQuery: String, sort: String): SourcePage {
        val encodedQ = URLEncoder.encode(luceneQuery, "UTF-8")
        val encodedSort = URLEncoder.encode(sort, "UTF-8")
        val url = "${config.baseUrl}/advancedsearch.php?q=$encodedQ" +
            "&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=year&fl[]=downloads&fl[]=description&fl[]=subject" +
            "&sort[]=$encodedSort&rows=20&page=1&output=json"
        val raw = HttpClient.getString(url, accept = "application/json")
        val response = json.decodeFromString<IaSearchResponse>(raw)
        val books = response.response.docs.mapNotNull { doc ->
            val id = doc.identifier ?: return@mapNotNull null
            val title = asStringList(doc.title).firstOrNull() ?: id
            val creators = asStringList(doc.creator)
            val description = asStringList(doc.description).firstOrNull().orEmpty()
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "Public-domain item hosted on Internet Archive." }
            val subjects = asStringList(doc.subject).take(6)
            val year = asStringList(doc.year).firstOrNull()?.toIntOrNull()

            Book(
                id = "${config.id}:$id",
                sourceId = config.id,
                externalId = id,
                title = title,
                authors = creators,
                description = description,
                coverUrl = "https://archive.org/services/img/$id",
                subjects = subjects,
                language = "en",
                publishYear = year,
                downloadCount = doc.downloads,
                webUrl = "https://archive.org/details/$id",
                // Placeholder URL resolved to exact filenames via /metadata/{id} before downloading
                downloads = listOf(
                    DownloadOption(BookFormat.EPUB, "https://archive.org/download/$id/$id.epub", "EPUB"),
                ),
                isPublicDomain = true,
            )
        }
        return SourcePage(sourceId = config.id, books = books, hasNextPage = false)
    }

    override suspend fun enrichBook(book: Book): Book {
        val resolved = resolveDownloadOptions(book.externalId)
        return if (resolved.isNotEmpty()) book.copy(downloads = resolved) else book
    }

    private fun asStringList(element: JsonElement?): List<String> = when (element) {
        is JsonPrimitive -> listOf(element.content)
        is JsonArray -> element.mapNotNull { (it as? JsonPrimitive)?.content }
        else -> emptyList()
    }

    @Serializable
    private data class IaSearchResponse(val response: IaDocsContainer = IaDocsContainer())

    @Serializable
    private data class IaDocsContainer(val docs: List<IaDoc> = emptyList())

    @Serializable
    private data class IaDoc(
        val identifier: String? = null,
        val title: JsonElement? = null,
        val creator: JsonElement? = null,
        val year: JsonElement? = null,
        val downloads: Int? = null,
        val description: JsonElement? = null,
        val subject: JsonElement? = null,
    )

    @Serializable
    private data class IaMetadataResponse(val files: List<IaFile> = emptyList())

    @Serializable
    private data class IaFile(
        val name: String = "",
        val format: String = "",
    )

    companion object {
        private val metaJson = Json { ignoreUnknownKeys = true }

        suspend fun resolveDownloadOptions(identifier: String): List<DownloadOption> {
            return runCatching {
                val raw = HttpClient.getString("https://archive.org/metadata/$identifier", accept = "application/json")
                val meta = metaJson.decodeFromString<IaMetadataResponse>(raw)
                val out = mutableListOf<DownloadOption>()

                // Skip encrypted/LCP EPUBs which cannot be opened in an unencrypted reader
                meta.files.firstOrNull { file ->
                    val lower = file.name.lowercase()
                    val fmt = file.format.lowercase()
                    lower.endsWith(".epub") &&
                        !lower.contains("_encrypted") &&
                        !lower.contains("_lcp") &&
                        !fmt.contains("encrypted") &&
                        !fmt.contains("lcp")
                }?.let { file ->
                    out.add(
                        DownloadOption(
                            BookFormat.EPUB,
                            "https://archive.org/download/$identifier/${encodePathSegment(file.name)}",
                            "EPUB"
                        )
                    )
                }

                meta.files.firstOrNull { file ->
                    val lower = file.name.lowercase()
                    lower.endsWith("_djvu.txt") ||
                        (lower.endsWith(".txt") && !lower.contains("meta") && !lower.contains("archive_"))
                }?.let { file ->
                    out.add(
                        DownloadOption(
                            BookFormat.TXT,
                            "https://archive.org/download/$identifier/${encodePathSegment(file.name)}",
                            "Plain Text"
                        )
                    )
                }

                meta.files.firstOrNull { file ->
                    file.name.endsWith(".pdf", ignoreCase = true) && !file.name.contains("_encrypted")
                }?.let { file ->
                    out.add(
                        DownloadOption(
                            BookFormat.PDF,
                            "https://archive.org/download/$identifier/${encodePathSegment(file.name)}",
                            "PDF"
                        )
                    )
                }
                out
            }.getOrDefault(emptyList())
        }

        private fun encodePathSegment(name: String): String =
            name.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
    }
}
