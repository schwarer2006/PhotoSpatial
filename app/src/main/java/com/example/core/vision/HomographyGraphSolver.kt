package com.example.core.vision

import com.example.core.domain.model.NormalizedPoint
import org.opencv.core.Point
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ImageSizeInfo(
    val imageId: String,
    val fileName: String,
    val width: Int,
    val height: Int,
)

data class GlobalImagePlacement(
    val imageId: String,
    val fileName: String,
    val isReference: Boolean,
    val homographyToRef: DoubleArray,
    val canvasHomography: DoubleArray,
    val normalizedCorners: List<NormalizedPoint>,
    val residualErrorPx: Double,
)

data class GlobalRegistrationSolution(
    val referenceImageId: String,
    val placements: List<GlobalImagePlacement>,
    val rejectedImageIds: Map<String, String>,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val outputScale: Double,
    val meanRmsePx: Double,
)

/**
 * Selects the optimal central anchor image, composes homographies across a
 * maximum-confidence spanning tree, rejects disconnected/unstable placements,
 * and computes a memory-bounded panorama output canvas.
 */
class HomographyGraphSolver {

    fun solve(
        images: List<ImageSizeInfo>,
        pairwiseResults: List<PairwiseMatchResult>,
        maxCanvasSidePx: Int,
        maxCanvasPixels: Long,
    ): GlobalRegistrationSolution? {
        if (images.isEmpty()) return null
        val imageMap = images.associateBy { it.imageId }
        val acceptedPairs = pairwiseResults.filter { it.accepted }
        if (acceptedPairs.isEmpty()) return null

        val adjacency = HashMap<String, MutableList<DirectedEdge>>()
        for (pair in acceptedPairs) {
            val w = (pair.inliers.toDouble() * pair.inlierRatio.toDouble()) / max(0.8, pair.reprojectionRmsePx)
            adjacency.getOrPut(pair.sourceImageId) { mutableListOf() }
                .add(DirectedEdge(pair.targetImageId, pair.homography3x3, w, pair.reprojectionRmsePx))

            val invH = OpenCVFeatureMatcher.invertHomography3x3(pair.homography3x3)
            if (invH != null) {
                adjacency.getOrPut(pair.targetImageId) { mutableListOf() }
                    .add(DirectedEdge(pair.sourceImageId, invH, w, pair.reprojectionRmsePx))
            }
        }

        // Find connected components and select the largest component
        val visited = HashSet<String>()
        var largestComponent: Set<String> = emptySet()
        for (img in images) {
            if (img.imageId in visited || img.imageId !in adjacency) continue
            val comp = LinkedHashSet<String>()
            val queue = ArrayDeque<String>()
            queue.add(img.imageId)
            visited.add(img.imageId)
            while (queue.isNotEmpty()) {
                val curr = queue.removeFirst()
                comp.add(curr)
                for (edge in adjacency[curr].orEmpty()) {
                    if (edge.toImageId !in visited) {
                        visited.add(edge.toImageId)
                        queue.add(edge.toImageId)
                    }
                }
            }
            if (comp.size > largestComponent.size) {
                largestComponent = comp
            }
        }

        if (largestComponent.size < 2) return null

        // Reference image selection: minimal graph eccentricity within component, then highest edge weight sum
        val referenceId = selectBestReferenceImage(largestComponent, adjacency) ?: return null

        // Prim-style maximum-confidence spanning tree rooted at referenceId
        val composedToRef = LinkedHashMap<String, DoubleArray>()
        val residualErrors = LinkedHashMap<String, Double>()
        val rejected = LinkedHashMap<String, String>()

        val identity = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        composedToRef[referenceId] = identity
        residualErrors[referenceId] = 0.0

        data class CandidateLink(
            val parentId: String,
            val childId: String,
            val hChildToParent: DoubleArray,
            val score: Double,
            val rmse: Double,
            val hopDepth: Int,
        )

        val hopDepths = HashMap<String, Int>()
        hopDepths[referenceId] = 0

        while (true) {
            var bestCandidate: CandidateLink? = null
            for (parentId in composedToRef.keys) {
                val parentDepth = hopDepths[parentId] ?: 0
                for (edge in adjacency[parentId].orEmpty()) {
                    val childId = edge.toImageId
                    if (childId in composedToRef || childId in rejected) continue
                    val reverseH = OpenCVFeatureMatcher.invertHomography3x3(edge.hFromToTarget) ?: continue
                    // Penalize long chains slightly to keep cumulative drift small
                    val effectiveScore = edge.weight / (1.0 + parentDepth * 0.35)
                    if (bestCandidate == null || effectiveScore > bestCandidate.score) {
                        bestCandidate = CandidateLink(
                            parentId = parentId,
                            childId = childId,
                            hChildToParent = reverseH,
                            score = effectiveScore,
                            rmse = edge.rmsePx,
                            hopDepth = parentDepth + 1,
                        )
                    }
                }
            }

            if (bestCandidate == null) break

            val parentH = composedToRef[bestCandidate.parentId]!!
            val hChildToRef = OpenCVFeatureMatcher.multiply3x3(parentH, bestCandidate.hChildToParent)
            val childSize = imageMap[bestCandidate.childId]!!
            val validationError = validateGlobalHomography(hChildToRef, childSize.width, childSize.height)
            if (validationError != null) {
                rejected[bestCandidate.childId] = "Composed global transform rejected: $validationError"
            } else {
                composedToRef[bestCandidate.childId] = hChildToRef
                residualErrors[bestCandidate.childId] =
                    (residualErrors[bestCandidate.parentId] ?: 0.0) + bestCandidate.rmse
                hopDepths[bestCandidate.childId] = bestCandidate.hopDepth
            }
        }

        // Any images outside composedToRef are explicitly marked rejected with reason
        for (img in images) {
            if (img.imageId !in composedToRef && img.imageId !in rejected) {
                rejected[img.imageId] = if (img.imageId !in adjacency) {
                    "No verified feature overlap with other images"
                } else {
                    "Belongs to a smaller disconnected component"
                }
            }
        }

        if (composedToRef.size < 2) return null

        // Output Canvas Estimation across all registered images
        var minX = Double.POSITIVE_INFINITY
        var minY = Double.POSITIVE_INFINITY
        var maxX = Double.NEGATIVE_INFINITY
        var maxY = Double.NEGATIVE_INFINITY

        for ((imgId, hRef) in composedToRef) {
            val info = imageMap[imgId] ?: continue
            val corners = projectCorners(hRef, info.width, info.height) ?: continue
            for (pt in corners) {
                minX = min(minX, pt.x)
                minY = min(minY, pt.y)
                maxX = max(maxX, pt.x)
                maxY = max(maxY, pt.y)
            }
        }

        val rawSpanW = max(1.0, maxX - minX)
        val rawSpanH = max(1.0, maxY - minY)

        // Bound output canvas strictly within profile memory budget
        var scale = min(1.0, maxCanvasSidePx.toDouble() / max(rawSpanW, rawSpanH))
        val estimatedPixels = (rawSpanW * scale) * (rawSpanH * scale)
        if (estimatedPixels > maxCanvasPixels.toDouble()) {
            scale *= sqrt(maxCanvasPixels.toDouble() / estimatedPixels)
        }

        val canvasW = max(16, ceil(rawSpanW * scale).toInt())
        val canvasH = max(16, ceil(rawSpanH * scale).toInt())

        // Translation + Scale matrix ST = [[scale, 0, -minX * scale], [0, scale, -minY * scale], [0, 0, 1]]
        val scaleTranslate = doubleArrayOf(
            scale, 0.0, -minX * scale,
            0.0, scale, -minY * scale,
            0.0, 0.0, 1.0,
        )

        val placements = composedToRef.entries.map { (imgId, hRef) ->
            val info = imageMap[imgId]!!
            val canvasHMatrix = OpenCVFeatureMatcher.multiply3x3(scaleTranslate, hRef)
            val corners = projectCorners(canvasHMatrix, info.width, info.height).orEmpty()
            val normalized = corners.map { pt ->
                NormalizedPoint(
                    x = (pt.x / canvasW.toDouble()).coerceIn(-0.5, 1.5),
                    y = (pt.y / canvasH.toDouble()).coerceIn(-0.5, 1.5),
                )
            }
            GlobalImagePlacement(
                imageId = imgId,
                fileName = info.fileName,
                isReference = imgId == referenceId,
                homographyToRef = hRef,
                canvasHomography = canvasHMatrix,
                normalizedCorners = normalized,
                residualErrorPx = residualErrors[imgId] ?: 0.0,
            )
        }

        val nonRefResiduals = placements.filter { !it.isReference }.map { it.residualErrorPx }
        val meanRmse = if (nonRefResiduals.isNotEmpty()) nonRefResiduals.average() else 0.0

        return GlobalRegistrationSolution(
            referenceImageId = referenceId,
            placements = placements,
            rejectedImageIds = rejected,
            canvasWidth = canvasW,
            canvasHeight = canvasH,
            outputScale = scale,
            meanRmsePx = meanRmse,
        )
    }

