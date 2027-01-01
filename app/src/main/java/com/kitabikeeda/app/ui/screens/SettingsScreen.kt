package com.kitabikeeda.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kitabikeeda.app.model.ReaderFontFamily
import com.kitabikeeda.app.model.ReaderPageMode
import com.kitabikeeda.app.model.ReaderSettings
import com.kitabikeeda.app.model.ReaderTheme
import com.kitabikeeda.app.ui.components.formatBytes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    readerSettings: ReaderSettings,
    storageBytes: Long,
    activeSourcesCount: Int,
    onUpdateReaderSettings: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onClearDownloads: () -> Unit,
) {
    var showConfirmClear by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            windowInsets = WindowInsets(0, 0, 0, 0),
            title = {
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text("Default Book Style", style = MaterialTheme.typography.titleLarge)

                        // Circular paper theme swatches (fits comfortably on narrow phones)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            ReaderTheme.entries.forEach { theme ->
                                val selected = readerSettings.theme == theme
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable { onUpdateReaderSettings { it.copy(theme = theme) } },
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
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
                                                modifier = Modifier.size(18.dp),
                                            )
                                        } else {
                                            Text(
                                                "Aa",
                                                color = Color(theme.textHex),
                                                fontFamily = FontFamily.Serif,
                                                fontSize = 12.sp,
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

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReaderPageMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = readerSettings.pageMode == mode,
                                    onClick = { onUpdateReaderSettings { it.copy(pageMode = mode) } },
                                    label = { Text(mode.label) },
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReaderFontFamily.entries.forEach { fam ->
                                FilterChip(
                                    selected = readerSettings.fontFamily == fam,
                                    onClick = { onUpdateReaderSettings { it.copy(fontFamily = fam) } },
                                    label = { Text(fam.label) },
                                )
                            }
                        }

                        Column {
                            Text("Font size: ${readerSettings.fontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = readerSettings.fontSizeSp,
                                onValueChange = { v -> onUpdateReaderSettings { it.copy(fontSizeSp = v) } },
                                valueRange = 13f..28f,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("First-line indents", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = readerSettings.firstLineIndent,
                                onCheckedChange = { v -> onUpdateReaderSettings { it.copy(firstLineIndent = v) } },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Chapter drop cap", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = readerSettings.dropCap,
                                onCheckedChange = { v -> onUpdateReaderSettings { it.copy(dropCap = v) } },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Justify paragraphs", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = readerSettings.justifyText,
                                onCheckedChange = { v -> onUpdateReaderSettings { it.copy(justifyText = v) } },
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Offline Storage", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Downloaded books: ${formatBytes(storageBytes)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(2.dp))
                        OutlinedButton(
                            onClick = { showConfirmClear = true },
                            enabled = storageBytes > 0L,
                        ) {
                            Text("Clear downloaded books")
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Kitabikeeda", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "v1.2.0 · $activeSourcesCount active open-access source(s)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "A warm, calm Android reader for public-domain and open-access books — Project Gutenberg, Open Library, Internet Archive, Standard Ebooks, and custom OPDS feeds.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showConfirmClear) {
        AlertDialog(
            onDismissRequest = { showConfirmClear = false },
            title = { Text("Clear offline books?") },
            text = { Text("This deletes all downloaded files from your device. Your bookshelf and reading progress stay intact.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearDownloads()
                        showConfirmClear = false
                    }
                ) { Text("Clear", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClear = false }) { Text("Cancel") }
            },
        )
    }
}
