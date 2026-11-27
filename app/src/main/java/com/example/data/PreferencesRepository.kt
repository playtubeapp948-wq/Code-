package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppThemeMode
import com.example.model.EditorSettings
import com.example.model.SyntaxTheme
import com.example.model.UiLocale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "code_space_prefs")

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val FONT_SIZE = floatPreferencesKey("editor_font_size")
        val TAB_WIDTH = intPreferencesKey("editor_tab_width")
        val AUTO_SAVE = booleanPreferencesKey("editor_auto_save")
        val AUTO_INDENT = booleanPreferencesKey("editor_auto_indent")
        val LINE_NUMBERS = booleanPreferencesKey("editor_line_numbers")
        val WORD_WRAP = booleanPreferencesKey("editor_word_wrap")
        val THEME_MODE = stringPreferencesKey("app_theme_mode")
        val SYNTAX_THEME = stringPreferencesKey("editor_syntax_theme")
        val UI_LOCALE = stringPreferencesKey("app_ui_locale")
        val CLOUD_BUILD_URL = stringPreferencesKey("cloud_build_server_url")
    }

    val settingsFlow: Flow<EditorSettings> = context.dataStore.data.map { prefs ->
        EditorSettings(
            fontSizeSp = prefs[Keys.FONT_SIZE] ?: 14f,
            tabWidth = prefs[Keys.TAB_WIDTH] ?: 4,
            autoSave = prefs[Keys.AUTO_SAVE] ?: true,
            autoIndent = prefs[Keys.AUTO_INDENT] ?: true,
            showLineNumbers = prefs[Keys.LINE_NUMBERS] ?: true,
            wordWrap = prefs[Keys.WORD_WRAP] ?: false,
            themeMode = AppThemeMode.fromString(prefs[Keys.THEME_MODE]),
            syntaxTheme = SyntaxTheme.fromString(prefs[Keys.SYNTAX_THEME]),
            uiLocale = UiLocale.fromCode(prefs[Keys.UI_LOCALE]),
            cloudBuildServerUrl = prefs[Keys.CLOUD_BUILD_URL] ?: "",
        )
    }

    suspend fun updateSettings(transform: (EditorSettings) -> EditorSettings) {
        context.dataStore.edit { prefs ->
            val current = EditorSettings(
                fontSizeSp = prefs[Keys.FONT_SIZE] ?: 14f,
                tabWidth = prefs[Keys.TAB_WIDTH] ?: 4,
                autoSave = prefs[Keys.AUTO_SAVE] ?: true,
                autoIndent = prefs[Keys.AUTO_INDENT] ?: true,
                showLineNumbers = prefs[Keys.LINE_NUMBERS] ?: true,
                wordWrap = prefs[Keys.WORD_WRAP] ?: false,
                themeMode = AppThemeMode.fromString(prefs[Keys.THEME_MODE]),
                syntaxTheme = SyntaxTheme.fromString(prefs[Keys.SYNTAX_THEME]),
                uiLocale = UiLocale.fromCode(prefs[Keys.UI_LOCALE]),
                cloudBuildServerUrl = prefs[Keys.CLOUD_BUILD_URL] ?: "",
            )
            val next = transform(current)
            prefs[Keys.FONT_SIZE] = next.fontSizeSp.coerceIn(10f, 22f)
            prefs[Keys.TAB_WIDTH] = if (next.tabWidth == 2) 2 else 4
            prefs[Keys.AUTO_SAVE] = next.autoSave
            prefs[Keys.AUTO_INDENT] = next.autoIndent
            prefs[Keys.LINE_NUMBERS] = next.showLineNumbers
            prefs[Keys.WORD_WRAP] = next.wordWrap
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.SYNTAX_THEME] = next.syntaxTheme.name
            prefs[Keys.UI_LOCALE] = next.uiLocale.code
            prefs[Keys.CLOUD_BUILD_URL] = next.cloudBuildServerUrl.trim()
        }
    }
}