    private data class DirectedEdge(
        val toImageId: String,
        val hFromToTarget: DoubleArray,
        val weight: Double,
        val rmsePx: Double,
    )

    private fun selectBestReferenceImage(
        component: Set<String>,
        adjacency: Map<String, List<DirectedEdge>>,
    ): String? {
        var bestId: String? = null
        var bestScore = Double.NEGATIVE_INFINITY

        for (candidate in component) {
            val dist = HashMap<String, Int>()
            val q = ArrayDeque<String>()
            dist[candidate] = 0
            q.add(candidate)
            var maxDist = 0
            while (q.isNotEmpty()) {
                val u = q.removeFirst()
                val du = dist[u] ?: 0
                for (e in adjacency[u].orEmpty()) {
                    val toId = e.toImageId
                    if (toId !in dist && toId in component) {
                        val nd = du + 1
                        dist[toId] = nd
                        maxDist = max(maxDist, nd)
                        q.add(toId)
                    }
                }
            }

            val degree = adjacency[candidate]?.size ?: 0
            val score = degree.toDouble() * 10.0 - maxDist.toDouble() * 25.0
            if (score > bestScore) {
                bestScore = score
                bestId = candidate
            }
        }
        return bestId
    }

    private fun validateGlobalHomography(h: DoubleArray, srcW: Int, srcH: Int): String? {
        val corners = listOf(
            Point(0.0, 0.0),
            Point(srcW.toDouble(), 0.0),
            Point(srcW.toDouble(), srcH.toDouble()),
            Point(0.0, srcH.toDouble()),
        )
        val projected = mutableListOf<Point>()
        for (c in corners) {
            val w = h[6] * c.x + h[7] * c.y + h[8]
            if (w <= 0.08 || w >= 12.0) {
                return "Depth distortion w=${"%.3f".format(w)}"
            }
            val x = (h[0] * c.x + h[1] * c.y + h[2]) / w
            val y = (h[3] * c.x + h[4] * c.y + h[5]) / w
            if (!x.isFinite() || !y.isFinite()) return "Non-finite corner"
            projected.add(Point(x, y))
        }
        var area2 = 0.0
        for (i in 0 until 4) {
            val p1 = projected[i]
            val p2 = projected[(i + 1) % 4]
            area2 += (p1.x * p2.y - p2.x * p1.y)
        }
        val area = kotlin.math.abs(area2) * 0.5
        val origArea = srcW.toDouble() * srcH.toDouble()
        val ratio = area / max(1.0, origArea)
        if (ratio < 0.06 || ratio > 16.0) {
            return "Global warped area out of range (${"%.2f".format(ratio)})"
        }
        return null
    }

    private fun projectCorners(h: DoubleArray, w: Int, hPx: Int): List<Point>? {
        val corners = listOf(
            Point(0.0, 0.0),
            Point(w.toDouble(), 0.0),
            Point(w.toDouble(), hPx.toDouble()),
            Point(0.0, hPx.toDouble()),
        )
        return corners.map { c ->
            val denom = h[6] * c.x + h[7] * c.y + h[8]
            if (kotlin.math.abs(denom) < 1e-6) return null
            Point(
                (h[0] * c.x + h[1] * c.y + h[2]) / denom,
                (h[3] * c.x + h[4] * c.y + h[5]) / denom,
            )
        }
    }
}
