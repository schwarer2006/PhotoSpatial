package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.common.AppLogger
import com.example.core.common.LogEntry
import com.example.core.domain.model.AppLanguage
import com.example.core.domain.model.AppThemeMode
import com.example.core.domain.model.QualityProfile
import com.example.core.domain.model.SharingLicense
import com.example.core.domain.model.UserSettings
import com.example.ui.components.licenseLabel

@Composable
fun SettingsScreen(
    settings: UserSettings,
    logs: List<LogEntry>,
    onCaptureHintsChanged: (Boolean) -> Unit,
    onAutosaveChanged: (Boolean) -> Unit,
    onLocationServicesChanged: (Boolean) -> Unit,
    onGyroscopeChanged: (Boolean) -> Unit,
    onQualityProfileChanged: (QualityProfile) -> Unit,
    onSharingLicenseChanged: (SharingLicense) -> Unit,
    onThemeModeChanged: (AppThemeMode) -> Unit,
    onLanguageChanged: (AppLanguage) -> Unit,
    onRestoreDefaults: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showQualityDialog by remember { mutableStateOf(false) }
    var showLicenseDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showLogsDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            item { SectionHeader(stringResource(R.string.settings_section_capture)) }

            item {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_capture_hints),
                    subtitle = stringResource(R.string.settings_capture_hints_desc),
                    checked = settings.captureHintsEnabled,
                    onCheckedChange = onCaptureHintsChanged,
                    testTag = "settings_capture_hints_switch",
                )
            }
            item {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_autosave_originals),
                    subtitle = stringResource(R.string.settings_autosave_originals_desc),
                    checked = settings.autosaveOriginalPhotos,
                    onCheckedChange = onAutosaveChanged,
                    testTag = "settings_autosave_switch",
                )
            }
            item {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_location_services),
                    subtitle = stringResource(R.string.settings_location_services_desc),
                    checked = settings.locationServicesEnabled,
                    onCheckedChange = onLocationServicesChanged,
                    testTag = "settings_location_switch",
                )
            }
            item {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_gyroscope),
                    subtitle = stringResource(R.string.settings_gyroscope_desc),
                    checked = settings.gyroscopeEnabled,
                    onCheckedChange = onGyroscopeChanged,
                    testTag = "settings_gyroscope_switch",
                )
            }

            item { SectionHeader(stringResource(R.string.settings_section_processing)) }

            item {
                val qualityText = when (settings.qualityProfile) {
                    QualityProfile.ECONOMY -> stringResource(R.string.settings_quality_economy)
                    QualityProfile.BALANCED -> stringResource(R.string.settings_quality_balanced)
                    QualityProfile.HIGH_QUALITY -> stringResource(R.string.settings_quality_high)
                }
                SettingsActionRow(
                    title = stringResource(R.string.settings_quality_profile),
                    value = qualityText,
                    onClick = { showQualityDialog = true },
                    testTag = "settings_quality_row",
                )
            }
            item {
                SettingsActionRow(
                    title = stringResource(R.string.settings_sharing_license),
                    value = licenseLabel(settings.sharingLicense),
                    onClick = { showLicenseDialog = true },
                    testTag = "settings_license_row",
                )
            }

            item { SectionHeader(stringResource(R.string.settings_section_appearance)) }

            item {
                val themeText = when (settings.themeMode) {
                    AppThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
                    AppThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                    AppThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                }
                SettingsActionRow(
                    title = stringResource(R.string.settings_theme_mode),
                    value = themeText,
                    onClick = { showThemeDialog = true },
                    testTag = "settings_theme_row",
                )
            }
            item {
                val langText = when (settings.language) {
                    AppLanguage.SYSTEM -> stringResource(R.string.settings_language_system)
                    AppLanguage.ENGLISH -> stringResource(R.string.settings_language_en)
                    AppLanguage.GERMAN -> stringResource(R.string.settings_language_de)
                }
                SettingsActionRow(
                    title = stringResource(R.string.settings_language),
                    value = langText,
                    onClick = { showLanguageDialog = true },
                    testTag = "settings_language_row",
                )
            }

            item { SectionHeader(stringResource(R.string.settings_section_diagnostics)) }

            item {
                SettingsActionRow(
                    title = stringResource(R.string.settings_view_logs),
                    value = "${stringResource(R.string.settings_view_logs_desc)} (${logs.size})",
                    onClick = { showLogsDialog = true },
                    testTag = "settings_logs_row",
                )
            }
            item {
                SettingsActionRow(
                    title = stringResource(R.string.settings_restore_defaults),
                    value = stringResource(R.string.settings_restore_defaults_desc),
                    onClick = onRestoreDefaults,
                    testTag = "settings_restore_defaults_row",
                )
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_version_label, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            text = stringResource(R.string.settings_offline_notice),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showQualityDialog) {
        OptionSelectorDialog(
            title = stringResource(R.string.settings_quality_profile),
            options = QualityProfile.entries,
            selected = settings.qualityProfile,
            labelFor = {
                when (it) {
                    QualityProfile.ECONOMY -> stringResource(R.string.settings_quality_economy)
                    QualityProfile.BALANCED -> stringResource(R.string.settings_quality_balanced)
                    QualityProfile.HIGH_QUALITY -> stringResource(R.string.settings_quality_high)
                }
            },
            onSelect = {
                onQualityProfileChanged(it)
                showQualityDialog = false
            },
            onDismiss = { showQualityDialog = false },
        )
    }

    if (showLicenseDialog) {
        OptionSelectorDialog(
            title = stringResource(R.string.settings_sharing_license),
            options = SharingLicense.entries,
            selected = settings.sharingLicense,
            labelFor = { licenseLabel(it) },
            onSelect = {
                onSharingLicenseChanged(it)
                showLicenseDialog = false
            },
            onDismiss = { showLicenseDialog = false },
        )
    }

    if (showThemeDialog) {
        OptionSelectorDialog(
            title = stringResource(R.string.settings_theme_mode),
            options = AppThemeMode.entries,
            selected = settings.themeMode,
            labelFor = {
                when (it) {
                    AppThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
                    AppThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                    AppThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                }
            },
            onSelect = {
                onThemeModeChanged(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false },
        )
    }

    if (showLanguageDialog) {
        OptionSelectorDialog(
            title = stringResource(R.string.settings_language),
            options = AppLanguage.entries,
            selected = settings.language,
            labelFor = {
                when (it) {
                    AppLanguage.SYSTEM -> stringResource(R.string.settings_language_system)
                    AppLanguage.ENGLISH -> stringResource(R.string.settings_language_en)
                    AppLanguage.GERMAN -> stringResource(R.string.settings_language_de)
                }
            },
            onSelect = {
                onLanguageChanged(it)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false },
        )
    }

    if (showLogsDialog) {
        AlertDialog(
            onDismissRequest = { showLogsDialog = false },
            title = { Text(stringResource(R.string.settings_view_logs)) },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(logs.reversed()) { entry ->
                        Text(
                            text = "[${AppLogger.formatTimestamp(entry.timestampMillis)}] ${entry.level.name}/${entry.tag}: ${entry.message}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLogsDialog = false }) {
                    Text(stringResource(R.string.common_close))
                }
            },
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onCheckedChange(!checked) }
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun <T> OptionSelectorDialog(
    title: String,
    options: List<T>,
    selected: T,
    labelFor: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { onSelect(option) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = option == selected,
                            onClick = { onSelect(option) },
                        )
                        Text(
                            text = labelFor(option),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close))
            }
        },
    )
}
