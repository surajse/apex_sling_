package com.example.state

/**
 * Compile-time state machine making illegal overlapping states (e.g., Playing + GameOver) impossible.
 */
sealed interface GameState {
    data object Menu : GameState
    data object Playing : GameState
    data class RopeSnapped(
        val peakTensionN: Float,
        val limitN: Float,
        val distanceM: Float,
        val timestampMs: Long,
    ) : GameState
    data class Crashed(
        val reason: String,
        val distanceM: Float,
        val peakSpeedMps: Float,
        val maxGForce: Float,
        val timestampMs: Long,
    ) : GameState
    data class Paused(val resumeCountdownS: Float = 0f) : GameState
}
