package com.example.world

import com.example.physics.AnchorNode
import com.example.physics.PhysicsConstants
import com.example.physics.Vec2
import kotlin.math.cos
import kotlin.math.sin

data class ReachabilityReport(
    val isReachable: Boolean,
    val unreachablePairIndex: Int? = null,
    val minClearanceGapM: Float = 0f,
    val reason: String? = null,
)

/**
 * Deterministic parabolic arc reachability verifier.
 * Guarantees no procedural chunk ever spawns an impossible anchor gap.
 * Pure Kotlin: zero Android or Compose imports.
 */
object ReachabilityValidator {
    private const val CONSERVATIVE_LAUNCH_SPEED_MPS = 14.5f
    private const val LAUNCH_ANGLE_DEG = 36f
    private const val SIM_DT = 1f / 60f
    private const val MAX_FLIGHT_TIME_S = 2.8f

    fun validateSequence(
        anchors: List<AnchorNode>,
        gravityMps2: Float = PhysicsConstants.G_EARTH,
        conservativeReleaseSpeedMps: Float = CONSERVATIVE_LAUNCH_SPEED_MPS,
    ): ReachabilityReport {
        if (anchors.size < 2) return ReachabilityReport(isReachable = true)

        val angleRad = Math.toRadians(LAUNCH_ANGLE_DEG.toDouble())
        val vx0 = (conservativeReleaseSpeedMps * cos(angleRad)).toFloat()
        val vy0 = (conservativeReleaseSpeedMps * sin(angleRad)).toFloat()

        for (i in 0 until anchors.size - 1) {
            val from = anchors[i]
            val to = anchors[i + 1]
            // Conservative release position slightly forward and below previous anchor
            val releasePos = Vec2(
                x = from.basePosition.x + 4.5f,
                y = from.basePosition.y - 6.0f,
            )
            // Worst-case vertical offset for oscillating anchors
            val targetPos = to.basePosition
            val effectiveRadius = (to.captureRadiusM * 0.90f) - to.oscAmplitudeM.coerceAtLeast(0f)

            val reached = canArcReachAnchor(
                startPos = releasePos,
                vx0 = vx0,
                vy0 = vy0,
                target = targetPos,
                captureRadius = effectiveRadius.coerceAtLeast(4.0f),
                gravityMps2 = gravityMps2,
            )
            if (!reached) {
                val dist = Vec2.distance(releasePos, targetPos)
                return ReachabilityReport(
                    isReachable = false,
                    unreachablePairIndex = i,
                    minClearanceGapM = dist - effectiveRadius,
                    reason = "Anchor #${to.id} at x=${targetPos.x} unreachable from #${from.id} at x=${from.basePosition.x} (gap=${dist}m, cap=${effectiveRadius}m)",
                )
            }
        }
        return ReachabilityReport(isReachable = true)
    }

    private fun canArcReachAnchor(
        startPos: Vec2,
        vx0: Float,
        vy0: Float,
        target: Vec2,
        captureRadius: Float,
        gravityMps2: Float,
    ): Boolean {
        var t = 0f
        while (t <= MAX_FLIGHT_TIME_S) {
            val x = startPos.x + vx0 * t
            val y = startPos.y + vy0 * t - 0.5f * gravityMps2 * t * t
            val dx = x - target.x
            val dy = y - target.y
            if (dx * dx + dy * dy <= captureRadius * captureRadius) {
                return true
            }
            if (x > target.x + captureRadius && y < target.y - captureRadius) {
                return false
            }
            t += SIM_DT
        }
        return false
    }
}
