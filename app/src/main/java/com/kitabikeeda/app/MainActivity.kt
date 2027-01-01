package com.kitabikeeda.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kitabikeeda.app.ui.navigation.NavRoutes
import com.kitabikeeda.app.ui.navigation.TopTab
import com.kitabikeeda.app.ui.screens.BookDetailScreen
import com.kitabikeeda.app.ui.screens.BrowseScreen
import com.kitabikeeda.app.ui.screens.LibraryScreen
import com.kitabikeeda.app.ui.screens.ReaderScreen
import com.kitabikeeda.app.ui.screens.SettingsScreen
import com.kitabikeeda.app.ui.screens.SourcesScreen
import com.kitabikeeda.app.ui.theme.KitabikeedaTheme
import com.kitabikeeda.app.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KitabikeedaTheme {
                KitabikeedaRoot()
            }
        }
    }
}

@Composable
private fun KitabikeedaRoot(vm: MainViewModel = viewModel()) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val libraryBooks by vm.libraryBooks.collectAsStateWithLifecycle()
    val sources by vm.sources.collectAsStateWithLifecycle()
    val collections by vm.collections.collectAsStateWithLifecycle()
    val browseState by vm.browseState.collectAsStateWithLifecycle()
    val selectedBook by vm.selectedBook.collectAsStateWithLifecycle()
    val isEnriching by vm.selectedBookEnriching.collectAsStateWithLifecycle()
    val downloadStates by vm.downloadStates.collectAsStateWithLifecycle()
    val readerState by vm.readerState.collectAsStateWithLifecycle()
    val readerBookmarks by vm.readerBookmarks.collectAsStateWithLifecycle()
    val readerSettings by vm.readerSettings.collectAsStateWithLifecycle()
    val storageBytes by vm.storageBytes.collectAsStateWithLifecycle()
    val message by vm.snackbarMessage.collectAsStateWithLifecycle()

    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(text)
        vm.consumeMessage()
    }

    val topRoutes = remember { TopTab.entries.map { it.route }.toSet() }
    val isReader = currentRoute == NavRoutes.READER
    val showBottomBar = currentRoute in topRoutes

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopTab.entries.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(TopTab.LIBRARY.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                )
                            },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopTab.LIBRARY.route,
            enterTransition = { fadeIn(animationSpec = tween(180)) },
            exitTransition = { fadeOut(animationSpec = tween(150)) },
            modifier = if (isReader) Modifier else Modifier.padding(innerPadding),
        ) {
            composable(TopTab.LIBRARY.route) {
                LibraryScreen(
                    libraryBooks = libraryBooks,
                    collections = collections,
                    onBookClick = { book ->
                        vm.openBookDetail(book)
                        navController.navigate(NavRoutes.DETAIL)
                    },
                    onContinueReading = { book ->
                        vm.openReader(book)
                        navController.navigate(NavRoutes.READER)
                    },
                    onCreateCollection = vm::createCollection,
                    onGoToBrowse = {
                        navController.navigate(TopTab.BROWSE.route) {
                            launchSingleTop = true
                        }
                    },
                )
            }

            composable(TopTab.BROWSE.route) {
                BrowseScreen(
                    state = browseState,
                    sources = sources,
                    libraryBooks = libraryBooks,
                    onQueryChange = vm::updateQuery,
                    onSubmitSearch = vm::submitSearch,
                    onSelectSource = vm::selectSource,
                    onLoadMore = vm::loadMoreBrowse,
                    onBookClick = { book ->
                        vm.openBookDetail(book)
                        navController.navigate(NavRoutes.DETAIL)
                    },
                )
            }

            composable(TopTab.SOURCES.route) {
                SourcesScreen(
                    sources = sources,
                    onToggleSource = vm::setSourceEnabled,
                    onTestSource = vm::testSource,
                    onBrowseSource = { sourceId ->
                        vm.openSourceInBrowse(sourceId)
                        navController.navigate(TopTab.BROWSE.route) {
                            popUpTo(TopTab.LIBRARY.route) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                    onDeleteSource = vm::deleteCustomSource,
                    onAddCustomSource = vm::addCustomSource,
                    onImportRepoUrl = vm::importExtensionRepoUrl,
                    onImportManifestJson = vm::importExtensionManifestJson,
                )
            }

            composable(TopTab.SETTINGS.route) {
                SettingsScreen(
                    readerSettings = readerSettings,
                    storageBytes = storageBytes,
                    activeSourcesCount = sources.count { it.isEnabled },
                    onUpdateReaderSettings = vm::updateReaderSettings,
                    onClearDownloads = vm::clearAllDownloads,
                )
            }

            composable(NavRoutes.DETAIL) {
                val book = selectedBook
                if (book != null) {
                    val libEntry = remember(libraryBooks, book.id) {
                        libraryBooks.firstOrNull { it.book.id == book.id }
                    }
                    BookDetailScreen(
                        book = book,
                        libraryBook = libEntry,
                        collections = collections,
                        downloadState = downloadStates[book.id],
                        isEnriching = isEnriching,
                        onBack = { navController.popBackStack() },
                        onReadClick = {
                            vm.openReader(book)
                            navController.navigate(NavRoutes.READER)
                        },
                        onSetShelfStatus = { status -> vm.setShelfStatus(book, status) },
                        onToggleCollection = { col -> vm.toggleCollection(book, col) },
                        onDownload = { opt -> vm.downloadBook(book, opt) },
                        onRemoveDownload = { vm.removeDownload(book.id) },
                    )
                }
            }

            composable(NavRoutes.READER) {
                ReaderScreen(
                    state = readerState,
                    settings = readerSettings,
                    bookmarks = readerBookmarks,
                    onBack = { navController.popBackStack() },
                    onSelectChapter = { idx, ratio -> vm.setReaderChapter(idx, targetScrollRatio = ratio) },
                    onSaveProgress = vm::saveReaderProgress,
                    onAddBookmark = { chIdx, chTitle, ratio, snippet ->
                        readerState.book?.let { b ->
                            vm.addBookmark(b.id, chIdx, chTitle, ratio, snippet)
                        }
                    },
                    onDeleteBookmark = vm::deleteBookmark,
                    onUpdateSettings = vm::updateReaderSettings,
                )
            }
        }
    }
}
