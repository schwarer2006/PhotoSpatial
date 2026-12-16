package com.example.ui.viewmodel

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.common.AppLogger
import com.example.core.data.ProjectRepository
import com.example.core.data.SettingsRepository
import com.example.core.domain.model.CapturedImageAsset
import com.example.core.domain.model.SpatialOrientationSample
import com.example.core.domain.model.SpatialProject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SpatialCaptureUiState(
    val project: SpatialProject? = null,
    val capturedPhotos: List<CapturedImageAsset> = emptyList(),
    val isCapturing: Boolean = false,
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val flashMode: Int = ImageCapture.FLASH_MODE_OFF,
    val ghostOverlayEnabled: Boolean = true,
    val ghostOpacity: Float = 0.28f,
    val captureHintsEnabled: Boolean = true,
    val gyroscopeEnabled: Boolean = true,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

class SpatialCaptureViewModel(
    private val projectId: String,
    private val projectRepository: ProjectRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SpatialCaptureUiState())
    val uiState: StateFlow<SpatialCaptureUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                projectRepository.observeProject(projectId),
                projectRepository.observeProjectImages(projectId),
                settingsRepository.settings,
            ) { project, images, settings ->
                Triple(project, images, settings)
            }.collect { (project, images, settings) ->
                _uiState.update { current ->
                    current.copy(
                        project = project,
                        capturedPhotos = images,
                        captureHintsEnabled = settings.captureHintsEnabled,
                        gyroscopeEnabled = settings.gyroscopeEnabled,
                    )
                }
            }
        }
    }

    suspend fun createPhotoOutputFile(): File {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        return projectRepository.prepareOriginalPhotoFile(projectId, "PS_$stamp.jpg")
    }

    fun onCaptureStarted() {
        _uiState.update { it.copy(isCapturing = true, errorMessage = null, statusMessage = null) }
    }

    fun onPhotoSaved(photoFile: File, orientation: SpatialOrientationSample) {
        viewModelScope.launch {
            projectRepository.recordCapturedPhoto(
                projectId = projectId,
                photoFile = photoFile,
                orientation = orientation,
            ).fold(
                onSuccess = { asset ->
                    _uiState.update {
                        it.copy(
                            isCapturing = false,
                            statusMessage = asset.fileName,
                            errorMessage = null,
                        )
                    }
                },
                onFailure = { error ->
                    AppLogger.e("SpatialCaptureVM", "Failed saving captured photo", error)
                    _uiState.update {
                        it.copy(
                            isCapturing = false,
                            errorMessage = error.message ?: "Failed to save captured photo",
                        )
                    }
                },
            )
        }
    }

    fun onCaptureFailed(message: String) {
        AppLogger.e("SpatialCaptureVM", "CameraX capture failed: $message")
        _uiState.update { it.copy(isCapturing = false, errorMessage = message) }
    }

    fun undoLastPhoto() {
        val latest = _uiState.value.capturedPhotos.firstOrNull() ?: return
        viewModelScope.launch {
            projectRepository.deleteCapturedPhoto(projectId, latest.id)
        }
    }

    fun toggleLensFacing() {
        _uiState.update {
            val next = if (it.lensFacing == CameraSelector.LENS_FACING_BACK) {
                CameraSelector.LENS_FACING_FRONT
            } else {
                CameraSelector.LENS_FACING_BACK
            }
            it.copy(lensFacing = next)
        }
    }

    fun cycleFlashMode() {
        _uiState.update {
            val next = when (it.flashMode) {
                ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO
                ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
                else -> ImageCapture.FLASH_MODE_OFF
            }
            it.copy(flashMode = next)
        }
    }

    fun toggleGhostOverlay() {
        _uiState.update { it.copy(ghostOverlayEnabled = !it.ghostOverlayEnabled) }
    }

    fun setGhostOpacity(opacity: Float) {
        _uiState.update { it.copy(ghostOpacity = opacity.coerceIn(0f, 0.65f)) }
    }

    class Factory(
        private val projectId: String,
        private val projectRepository: ProjectRepository,
        private val settingsRepository: SettingsRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SpatialCaptureViewModel(projectId, projectRepository, settingsRepository) as T
    }
}
