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
        val resolvedBook = if (needsArchiveResolution(book)) enrichBook(book) else book
        val targetOption = resolvedBook.downloads.firstOrNull { it.format == option.format } ?: option

        val existing = libraryDao.getById(book.id)
        if (existing == null) {
            libraryDao.upsert(LibraryBookEntity.fromBook(resolvedBook, shelfStatus = ShelfStatus.WANT_TO_READ))
        }
        val result = downloader.download(book.id, targetOption)
        result.onSuccess { file ->
            libraryDao.updateLocalFile(book.id, file.absolutePath, targetOption.format.name)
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
            val candidatePath = existing?.localFilePath ?: downloader.existingFormatPath(book.id)?.first
            val candidateFormat = existing?.localFormat ?: downloader.existingFormatPath(book.id)?.second

            // 1. Try existing valid local copy first (self-heal if corrupt)
            if (candidatePath != null && candidateFormat != null &&
                (candidateFormat == BookFormat.EPUB || candidateFormat == BookFormat.TXT)
            ) {
                if (downloader.isValidLocalFile(candidatePath, candidateFormat)) {
                    val parsedLocal = runCatching {
                        parseLocalFile(File(candidatePath), candidateFormat, book)
                    }.getOrNull()
                    if (parsedLocal != null) {
                        ensureMarkedReading(book, File(candidatePath), candidateFormat)
                        return@runCatching parsedLocal
                    }
                }
                // Corrupt or unparseable cached file — remove so we fetch cleanly
                downloader.deleteFile(candidatePath)
                libraryDao.updateLocalFile(book.id, null, null)
            }

            // 2. Always resolve exact filenames for Open Library / Internet Archive before downloading
            val resolvedBook = if (needsArchiveResolution(book)) enrichBook(book) else book
            val readableOptions = buildList {
                resolvedBook.downloads.firstOrNull { it.format == BookFormat.EPUB }?.let(::add)
                resolvedBook.downloads.firstOrNull { it.format == BookFormat.TXT }?.let(::add)
            }

            if (readableOptions.isEmpty()) {
                throw IllegalStateException(
                    if (!resolvedBook.webUrl.isNullOrBlank())
                        "This title is only available to read on its website. Tap \"Open on Web\" below."
                    else
                        "No downloadable EPUB or Plain Text edition is available for this title."
                )
            }

            // 3. Try EPUB first, automatically falling back to Plain Text if needed
            var lastError: Throwable? = null
            for (option in readableOptions) {
                val downloadResult = downloadBook(resolvedBook, option)
                val file = downloadResult.getOrNull()
                if (file == null) {
                    lastError = downloadResult.exceptionOrNull()
                } else {
                    val parseResult = runCatching {
                        parseLocalFile(file, option.format, resolvedBook)
                    }
                    if (parseResult.isSuccess) {
                        ensureMarkedReading(resolvedBook, file, option.format)
                        return@runCatching parseResult.getOrThrow()
                    } else {
                        lastError = parseResult.exceptionOrNull()
                        downloader.deleteFile(file.absolutePath)
                        libraryDao.updateLocalFile(resolvedBook.id, null, null)
                    }
                }
            }

            throw lastError ?: IllegalStateException("Unable to open this book in the built-in reader.")
        }
    }

    private fun needsArchiveResolution(book: Book): Boolean {
        return book.downloads.any { it.url.contains("archive.org/download/") } &&
            book.downloads.size <= 2
    }

    private fun parseLocalFile(file: File, format: BookFormat, book: Book): ParsedBook = when (format) {
        BookFormat.EPUB -> EpubParser.parseFile(file, book.id, book.title, book.authorText)
        else -> TextParser.parseFile(file, book.id, book.title, book.authorText)
    }

    private suspend fun ensureMarkedReading(book: Book, file: File, format: BookFormat) {
        val latest = libraryDao.getById(book.id)
        if (latest == null) {
            libraryDao.upsert(
                LibraryBookEntity.fromBook(
                    book = book,
                    shelfStatus = ShelfStatus.READING,
                    localFilePath = file.absolutePath,
                    localFormat = format,
                )
            )
        } else {
            libraryDao.updateLocalFile(book.id, file.absolutePath, format.name)
            if (latest.shelfStatus == ShelfStatus.WANT_TO_READ.name) {
                libraryDao.updateShelfStatus(book.id, ShelfStatus.READING.name)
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
