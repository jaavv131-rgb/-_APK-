package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.AppLanguage
import com.example.core.AppThemeMode
import com.example.domain.model.GeoRegion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "thawra_plus_prefs")

data class UserSettingsState(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ARABIC,
    val permissionsOnboardingDone: Boolean = false,
    val autoGeoWallpaper: Boolean = true,
    val selectedRegion: GeoRegion = GeoRegion.DARAA,
    val chatWallpaperEnabled: Boolean = true,
    val compactChatDensity: Boolean = false
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val PERMISSIONS_DONE = booleanPreferencesKey("permissions_onboarding_done")
        val AUTO_GEO = booleanPreferencesKey("auto_geo_wallpaper")
        val REGION_KEY = stringPreferencesKey("selected_region_key")
        val CHAT_WALLPAPER = booleanPreferencesKey("chat_wallpaper_enabled")
        val COMPACT_CHAT = booleanPreferencesKey("compact_chat_density")
    }

    val settingsFlow: Flow<UserSettingsState> = context.dataStore.data.map { prefs ->
        UserSettingsState(
            themeMode = AppThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            permissionsOnboardingDone = prefs[Keys.PERMISSIONS_DONE] ?: false,
            autoGeoWallpaper = prefs[Keys.AUTO_GEO] ?: true,
            selectedRegion = GeoRegion.fromKey(prefs[Keys.REGION_KEY]),
            chatWallpaperEnabled = prefs[Keys.CHAT_WALLPAPER] ?: true,
            compactChatDensity = prefs[Keys.COMPACT_CHAT] ?: false
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setPermissionsOnboardingDone(done: Boolean) {
        context.dataStore.edit { it[Keys.PERMISSIONS_DONE] = done }
    }

    suspend fun setAutoGeoWallpaper(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_GEO] = enabled }
    }

    suspend fun setSelectedRegion(region: GeoRegion) {
        context.dataStore.edit { it[Keys.REGION_KEY] = region.key }
    }

    suspend fun setChatWallpaperEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CHAT_WALLPAPER] = enabled }
    }

    suspend fun setCompactChatDensity(compact: Boolean) {
        context.dataStore.edit { it[Keys.COMPACT_CHAT] = compact }
    }
}
