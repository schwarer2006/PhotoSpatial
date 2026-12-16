package com.example.core.vision

import org.opencv.calib3d.Calib3d
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfDMatch
import org.opencv.core.MatOfKeyPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.features2d.DescriptorMatcher
import org.opencv.features2d.ORB
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ImageFeatureBundle(
    val imageId: String,
    val fileName: String,
    val width: Int,
    val height: Int,
    val keypoints: List<Point>,
    val descriptors: Mat,
) {
    fun release() {
        descriptors.release()
    }
}

data class PairwiseMatchResult(
    val sourceImageId: String,
    val targetImageId: String,
    val sourceFileName: String,
    val targetFileName: String,
    val rawMatches: Int,
    val goodMatches: Int,
    val inliers: Int,
    val inlierRatio: Float,
    val reprojectionRmsePx: Double,
    val accepted: Boolean,
    val rejectionReason: String,
    val homography3x3: DoubleArray,
)

/**
 * Real OpenCV ORB feature detector, Hamming-distance KNN descriptor matcher,
 * Lowe's ratio filter, RANSAC homography estimator, and strict geometric verifier.
 */
class OpenCVFeatureMatcher {

    fun extractFeatures(
        imageId: String,
        fileName: String,
        matBgr: Mat,
        maxFeatures: Int,
    ): ImageFeatureBundle {
        val gray = Mat()
        val enhanced = Mat()
        val keypointsMat = MatOfKeyPoint()
        val descriptors = Mat()
        val orb = ORB.create(
            maxFeatures,
            1.2f,
            8,
            15,
            0,
            2,
            ORB.HARRIS_SCORE,
            15,
            12,
        )
        val clahe = Imgproc.createCLAHE(2.0, Size(8.0, 8.0))
        try {
            Imgproc.cvtColor(matBgr, gray, Imgproc.COLOR_BGR2GRAY)
            clahe.apply(gray, enhanced)
            orb.detectAndCompute(enhanced, Mat(), keypointsMat, descriptors)
            val points = keypointsMat.toArray().map { it.pt }
            return ImageFeatureBundle(
                imageId = imageId,
                fileName = fileName,
                width = matBgr.cols(),
                height = matBgr.rows(),
                keypoints = points,
                descriptors = descriptors,
            )
        } finally {
            gray.release()
            enhanced.release()
            keypointsMat.release()
        }
    }

