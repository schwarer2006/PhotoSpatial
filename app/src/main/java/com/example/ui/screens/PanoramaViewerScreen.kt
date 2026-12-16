package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.BorderAll
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.components.formatBytes
import com.example.ui.viewmodel.PanoramaViewerUiState
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun PanoramaViewerScreen(
    uiState: PanoramaViewerUiState,
    onToggleBoundaries: () -> Unit,
    onToggleOriginalsStrip: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onInspectOriginal: (com.example.core.domain.model.CapturedImageAsset?) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = uiState.isFullscreen || uiState.inspectedPhoto != null) {
        if (uiState.inspectedPhoto != null) {
            onInspectOriginal(null)
        } else if (uiState.isFullscreen) {
            onToggleFullscreen()
        }
    }

    var zoom by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val fitToScreen: () -> Unit = {
        zoom = 1f
        panOffset = Offset.Zero
    }
    val resetView: () -> Unit = {
        zoom = 1f
        panOffset = Offset.Zero
    }

    val checkerboardDark = MaterialTheme.colorScheme.background
    val checkerboardLight = MaterialTheme.colorScheme.surfaceVariant
    val boundaryColor = MaterialTheme.colorScheme.secondary
    val referenceColor = MaterialTheme.colorScheme.tertiary

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (uiState.isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        } else if (uiState.panorama == null || uiState.panoramaBitmap == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.viewer_no_panorama),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                OutlinedButton(
                    onClick = onBackClick,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(stringResource(R.string.cd_navigate_back))
                }
            }
        } else {
            val pano = uiState.panorama
            val bmp = uiState.panoramaBitmap
            val imageBmp = remember(bmp) { bmp.asImageBitmap() }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .testTag("viewer_canvas")
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            val nextZoom = (zoom * gestureZoom).coerceIn(0.5f, 8f)
                            zoom = nextZoom
                            panOffset += pan
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (zoom > 1.25f) {
                                    resetView()
                                } else {
                                    zoom = 2.5f
                                }
                            },
                        )
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Draw checkerboard transparency backing so unphotographed regions are clearly transparent
                    val tile = 22.dp.toPx()
                    val cols = (size.width / tile).toInt() + 1
                    val rows = (size.height / tile).toInt() + 1
                    for (r in 0..rows) {
                        for (c in 0..cols) {
                            val color = if ((r + c) % 2 == 0) checkerboardDark else checkerboardLight
                            drawRect(
                                color = color,
                                topLeft = Offset(c * tile, r * tile),
                                size = Size(tile, tile),
                            )
                        }
                    }

                    // Base Fit-to-Screen scale preserving exact panorama aspect ratio
                    val fitScale = min(
                        size.width / imageBmp.width.toFloat(),
                        size.height / imageBmp.height.toFloat(),
                    ) * 0.94f
                    val drawnW = imageBmp.width * fitScale * zoom
                    val drawnH = imageBmp.height * fitScale * zoom
                    val left = (size.width - drawnW) / 2f + panOffset.x
                    val top = (size.height - drawnH) / 2f + panOffset.y

                    drawImage(
                        image = imageBmp,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(imageBmp.width, imageBmp.height),
                        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                        dstSize = IntSize(drawnW.roundToInt().coerceAtLeast(1), drawnH.roundToInt().coerceAtLeast(1)),
                    )

                    // Optional Registered Image Boundaries overlay
                    if (uiState.showBoundaries) {
                        pano.placements.forEach { placement ->
                            val corners = placement.normalizedCorners
                            if (corners.size == 4) {
                                val path = Path()
                                corners.forEachIndexed { idx, pt ->
                                    val px = left + pt.x.toFloat() * drawnW
                                    val py = top + pt.y.toFloat() * drawnH
                                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                                }
                                path.close()
                                drawPath(
                                    path = path,
                                    color = if (placement.isReference) referenceColor else boundaryColor,
                                    style = Stroke(width = if (placement.isReference) 3.dp.toPx() else 1.8.dp.toPx()),
                                )
                            }
                        }
                    }
                }
            }

            // Fullscreen floating exit button when HUD hidden
            if (uiState.isFullscreen) {
                Surface(
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp),
                ) {
                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("viewer_exit_fullscreen_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FullscreenExit,
                            contentDescription = stringResource(R.string.viewer_fullscreen_cd),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            } else {
                // Top Control Bar
                Surface(
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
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
                                        .testTag("viewer_back_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.cd_navigate_back),
                                        tint = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                                Column {
                                    Text(
                                        text = stringResource(R.string.viewer_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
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
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = fitToScreen,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("viewer_fit_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CenterFocusStrong,
                                        contentDescription = stringResource(R.string.viewer_fit_screen_cd),
                                        tint = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                                IconButton(
                                    onClick = resetView,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("viewer_reset_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.RestartAlt,
                                        contentDescription = stringResource(R.string.viewer_reset_view_cd),
                                        tint = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                                IconButton(
                                    onClick = onToggleBoundaries,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("viewer_boundaries_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.BorderAll,
                                        contentDescription = stringResource(R.string.viewer_boundaries_cd),
                                        tint = if (uiState.showBoundaries) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                                IconButton(
                                    onClick = onToggleOriginalsStrip,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("viewer_originals_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PhotoLibrary,
                                        contentDescription = stringResource(R.string.viewer_originals_cd),
                                        tint = if (uiState.showOriginalsStrip) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                                IconButton(
                                    onClick = onToggleFullscreen,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("viewer_fullscreen_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Fullscreen,
                                        contentDescription = stringResource(R.string.viewer_fullscreen_cd),
                                        tint = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Originals Strip & Zoom Readout
                Surface(
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.86f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Zoom ${(zoom * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                            Text(
                                text = "SHA-256 ${pano.sha256.take(12)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (uiState.showOriginalsStrip && uiState.photos.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(uiState.photos, key = { it.id }) { asset ->
                                    val isRef = pano.placements.any { it.imageId == asset.id && it.isReference }
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        border = BorderStroke(
                                            1.5.dp,
                                            if (isRef) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                                        ),
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(MaterialTheme.shapes.small)
                                            .clickable { onInspectOriginal(asset) }
                                            .testTag("viewer_original_thumb_${asset.id}"),
                                    ) {
                                        Box {
                                            AsyncImage(
                                                model = File(asset.absolutePath),
                                                contentDescription = asset.fileName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                            if (isRef) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.tertiary,
                                                    modifier = Modifier.align(Alignment.TopStart),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.viewer_reference_badge),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onTertiary,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Original Image Inspector Dialog
        uiState.inspectedPhoto?.let { photo ->
            AlertDialog(
                onDismissRequest = { onInspectOriginal(null) },
                title = { Text(stringResource(R.string.viewer_inspect_original_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AsyncImage(
                            model = File(photo.absolutePath),
                            contentDescription = photo.fileName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(MaterialTheme.shapes.small),
                        )
                        Text(
                            text = "${photo.fileName} • ${photo.width}×${photo.height} • ${formatBytes(photo.fileSizeBytes)}",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            text = "EXIF=${photo.exifTagOrientation} (${photo.orientationDegrees}°) • SHA-256 ${photo.sha256.take(16)}…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { onInspectOriginal(null) }) {
                        Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.common_close))
                    }
                },
            )
        }
    }
}
