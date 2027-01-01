package com.kitabikeeda.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.kitabikeeda.app.model.Book
import com.kitabikeeda.app.model.LibraryBook
import com.kitabikeeda.app.model.SourceConfig
import com.kitabikeeda.app.ui.components.BookGridCard
import com.kitabikeeda.app.ui.components.EmptyStatePanel
import com.kitabikeeda.app.ui.viewmodel.BrowseUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
    state: BrowseUiState,
    sources: List<SourceConfig>,
    libraryBooks: List<LibraryBook>,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onSelectSource: (String?) -> Unit,
    onLoadMore: () -> Unit,
    onBookClick: (Book) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val enabledSources = androidx.compose.runtime.remember(sources) { sources.filter { it.isEnabled } }
    val libraryMap = androidx.compose.runtime.remember(libraryBooks) { libraryBooks.associateBy { it.book.id } }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
            title = {
                Column {
                    Text("Browse", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${enabledSources.size} active open-access source(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )

        // Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        if (state.isGlobalMode) "Search all enabled sources..."
                        else "Search title, author, or subject..."
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = {
                            onQueryChange("")
                            if (!state.isGlobalMode) onSubmitSearch()
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    focusManager.clearFocus()
                    onSubmitSearch()
                }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSubmitSearch()
                },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 16.dp),
            ) {
                Text("Go")
            }
        }

        // Source Selector Chips (Aniyomi-style Global Search + Per-Source)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = state.isGlobalMode,
                    onClick = { onSelectSource(null) },
                    label = { Text("All Sources") },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.TravelExplore,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
            items(enabledSources, key = { it.id }) { source ->
                FilterChip(
                    selected = !state.isGlobalMode && state.selectedSourceId == source.id,
                    onClick = { onSelectSource(source.id) },
                    label = { Text(source.name) },
                )
            }
        }

        if (state.isGlobalMode) {
            GlobalSearchContent(
                state = state,
                libraryMap = libraryMap,
                onBookClick = onBookClick,
                onSeeSource = { sourceId -> onSelectSource(sourceId) },
            )
        } else {
            SingleSourceContent(
                state = state,
                libraryMap = libraryMap,
                onBookClick = onBookClick,
                onRetry = onSubmitSearch,
                onLoadMore = onLoadMore,
            )
        }
    }
}

@Composable
private fun SingleSourceContent(
    state: BrowseUiState,
    libraryMap: Map<String, LibraryBook>,
    onBookClick: (Book) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
) {
    when {
        state.isLoading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(10.dp))
                    Text("Fetching catalog...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        state.error != null && state.books.isEmpty() -> {
            EmptyStatePanel(
                icon = Icons.Rounded.Explore,
                title = "Nothing loaded",
                subtitle = state.error,
                actionLabel = "Retry",
                onAction = onRetry,
            )
        }
        else -> {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(state.books, key = { it.id }) { book ->
                    val lib = libraryMap[book.id]
                    val formatBadge = book.downloads.firstOrNull()?.format?.label
                    BookGridCard(
                        book = book,
                        onClick = { onBookClick(book) },
                        inLibrary = lib != null,
                        isDownloaded = lib?.isDownloaded == true,
                        badgeText = formatBadge,
                    )
                }
                if (state.nextPageUrl != null) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (state.isLoadingMore) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            } else {
                                OutlinedButton(onClick = onLoadMore) {
                                    Text("Load more books")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlobalSearchContent(
    state: BrowseUiState,
    libraryMap: Map<String, LibraryBook>,
    onBookClick: (Book) -> Unit,
    onSeeSource: (String) -> Unit,
) {
    if (state.globalSections.isEmpty() && !state.isLoading) {
        EmptyStatePanel(
            icon = Icons.Rounded.TravelExplore,
            title = "Global Search",
            subtitle = state.error ?: "Type a book title or author above and tap Go to search across every enabled source at once.",
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(state.globalSections, key = { it.source.id }) { section ->
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(section.source.name, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = section.source.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (section.books.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { onSeeSource(section.source.id) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text("See all", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                when {
                    section.isLoading -> {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Searching...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    section.error != null -> {
                        Text(
                            text = section.error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    section.books.isEmpty() -> {
                        Text(
                            text = "No results in this catalog.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    else -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(section.books.take(12), key = { it.id }) { book ->
                                val lib = libraryMap[book.id]
                                BookGridCard(
                                    book = book,
                                    onClick = { onBookClick(book) },
                                    inLibrary = lib != null,
                                    isDownloaded = lib?.isDownloaded == true,
                                    badgeText = book.downloads.firstOrNull()?.format?.label,
                                    modifier = Modifier.width(116.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
