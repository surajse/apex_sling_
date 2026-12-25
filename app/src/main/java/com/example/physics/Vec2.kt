package com.example.physics

import kotlin.math.sqrt

/**
 * Immutable 2D SI vector (meters, m/s, m/s^2, or Newtons) with explicit NaN/Infinity guards.
 * Pure Kotlin: zero Android or Compose imports.
 */
data class Vec2(val x: Float, val y: Float) {
    operator fun plus(other: Vec2): Vec2 = Vec2(x + other.x, y + other.y)
    operator fun minus(other: Vec2): Vec2 = Vec2(x - other.x, y - other.y)
    operator fun times(scalar: Float): Vec2 = Vec2(x * scalar, y * scalar)
    operator fun div(scalar: Float): Vec2 {
        if (!scalar.isFinite() || kotlin.math.abs(scalar) < EPSILON) return ZERO
        return Vec2(x / scalar, y / scalar)
    }

    operator fun unaryMinus(): Vec2 = Vec2(-x, -y)

    fun dot(other: Vec2): Float = x * other.x + y * other.y
    fun cross(other: Vec2): Float = x * other.y - y * other.x

    fun lengthSquared(): Float = x * x + y * y
    fun length(): Float {
        val sq = lengthSquared()
        return if (sq.isFinite() && sq >= 0f) sqrt(sq) else 0f
    }

    fun normalized(): Vec2 {
        if (!isFinite()) return ZERO
        val len = length()
        if (len < EPSILON) return ZERO
        return Vec2(x / len, y / len)
    }

    fun isFinite(): Boolean = x.isFinite() && y.isFinite()

    fun sanitize(fallback: Vec2 = ZERO): Vec2 = if (isFinite()) this else fallback

    companion object {
        const val EPSILON = 1e-5f
        val ZERO = Vec2(0f, 0f)

        fun lerp(a: Vec2, b: Vec2, alpha: Float): Vec2 {
            val t = alpha.coerceIn(0f, 1f)
            return Vec2(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
        }

        fun distance(a: Vec2, b: Vec2): Float {
            val dx = b.x - a.x
            val dy = b.y - a.y
            val sq = dx * dx + dy * dy
            return if (sq.isFinite() && sq >= 0f) sqrt(sq) else 0f
        }
    }
}
