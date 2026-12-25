package com.example.world

import com.example.physics.AnchorNode
import com.example.physics.AnchorType
import com.example.physics.PhysicsConstants
import com.example.physics.SurfaceMaterial
import com.example.physics.Vec2
import com.example.physics.WorldSegment
import kotlin.random.Random

data class GeneratedChunk(
    val chunkIndex: Int,
    val startX: Float,
    val endX: Float,
    val anchors: List<AnchorNode>,
    val segments: List<WorldSegment>,
    val reachability: ReachabilityReport,
)

/**
 * Pure-Kotlin deterministic procedural chunk generator with progressive mechanics:
 * - 0-150m: forgiving opening safety runway (wide spacing + rubber safety floors)
 * - 300m+: elastic bungee anchors
 * - 600m+: angled bounce bumpers (Rubber e=0.92, Steel e=0.75, Cushion e=0.20)
 * - 1200m+: timed crumble anchors
 * - 2000m+: oscillating anchors
 * Every chunk passes [ReachabilityValidator] before returning.
 */
class ChunkGenerator(
    val worldSeed: Long,
    val chunkLengthM: Float = CHUNK_LENGTH_M,
) {
    private var nextAnchorId = 1
    private var nextSegmentId = 1

    constructor(seedCode: String, chunkLengthM: Float = CHUNK_LENGTH_M) : this(
        worldSeed = SeededRng.hashSeed(seedCode),
        chunkLengthM = chunkLengthM,
    )

    fun resetIds() {
        nextAnchorId = 1
        nextSegmentId = 1
    }

    fun generateChunk(
        chunkIndex: Int,
        previousLastAnchor: AnchorNode? = null,
        gravityMps2: Float = PhysicsConstants.G_EARTH,
    ): GeneratedChunk {
        val rng = SeededRng.forChunk(worldSeed, chunkIndex)
        val startX = chunkIndex * chunkLengthM
        val endX = startX + chunkLengthM

        val anchors = ArrayList<AnchorNode>(16)
        val segments = ArrayList<WorldSegment>(12)

        // Deterministic starting anchor x/y based on previous chunk tail or starter position
        var cursorX = if (chunkIndex == 0) {
            8f
        } else {
            val prevX = previousLastAnchor?.basePosition?.x ?: (startX - 10f)
            (prevX + rng.nextFloatIn(12f, 15.5f)).coerceAtLeast(startX + 4f)
        }
        var cursorY = if (chunkIndex == 0) 9.5f else (previousLastAnchor?.basePosition?.y ?: 9.5f)

        while (cursorX < endX - 6f) {
            val progressX = cursorX.coerceAtLeast(0f)
            val isSafetyRunway = progressX < 150f

            // Wave pacing: every 450m, give a 150m soaring valley with slightly wider generous anchors
            val cyclePos = progressX % 450f
            val isSoaringValley = cyclePos >= 300f

            val spacingX = when {
                isSafetyRunway -> rng.nextFloatIn(12.5f, 15.0f)
                isSoaringValley -> rng.nextFloatIn(14.0f, 17.5f)
                else -> rng.nextFloatIn(13.0f, 17.2f)
            }
            val heightDelta = when {
                isSafetyRunway -> rng.nextFloatIn(-1.0f, 1.2f)
                else -> rng.nextFloatIn(-2.0f, 2.2f)
            }
            val nextY = (cursorY + heightDelta).coerceIn(6.8f, 13.5f)
            val type = pickAnchorType(progressX, rng, isSafetyRunway)
            val captureRadius = if (isSafetyRunway) 16.5f else 16.0f

            val anchor = AnchorNode(
                id = nextAnchorId++,
                basePosition = Vec2(cursorX, nextY),
                type = type,
                captureRadiusM = captureRadius,
                springK = if (type == AnchorType.ELASTIC_BUNGEE) 42f else 0f,
                springC = if (type == AnchorType.ELASTIC_BUNGEE) 4.5f else 0f,
                crumbleDurationS = if (type == AnchorType.TIMED_CRUMBLE) 1.5f else 0f,
                oscAmplitudeM = if (type == AnchorType.OSCILLATING) rng.nextFloatIn(1.2f, 2.4f) else 0f,
                oscFrequencyHz = if (type == AnchorType.OSCILLATING) rng.nextFloatIn(0.35f, 0.55f) else 0f,
                oscPhaseRad = if (type == AnchorType.OSCILLATING) rng.nextFloatIn(0f, 6.28f) else 0f,
            )
            anchors.add(anchor)

            // Safety runway gets forgiving rubber bounce pads beneath gaps
            if (isSafetyRunway && rng.nextFloat() < 0.70f) {
                segments.add(
                    WorldSegment(
                        id = nextSegmentId++,
                        start = Vec2(cursorX - 4f, -6.5f),
                        end = Vec2(cursorX + 6f, -6.0f),
                        material = SurfaceMaterial.RUBBER,
                        thicknessM = 0.45f,
                    )
                )
            } else if (progressX >= 600f && rng.nextFloat() < 0.38f) {
                val bumperMat = when (rng.nextInt(3)) {
                    0 -> SurfaceMaterial.RUBBER
                    1 -> SurfaceMaterial.STEEL
                    else -> SurfaceMaterial.CUSHION
                }
                val bx = cursorX + spacingX * 0.48f
                val by = rng.nextFloatIn(-5.0f, -1.5f)
                val slope = rng.nextFloatIn(-1.2f, 1.4f)
                segments.add(
                    WorldSegment(
                        id = nextSegmentId++,
                        start = Vec2(bx - 3.0f, by),
                        end = Vec2(bx + 3.0f, by + slope),
                        material = bumperMat,
                        thicknessM = 0.35f,
                    )
                )
            } else if (progressX >= 350f && !isSafetyRunway && rng.nextFloat() < 0.22f) {
                // Sparse crimson hazard bar well below main swing arc
                val hx = cursorX + spacingX * 0.5f
                segments.add(
                    WorldSegment(
                        id = nextSegmentId++,
                        start = Vec2(hx - 2.0f, -8.5f),
                        end = Vec2(hx + 2.0f, -8.5f),
                        material = SurfaceMaterial.HAZARD,
                        thicknessM = 0.4f,
                    )
                )
            }

            cursorX += spacingX
            cursorY = nextY
        }

        // Validate reachability including transition from previous chunk's tail anchor
        val validationList = if (previousLastAnchor != null && anchors.isNotEmpty()) {
            listOf(previousLastAnchor) + anchors
        } else {
            anchors
        }
        var report = ReachabilityValidator.validateSequence(validationList, gravityMps2)

        // If any pair fails conservative arc validation, tighten spacing deterministically and re-check
        if (!report.isReachable) {
            val repaired = repairAnchors(anchors, previousLastAnchor)
            anchors.clear()
            anchors.addAll(repaired)
            val recheckList = if (previousLastAnchor != null && anchors.isNotEmpty()) {
                listOf(previousLastAnchor) + anchors
            } else {
                anchors
            }
            report = ReachabilityValidator.validateSequence(recheckList, gravityMps2)
        }

        return GeneratedChunk(
            chunkIndex = chunkIndex,
            startX = startX,
            endX = endX,
            anchors = anchors,
            segments = segments,
            reachability = report,
        )
    }

    private fun pickAnchorType(progressX: Float, rng: Random, isSafetyRunway: Boolean): AnchorType {
        if (isSafetyRunway || progressX < 300f) return AnchorType.RIGID
        val roll = rng.nextFloat()
        return when {
            progressX >= 2000f && roll < 0.16f -> AnchorType.OSCILLATING
            progressX >= 1200f && roll < 0.30f -> AnchorType.TIMED_CRUMBLE
            progressX >= 300f && roll < 0.58f -> AnchorType.ELASTIC_BUNGEE
            else -> AnchorType.RIGID
        }
    }

    private fun repairAnchors(
        raw: List<AnchorNode>,
        previousTail: AnchorNode?,
    ): List<AnchorNode> {
        val result = ArrayList<AnchorNode>(raw.size)
        var prev = previousTail
        for (node in raw) {
            val adjusted = if (prev != null) {
                val clampedX = node.basePosition.x.coerceAtMost(prev.basePosition.x + 14.0f)
                val clampedY = node.basePosition.y.coerceIn(prev.basePosition.y - 1.5f, prev.basePosition.y + 1.5f)
                node.copy(
                    basePosition = Vec2(clampedX, clampedY.coerceIn(7.0f, 12.5f)),
                    oscAmplitudeM = node.oscAmplitudeM.coerceAtMost(1.2f),
                    captureRadiusM = node.captureRadiusM.coerceAtLeast(16.0f),
                )
            } else {
                node
            }
            result.add(adjusted)
            prev = adjusted
        }
        return result
    }

    private fun Random.nextFloatIn(min: Float, max: Float): Float = min + nextFloat() * (max - min)

    companion object {
        const val CHUNK_LENGTH_M = 120f
    }
}
