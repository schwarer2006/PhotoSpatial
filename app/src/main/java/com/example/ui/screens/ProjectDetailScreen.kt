package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Panorama
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.core.domain.model.ProjectStatus
import com.example.core.domain.model.SharingLicense
import com.example.ui.components.ProjectStatusBadge
import com.example.ui.components.formatBytes
import com.example.ui.components.formatDateTime
import com.example.ui.components.licenseLabel
import com.example.ui.viewmodel.ProjectDetailUiState

import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(
    uiState: ProjectDetailUiState,
    onNameChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onLocationChanged: (String) -> Unit,
    onAuthorChanged: (String) -> Unit,
    onTagsChanged: (String) -> Unit,
    onLicenseChanged: (SharingLicense) -> Unit,
    onCaptureClick: () -> Unit,
    onCreatePanoramaClick: () -> Unit,
    onOpenPanoramaClick: () -> Unit,
    onDeletePhotoClick: (String) -> Unit,
    onSaveClick: () -> Unit,
    onDuplicateClick: () -> Unit,
    onToggleArchiveClick: () -> Unit,
    onDeleteConfirm: () -> Unit,
    onBackClick: () -> Unit,
    onOpenDuplicatedProject: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(uiState.deleted) {
        if (uiState.deleted) onBackClick()
    }
    LaunchedEffect(uiState.duplicatedProjectId) {
        uiState.duplicatedProjectId?.let(onOpenDuplicatedProject)
    }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var licenseExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (uiState.isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        } else if (uiState.project == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.project_not_found),
                    style = MaterialTheme.typography.titleLarge,
                )
                OutlinedButton(onClick = onBackClick) {
                    Text(stringResource(R.string.cd_navigate_back))
                }
            }
        } else {
            val project = uiState.project
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("project_detail_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_navigate_back),
                            )
                        }
                        Text(
                            text = stringResource(R.string.project_detail_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    ProjectStatusBadge(status = project.status)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {

                // Manifest SHA-256 Integrity Banner
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = if (uiState.integrityVerified) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (uiState.integrityVerified) {
                                    stringResource(R.string.project_integrity_verified)
                                } else {
                                    stringResource(R.string.project_integrity_warning)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = project.id,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Technical Metadata Grid
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MetaRow(stringResource(R.string.project_meta_created), formatDateTime(project.createdAt))
                        MetaRow(stringResource(R.string.project_meta_updated), formatDateTime(project.updatedAt))
                        MetaRow(stringResource(R.string.project_meta_storage), formatBytes(project.storageBytes))
                        MetaRow(stringResource(R.string.project_meta_sessions), "${uiState.sessions.size}")
                        MetaRow(stringResource(R.string.project_meta_nodes_edges), "${project.nodeCount} / ${project.edgeCount}")
                        MetaRow(stringResource(R.string.project_meta_schema), "v${project.schemaVersion} • ${project.appVersion}")
                    }
                }

                // Editable Project Properties
                OutlinedTextField(
                    value = uiState.editName,
                    onValueChange = onNameChanged,
                    label = { Text(stringResource(R.string.new_project_name_label)) },
                    isError = uiState.nameError,
                    supportingText = if (uiState.nameError) {
                        { Text(stringResource(R.string.new_project_name_error)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_detail_name_input"),
                )

                OutlinedTextField(
                    value = uiState.editDescription,
                    onValueChange = onDescriptionChanged,
                    label = { Text(stringResource(R.string.new_project_description_label)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_detail_description_input"),
                )

                OutlinedTextField(
                    value = uiState.editLocationName,
                    onValueChange = onLocationChanged,
                    label = { Text(stringResource(R.string.new_project_location_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_detail_location_input"),
                )

                OutlinedTextField(
                    value = uiState.editAuthor,
                    onValueChange = onAuthorChanged,
                    label = { Text(stringResource(R.string.new_project_author_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_detail_author_input"),
                )

                OutlinedTextField(
                    value = uiState.editTagsText,
                    onValueChange = onTagsChanged,
                    label = { Text(stringResource(R.string.new_project_tags_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_detail_tags_input"),
                )

                ExposedDropdownMenuBox(
                    expanded = licenseExpanded,
                    onExpandedChange = { licenseExpanded = it },
                ) {
                    OutlinedTextField(
                        value = licenseLabel(uiState.editLicense),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.new_project_license_label)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = licenseExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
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

                if (uiState.savedBannerVisible) {
                    Text(
                        text = stringResource(R.string.project_saved_feedback),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.testTag("project_saved_banner"),
                    )
                }

                Button(
                    onClick = onSaveClick,
                    enabled = !uiState.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("project_detail_save_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.project_save_changes))
                }

                // Secondary Project Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onDuplicateClick,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("project_detail_duplicate_button"),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.project_duplicate), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onToggleArchiveClick,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("project_detail_archive_button"),
                    ) {
                        val archived = project.status == ProjectStatus.ARCHIVED
                        Icon(
                            if (archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            if (archived) stringResource(R.string.project_unarchive) else stringResource(R.string.project_archive),
                            maxLines = 1,
                        )
                    }
                }

                OutlinedButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("project_detail_delete_button"),
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.project_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                // Panorama & CameraX Spatial Actions
                if (uiState.activePanorama != null) {
                    val pano = uiState.activePanorama
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AsyncImage(
                                model = File(pano.previewAbsolutePath),
                                contentDescription = pano.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(MaterialTheme.shapes.small),
                            )
                            Text(
                                text = stringResource(
                                    R.string.viewer_canvas_meta,
                                    pano.width,
                                    pano.height,
                                    pano.registeredImageCount,
                                    pano.totalImageCount,
                                    pano.meanRmsePx,
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            Button(
                                onClick = onOpenPanoramaClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("project_detail_open_panorama_button"),
                            ) {
                                Icon(Icons.Filled.Panorama, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.processing_open_panorama_cta))
                            }
                            OutlinedButton(
                                onClick = onCreatePanoramaClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("project_detail_recalculate_panorama_button"),
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.processing_recalculate_cta))
                            }
                        }
                    }
                } else {
                    Button(
                        onClick = onCreatePanoramaClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("project_detail_create_panorama_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesomeMosaic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.processing_start_cta))
                    }
                }

                OutlinedButton(
                    onClick = onCaptureClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("project_detail_capture_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.capturedPhotos.isEmpty()) {
                            stringResource(R.string.capture_start_cta)
                        } else {
                            stringResource(R.string.processing_add_more_photos_cta)
                        },
                    )
                }

                // Registration Diagnostics Card
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_detail_diagnostics_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.processing_diagnostics_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val run = uiState.latestRun
                        if (run == null) {
                            Text(
                                text = stringResource(R.string.processing_no_runs_yet),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = stringResource(
                                    R.string.processing_stats_summary,
                                    run.registeredImages,
                                    run.totalImages,
                                    run.verifiedPairs,
                                    run.meanRmsePx,
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (run.status == "COMPLETED") {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                            )
                            Text(
                                text = "${run.status} • ${run.rejectedPairs} rejected pairs • ${run.qualityProfile.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.project_captured_photos_title, uiState.capturedPhotos.size),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (uiState.capturedPhotos.isEmpty()) {
                            Text(
                                text = stringResource(R.string.project_no_photos_yet),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(uiState.capturedPhotos, key = { it.id }) { asset ->
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.width(128.dp),
                                    ) {
                                        Column {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(96.dp),
                                            ) {
                                                AsyncImage(
                                                    model = File(asset.absolutePath),
                                                    contentDescription = asset.fileName,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(MaterialTheme.shapes.extraSmall),
                                                )
                                                IconButton(
                                                    onClick = { onDeletePhotoClick(asset.id) },
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .minimumInteractiveComponentSize(),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Close,
                                                        contentDescription = stringResource(R.string.project_delete_photo_cd),
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                    )
                                                }
                                            }
                                            Column(modifier = Modifier.padding(8.dp)) {
                                                Text(
                                                    text = "${asset.width}×${asset.height}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                )
                                                Text(
                                                    text = formatBytes(asset.fileSizeBytes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
            }

            if (showDeleteDialog) {
                AlertDialog(
                    onDismissRequest = { showDeleteDialog = false },
                    title = { Text(stringResource(R.string.project_delete_confirm_title)) },
                    text = {
                        Text(stringResource(R.string.project_delete_confirm_body, project.name))
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showDeleteDialog = false
                                onDeleteConfirm()
                            },
                            modifier = Modifier.testTag("project_delete_confirm_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.project_confirm_delete),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteDialog = false }) {
                            Text(stringResource(R.string.project_confirm_cancel))
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
