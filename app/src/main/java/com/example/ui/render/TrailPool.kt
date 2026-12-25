package com.example.ui.render

import kotlin.math.sqrt

/**
 * Zero-allocation motion ribbon buffer (64 world vertices) + 6-node Verlet runner scarf.
 * Backed exclusively by primitive FloatArrays for zero GC churn inside Canvas draws.
 */
class TrailPool {
    // Ring buffer of 64 (x, y) trail points + corresponding speed
    private val trailX = FloatArray(TRAIL_CAPACITY)
    private val trailY = FloatArray(TRAIL_CAPACITY)
    private val trailSpeed = FloatArray(TRAIL_CAPACITY)
    private var trailHead = 0
    private var trailCount = 0
    private var sampleAccumS = 0f

    // 6-node Verlet scarf (world space, +Y up)
    private val scarfX = FloatArray(SCARF_NODES)
    private val scarfY = FloatArray(SCARF_NODES)
    private val scarfPrevX = FloatArray(SCARF_NODES)
    private val scarfPrevY = FloatArray(SCARF_NODES)

    fun reset(startX: Float, startY: Float) {
        trailX.fill(startX)
        trailY.fill(startY)
        trailSpeed.fill(0f)
        trailHead = 0
        trailCount = 0
        sampleAccumS = 0f

        for (i in 0 until SCARF_NODES) {
            val nx = startX - i * SCARF_SEG_LEN_M
            scarfX[i] = nx
            scarfY[i] = startY
            scarfPrevX[i] = nx
            scarfPrevY[i] = startY
        }
    }

    fun recordTrailSample(dt: Float, x: Float, y: Float, speedMps: Float) {
        sampleAccumS += dt
        if (sampleAccumS < TRAIL_SAMPLE_INTERVAL_S && trailCount > 0) return
        sampleAccumS = 0f

        trailX[trailHead] = x
        trailY[trailHead] = y
        trailSpeed[trailHead] = speedMps
        trailHead = (trailHead + 1) % TRAIL_CAPACITY
        if (trailCount < TRAIL_CAPACITY) trailCount++
    }

    fun updateScarf(
        dt: Float,
        anchorX: Float,
        anchorY: Float,
        runnerVx: Float,
        runnerVy: Float,
        gravityMps2: Float,
    ) {
        val safeDt = dt.coerceIn(0f, 0.033f)
        val dtSq = safeDt * safeDt

        // Pin node 0 at runner's shoulder
        scarfX[0] = anchorX
        scarfY[0] = anchorY
        scarfPrevX[0] = anchorX
        scarfPrevY[0] = anchorY

        // Verlet integration for trailing nodes 1..5 with wind trail opposing velocity
        val dragPushX = -runnerVx * 1.15f
        val dragPushY = -runnerVy * 0.45f - gravityMps2 * 0.45f

        for (i in 1 until SCARF_NODES) {
            val x = scarfX[i]
            val y = scarfY[i]
            val vx = (x - scarfPrevX[i]) * SCARF_DAMPING
            val vy = (y - scarfPrevY[i]) * SCARF_DAMPING
            scarfPrevX[i] = x
            scarfPrevY[i] = y
            scarfX[i] = x + vx + dragPushX * dtSq
            scarfY[i] = y + vy + dragPushY * dtSq
        }

        // 3 constraint relaxation passes keep scarf crisp even at 50 m/s
        repeat(3) {
            scarfX[0] = anchorX
            scarfY[0] = anchorY
            for (i in 0 until SCARF_NODES - 1) {
                val dx = scarfX[i + 1] - scarfX[i]
                val dy = scarfY[i + 1] - scarfY[i]
                val distSq = dx * dx + dy * dy
                if (distSq < 1e-8f) continue
                val dist = sqrt(distSq)
                val diff = (dist - SCARF_SEG_LEN_M) / dist
                if (i == 0) {
                    scarfX[i + 1] -= dx * diff
                    scarfY[i + 1] -= dy * diff
                } else {
                    scarfX[i] += dx * diff * 0.35f
                    scarfY[i] += dy * diff * 0.35f
                    scarfX[i + 1] -= dx * diff * 0.65f
                    scarfY[i + 1] -= dy * diff * 0.65f
                }
            }
        }
    }

    fun trailSize(): Int = trailCount

    /** Returns vertex from oldest (0) to newest (trailSize - 1). */
    fun getTrailX(ageIndex: Int): Float {
        val idx = (trailHead - trailCount + ageIndex + TRAIL_CAPACITY) % TRAIL_CAPACITY
        return trailX[idx]
    }

    fun getTrailY(ageIndex: Int): Float {
        val idx = (trailHead - trailCount + ageIndex + TRAIL_CAPACITY) % TRAIL_CAPACITY
        return trailY[idx]
    }

    fun getTrailSpeed(ageIndex: Int): Float {
        val idx = (trailHead - trailCount + ageIndex + TRAIL_CAPACITY) % TRAIL_CAPACITY
        return trailSpeed[idx]
    }

    fun scarfCount(): Int = SCARF_NODES
    fun getScarfX(i: Int): Float = scarfX[i]
    fun getScarfY(i: Int): Float = scarfY[i]

    companion object {
        const val TRAIL_CAPACITY = 64
        const val SCARF_NODES = 6
        private const val SCARF_SEG_LEN_M = 0.24f
        private const val SCARF_DAMPING = 0.90f
        private const val TRAIL_SAMPLE_INTERVAL_S = 1f / 60f
    }
}
