package com.kitabikeeda.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kitabikeeda.app.model.SourceConfig
import com.kitabikeeda.app.model.SourceType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourcesScreen(
    sources: List<SourceConfig>,
    onToggleSource: (String, Boolean) -> Unit,
    onTestSource: (SourceConfig) -> Unit,
    onBrowseSource: (String) -> Unit,
    onDeleteSource: (String) -> Unit,
    onAddCustomSource: (name: String, url: String, type: SourceType, description: String) -> Unit,
    onImportRepoUrl: (String) -> Unit,
    onImportManifestJson: (String) -> Unit,
) {
    var showAddSheet by remember { mutableStateOf(false) }
    var inspectedSource by remember { mutableStateOf<SourceConfig?>(null) }

    val builtIn = remember(sources) { sources.filter { it.isBuiltIn } }
    val custom = remember(sources) { sources.filter { !it.isBuiltIn } }
    val activeCount = remember(sources) { sources.count { it.isEnabled } }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            windowInsets = WindowInsets(0, 0, 0, 0),
            title = {
                Column {
                    Text("Sources", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "$activeCount of ${sources.size} active",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            actions = {
                IconButton(onClick = { showAddSheet = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add source or repo",
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                SectionLabel("BUILT-IN CATALOGS")
                Spacer(Modifier.height(8.dp))
                GroupedSourceList(
                    items = builtIn,
                    onRowClick = { inspectedSource = it },
                    onToggle = onToggleSource,
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionLabel("CUSTOM & EXTENSIONS")
                    TextButton(
                        onClick = { showAddSheet = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
                Spacer(Modifier.height(4.dp))
                if (custom.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(18.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { showAddSheet = true },
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                "Add your own catalogs",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                "Plug in any public OPDS feed, Gutendex mirror, or JSON repository.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    GroupedSourceList(
                        items = custom,
                        onRowClick = { inspectedSource = it },
                        onToggle = onToggleSource,
                    )
                }
            }

            item {
                Text(
                    text = "Tap any source to test connectivity, view its URL, or browse it directly. Standard Ebooks opens in your browser for reading.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }

    inspectedSource?.let { source ->
        val latest = sources.firstOrNull { it.id == source.id } ?: source
        SourceDetailSheet(
            source = latest,
            onDismiss = { inspectedSource = null },
            onToggle = { onToggleSource(latest.id, it) },
            onTest = { onTestSource(latest) },
            onBrowse = {
                inspectedSource = null
                onBrowseSource(latest.id)
            },
            onDelete = if (!latest.isBuiltIn) {
                {
                    onDeleteSource(latest.id)
                    inspectedSource = null
                }
            } else null,
        )
    }

    if (showAddSheet) {
        AddOrImportSheet(
            onDismiss = { showAddSheet = false },
            onAddCustom = { name, url, type, desc ->
                onAddCustomSource(name, url, type, desc)
                showAddSheet = false
            },
            onImportUrl = { url ->
                onImportRepoUrl(url)
                showAddSheet = false
            },
            onImportJson = { json ->
                onImportManifestJson(json)
                showAddSheet = false
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun GroupedSourceList(
    items: List<SourceConfig>,
    onRowClick: (SourceConfig) -> Unit,
    onToggle: (String, Boolean) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, source ->
                SourceRow(
                    source = source,
                    onClick = { onRowClick(source) },
                    onToggle = { enabled -> onToggle(source.id, enabled) },
                )
                if (index < items.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 68.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceRow(
    source: SourceConfig,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    val icon = sourceIconFor(source.type)
    val tint = if (source.isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val container = if (source.isEnabled) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = source.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = source.badge,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.width(8.dp))

        Switch(
            checked = source.isEnabled,
            onCheckedChange = onToggle,
        )
    }
}

private fun sourceIconFor(type: SourceType): ImageVector = when (type) {
    SourceType.GUTENDEX -> Icons.AutoMirrored.Rounded.MenuBook
    SourceType.OPEN_LIBRARY -> Icons.Rounded.School
    SourceType.INTERNET_ARCHIVE -> Icons.Rounded.Public
    SourceType.STANDARD_EBOOKS -> Icons.Rounded.Language
    SourceType.OPDS -> Icons.Rounded.RssFeed
    SourceType.CUSTOM_JSON -> Icons.Rounded.RssFeed
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceDetailSheet(
    source: SourceConfig,
    onDismiss: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onTest: () -> Unit,
    onBrowse: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(source.name, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        source.badge,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Switch(checked = source.isEnabled, onCheckedChange = onToggle)
            }

            Text(
                source.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = source.baseUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(12.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onBrowse,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Browse")
                }
                OutlinedButton(
                    onClick = onTest,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Test")
                }
            }

            if (onDelete != null) {
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Remove custom source", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddOrImportSheet(
    onDismiss: () -> Unit,
    onAddCustom: (name: String, url: String, type: SourceType, description: String) -> Unit,
    onImportUrl: (String) -> Unit,
    onImportJson: (String) -> Unit,
) {
    var mode by remember { mutableStateOf(0) } // 0 = Add Feed, 1 = Repo URL, 2 = Paste JSON
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var description by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(SourceType.OPDS) }
    var jsonText by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Add Source", style = MaterialTheme.typography.headlineSmall)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mode == 0, onClick = { mode = 0 }, label = { Text("Single Feed") })
                FilterChip(selected = mode == 1, onClick = { mode = 1 }, label = { Text("Repo URL") })
                FilterChip(selected = mode == 2, onClick = { mode = 2 }, label = { Text("Paste JSON") })
            }

            when (mode) {
                0 -> {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name") },
                        placeholder = { Text("e.g., My OPDS Shelf") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("HTTPS URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = type == SourceType.OPDS, onClick = { type = SourceType.OPDS }, label = { Text("OPDS / Atom") })
                        FilterChip(selected = type == SourceType.GUTENDEX, onClick = { type = SourceType.GUTENDEX }, label = { Text("Gutendex JSON") })
                    }
                    Button(
                        onClick = { onAddCustom(name, url, type, description) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Add Source")
                    }
                }
                1 -> {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Manifest HTTPS URL") },
                        placeholder = { Text("https://example.com/kitabikeeda-repo.json") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { onImportUrl(url) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Import Repository")
                    }
                }
                else -> {
                    OutlinedTextField(
                        value = jsonText,
                        onValueChange = { jsonText = it },
                        label = { Text("Repository JSON") },
                        minLines = 4,
                        maxLines = 7,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { onImportJson(jsonText) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Import JSON")
                    }
                }
            }
        }
    }
}
