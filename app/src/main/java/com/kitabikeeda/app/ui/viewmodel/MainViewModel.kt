package com.kitabikeeda.app.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kitabikeeda.app.KitabikeedaApp
import com.kitabikeeda.app.model.Book
import com.kitabikeeda.app.model.Bookmark
import com.kitabikeeda.app.model.DownloadOption
import com.kitabikeeda.app.model.DownloadState
import com.kitabikeeda.app.model.GlobalSearchSection
import com.kitabikeeda.app.model.LibraryBook
import com.kitabikeeda.app.model.ParsedBook
import com.kitabikeeda.app.model.ReaderSettings
import com.kitabikeeda.app.model.ShelfStatus
import com.kitabikeeda.app.model.SourceConfig
import com.kitabikeeda.app.model.SourceType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BrowseUiState(
    val selectedSourceId: String? = null, // null = Global search across all enabled sources
    val query: String = "",
    val isGlobalMode: Boolean = false,
    val isLoading: Boolean = false,
    val books: List<Book> = emptyList(),
    val nextPageUrl: String? = null,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val globalSections: List<GlobalSearchSection> = emptyList(),
)

data class ReaderUiState(
    val book: Book? = null,
    val parsedBook: ParsedBook? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val currentChapterIndex: Int = 0,
    val initialScrollRatio: Float = 0f,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = (application as KitabikeedaApp).repository

    val libraryBooks: StateFlow<List<LibraryBook>> = repo.libraryBooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sources: StateFlow<List<SourceConfig>> = repo.sources
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val collections: StateFlow<List<String>> = repo.collections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadStates: StateFlow<Map<String, DownloadState>> = repo.downloadStates
    val readerSettings: StateFlow<ReaderSettings> = repo.readerSettings

    private val _activeReaderBookId = MutableStateFlow<String?>(null)
    val readerBookmarks: StateFlow<List<Bookmark>> = _activeReaderBookId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList()) else repo.observeBookmarks(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _browseState = MutableStateFlow(BrowseUiState())
    val browseState: StateFlow<BrowseUiState> = _browseState.asStateFlow()

    private val _selectedBook = MutableStateFlow<Book?>(null)
    val selectedBook: StateFlow<Book?> = _selectedBook.asStateFlow()

    private val _selectedBookEnriching = MutableStateFlow(false)
    val selectedBookEnriching: StateFlow<Boolean> = _selectedBookEnriching.asStateFlow()

    private val _readerState = MutableStateFlow(ReaderUiState())
    val readerState: StateFlow<ReaderUiState> = _readerState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _storageBytes = MutableStateFlow(0L)
    val storageBytes: StateFlow<Long> = _storageBytes.asStateFlow()

    private var browseJob: Job? = null
    private var readerJob: Job? = null
    private var enrichJob: Job? = null

    init {
        viewModelScope.launch {
            repo.ensureDefaultsSeeded()
            refreshStorageStats()
            val list = repo.sources.first { it.isNotEmpty() }
            val first = list.firstOrNull { it.isEnabled } ?: list.first()
            _browseState.update { it.copy(selectedSourceId = first.id) }
            loadBrowseFeed(first, query = "")
        }
    }

    fun consumeMessage() {
        _snackbarMessage.value = null
    }

    // --- Browse & Global Search ---

    fun selectSource(sourceId: String?) {
        if (sourceId == null) {
            browseJob?.cancel()
            _browseState.update { it.copy(selectedSourceId = null, isGlobalMode = true, error = null) }
            val q = _browseState.value.query
            if (q.isNotBlank()) runGlobalSearch(q)
            return
        }
        val source = sources.value.firstOrNull { it.id == sourceId } ?: return
        _browseState.update { it.copy(selectedSourceId = sourceId, isGlobalMode = false, error = null) }
        loadBrowseFeed(source, _browseState.value.query)
    }

    fun openSourceInBrowse(sourceId: String) {
        val source = sources.value.firstOrNull { it.id == sourceId } ?: return
        _browseState.update { it.copy(selectedSourceId = sourceId, isGlobalMode = false, query = "", error = null) }
        loadBrowseFeed(source, query = "")
    }

    fun updateQuery(query: String) {
        _browseState.update { it.copy(query = query) }
    }

    fun submitSearch() {
        val state = _browseState.value
        val q = state.query.trim()
        if (state.isGlobalMode || state.selectedSourceId == null) {
            if (q.isBlank()) {
                val first = sources.value.firstOrNull { it.isEnabled } ?: return
                _browseState.update { it.copy(selectedSourceId = first.id, isGlobalMode = false) }
                loadBrowseFeed(first, "")
            } else {
                runGlobalSearch(q)
            }
        } else {
            val source = sources.value.firstOrNull { it.id == state.selectedSourceId } ?: return
            loadBrowseFeed(source, q)
        }
    }

    private fun loadBrowseFeed(source: SourceConfig, query: String) {
        browseJob?.cancel()
        browseJob = viewModelScope.launch {
            _browseState.update { it.copy(isLoading = true, error = null, books = emptyList(), nextPageUrl = null) }
            val result = if (query.isBlank()) {
                repo.getPopular(source)
            } else {
                repo.searchSource(source, query)
            }
            result.onSuccess { page ->
                _browseState.update {
                    it.copy(
                        isLoading = false,
                        books = page.books,
                        nextPageUrl = page.nextPageUrl,
                        error = if (page.books.isEmpty()) "No books found for \"$query\" in ${source.name}." else null,
                    )
                }
            }.onFailure { err ->
                _browseState.update {
                    it.copy(
                        isLoading = false,
                        error = err.message ?: "Couldn't load ${source.name}. Check your connection.",
                    )
                }
            }
        }
    }

    fun loadMoreBrowse() {
        val state = _browseState.value
        val nextUrl = state.nextPageUrl ?: return
        if (state.isLoadingMore || state.isGlobalMode) return
        val source = sources.value.firstOrNull { it.id == state.selectedSourceId } ?: return

        viewModelScope.launch {
            _browseState.update { it.copy(isLoadingMore = true) }
            val result = if (state.query.isBlank()) {
                repo.getPopular(source, nextUrl)
            } else {
                repo.searchSource(source, state.query, nextUrl)
            }
            result.onSuccess { page ->
                _browseState.update {
                    it.copy(
                        isLoadingMore = false,
                        books = (it.books + page.books).distinctBy { b -> b.id },
                        nextPageUrl = page.nextPageUrl,
                    )
                }
            }.onFailure {
                _browseState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun runGlobalSearch(query: String) {
        val enabled = sources.value.filter { it.isEnabled }
        if (enabled.isEmpty()) {
            _browseState.update {
                it.copy(
                    isGlobalMode = true,
                    isLoading = false,
                    globalSections = emptyList(),
                    error = "Enable at least one source in Sources to search.",
                )
            }
            return
        }
        browseJob?.cancel()
        browseJob = viewModelScope.launch {
            _browseState.update {
                it.copy(
                    isGlobalMode = true,
                    selectedSourceId = null,
                    isLoading = true,
                    error = null,
                    globalSections = enabled.map { s -> GlobalSearchSection(s, emptyList(), isLoading = true) },
                )
            }
            val results = enabled.map { src ->
                async {
                    val res = repo.searchSource(src, query)
                    res.fold(
                        onSuccess = { page -> GlobalSearchSection(src, page.books, isLoading = false) },
                        onFailure = { err -> GlobalSearchSection(src, emptyList(), error = err.message ?: "Request failed", isLoading = false) },
                    )
                }
            }.awaitAll()

            _browseState.update {
                it.copy(isLoading = false, globalSections = results)
            }
        }
    }

    // --- Detail & Library ---

    fun openBookDetail(book: Book) {
        enrichJob?.cancel()
        _selectedBook.value = book
        _selectedBookEnriching.value = true
        enrichJob = viewModelScope.launch {
            val enriched = repo.enrichBook(book)
            if (_selectedBook.value?.id == book.id) {
                _selectedBook.value = enriched
            }
            _selectedBookEnriching.value = false
        }
    }

    fun setShelfStatus(book: Book, status: ShelfStatus) {
        viewModelScope.launch {
            repo.setShelfStatus(book, status)
            _snackbarMessage.value = if (status == ShelfStatus.NONE) {
                "Removed from library"
            } else {
                "Moved to ${status.label}"
            }
            refreshStorageStats()
        }
    }

    fun toggleCollection(book: Book, name: String) {
        viewModelScope.launch {
            repo.toggleCollection(book, name)
        }
    }

    fun createCollection(name: String) {
        viewModelScope.launch {
            repo.createCollection(name)
            _snackbarMessage.value = "Collection \"$name\" created"
        }
    }

    fun downloadBook(book: Book, option: DownloadOption) {
        viewModelScope.launch {
            _snackbarMessage.value = "Downloading ${option.label}..."
            repo.downloadBook(book, option)
                .onSuccess {
                    _snackbarMessage.value = "Saved \"${book.title}\" for offline reading"
                    refreshStorageStats()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.message ?: "Download failed"
                }
        }
    }

    fun removeDownload(bookId: String) {
        viewModelScope.launch {
            repo.removeDownload(bookId)
            _snackbarMessage.value = "Offline copy removed"
            refreshStorageStats()
        }
    }

    // --- Reader ---

    fun openReader(book: Book, chapterIndex: Int? = null, scrollRatio: Float? = null) {
        readerJob?.cancel()
        _activeReaderBookId.value = book.id
        val libEntry = libraryBooks.value.firstOrNull { it.book.id == book.id }
        val startChapter = chapterIndex ?: libEntry?.currentChapterIndex ?: 0
        val startScroll = scrollRatio ?: libEntry?.chapterScrollRatio ?: 0f

        _readerState.value = ReaderUiState(
            book = book,
            isLoading = true,
            currentChapterIndex = startChapter,
            initialScrollRatio = startScroll,
        )

        readerJob = viewModelScope.launch {
            repo.openBookForReading(book)
                .onSuccess { parsed ->
                    val clampedChapter = startChapter.coerceIn(0, (parsed.chapters.size - 1).coerceAtLeast(0))
                    _readerState.value = ReaderUiState(
                        book = book,
                        parsedBook = parsed,
                        isLoading = false,
                        currentChapterIndex = clampedChapter,
                        initialScrollRatio = startScroll,
                    )
                    refreshStorageStats()
                }
                .onFailure { err ->
                    _readerState.value = ReaderUiState(
                        book = book,
                        isLoading = false,
                        error = err.message ?: "Unable to open this book in the built-in reader.",
                    )
                }
        }
    }

    fun setReaderChapter(index: Int, resetScroll: Boolean = true, targetScrollRatio: Float = 0f) {
        val parsed = _readerState.value.parsedBook ?: return
        val clamped = index.coerceIn(0, (parsed.chapters.size - 1).coerceAtLeast(0))
        _readerState.update {
            it.copy(
                currentChapterIndex = clamped,
                initialScrollRatio = if (resetScroll) targetScrollRatio.coerceIn(0f, 1f) else it.initialScrollRatio,
            )
        }
        val book = _readerState.value.book ?: return
        viewModelScope.launch {
            repo.saveProgress(book, clamped, parsed.chapters.size, targetScrollRatio.coerceIn(0f, 1f))
        }
    }

    fun saveReaderProgress(chapterIndex: Int, scrollRatio: Float) {
        val book = _readerState.value.book ?: return
        val total = _readerState.value.parsedBook?.chapters?.size ?: return
        viewModelScope.launch {
            repo.saveProgress(book, chapterIndex, total, scrollRatio)
        }
    }

    fun addBookmark(bookId: String, chapterIndex: Int, chapterTitle: String, scrollRatio: Float, snippet: String) {
        viewModelScope.launch {
            repo.addBookmark(bookId, chapterIndex, chapterTitle, scrollRatio, snippet)
            _snackbarMessage.value = "Bookmark saved"
        }
    }

    fun deleteBookmark(bookmarkId: Long) {
        viewModelScope.launch {
            repo.deleteBookmark(bookmarkId)
        }
    }

    fun updateReaderSettings(transform: (ReaderSettings) -> ReaderSettings) {
        repo.readerPrefs.update(transform)
    }

    // --- Sources & Extensions ---

    fun setSourceEnabled(sourceId: String, enabled: Boolean) {
        viewModelScope.launch {
            repo.setSourceEnabled(sourceId, enabled)
        }
    }

    fun addCustomSource(name: String, url: String, type: SourceType, description: String) {
        viewModelScope.launch {
            repo.addCustomSource(name, url, type, description)
                .onSuccess { _snackbarMessage.value = "Added \"${it.name}\"" }
                .onFailure { _snackbarMessage.value = it.message ?: "Failed to add source" }
        }
    }

    fun importExtensionRepoUrl(url: String) {
        viewModelScope.launch {
            repo.importExtensionManifestFromUrl(url)
                .onSuccess { count -> _snackbarMessage.value = "Imported $count source(s)" }
                .onFailure { _snackbarMessage.value = it.message ?: "Failed to import repository" }
        }
    }

    fun importExtensionManifestJson(rawJson: String) {
        viewModelScope.launch {
            repo.importExtensionManifestJson(rawJson)
                .onSuccess { count -> _snackbarMessage.value = "Imported $count source(s)" }
                .onFailure { _snackbarMessage.value = it.message ?: "Invalid extension JSON" }
        }
    }

    fun testSource(source: SourceConfig) {
        viewModelScope.launch {
            _snackbarMessage.value = "Checking ${source.name}..."
            repo.testSource(source)
                .onSuccess { count -> _snackbarMessage.value = "${source.name} is ready ($count titles)" }
                .onFailure { err -> _snackbarMessage.value = "${source.name}: ${err.message}" }
        }
    }

    fun deleteCustomSource(sourceId: String) {
        viewModelScope.launch {
            repo.deleteCustomSource(sourceId)
            _snackbarMessage.value = "Source removed"
        }
    }

    // --- Storage ---

    fun refreshStorageStats() {
        _storageBytes.value = repo.getStorageUsedBytes()
    }

    fun clearAllDownloads() {
        viewModelScope.launch {
            val removed = repo.clearAllDownloads()
            refreshStorageStats()
            _snackbarMessage.value = "Cleared $removed downloaded file(s)"
        }
    }
}
