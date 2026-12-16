package com.example.ui

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.AppContainer
import com.example.R
import com.example.core.domain.model.AppLanguage
import com.example.core.domain.model.UserSettings
import com.example.ui.navigation.PhotoSpatialRoutes
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NewProjectScreen
import com.example.ui.screens.PanoramaViewerScreen
import com.example.ui.screens.ProcessingScreen
import com.example.ui.screens.ProjectDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpatialCaptureScreen
import com.example.ui.theme.PhotoSpatialTheme
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.NewProjectViewModel
import com.example.ui.viewmodel.PanoramaViewerViewModel
import com.example.ui.viewmodel.ProcessingViewModel
import com.example.ui.viewmodel.ProjectDetailViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.SpatialCaptureViewModel
import java.util.Locale
import java.util.concurrent.ExecutorService

private data class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TopDestinations = listOf(
    TopDestination(
        route = PhotoSpatialRoutes.ROUTE_HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home",
    ),
    TopDestination(
        route = PhotoSpatialRoutes.ROUTE_LIBRARY,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Filled.PhotoLibrary,
        unselectedIcon = Icons.Outlined.PhotoLibrary,
        testTag = "nav_library",
    ),
    TopDestination(
        route = PhotoSpatialRoutes.ROUTE_SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings",
    ),
)

