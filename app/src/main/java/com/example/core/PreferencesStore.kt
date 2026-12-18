package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studyMateDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "studymate_settings"
)

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentPalette: AccentPalette = AccentPalette.BLUE,
    val notificationsEnabled: Boolean = true,
    val studyRemindersEnabled: Boolean = true,
    val reminderTimeLabel: String = "07:00 PM",
    val preferredLanguage: String = "English",
    val localAvatarPath: String = "",
    val lastOpenedDocId: String = "",
    val backendBaseUrl: String = DEFAULT_BACKEND_URL,
) {
    companion object {
        const val DEFAULT_BACKEND_URL = "http://10.0.2.2:8000/"
    }
}

class PreferencesStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val STUDY_REMINDERS_ENABLED = booleanPreferencesKey("study_reminders_enabled")
        val REMINDER_TIME_LABEL = stringPreferencesKey("reminder_time_label")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val LOCAL_AVATAR_PATH = stringPreferencesKey("local_avatar_path")
        val LAST_OPENED_DOC_ID = stringPreferencesKey("last_opened_doc_id")
        val BACKEND_BASE_URL = stringPreferencesKey("backend_base_url")
    }

    val preferencesFlow: Flow<AppPreferences> = context.studyMateDataStore.data.map { prefs ->
        val themeMode = prefs[Keys.THEME_MODE]?.let { raw ->
            ThemeMode.entries.firstOrNull { it.name == raw }
        } ?: ThemeMode.SYSTEM
        val accent = AccentPalette.fromStored(prefs[Keys.ACCENT_PALETTE])

        AppPreferences(
            themeMode = themeMode,
            accentPalette = accent,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            studyRemindersEnabled = prefs[Keys.STUDY_REMINDERS_ENABLED] ?: true,
            reminderTimeLabel = prefs[Keys.REMINDER_TIME_LABEL] ?: "07:00 PM",
            preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE] ?: "English",
            localAvatarPath = prefs[Keys.LOCAL_AVATAR_PATH] ?: "",
            lastOpenedDocId = prefs[Keys.LAST_OPENED_DOC_ID] ?: "",
            backendBaseUrl = prefs[Keys.BACKEND_BASE_URL]?.ifBlank { AppPreferences.DEFAULT_BACKEND_URL }
                ?: AppPreferences.DEFAULT_BACKEND_URL,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.studyMateDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.studyMateDataStore.edit { it[Keys.ACCENT_PALETTE] = palette.name }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.studyMateDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setStudyRemindersEnabled(enabled: Boolean) {
        context.studyMateDataStore.edit { it[Keys.STUDY_REMINDERS_ENABLED] = enabled }
    }

    suspend fun setReminderTimeLabel(label: String) {
        context.studyMateDataStore.edit { it[Keys.REMINDER_TIME_LABEL] = label }
    }

    suspend fun setPreferredLanguage(language: String) {
        context.studyMateDataStore.edit { it[Keys.PREFERRED_LANGUAGE] = language }
    }

    suspend fun setLocalAvatarPath(path: String) {
        context.studyMateDataStore.edit { it[Keys.LOCAL_AVATAR_PATH] = path }
    }

    suspend fun setLastOpenedDocId(docId: String) {
        context.studyMateDataStore.edit { it[Keys.LAST_OPENED_DOC_ID] = docId }
    }

    suspend fun setBackendBaseUrl(url: String) {
        val trimmed = url.trim().let {
            if (it.isBlank()) AppPreferences.DEFAULT_BACKEND_URL
            else if (it.endsWith("/")) it else "$it/"
        }
        context.studyMateDataStore.edit { it[Keys.BACKEND_BASE_URL] = trimmed }
    }
}
