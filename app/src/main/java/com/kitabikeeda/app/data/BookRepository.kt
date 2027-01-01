package com.kitabikeeda.app.data

import android.content.Context
import com.kitabikeeda.app.data.download.BookDownloader
import com.kitabikeeda.app.data.local.BookmarkEntity
import com.kitabikeeda.app.data.local.CollectionEntity
import com.kitabikeeda.app.data.local.KitabikeedaDb
import com.kitabikeeda.app.data.local.LibraryBookEntity
import com.kitabikeeda.app.data.local.ReaderPrefs
import com.kitabikeeda.app.data.local.SourceConfigEntity
import com.kitabikeeda.app.data.reader.EpubParser
import com.kitabikeeda.app.data.reader.TextParser
import com.kitabikeeda.app.data.remote.BookSource
import com.kitabikeeda.app.data.remote.BuiltInSources
import com.kitabikeeda.app.data.remote.ExtensionManifestParser
import com.kitabikeeda.app.data.remote.HttpClient
import com.kitabikeeda.app.model.Book
import com.kitabikeeda.app.model.BookFormat
import com.kitabikeeda.app.model.Bookmark
import com.kitabikeeda.app.model.DownloadOption
import com.kitabikeeda.app.model.DownloadState
import com.kitabikeeda.app.model.LibraryBook
import com.kitabikeeda.app.model.ParsedBook
import com.kitabikeeda.app.model.ReaderSettings
import com.kitabikeeda.app.model.ShelfStatus
import com.kitabikeeda.app.model.SourceConfig
import com.kitabikeeda.app.model.SourcePage
import com.kitabikeeda.app.model.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class BookRepository(context: Context) {

    private val db = KitabikeedaDb.getInstance(context)
    private val libraryDao = db.libraryDao()
    private val bookmarkDao = db.bookmarkDao()
    private val sourceDao = db.sourceDao()
    private val collectionDao = db.collectionDao()
    private val downloader = BookDownloader(context)
    val readerPrefs = ReaderPrefs(context)

    private val json = Json { ignoreUnknownKeys = true }

    val libraryBooks: Flow<List<LibraryBook>> = libraryDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val sources: Flow<List<SourceConfig>> = sourceDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val collections: Flow<List<String>> = collectionDao.observeAll().map { list ->
        list.map { it.name }
    }

    val downloadStates: StateFlow<Map<String, DownloadState>> = downloader.states
    val readerSettings: StateFlow<ReaderSettings> = readerPrefs.settings

    suspend fun ensureDefaultsSeeded() = withContext(Dispatchers.IO) {
        val entities = BuiltInSources.defaults.mapIndexed { idx, src ->
            SourceConfigEntity.fromDomain(src, sortOrder = idx)
        }
        sourceDao.insertIgnore(entities)
        listOf("Favorites", "Classics", "Philosophy", "Sci-Fi").forEach { name ->
            collectionDao.insert(CollectionEntity(name))
        }
    }

    fun observeLibraryBook(bookId: String): Flow<LibraryBook?> =
        libraryDao.observeById(bookId).map { it?.toDomain() }

    fun observeBookmarks(bookId: String): Flow<List<Bookmark>> =
        bookmarkDao.observeForBook(bookId).map { list -> list.map { it.toDomain() } }

    suspend fun getPopular(source: SourceConfig, pageUrl: String? = null): Result<SourcePage> =
        runCatching { createSource(source).getPopular(pageUrl) }

    suspend fun searchSource(source: SourceConfig, query: String, pageUrl: String? = null): Result<SourcePage> =
        runCatching { createSource(source).search(query, pageUrl) }

    suspend fun enrichBook(book: Book): Book = withContext(Dispatchers.IO) {
        val cfg = sourceDao.getById(book.sourceId)?.toDomain() ?: return@withContext book
        runCatching { createSource(cfg).enrichBook(book) }.getOrDefault(book)
    }

    suspend fun setShelfStatus(book: Book, status: ShelfStatus) = withContext(Dispatchers.IO) {
        val existing = libraryDao.getById(book.id)
        if (status == ShelfStatus.NONE) {
            if (existing != null) {
                downloader.deleteFile(existing.localFilePath)
                libraryDao.deleteById(book.id)
            }
            return@withContext
        }
        if (existing != null) {
            libraryDao.updateShelfStatus(book.id, status.name)
        } else {
            val local = downloader.existingFormatPath(book.id)
            libraryDao.upsert(
                LibraryBookEntity.fromBook(
                    book = book,
                    shelfStatus = status,
                    localFilePath = local?.first,
                    localFormat = local?.second,
                )
            )
        }
    }

    suspend fun toggleCollection(book: Book, collectionName: String) = withContext(Dispatchers.IO) {
        val existing = libraryDao.getById(book.id)
        val currentCollections = existing?.toDomain()?.collections?.toMutableSet() ?: mutableSetOf()
        if (!currentCollections.add(collectionName)) {
            currentCollections.remove(collectionName)
        }
        if (existing == null) {
            libraryDao.upsert(
                LibraryBookEntity.fromBook(
                    book = book,
                    shelfStatus = ShelfStatus.WANT_TO_READ,
                    collections = currentCollections.sorted(),
                )
            )
        } else {
            libraryDao.updateCollections(book.id, json.encodeToString(currentCollections.sorted()))
        }
    }

    suspend fun createCollection(name: String) = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.isNotBlank()) {
            collectionDao.insert(CollectionEntity(trimmed))
        }
    }

    suspend fun deleteCollection(name: String) = withContext(Dispatchers.IO) {
        collectionDao.delete(name)
    }

    suspend fun downloadBook(book: Book, option: DownloadOption): Result<File> = withContext(Dispatchers.IO) {
        // Ensure book exists in library so download is tracked across sessions
        val existing = libraryDao.getById(book.id)
        if (existing == null) {
            libraryDao.upsert(LibraryBookEntity.fromBook(book, shelfStatus = ShelfStatus.WANT_TO_READ))
        }
        val result = downloader.download(book.id, option)
        result.onSuccess { file ->
            libraryDao.updateLocalFile(book.id, file.absolutePath, option.format.name)
        }
        result
    }

    suspend fun removeDownload(bookId: String) = withContext(Dispatchers.IO) {
        val existing = libraryDao.getById(bookId)
        downloader.deleteFile(existing?.localFilePath)
        libraryDao.updateLocalFile(bookId, null, null)
    }

    suspend fun openBookForReading(book: Book): Result<ParsedBook> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = libraryDao.getById(book.id)?.toDomain()
            val localPath = existing?.localFilePath ?: downloader.existingFormatPath(book.id)?.first
            val localFormat = existing?.localFormat ?: downloader.existingFormatPath(book.id)?.second

            val targetFile: File
            val targetFormat: BookFormat

            if (localPath != null && File(localPath).exists() &&
                (localFormat == BookFormat.EPUB || localFormat == BookFormat.TXT)
            ) {
                targetFile = File(localPath)
                targetFormat = localFormat
            } else {
                val option = book.downloads.firstOrNull { it.format == BookFormat.EPUB }
                    ?: book.downloads.firstOrNull { it.format == BookFormat.TXT }
                    ?: throw IllegalStateException("No downloadable EPUB or TXT format available for this title.")
                targetFile = downloadBook(book, option).getOrThrow()
                targetFormat = option.format
            }

            // Ensure marked as READING when opened for the first time
            val latest = libraryDao.getById(book.id)
            if (latest == null) {
                libraryDao.upsert(
                    LibraryBookEntity.fromBook(
                        book = book,
                        shelfStatus = ShelfStatus.READING,
                        localFilePath = targetFile.absolutePath,
                        localFormat = targetFormat,
                    )
                )
            } else if (latest.shelfStatus == ShelfStatus.WANT_TO_READ.name) {
                libraryDao.updateShelfStatus(book.id, ShelfStatus.READING.name)
            }

            when (targetFormat) {
                BookFormat.EPUB -> EpubParser.parseFile(targetFile, book.id, book.title, book.authorText)
                else -> TextParser.parseFile(targetFile, book.id, book.title, book.authorText)
            }
        }
    }

    suspend fun saveProgress(
        book: Book,
        chapterIndex: Int,
        totalChapters: Int,
        scrollRatio: Float,
    ) = withContext(Dispatchers.IO) {
        val safeTotal = totalChapters.coerceAtLeast(1)
        val overall = ((chapterIndex.toFloat() + scrollRatio.coerceIn(0f, 1f)) / safeTotal.toFloat())
            .coerceIn(0f, 1f)
        if (libraryDao.getById(book.id) == null) {
            libraryDao.upsert(
                LibraryBookEntity.fromBook(
                    book = book,
                    shelfStatus = ShelfStatus.READING,
                    lastReadAt = System.currentTimeMillis(),
                    currentChapterIndex = chapterIndex,
                    totalChapters = safeTotal,
                    chapterScrollRatio = scrollRatio,
                    overallProgress = overall,
                )
            )
        } else {
            libraryDao.updateProgress(
                bookId = book.id,
                chapterIndex = chapterIndex,
                totalChapters = safeTotal,
                scrollRatio = scrollRatio,
                overallProgress = overall,
                lastReadAt = System.currentTimeMillis(),
            )
            if (overall >= 0.99f) {
                libraryDao.updateShelfStatus(book.id, ShelfStatus.FINISHED.name)
            }
        }
    }

    suspend fun addBookmark(
        bookId: String,
        chapterIndex: Int,
        chapterTitle: String,
        scrollRatio: Float,
        snippet: String,
    ) = withContext(Dispatchers.IO) {
        bookmarkDao.insert(
            BookmarkEntity(
                bookId = bookId,
                chapterIndex = chapterIndex,
                chapterTitle = chapterTitle,
                scrollRatio = scrollRatio,
                snippet = snippet.take(160),
                createdAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteBookmark(bookmarkId: Long) = withContext(Dispatchers.IO) {
        bookmarkDao.deleteById(bookmarkId)
    }

    suspend fun setSourceEnabled(sourceId: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        sourceDao.setEnabled(sourceId, enabled)
    }

    suspend fun addCustomSource(
        name: String,
        url: String,
        type: SourceType,
        description: String,
    ): Result<SourceConfig> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = url.trim()
            require(cleanUrl.startsWith("https://")) { "Source URL must start with https://" }
            val cleanName = name.trim()
            require(cleanName.isNotBlank()) { "Please enter a source name" }

            val config = SourceConfig(
                id = "custom_${cleanUrl.hashCode().toUInt().toString(16)}",
                name = cleanName,
                description = description.trim().ifBlank { "Custom ${type.label} source." },
                baseUrl = cleanUrl,
                type = type,
                language = "en",
                isEnabled = true,
                isBuiltIn = false,
                supportsSearch = true,
                badge = if (type == SourceType.OPDS) "OPDS" else "Custom",
            )
            sourceDao.upsert(SourceConfigEntity.fromDomain(config, sortOrder = 50))
            config
        }
    }

    suspend fun importExtensionManifestFromUrl(manifestUrl: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = manifestUrl.trim()
            require(cleanUrl.startsWith("https://")) { "Manifest URL must start with https://" }
            val raw = HttpClient.getString(cleanUrl, accept = "application/json")
            importExtensionManifestJson(raw).getOrThrow()
        }
    }

    suspend fun importExtensionManifestJson(rawJson: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val configs = ExtensionManifestParser.parse(rawJson)
            require(configs.isNotEmpty()) { "No valid HTTPS sources found in manifest JSON." }
            configs.forEachIndexed { idx, cfg ->
                sourceDao.upsert(SourceConfigEntity.fromDomain(cfg, sortOrder = 60 + idx))
            }
            configs.size
        }
    }

    suspend fun testSource(source: SourceConfig): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val page = createSource(source).getPopular()
            page.books.size
        }
    }

    suspend fun deleteCustomSource(sourceId: String) = withContext(Dispatchers.IO) {
        sourceDao.deleteCustom(sourceId)
    }

    fun getStorageUsedBytes(): Long = downloader.storageUsedBytes()

    suspend fun clearAllDownloads(): Int = withContext(Dispatchers.IO) {
        val count = downloader.clearAllDownloads()
        libraryDao.clearAllLocalFiles()
        count
    }

    private fun createSource(config: SourceConfig): BookSource = BuiltInSources.create(config)
}
