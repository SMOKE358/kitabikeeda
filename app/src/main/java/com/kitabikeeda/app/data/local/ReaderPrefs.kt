package com.kitabikeeda.app.data.local

import android.content.Context
import com.kitabikeeda.app.model.ReaderFontFamily
import com.kitabikeeda.app.model.ReaderPageMode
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
        val modeName = prefs.getString("page_mode", ReaderPageMode.PAGED.name)
        val rawBrightness = prefs.getFloat("brightness", -1f)
        return ReaderSettings(
            theme = ReaderTheme.entries.firstOrNull { it.name == themeName } ?: ReaderTheme.SEPIA,
            fontSizeSp = prefs.getFloat("font_size_sp", 18.5f).coerceIn(13f, 28f),
            lineHeightMultiplier = prefs.getFloat("line_height", 1.6f).coerceIn(1.25f, 2.15f),
            horizontalPaddingDp = prefs.getInt("h_padding", 24).coerceIn(14, 42),
            fontFamily = ReaderFontFamily.entries.firstOrNull { it.name == fontName } ?: ReaderFontFamily.SERIF,
            justifyText = prefs.getBoolean("justify_text", true),
            pageMode = ReaderPageMode.entries.firstOrNull { it.name == modeName } ?: ReaderPageMode.PAGED,
            firstLineIndent = prefs.getBoolean("first_line_indent", true),
            dropCap = prefs.getBoolean("drop_cap", true),
            showRunningHeader = prefs.getBoolean("running_header", true),
            brightnessOverride = if (rawBrightness in 0.05f..1f) rawBrightness else null,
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
            .putString("page_mode", next.pageMode.name)
            .putBoolean("first_line_indent", next.firstLineIndent)
            .putBoolean("drop_cap", next.dropCap)
            .putBoolean("running_header", next.showRunningHeader)
            .putFloat("brightness", next.brightnessOverride ?: -1f)
            .apply()
    }
}
