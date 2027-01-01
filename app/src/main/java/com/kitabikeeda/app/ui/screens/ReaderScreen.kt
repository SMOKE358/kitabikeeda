package com.kitabikeeda.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.ViewDay
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kitabikeeda.app.data.reader.PagePaginator
import com.kitabikeeda.app.model.Bookmark
import com.kitabikeeda.app.model.Chapter
import com.kitabikeeda.app.model.PageBlock
import com.kitabikeeda.app.model.ReaderFontFamily
import com.kitabikeeda.app.model.ReaderPage
import com.kitabikeeda.app.model.ReaderPageMode
import com.kitabikeeda.app.model.ReaderSettings
import com.kitabikeeda.app.model.ReaderTheme
import com.kitabikeeda.app.ui.components.EmptyStatePanel
import com.kitabikeeda.app.ui.viewmodel.ReaderUiState
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
fun ReaderScreen(
    state: ReaderUiState,
    settings: ReaderSettings,
    bookmarks: List<Bookmark>,
    onBack: () -> Unit,
    onSelectChapter: (chapterIndex: Int, targetScrollRatio: Float) -> Unit,
    onSaveProgress: (chapterIndex: Int, scrollRatio: Float) -> Unit,
    onAddBookmark: (chapterIndex: Int, chapterTitle: String, scrollRatio: Float, snippet: String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onUpdateSettings: ((ReaderSettings) -> ReaderSettings) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val bgColor = Color(settings.theme.backgroundHex)
    val inkColor = Color(settings.theme.textHex)
    val mutedColor = Color(settings.theme.mutedHex)
    val accentColor = Color(settings.theme.accentHex)
    val chromeColor = Color(settings.theme.chromeHex)
    val dividerColor = Color(settings.theme.dividerHex)

    var showChrome by remember { mutableStateOf(false) }
    var showChaptersSheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showTypographySheet by remember { mutableStateOf(false) }

    // Apply optional reading-lamp brightness override inside the reader only
    val activity = context as? Activity
    DisposableEffect(settings.brightnessOverride, activity) {
        val window = activity?.window
        val original = window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (window != null) {
            val lp = window.attributes
            lp.screenBrightness = settings.brightnessOverride
                ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window.attributes = lp
        }
        onDispose {
            if (window != null) {
                val lp = window.attributes
                lp.screenBrightness = original
                window.attributes = lp
            }
        }
    }

    val fontFamily = when (settings.fontFamily) {
        ReaderFontFamily.SERIF -> FontFamily.Serif
        ReaderFontFamily.SANS -> FontFamily.SansSerif
        ReaderFontFamily.MONO -> FontFamily.Monospace
    }

    val parsedBook = state.parsedBook
    val currentChapter = parsedBook?.chapters?.getOrNull(state.currentChapterIndex)
    val totalChapters = parsedBook?.chapters?.size ?: 1

    // Track current reading ratio & snippet for bookmarking / footer across either mode
    var liveRatio by remember(state.currentChapterIndex) { mutableStateOf(state.initialScrollRatio) }
    var livePageInfo by remember(state.currentChapterIndex) { mutableStateOf<Pair<Int, Int>?>(null) }
    var liveSnippet by remember(state.currentChapterIndex) { mutableStateOf("") }

    val overallProgress = ((state.currentChapterIndex + liveRatio) / totalChapters.coerceAtLeast(1))
        .coerceIn(0f, 1f)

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
                    Icon(
                        imageVector = Icons.Rounded.AutoStories,
                        contentDescription = null,
                        tint = accentColor.copy(alpha = 0.75f),
                        modifier = Modifier.size(38.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    CircularProgressIndicator(
                        color = accentColor,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = state.book?.title ?: "Opening book…",
                        color = inkColor,
                        fontFamily = FontFamily.Serif,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Setting type & preparing pages",
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor,
                    )
                }
            }

            state.error != null || currentChapter == null -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.ErrorOutline,
                        title = "Couldn't open reader",
                        subtitle = state.error ?: "No readable chapters were found.",
                    )
                    val webUrl = state.book?.webUrl
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onBack) {
                            Text("Go back", color = inkColor)
                        }
                        if (!webUrl.isNullOrBlank()) {
                            Button(onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)))
                                }
                            }) {
                                Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open on Web")
                            }
                        }
                    }
                }
            }

            else -> {
                val chapterRemainingMin = max(1, (currentChapter.readingMinutes * (1f - liveRatio)).roundToInt())

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                ) {
                    // Running header (quiet book-top margin)
                    if (settings.showRunningHeader) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = settings.horizontalPaddingDp.dp)
                                .padding(top = 10.dp, bottom = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = parsedBook.title.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Serif,
                                    letterSpacing = 1.4.sp,
                                    fontSize = 10.sp,
                                ),
                                color = mutedColor.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Spacer(Modifier.height(12.dp))
                    }

                    // Body reading viewport (Paged or Scroll)
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (settings.pageMode == ReaderPageMode.PAGED) {
                            PagedChapterContent(
                                chapter = currentChapter,
                                settings = settings,
                                fontFamily = fontFamily,
                                inkColor = inkColor,
                                mutedColor = mutedColor,
                                accentColor = accentColor,
                                dividerColor = dividerColor,
                                initialScrollRatio = state.initialScrollRatio,
                                canGoPreviousChapter = state.currentChapterIndex > 0,
                                canGoNextChapter = state.currentChapterIndex < parsedBook.chapters.lastIndex,
                                onToggleChrome = { showChrome = !showChrome },
                                onPreviousChapter = { onSelectChapter(state.currentChapterIndex - 1, 0.99f) },
                                onNextChapter = { onSelectChapter(state.currentChapterIndex + 1, 0f) },
                                onPageChanged = { pageIdx, totalPages, snippet ->
                                    val ratio = if (totalPages <= 1) 0f
                                    else pageIdx.toFloat() / (totalPages - 1).toFloat()
                                    liveRatio = ratio
                                    livePageInfo = (pageIdx + 1) to totalPages
                                    liveSnippet = snippet
                                    onSaveProgress(state.currentChapterIndex, ratio)
                                },
                                scope = scope,
                            )
                        } else {
                            ScrollChapterContent(
                                chapter = currentChapter,
                                settings = settings,
                                fontFamily = fontFamily,
                                inkColor = inkColor,
                                mutedColor = mutedColor,
                                accentColor = accentColor,
                                dividerColor = dividerColor,
                                initialScrollRatio = state.initialScrollRatio,
                                canGoPreviousChapter = state.currentChapterIndex > 0,
                                canGoNextChapter = state.currentChapterIndex < parsedBook.chapters.lastIndex,
                                onToggleChrome = { showChrome = !showChrome },
                                onPreviousChapter = { onSelectChapter(state.currentChapterIndex - 1, 0f) },
                                onNextChapter = { onSelectChapter(state.currentChapterIndex + 1, 0f) },
                                onProgressChanged = { ratio, snippet ->
                                    liveRatio = ratio
                                    livePageInfo = null
                                    liveSnippet = snippet
                                    onSaveProgress(state.currentChapterIndex, ratio)
                                },
                            )
                        }

                        // Subtle left-edge bound-book spine crease shadow
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(14.dp)
                                .align(Alignment.CenterStart)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Black.copy(
                                                alpha = if (settings.theme == ReaderTheme.NIGHT || settings.theme == ReaderTheme.DUSK) 0.28f else 0.055f
                                            ),
                                            Color.Transparent,
                                        )
                                    )
                                )
                        )
                    }

                    // Running footer (page number, delicate progress hairline, time left & %)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = settings.horizontalPaddingDp.dp)
                            .padding(top = 6.dp, bottom = 10.dp),
                    ) {
                        LinearProgressIndicator(
                            progress = { overallProgress },
                            color = accentColor.copy(alpha = 0.72f),
                            trackColor = dividerColor.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.5.dp)
                                .clip(RoundedCornerShape(1.dp)),
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = livePageInfo?.let { (cur, tot) -> "p. $cur of $tot" }
                                    ?: "Ch. ${state.currentChapterIndex + 1} of $totalChapters",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 11.sp,
                                ),
                                color = mutedColor,
                            )
                            Text(
                                text = "~$chapterRemainingMin min left · ${(overallProgress * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 11.sp,
                                ),
                                color = mutedColor,
                            )
                        }
                    }
                }
            }
        }

        // Top overlay chrome (slides in cleanly on center tap)
        AnimatedVisibility(
            visible = showChrome && parsedBook != null,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Surface(
                color = chromeColor.copy(alpha = 0.97f),
                shadowElevation = 4.dp,
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = inkColor,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = parsedBook?.title.orEmpty(),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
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
                            val snippet = liveSnippet.ifBlank { chapter.paragraphs.firstOrNull().orEmpty() }
                            onAddBookmark(chapter.index, chapter.title, liveRatio, snippet)
                        }) {
                            Icon(
                                Icons.Rounded.BookmarkAdd,
                                contentDescription = "Bookmark this page",
                                tint = accentColor,
                            )
                        }
                    }
                    HorizontalDivider(color = dividerColor.copy(alpha = 0.7f))
                }
            }
        }

        // Bottom overlay chrome
        AnimatedVisibility(
            visible = showChrome && parsedBook != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Surface(
                color = chromeColor.copy(alpha = 0.97f),
                shadowElevation = 8.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                ) {
                    HorizontalDivider(color = dividerColor.copy(alpha = 0.7f))
                    if (totalChapters > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { onSelectChapter(state.currentChapterIndex - 1, 0f) },
                                enabled = state.currentChapterIndex > 0,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Previous chapter",
                                    tint = if (state.currentChapterIndex > 0) inkColor else mutedColor.copy(alpha = 0.4f),
                                )
                            }
                            Slider(
                                value = state.currentChapterIndex.toFloat(),
                                onValueChange = { onSelectChapter(it.roundToInt(), 0f) },
                                valueRange = 0f..(totalChapters - 1).toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = accentColor,
                                    activeTrackColor = accentColor,
                                    inactiveTrackColor = dividerColor,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { onSelectChapter(state.currentChapterIndex + 1, 0f) },
                                enabled = state.currentChapterIndex < totalChapters - 1,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Next chapter",
                                    tint = if (state.currentChapterIndex < totalChapters - 1) inkColor else mutedColor.copy(alpha = 0.4f),
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ChromeAction(
                            icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                            label = "Contents",
                            tint = inkColor,
                            onClick = {
                                showChrome = false
                                showChaptersSheet = true
                            },
                        )
                        ChromeAction(
                            icon = Icons.Rounded.Bookmarks,
                            label = "Bookmarks",
                            tint = inkColor,
                            onClick = {
                                showChrome = false
                                showBookmarksSheet = true
                            },
                        )
                        ChromeAction(
                            icon = if (settings.pageMode == ReaderPageMode.PAGED) Icons.Rounded.AutoStories else Icons.Rounded.ViewDay,
                            label = if (settings.pageMode == ReaderPageMode.PAGED) "Paged" else "Scroll",
                            tint = inkColor,
                            onClick = {
                                onUpdateSettings {
                                    it.copy(
                                        pageMode = if (it.pageMode == ReaderPageMode.PAGED) ReaderPageMode.SCROLL
                                        else ReaderPageMode.PAGED
                                    )
                                }
                            },
                        )
                        ChromeAction(
                            icon = Icons.Rounded.TextFields,
                            label = "Aa",
                            tint = accentColor,
                            onClick = {
                                showChrome = false
                                showTypographySheet = true
                            },
                        )
                    }
                }
            }
        }
    }

    // --- Table of Contents Sheet ---
    if (showChaptersSheet && parsedBook != null) {
        ModalBottomSheet(
            onDismissRequest = { showChaptersSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    "Contents",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
                Text(
                    "${parsedBook.title} · ${parsedBook.chapters.size} chapters",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
                )
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(400.dp),
                ) {
                    items(parsedBook.chapters, key = { it.index }) { ch ->
                        val isCurrent = ch.index == state.currentChapterIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectChapter(ch.index, 0f)
                                    showChaptersSheet = false
                                }
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                }
                                Text(
                                    text = ch.title,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "${ch.readingMinutes} min",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        )
                    }
                }
            }
        }
    }

    // --- Bookmarks Sheet ---
    if (showBookmarksSheet) {
        ModalBottomSheet(onDismissRequest = { showBookmarksSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    "Bookmarks (${bookmarks.size})",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                )
                if (bookmarks.isEmpty()) {
                    Text(
                        "Tap the center of a page, then press the bookmark icon to keep your place.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp),
                    ) {
                        items(bookmarks, key = { it.id }) { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectChapter(bm.chapterIndex, bm.scrollRatio)
                                        showBookmarksSheet = false
                                    }
                                    .padding(horizontal = 24.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        bm.chapterTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
                                    )
                                    Text(
                                        bm.snippet,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Serif),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete bookmark")
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp))
                        }
                    }
                }
            }
        }
    }

    // --- Book Appearance (Aa) Sheet ---
    if (showTypographySheet) {
        ModalBottomSheet(
            onDismissRequest = { showTypographySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            AppearanceSheetContent(
                settings = settings,
                onUpdateSettings = onUpdateSettings,
            )
        }
    }
}

