package com.kitabikeeda.app.data.local

import android.content.Context
import com.kitabikeeda.app.model.ReaderFontFamily
import com.kitabikeeda.app.model.ReaderSettings
import com.kitabikeeda.app.model.ReaderTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ReaderPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("kitabikeeda_reader_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<ReaderSettings> = _settings.asStateFlow()

    private fun load(): ReaderSettings {
        val themeName = prefs.getString("theme", ReaderTheme.SEPIA.name)
        val fontName = prefs.getString("font_family", ReaderFontFamily.SERIF.name)
        return ReaderSettings(
            theme = ReaderTheme.entries.firstOrNull { it.name == themeName } ?: ReaderTheme.SEPIA,
            fontSizeSp = prefs.getFloat("font_size_sp", 18f).coerceIn(13f, 30f),
            lineHeightMultiplier = prefs.getFloat("line_height", 1.55f).coerceIn(1.2f, 2.2f),
            horizontalPaddingDp = prefs.getInt("h_padding", 20).coerceIn(10, 40),
            fontFamily = ReaderFontFamily.entries.firstOrNull { it.name == fontName } ?: ReaderFontFamily.SERIF,
            justifyText = prefs.getBoolean("justify_text", false),
        )
    }

    fun update(transform: (ReaderSettings) -> ReaderSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putString("theme", next.theme.name)
            .putFloat("font_size_sp", next.fontSizeSp)
            .putFloat("line_height", next.lineHeightMultiplier)
            .putInt("h_padding", next.horizontalPaddingDp)
            .putString("font_family", next.fontFamily.name)
            .putBoolean("justify_text", next.justifyText)
            .apply()
    }
}
