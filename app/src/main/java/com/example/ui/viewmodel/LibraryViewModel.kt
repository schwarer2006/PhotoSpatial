package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.ProjectRepository
import com.example.core.domain.model.ProjectStatus
import com.example.core.domain.model.SpatialProject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class LibraryFilter {
    ALL, ACTIVE, ARCHIVED
}

enum class LibrarySort {
    RECENT, NAME
}

data class LibraryUiState(
    val projects: List<SpatialProject> = emptyList(),
    val totalCount: Int = 0,
    val searchQuery: String = "",
    val filter: LibraryFilter = LibraryFilter.ACTIVE,
    val sort: LibrarySort = LibrarySort.RECENT,
    val isLoading: Boolean = true,
)

class LibraryViewModel(
    projectRepository: ProjectRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val filter = MutableStateFlow(LibraryFilter.ACTIVE)
    private val sort = MutableStateFlow(LibrarySort.RECENT)

    val uiState: StateFlow<LibraryUiState> = combine(
        projectRepository.observeAllProjects(),
        searchQuery,
        filter,
        sort,
    ) { allProjects, query, activeFilter, activeSort ->
        val filtered = allProjects
            .filter { project ->
                when (activeFilter) {
                    LibraryFilter.ALL -> true
                    LibraryFilter.ACTIVE -> project.status != ProjectStatus.ARCHIVED
                    LibraryFilter.ARCHIVED -> project.status == ProjectStatus.ARCHIVED
                }
            }
            .filter { project ->
                if (query.isBlank()) true
                else {
                    val q = query.trim().lowercase()
                    project.name.lowercase().contains(q) ||
                        project.locationName.lowercase().contains(q) ||
                        project.description.lowercase().contains(q) ||
                        project.tags.any { it.lowercase().contains(q) }
                }
            }
            .let { list ->
                when (activeSort) {
                    LibrarySort.RECENT -> list.sortedByDescending { it.updatedAt }
                    LibrarySort.NAME -> list.sortedBy { it.name.lowercase() }
                }
            }

        LibraryUiState(
            projects = filtered,
            totalCount = allProjects.size,
            searchQuery = query,
            filter = activeFilter,
            sort = activeSort,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState(),
    )

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
    }

    fun onFilterChanged(newFilter: LibraryFilter) {
        filter.value = newFilter
    }

    fun onSortChanged(newSort: LibrarySort) {
        sort.value = newSort
    }

    class Factory(private val projectRepository: ProjectRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            LibraryViewModel(projectRepository) as T
    }
}
