package com.example.ui.components

import android.content.Context
import android.view.ViewGroup
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.common.AppLogger
import com.example.core.domain.model.SpatialOrientationSample
import kotlinx.coroutines.delay
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.TimeUnit

/**
 * Custom CameraX spatial camera view with PreviewView, ImageCapture,
 * touch-to-focus metering, and Photosynth-inspired alignment reticle.
 */
@Composable
fun SpatialCameraView(
    lensFacing: Int,
    flashMode: Int,
    orientation: SpatialOrientationSample,
    showAlignmentFrame: Boolean,
    captureExecutor: ExecutorService,
    onImageCaptureReady: (ImageCapture?) -> Unit,
    onCameraUnavailable: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCaptureUseCase by remember { mutableStateOf<ImageCapture?>(null) }
    var focusTapOffset by remember { mutableStateOf<Offset?>(null) }

    // Clear touch-to-focus reticle after 1.2s
    LaunchedEffect(focusTapOffset) {
        if (focusTapOffset != null) {
            delay(1_200L)
            focusTapOffset = null
        }
    }

    // Update flash mode dynamically on bound ImageCapture
    LaunchedEffect(flashMode, imageCaptureUseCase) {
        imageCaptureUseCase?.flashMode = flashMode
    }

    DisposableEffect(lensFacing, previewViewRef, lifecycleOwner) {
        val previewView = previewViewRef ?: return@DisposableEffect onDispose {}
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)

        val listener = Runnable {
            try {
                val cameraProvider = cameraProviderFuture.get()
                val selector = CameraSelector.Builder()
                    .requireLensFacing(lensFacing)
                    .build()

                if (!cameraProvider.hasCamera(selector)) {
                    onCameraUnavailable("Requested camera lens is not available")
                    return@Runnable
                }

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val rotation = previewView.display?.rotation ?: android.view.Surface.ROTATION_0
                val imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setFlashMode(flashMode)
                    .setTargetRotation(rotation)
                    .build()

                cameraProvider.unbindAll()
                val camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    imageCapture,
                )
                boundCamera = camera
                imageCaptureUseCase = imageCapture
                onImageCaptureReady(imageCapture)
            } catch (exc: Exception) {
                AppLogger.e("SpatialCameraView", "Failed binding CameraX use cases", exc)
                onCameraUnavailable(exc.message ?: "Camera initialization error")
            }
        }
        cameraProviderFuture.addListener(listener, mainExecutor)

        onDispose {
            onImageCaptureReady(null)
            runCatching {
                if (cameraProviderFuture.isDone) {
                    cameraProviderFuture.get().unbindAll()
                }
            }
        }
    }

    val frameColor = MaterialTheme.colorScheme.secondary
    val reticleColor = MaterialTheme.colorScheme.tertiary

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("spatial_camera_view")
            .pointerInput(boundCamera, previewViewRef) {
                detectTapGestures { offset ->
                    val camera = boundCamera ?: return@detectTapGestures
                    val pv = previewViewRef ?: return@detectTapGestures
                    focusTapOffset = offset
                    val point = pv.meteringPointFactory.createPoint(offset.x, offset.y)
                    val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
                        .setAutoCancelDuration(3, TimeUnit.SECONDS)
                        .build()
                    camera.cameraControl.startFocusAndMetering(action)
                }
            },
    ) {
        AndroidView(
            factory = { ctx: Context ->
                PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }.also { previewViewRef = it }
            },
            modifier = Modifier.fillMaxSize(),
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (showAlignmentFrame) {
                val padX = size.width * 0.14f
                val padY = size.height * 0.18f
                val frameW = size.width - padX * 2f
                val frameH = size.height - padY * 2f

                // Photosynth-inspired spatial alignment frame
                drawRect(
                    color = frameColor,
                    topLeft = Offset(padX, padY),
                    size = Size(frameW, frameH),
                    style = Stroke(width = 2.5.dp.toPx()),
                )

                val cx = size.width / 2f
                val cy = size.height / 2f

                // Center spatial capture dot
                drawCircle(
                    color = frameColor,
                    radius = 5.dp.toPx(),
                    center = Offset(cx, cy),
                )

                // Live IMU roll horizon guide
                if (orientation.sensorAvailable) {
                    rotate(degrees = -orientation.rollDeg, pivot = Offset(cx, cy)) {
                        drawLine(
                            color = reticleColor.copy(alpha = 0.7f),
                            start = Offset(cx - 28.dp.toPx(), cy),
                            end = Offset(cx - 10.dp.toPx(), cy),
                            strokeWidth = 2.dp.toPx(),
                        )
                        drawLine(
                            color = reticleColor.copy(alpha = 0.7f),
                            start = Offset(cx + 10.dp.toPx(), cy),
                            end = Offset(cx + 28.dp.toPx(), cy),
                            strokeWidth = 2.dp.toPx(),
                        )
                    }
                }
            }

            // Touch-to-focus ring
            focusTapOffset?.let { tap ->
                drawCircle(
                    color = reticleColor,
                    radius = 28.dp.toPx(),
                    center = tap,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
    }
}

fun captureOriginalPhoto(
    imageCapture: ImageCapture,
    outputFile: File,
    captureExecutor: ExecutorService,
    onSaved: (File) -> Unit,
    onError: (String) -> Unit,
) {
    val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()
    imageCapture.takePicture(
        outputOptions,
        captureExecutor,
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                onSaved(outputFile)
            }

            override fun onError(exception: ImageCaptureException) {
                onError(exception.message ?: "ImageCapture failed (${exception.imageCaptureError})")
            }
        },
    )
}