    fun matchAndVerifyPair(
        src: ImageFeatureBundle,
        dst: ImageFeatureBundle,
        ratioThreshold: Float = 0.75f,
        ransacReprojThreshPx: Double = 4.5,
        minGoodMatches: Int = 12,
        minInliers: Int = 10,
        minInlierRatio: Float = 0.22f,
        maxRmsePx: Double = 6.5,
    ): PairwiseMatchResult {
        if (src.descriptors.empty() || dst.descriptors.empty() ||
            src.descriptors.rows() < minGoodMatches || dst.descriptors.rows() < minGoodMatches
        ) {
            return rejected(
                src = src,
                dst = dst,
                rawMatches = 0,
                goodMatches = 0,
                inliers = 0,
                inlierRatio = 0f,
                rmse = 999.0,
                reason = "Insufficient ORB descriptors (${src.descriptors.rows()} vs ${dst.descriptors.rows()})",
            )
        }

        val matcher = DescriptorMatcher.create(DescriptorMatcher.BRUTEFORCE_HAMMING)
        val knnMatches = mutableListOf<MatOfDMatch>()
        try {
            matcher.knnMatch(src.descriptors, dst.descriptors, knnMatches, 2)
            val rawCount = knnMatches.size

            // Ratio test + enforce unique trainIdx by shortest distance
            val bestByTrain = LinkedHashMap<Int, Pair<Int, Float>>()
            for (pairMat in knnMatches) {
                val arr = pairMat.toArray()
                if (arr.size >= 2) {
                    val m0 = arr[0]
                    val m1 = arr[1]
                    if (m0.distance < ratioThreshold * m1.distance) {
                        val existing = bestByTrain[m0.trainIdx]
                        if (existing == null || m0.distance < existing.second) {
                            bestByTrain[m0.trainIdx] = m0.queryIdx to m0.distance
                        }
                    }
                }
            }

            val srcPtsList = mutableListOf<Point>()
            val dstPtsList = mutableListOf<Point>()
            for ((trainIdx, qPair) in bestByTrain) {
                val qIdx = qPair.first
                if (qIdx in src.keypoints.indices && trainIdx in dst.keypoints.indices) {
                    srcPtsList.add(src.keypoints[qIdx])
                    dstPtsList.add(dst.keypoints[trainIdx])
                }
            }

            val goodCount = srcPtsList.size
            if (goodCount < minGoodMatches) {
                return rejected(
                    src = src,
                    dst = dst,
                    rawMatches = rawCount,
                    goodMatches = goodCount,
                    inliers = 0,
                    inlierRatio = 0f,
                    rmse = 999.0,
                    reason = "Too few Lowe-ratio matches ($goodCount < $minGoodMatches)",
                )
            }

            val srcMat = MatOfPoint2f(*srcPtsList.toTypedArray())
            val dstMat = MatOfPoint2f(*dstPtsList.toTypedArray())
            val inlierMask = Mat()
            var homographyMat: Mat? = null
            try {
                homographyMat = Calib3d.findHomography(
                    srcMat,
                    dstMat,
                    Calib3d.RANSAC,
                    ransacReprojThreshPx,
                    inlierMask,
                    2000,
                    0.995,
                )

                if (homographyMat == null || homographyMat.empty() ||
                    homographyMat.rows() != 3 || homographyMat.cols() != 3
                ) {
                    return rejected(
                        src = src,
                        dst = dst,
                        rawMatches = rawCount,
                        goodMatches = goodCount,
                        inliers = 0,
                        inlierRatio = 0f,
                        rmse = 999.0,
                        reason = "RANSAC failed to estimate homography",
                    )
                }

                val h = DoubleArray(9)
                homographyMat.get(0, 0, h)
                if (abs(h[8]) < 1e-9 || h.any { !it.isFinite() }) {
                    return rejected(
                        src = src,
                        dst = dst,
                        rawMatches = rawCount,
                        goodMatches = goodCount,
                        inliers = 0,
                        inlierRatio = 0f,
                        rmse = 999.0,
                        reason = "Degenerate homography matrix (singular / non-finite)",
                    )
                }
                for (i in 0..8) h[i] /= h[8]

                val maskBytes = ByteArray(goodCount)
                inlierMask.get(0, 0, maskBytes)

                var inlierCount = 0
                var squaredErrSum = 0.0
                for (i in 0 until goodCount) {
                    if (maskBytes[i].toInt() != 0) {
                        inlierCount++
                        val err = reprojectionError(h, srcPtsList[i], dstPtsList[i])
                        squaredErrSum += err * err
                    }
                }

                val inlierRatio = inlierCount.toFloat() / goodCount.toFloat()
                val rmse = if (inlierCount > 0) sqrt(squaredErrSum / inlierCount.toDouble()) else 999.0

                if (inlierCount < minInliers) {
                    return rejected(
                        src = src,
                        dst = dst,
                        rawMatches = rawCount,
                        goodMatches = goodCount,
                        inliers = inlierCount,
                        inlierRatio = inlierRatio,
                        rmse = rmse,
                        reason = "Insufficient RANSAC inliers ($inlierCount < $minInliers)",
                    )
                }

                if (inlierRatio < minInlierRatio) {
                    return rejected(
                        src = src,
                        dst = dst,
                        rawMatches = rawCount,
                        goodMatches = goodCount,
                        inliers = inlierCount,
                        inlierRatio = inlierRatio,
                        rmse = rmse,
                        reason = "Low inlier ratio (${"%.2f".format(inlierRatio)} < $minInlierRatio)",
                    )
                }

                if (rmse > maxRmsePx) {
                    return rejected(
                        src = src,
                        dst = dst,
                        rawMatches = rawCount,
                        goodMatches = goodCount,
                        inliers = inlierCount,
                        inlierRatio = inlierRatio,
                        rmse = rmse,
                        reason = "High reprojection RMSE (${"%.2f".format(rmse)} px > $maxRmsePx px)",
                    )
                }

                val geomCheck = validateHomographyGeometry(h, src.width, src.height)
                if (geomCheck != null) {
                    return rejected(
                        src = src,
                        dst = dst,
                        rawMatches = rawCount,
                        goodMatches = goodCount,
                        inliers = inlierCount,
                        inlierRatio = inlierRatio,
                        rmse = rmse,
                        reason = geomCheck,
                    )
                }

                return PairwiseMatchResult(
                    sourceImageId = src.imageId,
                    targetImageId = dst.imageId,
                    sourceFileName = src.fileName,
                    targetFileName = dst.fileName,
                    rawMatches = rawCount,
                    goodMatches = goodCount,
                    inliers = inlierCount,
                    inlierRatio = inlierRatio,
                    reprojectionRmsePx = rmse,
                    accepted = true,
                    rejectionReason = "",
                    homography3x3 = h,
                )
            } finally {
                srcMat.release()
                dstMat.release()
                inlierMask.release()
                homographyMat?.release()
            }
        } finally {
            knnMatches.forEach { it.release() }
        }
    }

    private fun reprojectionError(h: DoubleArray, src: Point, dst: Point): Double {
        val denom = h[6] * src.x + h[7] * src.y + h[8]
        if (abs(denom) < 1e-6) return 1_000.0
        val px = (h[0] * src.x + h[1] * src.y + h[2]) / denom
        val py = (h[3] * src.x + h[4] * src.y + h[5]) / denom
        return hypot(px - dst.x, py - dst.y)
    }

