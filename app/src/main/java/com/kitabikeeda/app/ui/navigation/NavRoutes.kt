package com.kitabikeeda.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class TopTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    LIBRARY("library", "Library", Icons.Rounded.LocalLibrary, Icons.Outlined.LocalLibrary),
    BROWSE("browse", "Browse", Icons.Rounded.Explore, Icons.Outlined.Explore),
    SOURCES("sources", "Sources", Icons.Rounded.Extension, Icons.Outlined.Extension),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
}

object NavRoutes {
    const val DETAIL = "detail"
    const val READER = "reader"
}
