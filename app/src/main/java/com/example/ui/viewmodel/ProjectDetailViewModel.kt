package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.ProjectRepository
import com.example.core.domain.model.CaptureSession
import com.example.core.domain.model.CapturedImageAsset
import com.example.core.domain.model.SharingLicense
import com.example.core.domain.model.SpatialProject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProjectDetailUiState(
    val isLoading: Boolean = true,
    val project: SpatialProject? = null,
    val sessions: List<CaptureSession> = emptyList(),
    val capturedPhotos: List<CapturedImageAsset> = emptyList(),
    val integrityVerified: Boolean = false,
    val editName: String = "",
    val editDescription: String = "",
    val editLocationName: String = "",
    val editAuthor: String = "",
    val editTagsText: String = "",
    val editLicense: SharingLicense = SharingLicense.CC_BY_NC_ND,
    val nameError: Boolean = false,
    val isSaving: Boolean = false,
    val savedBannerVisible: Boolean = false,
    val duplicatedProjectId: String? = null,
    val deleted: Boolean = false,
)

class ProjectDetailViewModel(
    private val projectId: String,
    private val projectRepository: ProjectRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProjectDetailUiState())
    val uiState: StateFlow<ProjectDetailUiState> = _uiState.asStateFlow()

    private var formInitialized = false

    init {
        viewModelScope.launch {
            combine(
                projectRepository.observeProject(projectId),
                projectRepository.observeSessions(projectId),
                projectRepository.observeProjectImages(projectId),
            ) { project, sessions, photos ->
                Triple(project, sessions, photos)
            }.collect { (project, sessions, photos) ->
                val verified = if (project != null) {
                    projectRepository.verifyIntegrity(projectId)
                } else {
                    false
                }
                _uiState.update { current ->
                    if (project == null) {
                        current.copy(isLoading = false, project = null, sessions = emptyList(), capturedPhotos = emptyList())
                    } else if (!formInitialized) {
                        formInitialized = true
                        current.copy(
                            isLoading = false,
                            project = project,
                            sessions = sessions,
                            capturedPhotos = photos,
                            integrityVerified = verified,
                            editName = project.name,
                            editDescription = project.description,
                            editLocationName = project.locationName,
                            editAuthor = project.author,
                            editTagsText = project.tags.joinToString(", "),
                            editLicense = project.license,
                        )
                    } else {
                        current.copy(
                            isLoading = false,
                            project = project,
                            sessions = sessions,
                            capturedPhotos = photos,
                            integrityVerified = verified,
                        )
                    }
                }
            }
        }
    }

    fun updateName(value: String) = _uiState.update {
        it.copy(editName = value, nameError = false, savedBannerVisible = false)
    }

    fun updateDescription(value: String) = _uiState.update {
        it.copy(editDescription = value, savedBannerVisible = false)
    }

    fun updateLocationName(value: String) = _uiState.update {
        it.copy(editLocationName = value, savedBannerVisible = false)
    }

    fun updateAuthor(value: String) = _uiState.update {
        it.copy(editAuthor = value, savedBannerVisible = false)
    }

    fun updateTagsText(value: String) = _uiState.update {
        it.copy(editTagsText = value, savedBannerVisible = false)
    }

    fun updateLicense(value: SharingLicense) = _uiState.update {
        it.copy(editLicense = value, savedBannerVisible = false)
    }

    fun saveProperties() {
        val current = _uiState.value
        val existing = current.project ?: return
        if (current.editName.isBlank()) {
            _uiState.update { it.copy(nameError = true) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val tags = current.editTagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val res = projectRepository.updateProjectProperties(
                projectId = existing.id,
                name = current.editName,
                description = current.editDescription,
                locationName = current.editLocationName,
                latitude = existing.latitude,
                longitude = existing.longitude,
                author = current.editAuthor,
                license = current.editLicense,
                tags = tags,
            )
            val verified = projectRepository.verifyIntegrity(existing.id)
            _uiState.update {
                it.copy(
                    isSaving = false,
                    integrityVerified = verified,
                    savedBannerVisible = res.isSuccess,
                )
            }
        }
    }

    fun toggleArchive() {
        val project = _uiState.value.project ?: return
        val archive = project.status != com.example.core.domain.model.ProjectStatus.ARCHIVED
        viewModelScope.launch {
            projectRepository.setArchived(project.id, archive)
        }
    }

    fun duplicateProject() {
        val project = _uiState.value.project ?: return
        viewModelScope.launch {
            projectRepository.duplicateProject(project.id).onSuccess { copy ->
                _uiState.update { it.copy(duplicatedProjectId = copy.id) }
            }
        }
    }

    fun deleteProject() {
        val project = _uiState.value.project ?: return
        viewModelScope.launch {
            projectRepository.deleteProject(project.id).onSuccess {
                _uiState.update { it.copy(deleted = true) }
            }
        }
    }

    fun deletePhoto(assetId: String) {
        viewModelScope.launch {
            projectRepository.deleteCapturedPhoto(projectId, assetId)
        }
    }

    class Factory(
        private val projectId: String,
        private val projectRepository: ProjectRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ProjectDetailViewModel(projectId, projectRepository) as T
    }
}
