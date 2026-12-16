package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.ProjectRepository
import com.example.core.data.SettingsRepository
import com.example.core.domain.model.SharingLicense
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NewProjectUiState(
    val name: String = "",
    val description: String = "",
    val locationName: String = "",
    val author: String = "",
    val tagsText: String = "",
    val license: SharingLicense = SharingLicense.CC_BY_NC_ND,
    val nameError: Boolean = false,
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val createdProjectId: String? = null,
    val startCaptureAfterCreate: Boolean = false,
)

class NewProjectViewModel(
    private val projectRepository: ProjectRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NewProjectUiState())
    val uiState: StateFlow<NewProjectUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val defaults = settingsRepository.settings.first()
            _uiState.update { it.copy(license = defaults.sharingLicense) }
        }
    }

    fun updateName(value: String) = _uiState.update {
        it.copy(name = value, nameError = false, saveError = null)
    }

    fun updateDescription(value: String) = _uiState.update { it.copy(description = value) }
    fun updateLocationName(value: String) = _uiState.update { it.copy(locationName = value) }
    fun updateAuthor(value: String) = _uiState.update { it.copy(author = value) }
    fun updateTagsText(value: String) = _uiState.update { it.copy(tagsText = value) }
    fun updateLicense(value: SharingLicense) = _uiState.update { it.copy(license = value) }

    fun createProject(openCameraAfterCreate: Boolean = false) {
        val current = _uiState.value
        if (current.name.isBlank()) {
            _uiState.update { it.copy(nameError = true) }
            return
        }
        if (current.isSaving) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, saveError = null) }
            val tags = current.tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val result = projectRepository.createProject(
                name = current.name,
                description = current.description,
                locationName = current.locationName,
                author = current.author,
                license = current.license,
                tags = tags,
            )
            result.fold(
                onSuccess = { project ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            createdProjectId = project.id,
                            startCaptureAfterCreate = openCameraAfterCreate,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isSaving = false, saveError = error.message ?: "Unable to create project")
                    }
                },
            )
        }
    }

    class Factory(
        private val projectRepository: ProjectRepository,
        private val settingsRepository: SettingsRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            NewProjectViewModel(projectRepository, settingsRepository) as T
    }
}
