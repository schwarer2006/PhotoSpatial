package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.ProjectListCard
import com.example.ui.viewmodel.LibraryFilter
import com.example.ui.viewmodel.LibrarySort
import com.example.ui.viewmodel.LibraryUiState

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    onSearchQueryChanged: (String) -> Unit,
    onFilterChanged: (LibraryFilter) -> Unit,
    onSortChanged: (LibrarySort) -> Unit,
    onProjectClick: (String) -> Unit,
    onCreateProjectClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.library_title),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            item {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChanged,
                    placeholder = { Text(stringResource(R.string.library_search_placeholder)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChanged("") }) {
                                Icon(
                                    imageVector = Icons.Outlined.Clear,
                                    contentDescription = stringResource(R.string.common_close),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_search_input"),
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = uiState.filter == LibraryFilter.ACTIVE,
                            onClick = { onFilterChanged(LibraryFilter.ACTIVE) },
                            label = { Text(stringResource(R.string.library_filter_active)) },
                            modifier = Modifier.testTag("library_filter_active"),
                        )
                        FilterChip(
                            selected = uiState.filter == LibraryFilter.ALL,
                            onClick = { onFilterChanged(LibraryFilter.ALL) },
                            label = { Text(stringResource(R.string.library_filter_all)) },
                            modifier = Modifier.testTag("library_filter_all"),
                        )
                        FilterChip(
                            selected = uiState.filter == LibraryFilter.ARCHIVED,
                            onClick = { onFilterChanged(LibraryFilter.ARCHIVED) },
                            label = { Text(stringResource(R.string.library_filter_archived)) },
                            modifier = Modifier.testTag("library_filter_archived"),
                        )
                    }
                    FilterChip(
                        selected = uiState.sort == LibrarySort.NAME,
                        onClick = {
                            onSortChanged(
                                if (uiState.sort == LibrarySort.RECENT) LibrarySort.NAME else LibrarySort.RECENT,
                            )
                        },
                        label = {
                            Text(
                                if (uiState.sort == LibrarySort.RECENT) {
                                    stringResource(R.string.library_sort_recent)
                                } else {
                                    stringResource(R.string.library_sort_name)
                                },
                            )
                        },
                        modifier = Modifier.testTag("library_sort_toggle"),
                    )
                }
            }

            if (uiState.projects.isEmpty() && !uiState.isLoading) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_empty_state"),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = if (uiState.totalCount == 0) {
                                    stringResource(R.string.library_empty_title)
                                } else {
                                    stringResource(R.string.library_no_match)
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.library_empty_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(uiState.projects, key = { it.id }) { project ->
                    ProjectListCard(
                        project = project,
                        onClick = { onProjectClick(project.id) },
                        testTag = "library_project_${project.id}",
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = onCreateProjectClick,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .minimumInteractiveComponentSize()
                .testTag("library_create_fab"),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.library_fab_create),
            )
        }
    }
}
