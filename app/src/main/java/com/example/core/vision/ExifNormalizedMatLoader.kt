package com.example.core.vision

import android.graphics.BitmapFactory
import android.media.ExifInterface
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.roundToInt

data class LoadedOrientedMat(
    val matBgr: Mat,
    val originalWidth: Int,
    val originalHeight: Int,
    val scaleFromOriginal: Double,
    val exifOrientation: Int,
) {
    fun release() {
        matBgr.release()
    }
}

/**
 * Loads original image files read-only into bounded BGR OpenCV Mats and
 * applies all 8 EXIF orientation transformations deterministically without
 * modifying source files on disk.
 */
object ExifNormalizedMatLoader {

    fun loadNormalized(
        file: File,
        storedExifOrientation: Int,
        maxDimensionPx: Int,
    ): LoadedOrientedMat {
        require(file.exists() && file.length() > 0L) {
            "Image file missing or empty: ${file.absolutePath}"
        }

        val exifOrientation = runCatching {
            val exif = ExifInterface(file.absolutePath)
            exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, storedExifOrientation)
        }.getOrDefault(storedExifOrientation)

        val decodedRaw = decodeRawBgr(file, maxDimensionPx)
        val rawWidth = decodedRaw.cols()
        val rawHeight = decodedRaw.rows()

        val scaled = if (max(rawWidth, rawHeight) > maxDimensionPx) {
            val factor = maxDimensionPx.toDouble() / max(rawWidth, rawHeight).toDouble()
            val targetW = max(1, (rawWidth * factor).roundToInt())
            val targetH = max(1, (rawHeight * factor).roundToInt())
            val resized = Mat()
            Imgproc.resize(decodedRaw, resized, Size(targetW.toDouble(), targetH.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)
            decodedRaw.release()
            resized
        } else {
            decodedRaw
        }

        val oriented = applyExifOrientation(scaled, exifOrientation)
        if (oriented !== scaled) {
            scaled.release()
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val swaps = swapsDimensions(exifOrientation)
        val origW = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            if (swaps) bounds.outHeight else bounds.outWidth
        } else {
            oriented.cols()
        }
        val origH = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            if (swaps) bounds.outWidth else bounds.outHeight
        } else {
            oriented.rows()
        }

        return LoadedOrientedMat(
            matBgr = oriented,
            originalWidth = origW,
            originalHeight = origH,
            scaleFromOriginal = oriented.cols().toDouble() / max(1, origW).toDouble(),
            exifOrientation = exifOrientation,
        )
    }

    private fun decodeRawBgr(file: File, maxDimensionPx: Int): Mat {
        val imreadMat = runCatching {
            Imgcodecs.imread(
                file.absolutePath,
                Imgcodecs.IMREAD_COLOR or Imgcodecs.IMREAD_IGNORE_ORIENTATION,
            )
        }.getOrNull()

        if (imreadMat != null && !imreadMat.empty()) {
            return imreadMat
        }
        imreadMat?.release()

        // Fallback via Android BitmapFactory (e.g. formats unsupported by native libjpeg/libpng)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > maxDimensionPx * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
            ?: error("Unable to decode image ${file.name}")
        return try {
            val argb = bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
            try {
                val rgbaMat = Mat(argb.height, argb.width, CvType.CV_8UC4)
                val byteBuffer = ByteBuffer.allocate(argb.byteCount)
                argb.copyPixelsToBuffer(byteBuffer)
                rgbaMat.put(0, 0, byteBuffer.array())
                val bgrMat = Mat()
                Imgproc.cvtColor(rgbaMat, bgrMat, Imgproc.COLOR_RGBA2BGR)
                rgbaMat.release()
                bgrMat
            } finally {
                if (argb !== bitmap) argb.recycle()
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun swapsDimensions(exifOrientation: Int): Boolean =
        exifOrientation == ExifInterface.ORIENTATION_ROTATE_90 ||
            exifOrientation == ExifInterface.ORIENTATION_ROTATE_270 ||
            exifOrientation == ExifInterface.ORIENTATION_TRANSPOSE ||
            exifOrientation == ExifInterface.ORIENTATION_TRANSVERSE

    fun applyExifOrientation(src: Mat, exifOrientation: Int): Mat {
        return when (exifOrientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> {
                Mat().also { Core.flip(src, it, 1) }
            }
            ExifInterface.ORIENTATION_ROTATE_180 -> {
                Mat().also { Core.rotate(src, it, Core.ROTATE_180) }
            }
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                Mat().also { Core.flip(src, it, 0) }
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                val tmp = Mat()
                Core.transpose(src, tmp)
                tmp
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> {
                Mat().also { Core.rotate(src, it, Core.ROTATE_90_CLOCKWISE) }
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                val rot = Mat()
                Core.rotate(src, rot, Core.ROTATE_90_COUNTERCLOCKWISE)
                val flipped = Mat()
                Core.flip(rot, flipped, 1)
                rot.release()
                flipped
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> {
                Mat().also { Core.rotate(src, it, Core.ROTATE_90_COUNTERCLOCKWISE) }
            }
            else -> src
        }
    }
}
