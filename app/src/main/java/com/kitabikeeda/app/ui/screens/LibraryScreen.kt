package com.kitabikeeda.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kitabikeeda.app.model.Book
import com.kitabikeeda.app.model.LibraryBook
import com.kitabikeeda.app.model.ShelfStatus
import com.kitabikeeda.app.ui.components.BookGridCard
import com.kitabikeeda.app.ui.components.EmptyStatePanel

private enum class LibraryFilter(val label: String) {
    ALL("All"),
    READING("Reading"),
    WANT_TO_READ("Want to Read"),
    FINISHED("Finished"),
    DOWNLOADED("Offline"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    libraryBooks: List<LibraryBook>,
    collections: List<String>,
    onBookClick: (Book) -> Unit,
    onCreateCollection: (String) -> Unit,
    onGoToBrowse: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedCollection by remember { mutableStateOf<String?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var filterQuery by remember { mutableStateOf("") }
    var showNewCollectionDialog by remember { mutableStateOf(false) }

    val filters = LibraryFilter.entries
    val activeFilter = filters[selectedTab]

    val filtered = remember(libraryBooks, activeFilter, selectedCollection, filterQuery) {
        libraryBooks.filter { item ->
            val tabMatch = when (activeFilter) {
                LibraryFilter.ALL -> true
                LibraryFilter.READING -> item.shelfStatus == ShelfStatus.READING
                LibraryFilter.WANT_TO_READ -> item.shelfStatus == ShelfStatus.WANT_TO_READ
                LibraryFilter.FINISHED -> item.shelfStatus == ShelfStatus.FINISHED
                LibraryFilter.DOWNLOADED -> item.isDownloaded
            }
            val collectionMatch = selectedCollection == null || item.collections.contains(selectedCollection)
            val queryMatch = filterQuery.isBlank() ||
                item.book.title.contains(filterQuery, ignoreCase = true) ||
                item.book.authorText.contains(filterQuery, ignoreCase = true)
            tabMatch && collectionMatch && queryMatch
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
            title = {
                if (showSearch) {
                    OutlinedTextField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        placeholder = { Text("Filter bookshelf...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Column {
                        Text("Kitabikeeda", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "${libraryBooks.size} book(s) on your shelf",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            actions = {
                IconButton(onClick = {
                    showSearch = !showSearch
                    if (!showSearch) filterQuery = ""
                }) {
                    Icon(
                        imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Filter library",
                    )
                }
                IconButton(onClick = { showNewCollectionDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "New collection")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
        )

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            edgePadding = 16.dp,
            divider = {},
        ) {
            filters.forEachIndexed { index, filter ->
                val count = when (filter) {
                    LibraryFilter.ALL -> libraryBooks.size
                    LibraryFilter.READING -> libraryBooks.count { it.shelfStatus == ShelfStatus.READING }
                    LibraryFilter.WANT_TO_READ -> libraryBooks.count { it.shelfStatus == ShelfStatus.WANT_TO_READ }
                    LibraryFilter.FINISHED -> libraryBooks.count { it.shelfStatus == ShelfStatus.FINISHED }
                    LibraryFilter.DOWNLOADED -> libraryBooks.count { it.isDownloaded }
                }
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text("${filter.label} ($count)", style = MaterialTheme.typography.labelLarge)
                    },
                )
            }
        }

        if (collections.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(
                        selected = selectedCollection == null,
                        onClick = { selectedCollection = null },
                        label = { Text("All shelves") },
                    )
                }
                items(collections) { name ->
                    FilterChip(
                        selected = selectedCollection == name,
                        onClick = { selectedCollection = if (selectedCollection == name) null else name },
                        label = { Text(name) },
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.Book,
                title = if (libraryBooks.isEmpty()) "Your bookshelf is waiting" else "No matching books",
                subtitle = if (libraryBooks.isEmpty()) {
                    "Search Project Gutenberg, Standard Ebooks, Open Library, and Internet Archive to add free reads."
                } else {
                    "Try switching shelf tabs or clearing the collection filter."
                },
                actionLabel = if (libraryBooks.isEmpty()) "Browse Free Books" else null,
                onAction = if (libraryBooks.isEmpty()) onGoToBrowse else null,
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(filtered, key = { it.book.id }) { item ->
                    val pct = if (item.overallProgress > 0f) "${(item.overallProgress * 100).toInt()}%" else null
                    BookGridCard(
                        book = item.book,
                        onClick = { onBookClick(item.book) },
                        progress = item.overallProgress,
                        isDownloaded = item.isDownloaded,
                        inLibrary = true,
                        badgeText = pct ?: item.localFormat?.label,
                    )
                }
            }
        }
    }

    if (showNewCollectionDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewCollectionDialog = false },
            title = { Text("New collection") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Shelf / collection name") },
                    placeholder = { Text("e.g., Weekend Reads") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) onCreateCollection(name)
                        showNewCollectionDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewCollectionDialog = false }) { Text("Cancel") }
            },
        )
    }
}
