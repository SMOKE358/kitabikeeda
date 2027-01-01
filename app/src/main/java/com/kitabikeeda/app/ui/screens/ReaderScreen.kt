package com.kitabikeeda.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kitabikeeda.app.model.Bookmark
import com.kitabikeeda.app.model.ReaderFontFamily
import com.kitabikeeda.app.model.ReaderSettings
import com.kitabikeeda.app.model.ReaderTheme
import com.kitabikeeda.app.ui.components.EmptyStatePanel
import com.kitabikeeda.app.ui.viewmodel.ReaderUiState
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    state: ReaderUiState,
    settings: ReaderSettings,
    bookmarks: List<Bookmark>,
    onBack: () -> Unit,
    onSelectChapter: (Int) -> Unit,
    onSaveProgress: (chapterIndex: Int, scrollRatio: Float) -> Unit,
    onAddBookmark: (chapterIndex: Int, chapterTitle: String, scrollRatio: Float, snippet: String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onUpdateSettings: ((ReaderSettings) -> ReaderSettings) -> Unit,
) {
    val bgColor = Color(settings.theme.backgroundHex)
    val inkColor = Color(settings.theme.textHex)
    val mutedColor = Color(settings.theme.mutedHex)
    val accentColor = Color(settings.theme.accentHex)
    val chromeColor = Color(settings.theme.chromeHex)

    var showChrome by remember { mutableStateOf(true) }
    var showChaptersSheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showTypographySheet by remember { mutableStateOf(false) }

    val fontFamily = when (settings.fontFamily) {
        ReaderFontFamily.SERIF -> FontFamily.Serif
        ReaderFontFamily.SANS -> FontFamily.SansSerif
        ReaderFontFamily.MONO -> FontFamily.Monospace
    }

    val scrollState = rememberScrollState()
    val parsedBook = state.parsedBook
    val currentChapter = parsedBook?.chapters?.getOrNull(state.currentChapterIndex)

    // Restore scroll position when chapter or book finishes loading
    LaunchedEffect(parsedBook?.bookId, state.currentChapterIndex) {
        if (parsedBook != null && scrollState.maxValue > 0 && state.initialScrollRatio > 0f) {
            scrollState.scrollTo((state.initialScrollRatio * scrollState.maxValue).toInt())
        } else {
            scrollState.scrollTo(0)
        }
    }

    // Periodically persist scroll progress
    LaunchedEffect(scrollState.value, state.currentChapterIndex, parsedBook?.bookId) {
        if (parsedBook == null) return@LaunchedEffect
        delay(500)
        val ratio = if (scrollState.maxValue > 0) {
            (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
        } else 0f
        onSaveProgress(state.currentChapterIndex, ratio)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        when {
            state.isLoading -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = accentColor)
                    Spacer(Modifier.height(12.dp))
                    Text("Preparing your book...", color = inkColor)
                    Text(
                        "Downloading & parsing chapters",
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor,
                    )
                }
            }
            state.error != null || currentChapter == null -> {
                EmptyStatePanel(
                    icon = Icons.Rounded.ErrorOutline,
                    title = "Couldn't open reader",
                    subtitle = state.error ?: "No readable chapters found.",
                    actionLabel = "Go back",
                    onAction = onBack,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { showChrome = !showChrome }
                        .verticalScroll(scrollState)
                        .padding(
                            horizontal = settings.horizontalPaddingDp.dp,
                            vertical = 76.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy((settings.fontSizeSp * 0.7f).dp),
                ) {
                    Text(
                        text = currentChapter.title,
                        color = inkColor,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (settings.fontSizeSp + 6f).sp,
                        lineHeight = (settings.fontSizeSp + 12f).sp,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )

                    currentChapter.paragraphs.forEach { paragraph ->
                        Text(
                            text = paragraph,
                            color = inkColor,
                            fontFamily = fontFamily,
                            fontSize = settings.fontSizeSp.sp,
                            lineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp,
                            textAlign = if (settings.justifyText) TextAlign.Justify else TextAlign.Start,
                        )
                    }

                    Spacer(Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (state.currentChapterIndex > 0) {
                            OutlinedButton(onClick = { onSelectChapter(state.currentChapterIndex - 1) }) {
                                Text("Previous", color = inkColor)
                            }
                        } else Spacer(Modifier.width(1.dp))

                        if (state.currentChapterIndex < parsedBook.chapters.lastIndex) {
                            Button(onClick = { onSelectChapter(state.currentChapterIndex + 1) }) {
                                Text("Next Chapter")
                            }
                        }
                    }
                    Spacer(Modifier.height(28.dp))
                }

                // Subtle bottom progress readout when chrome is hidden
                if (!showChrome) {
                    val chapterRatio = if (scrollState.maxValue > 0) scrollState.value.toFloat() / scrollState.maxValue else 0f
                    val totalPct = (((state.currentChapterIndex + chapterRatio) / parsedBook.chapters.size.coerceAtLeast(1)) * 100).toInt()
                    Text(
                        text = "${state.currentChapterIndex + 1}/${parsedBook.chapters.size} · $totalPct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp),
                    )
                }
            }
        }

        // Top overlay bar
        AnimatedVisibility(
            visible = showChrome && parsedBook != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Surface(color = chromeColor.copy(alpha = 0.96f), shadowElevation = 4.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = inkColor)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = parsedBook?.title.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = inkColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = currentChapter?.title.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = {
                        val chapter = currentChapter ?: return@IconButton
                        val ratio = if (scrollState.maxValue > 0) scrollState.value.toFloat() / scrollState.maxValue else 0f
                        val snippet = chapter.paragraphs.firstOrNull().orEmpty()
                        onAddBookmark(chapter.index, chapter.title, ratio, snippet)
                    }) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Add bookmark", tint = accentColor)
                    }
                }
            }
        }

        // Bottom overlay bar
        AnimatedVisibility(
            visible = showChrome && parsedBook != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val totalChapters = parsedBook?.chapters?.size ?: 1
            Surface(color = chromeColor.copy(alpha = 0.96f), shadowElevation = 6.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { onSelectChapter(state.currentChapterIndex - 1) },
                            enabled = state.currentChapterIndex > 0,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous", tint = inkColor)
                        }
                        Slider(
                            value = state.currentChapterIndex.toFloat(),
                            onValueChange = { onSelectChapter(it.toInt()) },
                            valueRange = 0f..(totalChapters - 1).coerceAtLeast(1).toFloat(),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onSelectChapter(state.currentChapterIndex + 1) },
                            enabled = state.currentChapterIndex < totalChapters - 1,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next", tint = inkColor)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        IconButton(onClick = { showChaptersSheet = true }) {
                            Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, contentDescription = "Chapters", tint = inkColor)
                        }
                        IconButton(onClick = { showBookmarksSheet = true }) {
                            Icon(Icons.Rounded.Bookmarks, contentDescription = "Bookmarks", tint = inkColor)
                        }
                        IconButton(onClick = { showTypographySheet = true }) {
                            Icon(Icons.Rounded.TextFields, contentDescription = "Typography & theme", tint = inkColor)
                        }
                    }
                }
            }
        }
    }

    if (showChaptersSheet && parsedBook != null) {
        ModalBottomSheet(onDismissRequest = { showChaptersSheet = false }) {
            Text(
                "Chapters (${parsedBook.chapters.size})",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LazyColumn(
                contentPadding = PaddingValues(bottom = 28.dp),
                modifier = Modifier.height(380.dp),
            ) {
                items(parsedBook.chapters, key = { it.index }) { ch ->
                    val isCurrent = ch.index == state.currentChapterIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectChapter(ch.index)
                                showChaptersSheet = false
                            }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = ch.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${ch.wordCount} w",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    if (showBookmarksSheet) {
        ModalBottomSheet(onDismissRequest = { showBookmarksSheet = false }) {
            Text(
                "Bookmarks (${bookmarks.size})",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            if (bookmarks.isEmpty()) {
                Text(
                    "Tap the bookmark icon in the reader toolbar to save your spot.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.height(320.dp),
                ) {
                    items(bookmarks, key = { it.id }) { bm ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectChapter(bm.chapterIndex)
                                    showBookmarksSheet = false
                                }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bm.chapterTitle, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    bm.snippet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete bookmark")
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (showTypographySheet) {
        ModalBottomSheet(onDismissRequest = { showTypographySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Reading Preferences", style = MaterialTheme.typography.titleLarge)

                // Theme picker
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReaderTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = settings.theme == theme,
                            onClick = { onUpdateSettings { it.copy(theme = theme) } },
                            label = { Text(theme.label) },
                        )
                    }
                }

                // Font family
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReaderFontFamily.entries.forEach { fam ->
                        FilterChip(
                            selected = settings.fontFamily == fam,
                            onClick = { onUpdateSettings { it.copy(fontFamily = fam) } },
                            label = { Text(fam.label) },
                        )
                    }
                }

                // Font size
                Column {
                    Text("Font size: ${settings.fontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = settings.fontSizeSp,
                        onValueChange = { size -> onUpdateSettings { it.copy(fontSizeSp = size) } },
                        valueRange = 13f..28f,
                    )
                }

                // Line spacing
                Column {
                    Text(
                        "Line spacing: ${String.format("%.2f", settings.lineHeightMultiplier)}x",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Slider(
                        value = settings.lineHeightMultiplier,
                        onValueChange = { lh -> onUpdateSettings { it.copy(lineHeightMultiplier = lh) } },
                        valueRange = 1.25f..2.1f,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Justify paragraphs", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = settings.justifyText,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(justifyText = v) } },
                    )
                }
            }
        }
    }
}
