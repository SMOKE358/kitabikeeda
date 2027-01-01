package com.kitabikeeda.app.model

import kotlinx.serialization.Serializable

enum class SourceType(val label: String) {
    GUTENDEX("Gutendex API"),
    OPEN_LIBRARY("Open Library"),
    INTERNET_ARCHIVE("Internet Archive"),
    STANDARD_EBOOKS("Standard Ebooks"),
    OPDS("OPDS / Atom Feed"),
    CUSTOM_JSON("Custom JSON API"),
}

@Serializable
data class SourceConfig(
    val id: String,
    val name: String,
    val description: String,
    val baseUrl: String,
    val type: SourceType,
    val language: String = "en",
    val isEnabled: Boolean = true,
    val isBuiltIn: Boolean = false,
    val supportsSearch: Boolean = true,
    val badge: String = "Open Catalog",
)

@Serializable
data class ExtensionManifest(
    val name: String = "Custom Source Repository",
    val description: String = "",
    val sources: List<ExtensionSourceEntry> = emptyList(),
)

@Serializable
data class ExtensionSourceEntry(
    val id: String,
    val name: String,
    val description: String = "",
    val baseUrl: String,
    val type: String = "OPDS", // OPDS | GUTENDEX | OPEN_LIBRARY | INTERNET_ARCHIVE
    val language: String = "en",
    val badge: String = "Extension",
)

data class SourcePage(
    val sourceId: String,
    val books: List<Book>,
    val hasNextPage: Boolean = false,
    val nextPageUrl: String? = null,
)

data class GlobalSearchSection(
    val source: SourceConfig,
    val books: List<Book>,
    val error: String? = null,
    val isLoading: Boolean = false,
)
