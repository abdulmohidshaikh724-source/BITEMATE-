package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

enum class AppLanguage { EN, UR }

private val Context.bitemateDataStore: DataStore<Preferences> by preferencesDataStore(name = "bitemate_prefs")

class AppPreferences(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_preference")
    private val languageKey = stringPreferencesKey("app_language")
    private val recentlyViewedKey = stringPreferencesKey("recently_viewed_ids")
    private val deviceIdKey = stringPreferencesKey("device_installation_id")

    val themePreference: Flow<ThemePreference> = context.bitemateDataStore.data.map { prefs ->
        val raw = prefs[themeKey] ?: ThemePreference.AUTO.name
        enumValues<ThemePreference>().firstOrNull { it.name == raw } ?: ThemePreference.AUTO
    }

    val language: Flow<AppLanguage> = context.bitemateDataStore.data.map { prefs ->
        val raw = prefs[languageKey] ?: AppLanguage.EN.name
        enumValues<AppLanguage>().firstOrNull { it.name == raw } ?: AppLanguage.EN
    }

    val recentlyViewedIds: Flow<List<String>> = context.bitemateDataStore.data.map { prefs ->
        val raw = prefs[recentlyViewedKey].orEmpty()
        if (raw.isBlank()) emptyList() else raw.split(",").filter { it.isNotBlank() }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.bitemateDataStore.edit { it[themeKey] = theme.name }
    }

    suspend fun setLanguage(lang: AppLanguage) {
        context.bitemateDataStore.edit { it[languageKey] = lang.name }
    }

    suspend fun recordRecentlyViewed(itemId: String) {
        context.bitemateDataStore.edit { prefs ->
            val current = prefs[recentlyViewedKey].orEmpty()
                .split(",")
                .filter { it.isNotBlank() && it != itemId }
            val updated = (listOf(itemId) + current).take(12)
            prefs[recentlyViewedKey] = updated.joinToString(",")
        }
    }

    suspend fun getOrCreateDeviceId(): String {
        val existing = context.bitemateDataStore.data.first()[deviceIdKey]
        if (!existing.isNullOrBlank()) return existing
        val generated = "BM-DEV-${UUID.randomUUID()}"
        context.bitemateDataStore.edit { it[deviceIdKey] = generated }
        return generated
    }
}
