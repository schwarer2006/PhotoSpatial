package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.common.AppLogger
import com.example.core.common.LogEntry
import com.example.core.data.SettingsRepository
import com.example.core.domain.model.AppLanguage
import com.example.core.domain.model.AppThemeMode
import com.example.core.domain.model.QualityProfile
import com.example.core.domain.model.SharingLicense
import com.example.core.domain.model.UserSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val settings: StateFlow<UserSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserSettings(),
    )

    val logs: StateFlow<List<LogEntry>> = AppLogger.entries

    fun setCaptureHints(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setCaptureHintsEnabled(enabled)
    }

    fun setAutosaveOriginals(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setAutosaveOriginalPhotos(enabled)
    }

    fun setLocationServices(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setLocationServicesEnabled(enabled)
    }

    fun setGyroscope(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setGyroscopeEnabled(enabled)
    }

    fun setSharingLicense(license: SharingLicense) = viewModelScope.launch {
        settingsRepository.setSharingLicense(license)
    }

    fun setQualityProfile(profile: QualityProfile) = viewModelScope.launch {
        settingsRepository.setQualityProfile(profile)
    }

    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch {
        settingsRepository.setThemeMode(mode)
    }

    fun setLanguage(language: AppLanguage) = viewModelScope.launch {
        settingsRepository.setLanguage(language)
    }

    fun restoreDefaults() = viewModelScope.launch {
        settingsRepository.restoreDefaults()
        AppLogger.i("SettingsViewModel", "Restored factory default settings")
    }

    class Factory(private val settingsRepository: SettingsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(settingsRepository) as T
    }
}
