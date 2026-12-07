package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.AppThemeMode
import com.example.data.local.PreferencesRepository
import com.example.data.local.UserSettingsState
import com.example.data.location.GeoWallpaperManager
import com.example.domain.model.GeoRegion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val geoWallpaperManager: GeoWallpaperManager
) : ViewModel() {

    val settings: StateFlow<UserSettingsState> = preferencesRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = UserSettingsState()
        )

    private val _geoStatusMessage = MutableStateFlow<String?>(null)
    val geoStatusMessage: StateFlow<String?> = _geoStatusMessage.asStateFlow()

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferencesRepository.setLanguage(language) }
    }

    fun markPermissionsOnboardingDone() {
        viewModelScope.launch { preferencesRepository.setPermissionsOnboardingDone(true) }
    }

    fun setAutoGeoWallpaper(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoGeoWallpaper(enabled)
            if (enabled) refreshGeoWallpaperOnce()
        }
    }

    fun selectManualRegion(region: GeoRegion) {
        viewModelScope.launch {
            preferencesRepository.setAutoGeoWallpaper(false)
            preferencesRepository.setSelectedRegion(region)
        }
    }

    fun setChatWallpaperEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setChatWallpaperEnabled(enabled) }
    }

    fun setCompactChatDensity(compact: Boolean) {
        viewModelScope.launch { preferencesRepository.setCompactChatDensity(compact) }
    }

    fun refreshGeoWallpaperOnce() {
        viewModelScope.launch {
            if (!geoWallpaperManager.hasLocationPermission()) {
                _geoStatusMessage.value = "يرجى منح إذن الموقع الجغرافي لتفعيل التحديد التلقائي"
                return@launch
            }
            val result = geoWallpaperManager.detectCurrentRegionOnce()
            if (result != null) {
                preferencesRepository.setSelectedRegion(result.region)
                _geoStatusMessage.value = result.region.nameAr
            } else {
                _geoStatusMessage.value = "تعذر الحصول على الموقع حاليًا؛ تم الإبقاء على الخلفية المختارة"
            }
        }
    }

    fun clearGeoStatus() {
        _geoStatusMessage.value = null
    }
}
