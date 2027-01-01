package com.kitabikeeda.app.data.remote

import com.kitabikeeda.app.model.Book
import com.kitabikeeda.app.model.ExtensionManifest
import com.kitabikeeda.app.model.SourceConfig
import com.kitabikeeda.app.model.SourcePage
import com.kitabikeeda.app.model.SourceType
import kotlinx.serialization.json.Json

/**
 * Aniyomi-inspired pluggable book catalog interface.
 * Every built-in or user-installed extension implements this contract.
 */
interface BookSource {
    val config: SourceConfig
    suspend fun getPopular(pageUrl: String? = null): SourcePage
    suspend fun search(query: String, pageUrl: String? = null): SourcePage
    suspend fun enrichBook(book: Book): Book = book
}

object BuiltInSources {
    const val ID_GUTENDEX = "gutendex"
    const val ID_OPEN_LIBRARY = "open_library"
    const val ID_INTERNET_ARCHIVE = "internet_archive"
    const val ID_STANDARD_EBOOKS = "standard_ebooks"
    const val ID_GUTENBERG_OPDS = "gutenberg_opds"

    val defaults: List<SourceConfig> = listOf(
        SourceConfig(
            id = ID_GUTENDEX,
            name = "Project Gutenberg",
            description = "70,000+ free public-domain classics via the Gutendex JSON API (EPUB, TXT, HTML).",
            baseUrl = "https://gutendex.com/books/",
            type = SourceType.GUTENDEX,
            language = "en",
            isEnabled = true,
            isBuiltIn = true,
            supportsSearch = true,
            badge = "EPUB + TXT",
        ),
        SourceConfig(
            id = ID_STANDARD_EBOOKS,
            name = "Standard Ebooks",
            description = "Carefully formatted, proofread public-domain editions from the public Atom feed.",
            baseUrl = "https://standardebooks.org/feeds/atom/new-releases",
            type = SourceType.STANDARD_EBOOKS,
            language = "en",
            isEnabled = true,
            isBuiltIn = true,
            supportsSearch = true,
            badge = "Curated EPUB",
        ),
        SourceConfig(
            id = ID_OPEN_LIBRARY,
            name = "Open Library",
            description = "Internet Archive's open catalog with covers, metadata, and public-domain full text.",
            baseUrl = "https://openlibrary.org",
            type = SourceType.OPEN_LIBRARY,
            language = "en",
            isEnabled = true,
            isBuiltIn = true,
            supportsSearch = true,
            badge = "Metadata + IA",
        ),
        SourceConfig(
            id = ID_INTERNET_ARCHIVE,
            name = "Internet Archive",
            description = "Millions of public-domain scanned texts, historical books, and open downloads.",
            baseUrl = "https://archive.org",
            type = SourceType.INTERNET_ARCHIVE,
            language = "en",
            isEnabled = true,
            isBuiltIn = true,
            supportsSearch = true,
            badge = "Public Domain",
        ),
        SourceConfig(
            id = ID_GUTENBERG_OPDS,
            name = "Gutenberg OPDS Feed",
            description = "Built-in OPDS 1.2 Atom catalog demonstrating Kitabikeeda's live OPDS parser.",
            baseUrl = "https://www.gutenberg.org/ebooks/search.opds/?sort_order=downloads",
            type = SourceType.OPDS,
            language = "en",
            isEnabled = false,
            isBuiltIn = true,
            supportsSearch = true,
            badge = "OPDS 1.2",
        ),
    )

    fun create(config: SourceConfig): BookSource = when (config.type) {
        SourceType.GUTENDEX -> GutendexSource(config)
        SourceType.OPEN_LIBRARY -> OpenLibrarySource(config)
        SourceType.INTERNET_ARCHIVE -> InternetArchiveSource(config)
        SourceType.STANDARD_EBOOKS -> StandardEbooksSource(config)
        SourceType.OPDS -> OpdsSource(config)
        SourceType.CUSTOM_JSON -> GutendexSource(config)
    }
}

object ExtensionManifestParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(rawJson: String): List<SourceConfig> {
        val manifest = json.decodeFromString<ExtensionManifest>(rawJson)
        return manifest.sources.mapNotNull { entry ->
            val url = entry.baseUrl.trim()
            if (!url.startsWith("https://")) return@mapNotNull null
            val type = when (entry.type.trim().uppercase()) {
                "GUTENDEX", "CUSTOM_JSON" -> SourceType.GUTENDEX
                "OPEN_LIBRARY" -> SourceType.OPEN_LIBRARY
                "INTERNET_ARCHIVE" -> SourceType.INTERNET_ARCHIVE
                "STANDARD_EBOOKS" -> SourceType.STANDARD_EBOOKS
                else -> SourceType.OPDS
            }
            SourceConfig(
                id = entry.id.trim().ifBlank { "ext_${url.hashCode().toUInt()}" },
                name = entry.name.trim().ifBlank { "Custom Source" },
                description = entry.description.trim().ifBlank { "User-added ${type.label} catalog." },
                baseUrl = url,
                type = type,
                language = entry.language.ifBlank { "en" },
                isEnabled = true,
                isBuiltIn = false,
                supportsSearch = true,
                badge = entry.badge.ifBlank { type.label },
            )
        }
    }
}
