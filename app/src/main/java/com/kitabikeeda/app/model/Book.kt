package com.kitabikeeda.app.model

import kotlinx.serialization.Serializable

enum class ShelfStatus(val label: String) {
    NONE("Not in Library"),
    WANT_TO_READ("Want to Read"),
    READING("Reading"),
    FINISHED("Finished");

    companion object {
        fun fromName(name: String?): ShelfStatus =
            entries.firstOrNull { it.name == name } ?: NONE
    }
}

enum class BookFormat(val mimeType: String, val extension: String, val label: String) {
    EPUB("application/epub+zip", "epub", "EPUB"),
    TXT("text/plain", "txt", "TXT"),
    HTML("text/html", "html", "HTML"),
    PDF("application/pdf", "pdf", "PDF");

    companion object {
        fun fromName(name: String?): BookFormat =
            entries.firstOrNull { it.name == name } ?: EPUB
    }
}

@Serializable
data class DownloadOption(
    val format: BookFormat,
    val url: String,
    val label: String = format.label,
)

@Serializable
data class Book(
    val id: String,               // Unique key: "$sourceId:$externalId"
    val sourceId: String,
    val externalId: String,
    val title: String,
    val authors: List<String>,
    val description: String = "",
    val coverUrl: String? = null,
    val subjects: List<String> = emptyList(),
    val language: String = "en",
    val publishYear: Int? = null,
    val downloadCount: Int? = null,
    val webUrl: String? = null,
    val downloads: List<DownloadOption> = emptyList(),
    val isPublicDomain: Boolean = true,
) {
    val authorText: String
        get() = if (authors.isEmpty()) "Unknown Author" else authors.joinToString(", ")

    val bestDownload: DownloadOption?
        get() = downloads.firstOrNull { it.format == BookFormat.EPUB }
            ?: downloads.firstOrNull { it.format == BookFormat.TXT }
            ?: downloads.firstOrNull { it.format == BookFormat.HTML }
            ?: downloads.firstOrNull()

    val supportsBuiltInReader: Boolean
        get() = downloads.any { it.format == BookFormat.EPUB || it.format == BookFormat.TXT }
}

data class LibraryBook(
    val book: Book,
    val shelfStatus: ShelfStatus,
    val collections: List<String> = emptyList(),
    val addedAt: Long = System.currentTimeMillis(),
    val lastReadAt: Long? = null,
    val currentChapterIndex: Int = 0,
    val totalChapters: Int = 0,
    val chapterScrollRatio: Float = 0f,
    val overallProgress: Float = 0f,
    val localFilePath: String? = null,
    val localFormat: BookFormat? = null,
) {
    val isDownloaded: Boolean
        get() = !localFilePath.isNullOrBlank()
}

data class DownloadState(
    val bookId: String,
    val status: DownloadStatus,
    val progress: Float = 0f,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val localPath: String? = null,
    val format: BookFormat? = null,
    val error: String? = null,
)

enum class DownloadStatus {
    IDLE,
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
}
