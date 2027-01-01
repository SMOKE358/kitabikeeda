package com.kitabikeeda.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kitabikeeda.app.model.Book
import com.kitabikeeda.app.model.DownloadOption
import com.kitabikeeda.app.model.DownloadState
import com.kitabikeeda.app.model.DownloadStatus
import com.kitabikeeda.app.model.LibraryBook
import com.kitabikeeda.app.model.ShelfStatus
import com.kitabikeeda.app.ui.components.BookCoverArt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookDetailScreen(
    book: Book,
    libraryBook: LibraryBook?,
    collections: List<String>,
    downloadState: DownloadState?,
    isEnriching: Boolean,
    onBack: () -> Unit,
    onReadClick: () -> Unit,
    onSetShelfStatus: (ShelfStatus) -> Unit,
    onToggleCollection: (String) -> Unit,
    onDownload: (DownloadOption) -> Unit,
    onRemoveDownload: () -> Unit,
) {
    val context = LocalContext.current
    val currentStatus = libraryBook?.shelfStatus ?: ShelfStatus.NONE
    val isDownloading = downloadState?.status == DownloadStatus.DOWNLOADING

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            windowInsets = WindowInsets(0, 0, 0, 0),
            title = { Text("Book Details", style = MaterialTheme.typography.titleLarge) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                if (!book.webUrl.isNullOrBlank()) {
                    IconButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(book.webUrl)))
                        }
                    }) {
                        Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open source page")
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header: Cover + metadata
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                BookCoverArt(
                    book = book,
                    modifier = Modifier
                        .width(126.dp)
                        .aspectRatio(0.68f),
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(book.title, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        book.authorText,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = if (book.isPublicDomain) "Free / Public Domain" else "Open Catalog",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                        book.publishYear?.let { year ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = year.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                    if (libraryBook?.isDownloaded == true) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Saved Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                    book.downloadCount?.takeIf { it > 0 }?.let { count ->
                        Text(
                            "$count downloads",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (isEnriching) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Checking formats...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Primary Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        if (book.supportsBuiltInReader || libraryBook?.isDownloaded == true) {
                            onReadClick()
                        } else if (!book.webUrl.isNullOrBlank()) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(book.webUrl)))
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 14.dp),
                ) {
                    Icon(
                        imageVector = if (book.supportsBuiltInReader || libraryBook?.isDownloaded == true) {
                            Icons.AutoMirrored.Rounded.MenuBook
                        } else {
                            Icons.Rounded.OpenInBrowser
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            libraryBook != null && libraryBook.overallProgress > 0f ->
                                "Continue (${(libraryBook.overallProgress * 100).toInt()}%)"
                            book.supportsBuiltInReader || libraryBook?.isDownloaded == true -> "Read Now"
                            else -> "Open on Web"
                        }
                    )
                }

                if (libraryBook?.isDownloaded == true) {
                    OutlinedButton(
                        onClick = onRemoveDownload,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete offline copy", modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (isDownloading) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { downloadState?.progress ?: 0f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val pct = ((downloadState?.progress ?: 0f) * 100).toInt()
                    Text(
                        "Downloading offline copy... $pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Bookshelf Status
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Bookshelf", style = MaterialTheme.typography.titleLarge)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(ShelfStatus.WANT_TO_READ, ShelfStatus.READING, ShelfStatus.FINISHED).forEach { status ->
                        FilterChip(
                            selected = currentStatus == status,
                            onClick = { onSetShelfStatus(status) },
                            label = { Text(status.label) },
                        )
                    }
                    if (currentStatus != ShelfStatus.NONE) {
                        TextButton(onClick = { onSetShelfStatus(ShelfStatus.NONE) }) {
                            Text("Remove", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Collections
            if (collections.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Collections", style = MaterialTheme.typography.titleLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        collections.forEach { name ->
                            FilterChip(
                                selected = libraryBook?.collections?.contains(name) == true,
                                onClick = { onToggleCollection(name) },
                                label = { Text(name) },
                            )
                        }
                    }
                }
            }

            // Offline Downloads
            val downloadableOptions = book.downloads.filter { it.format != com.kitabikeeda.app.model.BookFormat.HTML }
            if (downloadableOptions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Offline Downloads", style = MaterialTheme.typography.titleLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        downloadableOptions.forEach { option ->
                            OutlinedButton(
                                onClick = { onDownload(option) },
                                enabled = !isDownloading,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(option.label)
                            }
                        }
                    }
                }
            }

            // Synopsis
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("About this book", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = book.description.ifBlank { "No synopsis provided by this catalog." },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Subjects
            if (book.subjects.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Subjects", style = MaterialTheme.typography.titleLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        book.subjects.forEach { subject ->
                            SuggestionChip(onClick = {}, label = { Text(subject, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