@Composable
private fun PagedChapterContent(
    chapter: Chapter,
    settings: ReaderSettings,
    fontFamily: FontFamily,
    inkColor: Color,
    mutedColor: Color,
    accentColor: Color,
    dividerColor: Color,
    initialScrollRatio: Float,
    canGoPreviousChapter: Boolean,
    canGoNextChapter: Boolean,
    onToggleChrome: () -> Unit,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onPageChanged: (pageIndex: Int, totalPages: Int, snippet: String) -> Unit,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    val widthFactor = when (settings.fontFamily) {
        ReaderFontFamily.SERIF -> 0.53f
        ReaderFontFamily.SANS -> 0.52f
        ReaderFontFamily.MONO -> 0.62f
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val innerWidthDp = (maxWidth.value - settings.horizontalPaddingDp * 2).coerceAtLeast(180f)
        val innerHeightDp = (maxHeight.value - 24f).coerceAtLeast(220f)

        val pages = remember(
            chapter.index,
            innerWidthDp.roundToInt(),
            innerHeightDp.roundToInt(),
            settings.fontSizeSp,
            settings.lineHeightMultiplier,
            settings.fontFamily,
        ) {
            val capacity = PagePaginator.estimateCapacity(
                contentWidthDp = innerWidthDp,
                contentHeightDp = innerHeightDp,
                fontSizeSp = settings.fontSizeSp,
                lineHeightMultiplier = settings.lineHeightMultiplier,
                fontWidthFactor = widthFactor,
            )
            PagePaginator.paginate(chapter, capacity)
        }

        val initialPage = remember(chapter.index, pages.size) {
            (initialScrollRatio * (pages.size - 1).coerceAtLeast(0))
                .roundToInt()
                .coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        }

        val pagerState = rememberPagerState(
            initialPage = initialPage,
            pageCount = { pages.size },
        )

        LaunchedEffect(chapter.index, pages.size) {
            val target = initialPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
            if (pagerState.currentPage != target) {
                pagerState.scrollToPage(target)
            }
        }

        LaunchedEffect(pagerState, chapter.index, pages) {
            snapshotFlow { pagerState.currentPage }
                .distinctUntilChanged()
                .collect { pageIdx ->
                    val page = pages.getOrNull(pageIdx)
                    val snippet = page?.blocks?.firstOrNull()?.text.orEmpty()
                    onPageChanged(pageIdx, pages.size, snippet)
                }
        }

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(pagerState, pages.size, canGoPreviousChapter, canGoNextChapter) {
                    detectTapGestures { offset ->
                        val w = size.width.toFloat()
                        when {
                            offset.x < w * 0.27f -> {
                                if (pagerState.currentPage > 0) {
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                } else if (canGoPreviousChapter) {
                                    onPreviousChapter()
                                }
                            }
                            offset.x > w * 0.73f -> {
                                if (pagerState.currentPage < pages.lastIndex) {
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                } else if (canGoNextChapter) {
                                    onNextChapter()
                                }
                            }
                            else -> onToggleChrome()
                        }
                    }
                },
        ) { pageIndex ->
            val page = pages[pageIndex]
            BookPageSheet(
                page = page,
                settings = settings,
                fontFamily = fontFamily,
                inkColor = inkColor,
                mutedColor = mutedColor,
                accentColor = accentColor,
                dividerColor = dividerColor,
                isLastPageOfChapter = pageIndex == pages.lastIndex,
                canGoNextChapter = canGoNextChapter,
                onNextChapter = onNextChapter,
            )
        }
    }
}

