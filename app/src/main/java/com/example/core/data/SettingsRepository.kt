package com.example.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.domain.model.AppLanguage
import com.example.core.domain.model.AppThemeMode
import com.example.core.domain.model.QualityProfile
import com.example.core.domain.model.SharingLicense
import com.example.core.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "photospatial_settings")

interface SettingsRepository {
    val settings: Flow<UserSettings>
    suspend fun setCaptureHintsEnabled(enabled: Boolean)
    suspend fun setAutosaveOriginalPhotos(enabled: Boolean)
    suspend fun setLocationServicesEnabled(enabled: Boolean)
    suspend fun setGyroscopeEnabled(enabled: Boolean)
    suspend fun setSharingLicense(license: SharingLicense)
    suspend fun setQualityProfile(profile: QualityProfile)
    suspend fun setThemeMode(mode: AppThemeMode)
    suspend fun setLanguage(language: AppLanguage)
    suspend fun restoreDefaults()
}

class DataStoreSettingsRepository(private val context: Context) : SettingsRepository {

    override val settings: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        UserSettings(
            captureHintsEnabled = prefs[KEY_CAPTURE_HINTS] ?: true,
            autosaveOriginalPhotos = prefs[KEY_AUTOSAVE_ORIGINALS] ?: true,
            locationServicesEnabled = prefs[KEY_LOCATION_SERVICES] ?: false,
            gyroscopeEnabled = prefs[KEY_GYROSCOPE] ?: true,
            sharingLicense = SharingLicense.fromKey(prefs[KEY_SHARING_LICENSE] ?: SharingLicense.CC_BY_NC_ND.key),
            qualityProfile = runCatching {
                QualityProfile.valueOf(prefs[KEY_QUALITY_PROFILE] ?: QualityProfile.BALANCED.name)
            }.getOrDefault(QualityProfile.BALANCED),
            themeMode = runCatching {
                AppThemeMode.valueOf(prefs[KEY_THEME_MODE] ?: AppThemeMode.DARK.name)
            }.getOrDefault(AppThemeMode.DARK),
            language = runCatching {
                AppLanguage.valueOf(prefs[KEY_LANGUAGE] ?: AppLanguage.SYSTEM.name)
            }.getOrDefault(AppLanguage.SYSTEM),
        )
    }

    override suspend fun setCaptureHintsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_CAPTURE_HINTS] = enabled }
    }

    override suspend fun setAutosaveOriginalPhotos(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_AUTOSAVE_ORIGINALS] = enabled }
    }

    override suspend fun setLocationServicesEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_LOCATION_SERVICES] = enabled }
    }

    override suspend fun setGyroscopeEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_GYROSCOPE] = enabled }
    }

    override suspend fun setSharingLicense(license: SharingLicense) {
        context.settingsDataStore.edit { it[KEY_SHARING_LICENSE] = license.key }
    }

    override suspend fun setQualityProfile(profile: QualityProfile) {
        context.settingsDataStore.edit { it[KEY_QUALITY_PROFILE] = profile.name }
    }

    override suspend fun setThemeMode(mode: AppThemeMode) {
        context.settingsDataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    override suspend fun setLanguage(language: AppLanguage) {
        context.settingsDataStore.edit { it[KEY_LANGUAGE] = language.name }
    }

    override suspend fun restoreDefaults() {
        context.settingsDataStore.edit { it.clear() }
    }

    private companion object {
        val KEY_CAPTURE_HINTS = booleanPreferencesKey("capture_hints_enabled")
        val KEY_AUTOSAVE_ORIGINALS = booleanPreferencesKey("autosave_original_photos")
        val KEY_LOCATION_SERVICES = booleanPreferencesKey("location_services_enabled")
        val KEY_GYROSCOPE = booleanPreferencesKey("gyroscope_enabled")
        val KEY_SHARING_LICENSE = stringPreferencesKey("sharing_license")
        val KEY_QUALITY_PROFILE = stringPreferencesKey("quality_profile")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_LANGUAGE = stringPreferencesKey("language")
    }
}
