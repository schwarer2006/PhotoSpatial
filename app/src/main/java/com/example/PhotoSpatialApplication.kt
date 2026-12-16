package com.example

import android.app.Application
import com.example.core.common.AppLogger
import com.example.core.data.DataStoreSettingsRepository
import com.example.core.data.LocalProjectRepository
import com.example.core.data.ProjectRepository
import com.example.core.data.SettingsRepository
import com.example.core.database.PhotoSpatialDatabase
import com.example.core.storage.ProjectStorageManager
import com.example.core.vision.OpenCVInitializer
import com.example.core.vision.PanoramaStitchingEngine

class AppContainer(application: Application) {
    val database: PhotoSpatialDatabase by lazy { PhotoSpatialDatabase.build(application) }
    val storageManager: ProjectStorageManager by lazy { ProjectStorageManager(application) }
    val projectRepository: ProjectRepository by lazy {
        LocalProjectRepository(database = database, storageManager = storageManager)
    }
    val settingsRepository: SettingsRepository by lazy {
        DataStoreSettingsRepository(context = application)
    }
    val stitchingEngine: PanoramaStitchingEngine by lazy {
        PanoramaStitchingEngine(database = database, storageManager = storageManager)
    }
}

class PhotoSpatialApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        val cvInfo = OpenCVInitializer.ensureInitialized()
        AppLogger.i(
            "PhotoSpatialApp",
            "Initialized container v${BuildConfig.VERSION_NAME} | OpenCV=${cvInfo.initialized} (${cvInfo.version}, ${cvInfo.loaderMode})",
        )
    }
}