@Composable
fun PhotoSpatialApp(
    container: AppContainer,
    captureExecutor: ExecutorService,
) {
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(
        initialValue = UserSettings(),
    )

    val baseContext = LocalContext.current
    val localizedContext = remember(baseContext, settings.language) {
        applyLanguageOverride(baseContext, settings.language)
    }

    CompositionLocalProvider(LocalContext provides localizedContext) {
        PhotoSpatialTheme(themeMode = settings.themeMode) {
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route
            val showTopNav = currentRoute in TopDestinations.map { it.route }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        if (showTopNav && !useNavRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ) {
                                TopDestinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    val label = localizedContext.getString(dest.labelRes)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(dest.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = label,
                                            )
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag(dest.testTag),
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (showTopNav && useNavRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ) {
                                TopDestinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    val label = localizedContext.getString(dest.labelRes)
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(dest.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = label,
                                            )
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag(dest.testTag),
                                    )
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = PhotoSpatialRoutes.ROUTE_HOME,
                            modifier = Modifier.weight(1f),
                        ) {
                            composable(PhotoSpatialRoutes.ROUTE_HOME) {
                                val vm: HomeViewModel = viewModel(
                                    factory = HomeViewModel.Factory(container.projectRepository),
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                HomeScreen(
                                    uiState = uiState,
                                    onCreateProjectClick = {
                                        navController.navigate(PhotoSpatialRoutes.ROUTE_NEW_PROJECT)
                                    },
                                    onOpenLibraryClick = {
                                        navController.navigate(PhotoSpatialRoutes.ROUTE_LIBRARY) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    onOpenProjectClick = { projectId ->
                                        navController.navigate(PhotoSpatialRoutes.projectDetail(projectId))
                                    },
                                )
                            }

                            composable(PhotoSpatialRoutes.ROUTE_LIBRARY) {
                                val vm: LibraryViewModel = viewModel(
                                    factory = LibraryViewModel.Factory(container.projectRepository),
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                LibraryScreen(
                                    uiState = uiState,
                                    onSearchQueryChanged = vm::onSearchQueryChanged,
                                    onFilterChanged = vm::onFilterChanged,
                                    onSortChanged = vm::onSortChanged,
                                    onProjectClick = { projectId ->
                                        navController.navigate(PhotoSpatialRoutes.projectDetail(projectId))
                                    },
                                    onCreateProjectClick = {
                                        navController.navigate(PhotoSpatialRoutes.ROUTE_NEW_PROJECT)
                                    },
                                )
                            }

                            composable(PhotoSpatialRoutes.ROUTE_SETTINGS) {
                                val vm: SettingsViewModel = viewModel(
                                    factory = SettingsViewModel.Factory(container.settingsRepository),
                                )
                                val currentSettings by vm.settings.collectAsStateWithLifecycle()
                                val logs by vm.logs.collectAsStateWithLifecycle()
                                SettingsScreen(
                                    settings = currentSettings,
                                    logs = logs,
                                    onCaptureHintsChanged = vm::setCaptureHints,
                                    onAutosaveChanged = vm::setAutosaveOriginals,
                                    onLocationServicesChanged = vm::setLocationServices,
                                    onGyroscopeChanged = vm::setGyroscope,
                                    onQualityProfileChanged = vm::setQualityProfile,
                                    onSharingLicenseChanged = vm::setSharingLicense,
                                    onThemeModeChanged = vm::setThemeMode,
                                    onLanguageChanged = vm::setLanguage,
                                    onRestoreDefaults = vm::restoreDefaults,
                                )
                            }

                            composable(PhotoSpatialRoutes.ROUTE_NEW_PROJECT) {
                                val vm: NewProjectViewModel = viewModel(
                                    factory = NewProjectViewModel.Factory(
                                        container.projectRepository,
                                        container.settingsRepository,
                                    ),
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                NewProjectScreen(
                                    uiState = uiState,
                                    onNameChanged = vm::updateName,
                                    onDescriptionChanged = vm::updateDescription,
                                    onLocationChanged = vm::updateLocationName,
                                    onAuthorChanged = vm::updateAuthor,
                                    onTagsChanged = vm::updateTagsText,
                                    onLicenseChanged = vm::updateLicense,
                                    onCreateClick = { vm.createProject(openCameraAfterCreate = false) },
                                    onCreateAndCaptureClick = { vm.createProject(openCameraAfterCreate = true) },
                                    onBackClick = { navController.popBackStack() },
                                    onProjectCreated = { projectId, openCamera ->
                                        val dest = if (openCamera) {
                                            PhotoSpatialRoutes.capture(projectId)
                                        } else {
                                            PhotoSpatialRoutes.projectDetail(projectId)
                                        }
                                        navController.navigate(dest) {
                                            popUpTo(PhotoSpatialRoutes.ROUTE_NEW_PROJECT) {
                                                inclusive = true
                                            }
                                        }
                                    },
                                )
                            }

                            composable(
                                route = PhotoSpatialRoutes.ROUTE_PROJECT_DETAIL,
                                arguments = listOf(
                                    navArgument(PhotoSpatialRoutes.ARG_PROJECT_ID) {
                                        type = NavType.StringType
                                    },
                                ),
                            ) { entry ->
                                val projectId = entry.arguments?.getString(PhotoSpatialRoutes.ARG_PROJECT_ID).orEmpty()
                                val vm: ProjectDetailViewModel = viewModel(
                                    key = "project_detail_$projectId",
                                    factory = ProjectDetailViewModel.Factory(
                                        projectId = projectId,
                                        projectRepository = container.projectRepository,
                                    ),
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                ProjectDetailScreen(
                                    uiState = uiState,
                                    onNameChanged = vm::updateName,
                                    onDescriptionChanged = vm::updateDescription,
                                    onLocationChanged = vm::updateLocationName,
                                    onAuthorChanged = vm::updateAuthor,
                                    onTagsChanged = vm::updateTagsText,
                                    onLicenseChanged = vm::updateLicense,
                                    onCaptureClick = {
                                        navController.navigate(PhotoSpatialRoutes.capture(projectId))
                                    },
                                    onCreatePanoramaClick = {
                                        navController.navigate(PhotoSpatialRoutes.processing(projectId))
                                    },
                                    onOpenPanoramaClick = {
                                        navController.navigate(PhotoSpatialRoutes.panoramaViewer(projectId))
                                    },
                                    onDeletePhotoClick = vm::deletePhoto,
                                    onSaveClick = vm::saveProperties,
                                    onDuplicateClick = vm::duplicateProject,
                                    onToggleArchiveClick = vm::toggleArchive,
                                    onDeleteConfirm = vm::deleteProject,
                                    onBackClick = { navController.popBackStack() },
                                    onOpenDuplicatedProject = { copyId ->
                                        navController.navigate(PhotoSpatialRoutes.projectDetail(copyId)) {
                                            popUpTo(PhotoSpatialRoutes.ROUTE_PROJECT_DETAIL) {
                                                inclusive = true
                                            }
                                        }
                                    },
                                )
                            }

                            composable(
                                route = PhotoSpatialRoutes.ROUTE_CAPTURE,
                                arguments = listOf(
                                    navArgument(PhotoSpatialRoutes.ARG_PROJECT_ID) {
                                        type = NavType.StringType
                                    },
                                ),
                            ) { entry ->
                                val projectId = entry.arguments?.getString(PhotoSpatialRoutes.ARG_PROJECT_ID).orEmpty()
                                val vm: SpatialCaptureViewModel = viewModel(
                                    key = "capture_$projectId",
                                    factory = SpatialCaptureViewModel.Factory(
                                        projectId = projectId,
                                        projectRepository = container.projectRepository,
                                        settingsRepository = container.settingsRepository,
                                    ),
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                SpatialCaptureScreen(
                                    uiState = uiState,
                                    captureExecutor = captureExecutor,
                                    createOutputFile = vm::createPhotoOutputFile,
                                    onCaptureStarted = vm::onCaptureStarted,
                                    onPhotoSaved = vm::onPhotoSaved,
                                    onCaptureFailed = vm::onCaptureFailed,
                                    onUndoClick = vm::undoLastPhoto,
                                    onToggleLens = vm::toggleLensFacing,
                                    onCycleFlash = vm::cycleFlashMode,
                                    onToggleGhost = vm::toggleGhostOverlay,
                                    onGhostOpacityChanged = vm::setGhostOpacity,
                                    onFinishClick = {
                                        val returnedToProcessing = navController.popBackStack(
                                            route = PhotoSpatialRoutes.ROUTE_PROCESSING,
                                            inclusive = false,
                                        )
                                        if (!returnedToProcessing) {
                                            navController.navigate(PhotoSpatialRoutes.processing(projectId)) {
                                                popUpTo(PhotoSpatialRoutes.ROUTE_CAPTURE) {
                                                    inclusive = true
                                                }
                                            }
                                        }
                                    },
                                    onBackClick = { navController.popBackStack() },
                                )
                            }

                            composable(
                                route = PhotoSpatialRoutes.ROUTE_PROCESSING,
                                arguments = listOf(
                                    navArgument(PhotoSpatialRoutes.ARG_PROJECT_ID) {
                                        type = NavType.StringType
                                    },
                                ),
                            ) { entry ->
                                val projectId = entry.arguments?.getString(PhotoSpatialRoutes.ARG_PROJECT_ID).orEmpty()
                                val vm: ProcessingViewModel = viewModel(
                                    key = "processing_$projectId",
                                    factory = ProcessingViewModel.Factory(
                                        projectId = projectId,
                                        projectRepository = container.projectRepository,
                                        settingsRepository = container.settingsRepository,
                                        stitchingEngine = container.stitchingEngine,
                                    ),
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                ProcessingScreen(
                                    uiState = uiState,
                                    onSelectProfile = vm::selectProfile,
                                    onStartStitchingClick = vm::startStitching,
                                    onOpenPanoramaClick = {
                                        navController.navigate(PhotoSpatialRoutes.panoramaViewer(projectId))
                                    },
                                    onAddMorePhotosClick = {
                                        navController.navigate(PhotoSpatialRoutes.capture(projectId))
                                    },
                                    onBackClick = { navController.popBackStack() },
                                )
                            }

                            composable(
                                route = PhotoSpatialRoutes.ROUTE_PANORAMA_VIEWER,
                                arguments = listOf(
                                    navArgument(PhotoSpatialRoutes.ARG_PROJECT_ID) {
                                        type = NavType.StringType
                                    },
                                ),
                            ) { entry ->
                                val projectId = entry.arguments?.getString(PhotoSpatialRoutes.ARG_PROJECT_ID).orEmpty()
                                val vm: PanoramaViewerViewModel = viewModel(
                                    key = "viewer_$projectId",
                                    factory = PanoramaViewerViewModel.Factory(
                                        projectId = projectId,
                                        projectRepository = container.projectRepository,
                                    ),
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                PanoramaViewerScreen(
                                    uiState = uiState,
                                    onToggleBoundaries = vm::toggleBoundaries,
                                    onToggleOriginalsStrip = vm::toggleOriginalsStrip,
                                    onToggleFullscreen = vm::toggleFullscreen,
                                    onInspectOriginal = vm::inspectOriginal,
                                    onBackClick = { navController.popBackStack() },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun applyLanguageOverride(context: Context, language: AppLanguage): Context {
    val locale = when (language) {
        AppLanguage.SYSTEM -> return context
        AppLanguage.ENGLISH -> Locale.ENGLISH
        AppLanguage.GERMAN -> Locale.GERMAN
    }
    val config = Configuration(context.resources.configuration)
    config.setLocale(locale)
    return context.createConfigurationContext(config)
}
