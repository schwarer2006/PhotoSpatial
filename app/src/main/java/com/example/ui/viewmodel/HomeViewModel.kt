package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.ProjectRepository
import com.example.core.domain.model.SpatialProject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val recentProjects: List<SpatialProject> = emptyList(),
    val totalActiveCount: Int = 0,
    val isLoading: Boolean = true,
)

class HomeViewModel(
    projectRepository: ProjectRepository,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = projectRepository.observeActiveProjects()
        .map { active ->
            HomeUiState(
                recentProjects = active.take(4),
                totalActiveCount = active.size,
                isLoading = false,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(),
        )

    class Factory(private val projectRepository: ProjectRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HomeViewModel(projectRepository) as T
    }
}