@Composable
private fun BookPageSheet(
    page: ReaderPage,
    settings: ReaderSettings,
    fontFamily: FontFamily,
    inkColor: Color,
    mutedColor: Color,
    accentColor: Color,
    dividerColor: Color,
    isLastPageOfChapter: Boolean,
    canGoNextChapter: Boolean,
    onNextChapter: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = settings.horizontalPaddingDp.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(if (settings.firstLineIndent) 6.dp else 12.dp),
    ) {
        if (page.isChapterStart) {
            ChapterOrnamentHeader(
                title = page.chapterTitle,
                inkColor = inkColor,
                accentColor = accentColor,
                dividerColor = dividerColor,
                fontFamily = fontFamily,
            )
        }

        page.blocks.forEach { block ->
            BookParagraph(
                block = block,
                settings = settings,
                fontFamily = fontFamily,
                inkColor = inkColor,
                accentColor = accentColor,
            )
        }

        if (isLastPageOfChapter) {
            Spacer(Modifier.weight(1f))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "·  ✦  ·",
                    color = mutedColor.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (canGoNextChapter) {
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = onNextChapter) {
                        Text(
                            text = "Turn to next chapter",
                            fontFamily = FontFamily.Serif,
                            color = accentColor,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(FlowPreview::class)
@Composable
private fun ScrollChapterContent(
    chapter: Chapter,
    settings: ReaderSettings,
    fontFamily: FontFamily,
    inkColor: Color,
    mutedColor: Color,
    accentColor: Color,
    dividerColor: Color,
    initialScrollRatio: Float,
    canGoPreviousChapter: Boolean,
    canGoNextChapter: Boolean,
    onToggleChrome: () -> Unit,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onProgressChanged: (ratio: Float, snippet: String) -> Unit,
) {
    val listState = rememberLazyListState()
    val paragraphCount = chapter.paragraphs.size

    LaunchedEffect(chapter.index) {
        val target = if (initialScrollRatio > 0f && paragraphCount > 0) {
            (initialScrollRatio * paragraphCount).toInt().coerceIn(0, paragraphCount - 1)
        } else 0
        listState.scrollToItem(target)
    }

    LaunchedEffect(chapter.index, paragraphCount) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .debounce(500)
            .collect { idx ->
                val ratio = if (paragraphCount <= 1) 0f
                else (idx.toFloat() / paragraphCount.toFloat()).coerceIn(0f, 1f)
                val snippet = chapter.paragraphs.getOrNull(idx).orEmpty()
                onProgressChanged(ratio, snippet)
            }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            horizontal = settings.horizontalPaddingDp.dp,
            vertical = 18.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(if (settings.firstLineIndent) 6.dp else 12.dp),
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onToggleChrome() },
    ) {
        item(key = "ornament_header") {
            ChapterOrnamentHeader(
                title = chapter.title,
                inkColor = inkColor,
                accentColor = accentColor,
                dividerColor = dividerColor,
                fontFamily = fontFamily,
            )
        }

        itemsIndexed(
            items = chapter.paragraphs,
            key = { idx, _ -> "${chapter.index}_$idx" },
        ) { idx, paragraph ->
            BookParagraph(
                block = PageBlock(
                    text = paragraph,
                    isFirstParagraphOfChapter = idx == 0,
                    isContinuation = false,
                ),
                settings = settings,
                fontFamily = fontFamily,
                inkColor = inkColor,
                accentColor = accentColor,
            )
        }

        item(key = "chapter_end") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("·  ✦  ·", color = mutedColor.copy(alpha = 0.7f))
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (canGoPreviousChapter) {
                        OutlinedButton(onClick = onPreviousChapter) {
                            Text("Previous", color = inkColor, fontFamily = FontFamily.Serif)
                        }
                    } else Spacer(Modifier.width(1.dp))
                    if (canGoNextChapter) {
                        Button(onClick = onNextChapter) {
                            Text("Next Chapter", fontFamily = FontFamily.Serif)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterOrnamentHeader(
    title: String,
    inkColor: Color,
    accentColor: Color,
    dividerColor: Color,
    fontFamily: FontFamily,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            color = inkColor,
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 22.sp,
            lineHeight = 29.sp,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(1.dp)
                    .background(dividerColor)
            )
            Text(
                text = "✦",
                color = accentColor.copy(alpha = 0.75f),
                fontSize = 11.sp,
            )
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(1.dp)
                    .background(dividerColor)
            )
        }
    }
}

@Composable
private fun BookParagraph(
    block: PageBlock,
    settings: ReaderSettings,
    fontFamily: FontFamily,
    inkColor: Color,
    accentColor: Color,
) {
    val useDropCap = settings.dropCap && block.isFirstParagraphOfChapter && block.text.length > 2
    val useIndent = settings.firstLineIndent && !block.isFirstParagraphOfChapter && !block.isContinuation

    val style = TextStyle(
        color = inkColor,
        fontFamily = fontFamily,
        fontSize = settings.fontSizeSp.sp,
        lineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp,
        textAlign = if (settings.justifyText) TextAlign.Justify else TextAlign.Start,
        textIndent = if (useIndent) TextIndent(firstLine = 22.sp) else TextIndent.None,
    )

    if (useDropCap) {
        val firstChar = block.text.first()
        val rest = block.text.substring(1)
        val annotated = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = accentColor,
                    fontSize = (settings.fontSizeSp * 1.95f).sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Serif,
                )
            ) {
                append(firstChar)
            }
            append(rest)
        }
        Text(text = annotated, style = style)
    } else {
        Text(text = block.text, style = style)
    }
}

