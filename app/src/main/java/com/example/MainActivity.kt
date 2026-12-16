package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ui.PhotoSpatialApp
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {

    private lateinit var cameraCaptureExecutor: ExecutorService

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        cameraCaptureExecutor = Executors.newSingleThreadExecutor()
        val appContainer = (application as PhotoSpatialApplication).container
        setContent {
            PhotoSpatialApp(
                container = appContainer,
                captureExecutor = cameraCaptureExecutor,
            )
        }
    }

    override fun onDestroy() {
        if (::cameraCaptureExecutor.isInitialized) {
            cameraCaptureExecutor.shutdown()
        }
        super.onDestroy()
    }
}
