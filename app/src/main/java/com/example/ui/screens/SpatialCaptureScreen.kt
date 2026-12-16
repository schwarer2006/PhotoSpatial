package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.FlashAuto
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.sensors.SpatialSensorTracker
import com.example.ui.components.SpatialCameraView
import com.example.ui.components.captureOriginalPhoto
import com.example.ui.viewmodel.SpatialCaptureUiState
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ExecutorService
import kotlin.math.roundToInt

@Composable
fun SpatialCaptureScreen(
    uiState: SpatialCaptureUiState,
    captureExecutor: ExecutorService,
    createOutputFile: suspend () -> File,
    onCaptureStarted: () -> Unit,
    onPhotoSaved: (File, com.example.core.domain.model.SpatialOrientationSample) -> Unit,
    onCaptureFailed: (String) -> Unit,
    onUndoClick: () -> Unit,
    onToggleLens: () -> Unit,
    onCycleFlash: () -> Unit,
    onToggleGhost: () -> Unit,
    onGhostOpacityChanged: (Float) -> Unit,
    onFinishClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    val sensorTracker = remember(context) { SpatialSensorTracker(context) }
    val orientation by sensorTracker.orientation.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner, uiState.gyroscopeEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && uiState.gyroscopeEnabled) {
                sensorTracker.start()
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                sensorTracker.stop()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (uiState.gyroscopeEnabled) {
            sensorTracker.start()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sensorTracker.stop()
        }
    }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (!hasCameraPermission) {
            PermissionRequiredCard(
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onBackClick = onBackClick,
                modifier = Modifier.align(Alignment.Center),
            )
        } else if (cameraError != null) {
            CameraUnavailableCard(
                message = cameraError ?: stringResource(R.string.capture_camera_unavailable),
                onBackClick = onBackClick,
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            SpatialCameraView(
                lensFacing = uiState.lensFacing,
                flashMode = uiState.flashMode,
                orientation = orientation,
                showAlignmentFrame = uiState.captureHintsEnabled,
                captureExecutor = captureExecutor,
                onImageCaptureReady = { imageCapture = it },
                onCameraUnavailable = { cameraError = it },
                modifier = Modifier.fillMaxSize(),
            )

            // Previous-frame Ghost Image Overlay
            val latestPhoto = uiState.capturedPhotos.firstOrNull()
            if (uiState.ghostOverlayEnabled && latestPhoto != null) {
                AsyncImage(
                    model = File(latestPhoto.absolutePath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(uiState.ghostOpacity),
                )
            }
        }

        // Top HUD Bar
        Surface(
            color = MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                                .testTag("capture_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_navigate_back),
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        Column {
                            Text(
                                text = uiState.project?.name ?: stringResource(R.string.capture_screen_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                            )
                            val countText = stringResource(
                                R.string.capture_photos_count,
                                uiState.capturedPhotos.size,
                            )
                            val imuText = if (orientation.sensorAvailable && uiState.gyroscopeEnabled) {
                                " • Y:${orientation.yawDeg.roundToInt()}° P:${orientation.pitchDeg.roundToInt()}° R:${orientation.rollDeg.roundToInt()}°"
                            } else {
                                ""
                            }
                            Text(
                                text = countText + imuText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleGhost,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("capture_ghost_toggle"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Layers,
                                contentDescription = stringResource(R.string.capture_ghost_cd),
                                tint = if (uiState.ghostOverlayEnabled) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        IconButton(
                            onClick = onCycleFlash,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("capture_flash_toggle"),
                        ) {
                            Icon(
                                imageVector = when (uiState.flashMode) {
                                    ImageCapture.FLASH_MODE_AUTO -> Icons.Outlined.FlashAuto
                                    ImageCapture.FLASH_MODE_ON -> Icons.Outlined.FlashOn
                                    else -> Icons.Outlined.FlashOff
                                },
                                contentDescription = stringResource(R.string.capture_flash_cd),
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        IconButton(
                            onClick = onToggleLens,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("capture_lens_switch"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Cameraswitch,
                                contentDescription = stringResource(R.string.capture_switch_lens_cd),
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }

                if (uiState.ghostOverlayEnabled && uiState.capturedPhotos.isNotEmpty() && hasCameraPermission && cameraError == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.capture_ghost_opacity,
                                (uiState.ghostOpacity * 100).roundToInt(),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Slider(
                            value = uiState.ghostOpacity,
                            onValueChange = onGhostOpacityChanged,
                            valueRange = 0f..0.65f,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Bottom Capture Controls & Spatial Strip
        Surface(
            color = MaterialTheme.colorScheme.background.copy(alpha = 0.82f),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (uiState.errorMessage != null) {
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (uiState.captureHintsEnabled && hasCameraPermission && cameraError == null) {
                    Text(
                        text = uiState.statusMessage?.let { "Saved: $it" }
                            ?: stringResource(R.string.capture_hint_ready),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (uiState.capturedPhotos.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(uiState.capturedPhotos.take(8), key = { it.id }) { asset ->
                            Surface(
                                shape = MaterialTheme.shapes.extraSmall,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                                modifier = Modifier.size(48.dp),
                            ) {
                                AsyncImage(
                                    model = File(asset.absolutePath),
                                    contentDescription = asset.fileName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Undo last shot
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .clickable(enabled = uiState.capturedPhotos.isNotEmpty() && !uiState.isCapturing) {
                                onUndoClick()
                            }
                            .testTag("capture_undo_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Undo,
                                contentDescription = stringResource(R.string.capture_undo_cd),
                                tint = if (uiState.capturedPhotos.isNotEmpty()) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                },
                            )
                        }
                    }

                    // Primary Shutter Button
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondary,
                        border = BorderStroke(3.dp, MaterialTheme.colorScheme.onBackground),
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .clickable(
                                enabled = hasCameraPermission && cameraError == null && imageCapture != null && !uiState.isCapturing,
                            ) {
                                val capture = imageCapture ?: return@clickable
                                val orientationSnapshot = orientation
                                onCaptureStarted()
                                scope.launch {
                                    val destFile = createOutputFile()
                                    captureOriginalPhoto(
                                        imageCapture = capture,
                                        outputFile = destFile,
                                        captureExecutor = captureExecutor,
                                        onSaved = { saved -> onPhotoSaved(saved, orientationSnapshot) },
                                        onError = { err -> onCaptureFailed(err) },
                                    )
                                }
                            }
                            .testTag("capture_shutter_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (uiState.isCapturing) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(28.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = stringResource(R.string.capture_shutter_cd),
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                    }

                    // Finish Session Button
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onFinishClick)
                            .testTag("capture_finish_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = stringResource(R.string.capture_finish_cd),
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRequiredCard(
    onRequestPermission: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .padding(24.dp)
            .fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.capture_permission_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.capture_permission_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onRequestPermission,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("capture_grant_permission_button"),
            ) {
                Text(stringResource(R.string.capture_permission_grant))
            }
            OutlinedButton(
                onClick = onBackClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize(),
            ) {
                Text(stringResource(R.string.cd_navigate_back))
            }
        }
    }
}

@Composable
private fun CameraUnavailableCard(
    message: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .padding(24.dp)
            .fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.capture_camera_unavailable),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onBackClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize(),
            ) {
                Text(stringResource(R.string.cd_navigate_back))
            }
        }
    }
}
