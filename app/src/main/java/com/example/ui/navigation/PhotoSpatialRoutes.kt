package com.example.ui.navigation

object PhotoSpatialRoutes {
    const val ROUTE_HOME = "home"
    const val ROUTE_LIBRARY = "library"
    const val ROUTE_SETTINGS = "settings"
    const val ROUTE_NEW_PROJECT = "new_project"
    const val ROUTE_PROJECT_DETAIL = "project/{projectId}"
    const val ROUTE_CAPTURE = "capture/{projectId}"
    const val ROUTE_PROCESSING = "processing/{projectId}"
    const val ROUTE_PANORAMA_VIEWER = "panorama/{projectId}"
    const val ARG_PROJECT_ID = "projectId"

    fun projectDetail(projectId: String): String = "project/$projectId"
    fun capture(projectId: String): String = "capture/$projectId"
    fun processing(projectId: String): String = "processing/$projectId"
    fun panoramaViewer(projectId: String): String = "panorama/$projectId"
}
