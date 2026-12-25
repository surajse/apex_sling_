package com.example.state

/**
 * Immutable telemetry snapshot displayed by Physics Vision HUD and post-run scorecard.
 */
data class RunTelemetry(
    val distanceMeters: Float = 0f,
    val speedMps: Float = 0f,
    val peakSpeedMps: Float = 0f,
    val tensionNewtons: Float = 0f,
    val tensionRatio: Float = 0f,
    val currentGForce: Float = 0f,
    val maxGForce: Float = 0f,
    val kineticEnergyJ: Float = 0f,
    val potentialEnergyJ: Float = 0f,
    val totalEnergyJ: Float = 0f,
    val elapsedSeconds: Float = 0f,
    val comboCount: Int = 0,
    val fps: Int = 0,
    val frameTimeMs: Float = 0f,
    val isTucked: Boolean = false,
    val isReeling: Boolean = false,
    val activeBiomeName: String = "Dawn Canyon",
    val activeMaterialName: String = "Braided Nylon",
)
