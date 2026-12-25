package com.example.ui.render

import com.example.physics.PhysicsConstants
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-allocation flat FloatArray particle pool for sparks and biome weather.
 * Standard mode: 128 sparks. Android Go / low-RAM Lite Mode: 32 sparks.
 */
class ParticlePool(val isLiteMode: Boolean = false) {
    val maxSparks: Int = if (isLiteMode) LITE_SPARK_COUNT else STANDARD_SPARK_COUNT
    val maxAmbient: Int = if (isLiteMode) LITE_AMBIENT_COUNT else STANDARD_AMBIENT_COUNT

    // Spark layout (stride 8): [x, y, vx, vy, life, maxLife, size, kind]
    // kind: 0 = cyan latch spark, 1 = amber/red tension spark, 2 = emerald/gold apex, 3 = crash/snap crimson
    private val sparkData = FloatArray(maxSparks * SPARK_STRIDE)
    private var sparkWriteCursor = 0

    // Ambient layout (stride 4): [normX (0..1), normY (0..1), speedScale, size]
    private val ambientData = FloatArray(maxAmbient * AMBIENT_STRIDE)

    // Lightweight deterministic LCG for zero-alloc spark randomness inside render loop
    private var rngState: Int = 0x5A3C91F7

    init {
        val initRng = Random(42_026)
        for (i in 0 until maxAmbient) {
            val base = i * AMBIENT_STRIDE
            ambientData[base] = initRng.nextFloat()
            ambientData[base + 1] = initRng.nextFloat()
            ambientData[base + 2] = 0.55f + initRng.nextFloat() * 0.9f
            ambientData[base + 3] = 1.0f + initRng.nextFloat() * 1.8f
        }
    }

    private fun nextRandFloat(): Float {
        rngState = rngState * 1664525 + 1013904223
        val bits = (rngState ushr 8) and 0x00FFFFFF
        return bits.toFloat() / 0x01000000.toFloat()
    }

    fun clearSparks() {
        sparkData.fill(0f)
        sparkWriteCursor = 0
    }

    fun spawnSpark(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        lifeS: Float,
        sizeM: Float,
        kind: Int,
    ) {
        val base = sparkWriteCursor * SPARK_STRIDE
        sparkData[base] = x
        sparkData[base + 1] = y
        sparkData[base + 2] = vx
        sparkData[base + 3] = vy
        sparkData[base + 4] = lifeS
        sparkData[base + 5] = lifeS.coerceAtLeast(0.05f)
        sparkData[base + 6] = sizeM
        sparkData[base + 7] = kind.toFloat()
        sparkWriteCursor = (sparkWriteCursor + 1) % maxSparks
    }

    fun spawnBurst(
        x: Float,
        y: Float,
        count: Int,
        speedMin: Float,
        speedMax: Float,
        lifeMin: Float,
        lifeMax: Float,
        kind: Int,
        biasVx: Float = 0f,
        biasVy: Float = 0f,
    ) {
        val effectiveCount = if (isLiteMode) (count / 3).coerceAtLeast(2) else count
        for (i in 0 until effectiveCount) {
            val angle = nextRandFloat() * TWO_PI
            val speed = speedMin + nextRandFloat() * (speedMax - speedMin)
            val life = lifeMin + nextRandFloat() * (lifeMax - lifeMin)
            val size = 0.08f + nextRandFloat() * 0.14f
            spawnSpark(
                x = x,
                y = y,
                vx = cos(angle) * speed + biasVx,
                vy = sin(angle) * speed + biasVy,
                lifeS = life,
                sizeM = size,
                kind = kind,
            )
        }
    }

    fun update(dt: Float, gravityMps2: Float = PhysicsConstants.G_EARTH) {
        val safeDt = dt.coerceIn(0f, 0.05f)
        for (i in 0 until maxSparks) {
            val base = i * SPARK_STRIDE
            val life = sparkData[base + 4]
            if (life <= 0f) continue
            val newLife = life - safeDt
            if (newLife <= 0f) {
                sparkData[base + 4] = 0f
                continue
            }
            val vx = sparkData[base + 2] * 0.96f
            val vy = sparkData[base + 3] - gravityMps2 * 0.65f * safeDt
            sparkData[base] = sparkData[base] + vx * safeDt
            sparkData[base + 1] = sparkData[base + 1] + vy * safeDt
            sparkData[base + 2] = vx
            sparkData[base + 3] = vy
            sparkData[base + 4] = newLife
        }
    }

    fun updateAmbient(dt: Float, playerVx: Float, playerVy: Float, isRain: Boolean, isEmbers: Boolean) {
        val safeDt = dt.coerceIn(0f, 0.05f)
        for (i in 0 until maxAmbient) {
            val base = i * AMBIENT_STRIDE
            val scale = ambientData[base + 2]
            var nx = ambientData[base] - (playerVx * 0.012f * scale) * safeDt
            var ny = ambientData[base + 1]
            if (isRain) {
                nx -= 0.08f * scale * safeDt
                ny += 1.35f * scale * safeDt
            } else if (isEmbers) {
                ny -= 0.20f * scale * safeDt
                nx += 0.03f * sin(ny * 8f) * safeDt
            } else {
                ny += (playerVy * 0.004f + 0.02f) * scale * safeDt
            }
            if (nx < 0f) nx += 1f else if (nx > 1f) nx -= 1f
            if (ny < 0f) ny += 1f else if (ny > 1f) ny -= 1f
            ambientData[base] = nx
            ambientData[base + 1] = ny
        }
    }

    fun sparkX(index: Int): Float = sparkData[index * SPARK_STRIDE]
    fun sparkY(index: Int): Float = sparkData[index * SPARK_STRIDE + 1]
    fun sparkVx(index: Int): Float = sparkData[index * SPARK_STRIDE + 2]
    fun sparkVy(index: Int): Float = sparkData[index * SPARK_STRIDE + 3]
    fun sparkLife(index: Int): Float = sparkData[index * SPARK_STRIDE + 4]
    fun sparkAlpha(index: Int): Float {
        val base = index * SPARK_STRIDE
        val life = sparkData[base + 4]
        val maxLife = sparkData[base + 5]
        return if (life <= 0f || maxLife <= 0f) 0f else (life / maxLife).coerceIn(0f, 1f)
    }
    fun sparkSizeM(index: Int): Float = sparkData[index * SPARK_STRIDE + 6]
    fun sparkKind(index: Int): Int = sparkData[index * SPARK_STRIDE + 7].toInt()

    fun ambientNormX(index: Int): Float = ambientData[index * AMBIENT_STRIDE]
    fun ambientNormY(index: Int): Float = ambientData[index * AMBIENT_STRIDE + 1]
    fun ambientScale(index: Int): Float = ambientData[index * AMBIENT_STRIDE + 2]
    fun ambientSize(index: Int): Float = ambientData[index * AMBIENT_STRIDE + 3]

    companion object {
        const val STANDARD_SPARK_COUNT = 128
        const val LITE_SPARK_COUNT = 32
        const val STANDARD_AMBIENT_COUNT = 36
        const val LITE_AMBIENT_COUNT = 14
        private const val SPARK_STRIDE = 8
        private const val AMBIENT_STRIDE = 4
        private const val TWO_PI = (Math.PI * 2.0).toFloat()
    }
}
