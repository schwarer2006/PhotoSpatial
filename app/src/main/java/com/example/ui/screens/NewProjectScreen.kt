package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.domain.model.SharingLicense
import com.example.ui.components.licenseLabel
import com.example.ui.viewmodel.NewProjectUiState

import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.size

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewProjectScreen(
    uiState: NewProjectUiState,
    onNameChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onLocationChanged: (String) -> Unit,
    onAuthorChanged: (String) -> Unit,
    onTagsChanged: (String) -> Unit,
    onLicenseChanged: (SharingLicense) -> Unit,
    onCreateClick: () -> Unit,
    onCreateAndCaptureClick: () -> Unit,
    onBackClick: () -> Unit,
    onProjectCreated: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(uiState.createdProjectId) {
        uiState.createdProjectId?.let { id ->
            onProjectCreated(id, uiState.startCaptureAfterCreate)
        }
    }

    var licenseExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("new_project_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_navigate_back),
                    )
                }
                Text(
                    text = stringResource(R.string.new_project_title),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            OutlinedTextField(
                value = uiState.name,
                onValueChange = onNameChanged,
                label = { Text(stringResource(R.string.new_project_name_label)) },
                placeholder = { Text(stringResource(R.string.new_project_name_placeholder)) },
                isError = uiState.nameError,
                supportingText = if (uiState.nameError) {
                    { Text(stringResource(R.string.new_project_name_error)) }
                } else {
                    null
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_project_name_input"),
            )

            OutlinedTextField(
                value = uiState.description,
                onValueChange = onDescriptionChanged,
                label = { Text(stringResource(R.string.new_project_description_label)) },
                placeholder = { Text(stringResource(R.string.new_project_description_placeholder)) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_project_description_input"),
            )

            OutlinedTextField(
                value = uiState.locationName,
                onValueChange = onLocationChanged,
                label = { Text(stringResource(R.string.new_project_location_label)) },
                placeholder = { Text(stringResource(R.string.new_project_location_placeholder)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_project_location_input"),
            )

            OutlinedTextField(
                value = uiState.author,
                onValueChange = onAuthorChanged,
                label = { Text(stringResource(R.string.new_project_author_label)) },
                placeholder = { Text(stringResource(R.string.new_project_author_placeholder)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_project_author_input"),
            )

            OutlinedTextField(
                value = uiState.tagsText,
                onValueChange = onTagsChanged,
                label = { Text(stringResource(R.string.new_project_tags_label)) },
                placeholder = { Text(stringResource(R.string.new_project_tags_placeholder)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_project_tags_input"),
            )

            ExposedDropdownMenuBox(
                expanded = licenseExpanded,
                onExpandedChange = { licenseExpanded = it },
            ) {
                OutlinedTextField(
                    value = licenseLabel(uiState.license),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.new_project_license_label)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = licenseExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("new_project_license_dropdown"),
                )
                ExposedDropdownMenu(
                    expanded = licenseExpanded,
                    onDismissRequest = { licenseExpanded = false },
                ) {
                    SharingLicense.entries.forEach { license ->
                        DropdownMenuItem(
                            text = { Text(licenseLabel(license)) },
                            onClick = {
                                onLicenseChanged(license)
                                licenseExpanded = false
                            },
                        )
                    }
                }
            }

            if (uiState.saveError != null) {
                Text(
                    text = uiState.saveError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = onCreateAndCaptureClick,
                enabled = !uiState.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("new_project_create_and_capture_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.CameraAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.capture_create_and_start))
            }

            OutlinedButton(
                onClick = onCreateClick,
                enabled = !uiState.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("new_project_create_button"),
            ) {
                Text(text = stringResource(R.string.new_project_create_cta))
            }
        }
    }
}
