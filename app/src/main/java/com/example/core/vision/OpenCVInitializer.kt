package com.example.core.vision

import android.os.Build
import com.example.core.common.AppLogger
import org.opencv.android.OpenCVLoader
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat

data class OpenCVRuntimeInfo(
    val initialized: Boolean,
    val version: String,
    val supportedAbis: List<String>,
    val loaderMode: String,
    val errorMessage: String? = null,
)

/**
 * Thread-safe OpenCV native loader supporting both Android device ABIs
 * (via OpenCVLoader.initLocal) and local JVM/Robolectric host verification.
 */
object OpenCVInitializer {

    private const val TAG = "OpenCVInitializer"

    @Volatile
    private var cachedInfo: OpenCVRuntimeInfo? = null

    fun ensureInitialized(): OpenCVRuntimeInfo {
        cachedInfo?.let { if (it.initialized) return it }
        synchronized(this) {
            cachedInfo?.let { if (it.initialized) return it }
            val abis = Build.SUPPORTED_ABIS?.toList().orEmpty()

            val androidLoaded = runCatching { OpenCVLoader.initLocal() }.getOrDefault(false)
            if (androidLoaded) {
                val verified = verifyNativeMatAllocation()
                if (verified == null) {
                    val info = OpenCVRuntimeInfo(
                        initialized = true,
                        version = Core.VERSION,
                        supportedAbis = abis,
                        loaderMode = "android_initLocal",
                    )
                    cachedInfo = info
                    AppLogger.i(TAG, "OpenCV ${info.version} initialized via initLocal (ABIs=${abis.joinToString()})")
                    return info
                }
            }

            // Host JVM / Robolectric fallback via openpnp test native library (only present in test classpath)
            val jvmLoaded = runCatching {
                val clazz = Class.forName("nu.pattern.OpenCV")
                clazz.getMethod("loadLocally").invoke(null)
                verifyNativeMatAllocation() == null
            }.getOrDefault(false)

            if (jvmLoaded) {
                val info = OpenCVRuntimeInfo(
                    initialized = true,
                    version = Core.VERSION,
                    supportedAbis = listOf(System.getProperty("os.arch").orEmpty()),
                    loaderMode = "jvm_openpnp_local",
                )
                cachedInfo = info
                AppLogger.i(TAG, "OpenCV ${info.version} initialized via JVM native loader")
                return info
            }

            val failureMsg = verifyNativeMatAllocation() ?: "OpenCV native library could not be loaded for ABIs=${abis.joinToString()}"
            val failed = OpenCVRuntimeInfo(
                initialized = false,
                version = Core.VERSION,
                supportedAbis = abis,
                loaderMode = "unavailable",
                errorMessage = failureMsg,
            )
            AppLogger.e(TAG, failureMsg)
            return failed
        }
    }

    private fun verifyNativeMatAllocation(): String? = runCatching {
        val probe = Mat(2, 2, CvType.CV_8UC1)
        try {
            if (probe.rows() != 2 || probe.cols() != 2) {
                return@runCatching "OpenCV Mat probe returned unexpected shape"
            }
        } finally {
            probe.release()
        }
        null
    }.exceptionOrNull()?.let { "${it::class.java.simpleName}: ${it.message}" }
}
