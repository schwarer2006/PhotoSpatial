package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.ProjectRepository
import com.example.core.domain.model.CapturedImageAsset
import com.example.core.domain.model.PanoramaResult
import com.example.core.domain.model.SpatialProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class PanoramaViewerUiState(
    val isLoading: Boolean = true,
    val project: SpatialProject? = null,
    val panorama: PanoramaResult? = null,
    val panoramaBitmap: Bitmap? = null,
    val photos: List<CapturedImageAsset> = emptyList(),
    val showBoundaries: Boolean = true,
    val showOriginalsStrip: Boolean = false,
    val isFullscreen: Boolean = false,
    val inspectedPhoto: CapturedImageAsset? = null,
    val errorMessage: String? = null,
)

class PanoramaViewerViewModel(
    private val projectId: String,
    private val projectRepository: ProjectRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PanoramaViewerUiState())
    val uiState: StateFlow<PanoramaViewerUiState> = _uiState.asStateFlow()

    private var loadedBitmapPath: String? = null

    init {
        viewModelScope.launch {
            combine(
                projectRepository.observeProject(projectId),
                projectRepository.observeActivePanorama(projectId),
                projectRepository.observeProjectImages(projectId),
            ) { project, pano, photos ->
                Triple(project, pano, photos)
            }.collect { (project, pano, photos) ->
                val bmp = if (pano != null && pano.imageAbsolutePath != loadedBitmapPath) {
                    loadBitmapSafely(pano.imageAbsolutePath).also {
                        loadedBitmapPath = pano.imageAbsolutePath
                    }
                } else {
                    _uiState.value.panoramaBitmap
                }
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        project = project,
                        panorama = pano,
                        panoramaBitmap = bmp,
                        photos = photos,
                    )
                }
            }
        }
    }

    private suspend fun loadBitmapSafely(path: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            if (!file.exists()) return@runCatching null
            BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull()
    }

    fun toggleBoundaries() = _uiState.update { it.copy(showBoundaries = !it.showBoundaries) }

    fun toggleOriginalsStrip() = _uiState.update { it.copy(showOriginalsStrip = !it.showOriginalsStrip) }

    fun toggleFullscreen() = _uiState.update { it.copy(isFullscreen = !it.isFullscreen) }

    fun inspectOriginal(asset: CapturedImageAsset?) = _uiState.update { it.copy(inspectedPhoto = asset) }

    override fun onCleared() {
        super.onCleared()
        _uiState.value.panoramaBitmap?.recycle()
    }

    class Factory(
        private val projectId: String,
        private val projectRepository: ProjectRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            PanoramaViewerViewModel(projectId, projectRepository) as T
    }
}