@Composable
private fun ChromeAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@Composable
private fun AppearanceSheetContent(
    settings: ReaderSettings,
    onUpdateSettings: ((ReaderSettings) -> ReaderSettings) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text("Reading Style", style = MaterialTheme.typography.headlineSmall)

        // Tactile circular paper swatches
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ReaderTheme.entries.forEach { theme ->
                val selected = settings.theme == theme
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { onUpdateSettings { it.copy(theme = theme) } },
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(theme.backgroundHex))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) Color(theme.accentHex) else Color(theme.dividerHex),
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = theme.label,
                                tint = Color(theme.accentHex),
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Text(
                                "Aa",
                                color = Color(theme.textHex),
                                fontFamily = FontFamily.Serif,
                                fontSize = 13.sp,
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        theme.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Reading mode + font family
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ReaderPageMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.pageMode == mode,
                        onClick = { onUpdateSettings { it.copy(pageMode = mode) } },
                        label = { Text(mode.label) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ReaderFontFamily.entries.forEach { fam ->
                    FilterChip(
                        selected = settings.fontFamily == fam,
                        onClick = { onUpdateSettings { it.copy(fontFamily = fam) } },
                        label = { Text(fam.label) },
                    )
                }
            }
        }

        // Font size A- / slider / A+
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { onUpdateSettings { it.copy(fontSizeSp = (it.fontSizeSp - 1f).coerceAtLeast(13f)) } },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) { Text("A−", fontFamily = FontFamily.Serif) }
            Slider(
                value = settings.fontSizeSp,
                onValueChange = { s -> onUpdateSettings { it.copy(fontSizeSp = s) } },
                valueRange = 13f..28f,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = { onUpdateSettings { it.copy(fontSizeSp = (it.fontSizeSp + 1f).coerceAtMost(28f)) } },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) { Text("A+", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold) }
        }

        // Line spacing & margins
        Column {
            Text(
                "Line spacing · ${String.format("%.2f", settings.lineHeightMultiplier)}×",
                style = MaterialTheme.typography.labelLarge,
            )
            Slider(
                value = settings.lineHeightMultiplier,
                onValueChange = { lh -> onUpdateSettings { it.copy(lineHeightMultiplier = lh) } },
                valueRange = 1.25f..2.1f,
            )
        }

        Column {
            Text(
                "Margins · ${settings.horizontalPaddingDp} dp",
                style = MaterialTheme.typography.labelLarge,
            )
            Slider(
                value = settings.horizontalPaddingDp.toFloat(),
                onValueChange = { p -> onUpdateSettings { it.copy(horizontalPaddingDp = p.roundToInt()) } },
                valueRange = 14f..40f,
            )
        }

        // Reading lamp brightness
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Brightness6, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (settings.brightnessOverride == null) "Brightness · System"
                        else "Brightness · ${(settings.brightnessOverride * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                if (settings.brightnessOverride != null) {
                    TextButton(onClick = { onUpdateSettings { it.copy(brightnessOverride = null) } }) {
                        Text("Auto")
                    }
                }
            }
            Slider(
                value = settings.brightnessOverride ?: 0.5f,
                onValueChange = { b -> onUpdateSettings { it.copy(brightnessOverride = b.coerceIn(0.05f, 1f)) } },
                valueRange = 0.05f..1f,
            )
        }

        HorizontalDivider()

        // Classic book typography switches
        ToggleRow("Justified margins", settings.justifyText) { v ->
            onUpdateSettings { it.copy(justifyText = v) }
        }
        ToggleRow("First-line paragraph indent", settings.firstLineIndent) { v ->
            onUpdateSettings { it.copy(firstLineIndent = v) }
        }
        ToggleRow("Chapter drop cap", settings.dropCap) { v ->
            onUpdateSettings { it.copy(dropCap = v) }
        }
        ToggleRow("Running book header", settings.showRunningHeader) { v ->
            onUpdateSettings { it.copy(showRunningHeader = v) }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