    private fun rejected(
        src: ImageFeatureBundle,
        dst: ImageFeatureBundle,
        rawMatches: Int,
        goodMatches: Int,
        inliers: Int,
        inlierRatio: Float,
        rmse: Double,
        reason: String,
    ): PairwiseMatchResult = PairwiseMatchResult(
        sourceImageId = src.imageId,
        targetImageId = dst.imageId,
        sourceFileName = src.fileName,
        targetFileName = dst.fileName,
        rawMatches = rawMatches,
        goodMatches = goodMatches,
        inliers = inliers,
        inlierRatio = inlierRatio,
        reprojectionRmsePx = rmse,
        accepted = false,
        rejectionReason = reason,
        homography3x3 = DoubleArray(0),
    )

    companion object {
        fun validateHomographyGeometry(h: DoubleArray, srcW: Int, srcH: Int): String? {
            if (h.size != 9 || h.any { !it.isFinite() }) return "Invalid homography array"

            val det2x2 = h[0] * h[4] - h[1] * h[3]
            if (det2x2 <= 0.04 || det2x2 >= 25.0) {
                return "Unrealistic affine scale/reflection determinant (${"%.3f".format(det2x2)})"
            }

            val det3x3 = h[0] * (h[4] * h[8] - h[5] * h[7]) -
                h[1] * (h[3] * h[8] - h[5] * h[6]) +
                h[2] * (h[3] * h[7] - h[4] * h[6])
            if (det3x3 <= 0.0) {
                return "Homography reverses orientation (det=$det3x3)"
            }

            // Check corner depths & quad convexity
            val corners = listOf(
                Point(0.0, 0.0),
                Point(srcW.toDouble(), 0.0),
                Point(srcW.toDouble(), srcH.toDouble()),
                Point(0.0, srcH.toDouble()),
            )
            val warped = mutableListOf<Point>()
            for (c in corners) {
                val w = h[6] * c.x + h[7] * c.y + h[8]
                if (w <= 0.12 || w >= 8.0) {
                    return "Extreme perspective depth distortion (w=${"%.3f".format(w)})"
                }
                val wx = (h[0] * c.x + h[1] * c.y + h[2]) / w
                val wy = (h[3] * c.x + h[4] * c.y + h[5]) / w
                if (!wx.isFinite() || !wy.isFinite()) return "Non-finite corner projection"
                warped.add(Point(wx, wy))
            }

            // All 4 edge cross products must be strictly positive (CW in image Y-down coords)
            var sign = 0.0
            for (i in 0 until 4) {
                val a = warped[i]
                val b = warped[(i + 1) % 4]
                val c = warped[(i + 2) % 4]
                val cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
                if (abs(cross) < 1e-3) return "Degenerate collinear warped corners"
                if (i == 0) {
                    sign = cross
                } else if (sign * cross <= 0.0) {
                    return "Self-intersecting or non-convex warped quadrilateral"
                }
            }

            // Shoelace polygon area check vs original area
            var area2 = 0.0
            for (i in 0 until 4) {
                val p1 = warped[i]
                val p2 = warped[(i + 1) % 4]
                area2 += (p1.x * p2.y - p2.x * p1.y)
            }
            val warpedArea = abs(area2) * 0.5
            val srcArea = srcW.toDouble() * srcH.toDouble()
            val areaRatio = warpedArea / max(1.0, srcArea)
            if (areaRatio < 0.12 || areaRatio > 8.5) {
                return "Warped area ratio out of bounds (${"%.2f".format(areaRatio)})"
            }

            // Edge length sanity check
            val minSide = min(srcW, srcH).toDouble()
            val maxSide = max(srcW, srcH).toDouble()
            for (i in 0 until 4) {
                val p1 = warped[i]
                val p2 = warped[(i + 1) % 4]
                val edgeLen = hypot(p2.x - p1.x, p2.y - p1.y)
                if (edgeLen < 0.15 * minSide || edgeLen > 6.5 * maxSide) {
                    return "Warped edge length distortion (${"%.1f".format(edgeLen)})"
                }
            }

            return null
        }

        fun invertHomography3x3(h: DoubleArray): DoubleArray? {
            val m = Mat(3, 3, CvType.CV_64FC1)
            val inv = Mat()
            return try {
                m.put(0, 0, *h)
                val det = Core.invert(m, inv, Core.DECOMP_LU)
                if (det == 0.0 || inv.empty()) return null
                val arr = DoubleArray(9)
                inv.get(0, 0, arr)
                if (abs(arr[8]) < 1e-9 || arr.any { !it.isFinite() }) return null
                for (i in 0..8) arr[i] /= arr[8]
                arr
            } finally {
                m.release()
                inv.release()
            }
        }

        fun multiply3x3(a: DoubleArray, b: DoubleArray): DoubleArray {
            val out = DoubleArray(9)
            for (r in 0..2) {
                for (c in 0..2) {
                    out[r * 3 + c] =
                        a[r * 3 + 0] * b[0 * 3 + c] +
                        a[r * 3 + 1] * b[1 * 3 + c] +
                        a[r * 3 + 2] * b[2 * 3 + c]
                }
            }
            val scale = out[8]
            if (abs(scale) > 1e-9) {
                for (i in 0..8) out[i] /= scale
            }
            return out
        }
    }
}
