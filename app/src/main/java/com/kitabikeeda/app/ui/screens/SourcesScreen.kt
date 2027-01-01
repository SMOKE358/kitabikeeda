package com.kitabikeeda.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
    onDeleteSource: (String) -> Unit,
    onAddCustomSource: (name: String, url: String, type: SourceType, description: String) -> Unit,
    onImportRepoUrl: (String) -> Unit,
    onImportManifestJson: (String) -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    val builtIn = sources.filter { it.isBuiltIn }
    val custom = sources.filter { !it.isBuiltIn }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text("Sources & Extensions", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Aniyomi-style pluggable OPDS & open-API catalogs",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            actions = {
                IconButton(onClick = { showImportDialog = true }) {
                    Icon(Icons.Rounded.Download, contentDescription = "Import JSON repository")
                }
                IconButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add source")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Extension,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Extend Kitabikeeda",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Add any public OPDS 1.2 / Atom catalog URL, Gutendex-compatible JSON API, or a JSON repository manifest. All enabled sources appear in Browse & Global Search.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { showAddDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Source")
                            }
                            OutlinedButton(onClick = { showImportDialog = true }) {
                                Text("Import Repo JSON")
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    "Built-in Open Catalogs",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            items(builtIn, key = { it.id }) { source ->
                SourceCard(
                    source = source,
                    onToggle = { onToggleSource(source.id, it) },
                    onTest = { onTestSource(source) },
                    onDelete = null,
                )
            }

            item {
                Text(
                    "Installed Extensions (${custom.size})",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }

            if (custom.isEmpty()) {
                item {
                    Text(
                        "No custom extensions installed yet. Tap \"Add Source\" to plug in an OPDS feed or DOAB / university open-access repository.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(custom, key = { it.id }) { source ->
                    SourceCard(
                        source = source,
                        onToggle = { onToggleSource(source.id, it) },
                        onTest = { onTestSource(source) },
                        onDelete = { onDeleteSource(source.id) },
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddSourceDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { name, url, type, desc ->
                onAddCustomSource(name, url, type, desc)
                showAddDialog = false
            },
        )
    }

    if (showImportDialog) {
        ImportManifestDialog(
            onDismiss = { showImportDialog = false },
            onImportUrl = { url ->
                onImportRepoUrl(url)
                showImportDialog = false
            },
            onImportJson = { json ->
                onImportManifestJson(json)
                showImportDialog = false
            },
        )
    }
}

@Composable
private fun SourceCard(
    source: SourceConfig,
    onToggle: (Boolean) -> Unit,
    onTest: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(source.name, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = source.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = source.baseUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(checked = source.isEnabled, onCheckedChange = onToggle)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = source.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onTest, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Test feed")
                }
                if (onDelete != null) {
                    TextButton(onClick = onDelete, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddSourceDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, url: String, type: SourceType, description: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var description by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(SourceType.OPDS) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Source") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Source name") },
                    placeholder = { Text("e.g., My Calibre OPDS") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("HTTPS Feed or API URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedType == SourceType.OPDS,
                        onClick = { selectedType = SourceType.OPDS },
                        label = { Text("OPDS / Atom") },
                    )
                    FilterChip(
                        selected = selectedType == SourceType.GUTENDEX,
                        onClick = { selectedType = SourceType.GUTENDEX },
                        label = { Text("Gutendex JSON") },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(name, url, selectedType, description) }) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun ImportManifestDialog(
    onDismiss: () -> Unit,
    onImportUrl: (String) -> Unit,
    onImportJson: (String) -> Unit,
) {
    var modeUrl by remember { mutableStateOf(true) }
    var input by remember {
        mutableStateOf("")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Extension Repo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = modeUrl,
                        onClick = { modeUrl = true },
                        label = { Text("From URL") },
                    )
                    FilterChip(
                        selected = !modeUrl,
                        onClick = { modeUrl = false },
                        label = { Text("Paste JSON") },
                    )
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(if (modeUrl) "Manifest HTTPS URL" else "Repository JSON") },
                    placeholder = {
                        Text(
                            if (modeUrl) "https://example.com/kitabikeeda-repo.json"
                            else "{\"name\":\"My Repo\",\"sources\":[{\"id\":\"...\",\"name\":\"...\",\"baseUrl\":\"https://...\",\"type\":\"OPDS\"}]}"
                        )
                    },
                    minLines = if (modeUrl) 1 else 4,
                    maxLines = if (modeUrl) 2 else 8,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (modeUrl) onImportUrl(input) else onImportJson(input) }) {
                Text("Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
