package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.DateFormatPreference
import com.example.data.model.ResumeTemplateId
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "resumecraft_settings"
)

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultTemplateId: ResumeTemplateId = ResumeTemplateId.MINIMALIST_ATS,
    val dateFormatPreference: DateFormatPreference = DateFormatPreference.MMM_YYYY
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_TEMPLATE = stringPreferencesKey("default_template")
        val DATE_FORMAT = stringPreferencesKey("date_format")
    }

    val preferencesFlow: Flow<AppPreferences> = context.settingsDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { name ->
            runCatching { ThemeMode.valueOf(name) }.getOrNull()
        } ?: ThemeMode.SYSTEM
        val template = prefs[Keys.DEFAULT_TEMPLATE]?.let { name ->
            runCatching { ResumeTemplateId.valueOf(name) }.getOrNull()
        } ?: ResumeTemplateId.MINIMALIST_ATS
        val dateFormat = prefs[Keys.DATE_FORMAT]?.let { name ->
            runCatching { DateFormatPreference.valueOf(name) }.getOrNull()
        } ?: DateFormatPreference.MMM_YYYY

        AppPreferences(
            themeMode = theme,
            defaultTemplateId = template,
            dateFormatPreference = dateFormat
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDefaultTemplate(templateId: ResumeTemplateId) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_TEMPLATE] = templateId.name }
    }

    suspend fun setDateFormat(format: DateFormatPreference) {
        context.settingsDataStore.edit { it[Keys.DATE_FORMAT] = format.name }
    }
}
