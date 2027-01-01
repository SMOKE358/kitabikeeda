package com.kitabikeeda.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.kitabikeeda.app.model.Book
import com.kitabikeeda.app.model.BookFormat
import com.kitabikeeda.app.model.Bookmark
import com.kitabikeeda.app.model.DownloadOption
import com.kitabikeeda.app.model.LibraryBook
import com.kitabikeeda.app.model.ShelfStatus
import com.kitabikeeda.app.model.SourceConfig
import com.kitabikeeda.app.model.SourceType
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val entityJson = Json { ignoreUnknownKeys = true }

@Entity(tableName = "library_books")
data class LibraryBookEntity(
    @PrimaryKey val id: String,
    val sourceId: String,
    val externalId: String,
    val title: String,
    val authorsJson: String,
    val description: String,
    val coverUrl: String?,
    val subjectsJson: String,
    val language: String,
    val publishYear: Int?,
    val downloadCount: Int?,
    val webUrl: String?,
    val downloadsJson: String,
    val isPublicDomain: Boolean,
    val shelfStatus: String,
    val collectionsJson: String,
    val addedAt: Long,
    val lastReadAt: Long?,
    val currentChapterIndex: Int,
    val totalChapters: Int,
    val chapterScrollRatio: Float,
    val overallProgress: Float,
    val localFilePath: String?,
    val localFormat: String?,
) {
    fun toDomain(): LibraryBook {
        val authors = runCatching { entityJson.decodeFromString<List<String>>(authorsJson) }.getOrDefault(emptyList())
        val subjects = runCatching { entityJson.decodeFromString<List<String>>(subjectsJson) }.getOrDefault(emptyList())
        val downloads = runCatching { entityJson.decodeFromString<List<DownloadOption>>(downloadsJson) }.getOrDefault(emptyList())
        val collections = runCatching { entityJson.decodeFromString<List<String>>(collectionsJson) }.getOrDefault(emptyList())

        val book = Book(
            id = id,
            sourceId = sourceId,
            externalId = externalId,
            title = title,
            authors = authors,
            description = description,
            coverUrl = coverUrl,
            subjects = subjects,
            language = language,
            publishYear = publishYear,
            downloadCount = downloadCount,
            webUrl = webUrl,
            downloads = downloads,
            isPublicDomain = isPublicDomain,
        )
        return LibraryBook(
            book = book,
            shelfStatus = ShelfStatus.fromName(shelfStatus),
            collections = collections,
            addedAt = addedAt,
            lastReadAt = lastReadAt,
            currentChapterIndex = currentChapterIndex,
            totalChapters = totalChapters,
            chapterScrollRatio = chapterScrollRatio,
            overallProgress = overallProgress,
            localFilePath = localFilePath,
            localFormat = localFormat?.let { BookFormat.fromName(it) },
        )
    }

    companion object {
        fun fromBook(
            book: Book,
            shelfStatus: ShelfStatus = ShelfStatus.WANT_TO_READ,
            collections: List<String> = emptyList(),
            addedAt: Long = System.currentTimeMillis(),
            lastReadAt: Long? = null,
            currentChapterIndex: Int = 0,
            totalChapters: Int = 0,
            chapterScrollRatio: Float = 0f,
            overallProgress: Float = 0f,
            localFilePath: String? = null,
            localFormat: BookFormat? = null,
        ): LibraryBookEntity = LibraryBookEntity(
            id = book.id,
            sourceId = book.sourceId,
            externalId = book.externalId,
            title = book.title,
            authorsJson = entityJson.encodeToString(book.authors),
            description = book.description,
            coverUrl = book.coverUrl,
            subjectsJson = entityJson.encodeToString(book.subjects),
            language = book.language,
            publishYear = book.publishYear,
            downloadCount = book.downloadCount,
            webUrl = book.webUrl,
            downloadsJson = entityJson.encodeToString(book.downloads),
            isPublicDomain = book.isPublicDomain,
            shelfStatus = shelfStatus.name,
            collectionsJson = entityJson.encodeToString(collections),
            addedAt = addedAt,
            lastReadAt = lastReadAt,
            currentChapterIndex = currentChapterIndex,
            totalChapters = totalChapters,
            chapterScrollRatio = chapterScrollRatio,
            overallProgress = overallProgress,
            localFilePath = localFilePath,
            localFormat = localFormat?.name,
        )
    }
}

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: String,
    val chapterIndex: Int,
    val chapterTitle: String,
    val scrollRatio: Float,
    val snippet: String,
    val createdAt: Long,
) {
    fun toDomain(): Bookmark = Bookmark(
        id = id,
        bookId = bookId,
        chapterIndex = chapterIndex,
        chapterTitle = chapterTitle,
        scrollRatio = scrollRatio,
        snippet = snippet,
        createdAt = createdAt,
    )
}

@Entity(tableName = "sources")
data class SourceConfigEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val baseUrl: String,
    val type: String,
    val language: String,
    val isEnabled: Boolean,
    val isBuiltIn: Boolean,
    val supportsSearch: Boolean,
    val badge: String,
    val sortOrder: Int = 0,
) {
    fun toDomain(): SourceConfig = SourceConfig(
        id = id,
        name = name,
        description = description,
        baseUrl = baseUrl,
        type = SourceType.entries.firstOrNull { it.name == type } ?: SourceType.OPDS,
        language = language,
        isEnabled = isEnabled,
        isBuiltIn = isBuiltIn,
        supportsSearch = supportsSearch,
        badge = badge,
    )

    companion object {
        fun fromDomain(config: SourceConfig, sortOrder: Int = 0): SourceConfigEntity =
            SourceConfigEntity(
                id = config.id,
                name = config.name,
                description = config.description,
                baseUrl = config.baseUrl,
                type = config.type.name,
                language = config.language,
                isEnabled = config.isEnabled,
                isBuiltIn = config.isBuiltIn,
                supportsSearch = config.supportsSearch,
                badge = config.badge,
                sortOrder = sortOrder,
            )
    }
}

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)
