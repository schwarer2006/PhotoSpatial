package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.ProjectRepository
import com.example.core.data.SettingsRepository
import com.example.core.domain.model.CapturedImageAsset
import com.example.core.domain.model.OriginalIntegrityReport
import com.example.core.domain.model.PairwiseRegistrationDiagnostic
import com.example.core.domain.model.PanoramaResult
import com.example.core.domain.model.QualityProfile
import com.example.core.domain.model.SpatialProject
import com.example.core.domain.model.StitchingProgress
import com.example.core.domain.model.StitchingRunSummary
import com.example.core.domain.model.StitchingStage
import com.example.core.vision.OpenCVInitializer
import com.example.core.vision.OpenCVRuntimeInfo
import com.example.core.vision.PanoramaStitchingEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProcessingUiState(
    val isLoading: Boolean = true,
    val project: SpatialProject? = null,
    val photos: List<CapturedImageAsset> = emptyList(),
    val selectedProfile: QualityProfile = QualityProfile.BALANCED,
    val openCVInfo: OpenCVRuntimeInfo = OpenCVRuntimeInfo(false, "", emptyList(), "pending"),
    val integrityReport: OriginalIntegrityReport? = null,
    val latestRun: StitchingRunSummary? = null,
    val registrations: List<PairwiseRegistrationDiagnostic> = emptyList(),
    val activePanorama: PanoramaResult? = null,
    val progress: StitchingProgress = StitchingProgress(),
    val isRunning: Boolean = false,
    val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ProcessingViewModel(
    private val projectId: String,
    private val projectRepository: ProjectRepository,
    private val settingsRepository: SettingsRepository,
    private val stitchingEngine: PanoramaStitchingEngine,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ProcessingUiState(openCVInfo = OpenCVInitializer.ensureInitialized()),
    )
    val uiState: StateFlow<ProcessingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val report = projectRepository.reconcileAndVerifyOriginals(projectId).getOrNull()
            _uiState.update { it.copy(integrityReport = report) }
        }

        viewModelScope.launch {
            settingsRepository.settings.collect { userSettings ->
                _uiState.update { current ->
                    if (current.isRunning) current else current.copy(selectedProfile = userSettings.qualityProfile)
                }
            }
        }

        val latestRunFlow = projectRepository.observeLatestStitchingRun(projectId)
        val registrationsFlow = latestRunFlow.flatMapLatest { run ->
            if (run == null) flowOf(emptyList()) else projectRepository.observeRegistrationsForRun(run.runId)
        }

        viewModelScope.launch {
            combine(
                projectRepository.observeProject(projectId),
                projectRepository.observeProjectImages(projectId),
                latestRunFlow,
                registrationsFlow,
                projectRepository.observeActivePanorama(projectId),
            ) { project, photos, latestRun, regs, pano ->
                ProcessingSnapshot(project, photos, latestRun, regs, pano)
            }.collect { snap ->
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        project = snap.project,
                        photos = snap.photos,
                        latestRun = snap.latestRun,
                        registrations = snap.registrations,
                        activePanorama = snap.activePanorama,
                    )
                }
            }
        }
    }

    fun selectProfile(profile: QualityProfile) {
        if (_uiState.value.isRunning) return
        _uiState.update { it.copy(selectedProfile = profile, errorMessage = null) }
    }

    fun startStitching() {
        if (_uiState.value.isRunning) return
        if (_uiState.value.photos.size < 2) {
            _uiState.update {
                it.copy(errorMessage = "At least 2 overlapping photos are required for stitching.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRunning = true,
                    errorMessage = null,
                    progress = StitchingProgress(StitchingStage.INITIALIZING_OPENCV, 5, "Starting…"),
                )
            }
            val result = stitchingEngine.stitchProject(
                projectId = projectId,
                qualityProfile = _uiState.value.selectedProfile,
                onProgress = { prog ->
                    _uiState.update { it.copy(progress = prog) }
                },
            )
            val integrity = projectRepository.reconcileAndVerifyOriginals(projectId).getOrNull()
            _uiState.update { current ->
                current.copy(
                    isRunning = false,
                    integrityReport = integrity ?: current.integrityReport,
                    errorMessage = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    private data class ProcessingSnapshot(
        val project: SpatialProject?,
        val photos: List<CapturedImageAsset>,
        val latestRun: StitchingRunSummary?,
        val registrations: List<PairwiseRegistrationDiagnostic>,
        val activePanorama: PanoramaResult?,
    )

    class Factory(
        private val projectId: String,
        private val projectRepository: ProjectRepository,
        private val settingsRepository: SettingsRepository,
        private val stitchingEngine: PanoramaStitchingEngine,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ProcessingViewModel(projectId, projectRepository, settingsRepository, stitchingEngine) as T
    }
}
