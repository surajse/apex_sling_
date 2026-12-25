package com.example.physics

/**
 * SI physics constants and material definitions for Apex Sling.
 * Internal coordinate system: +X right (meters), +Y up (meters).
 * Zero Android or Compose imports.
 */
object PhysicsConstants {
    // Fixed-timestep simulation invariants
    const val FIXED_DT = 1f / 120f
    const val MAX_FRAME_DT = 0.05f
    const val MAX_SUBSTEPS_PER_FRAME = 8

    // Earth gravity and atmosphere (SI units)
    const val G_EARTH = 9.81f
    const val G_MOON = 1.62f
    const val G_MARS = 3.72f
    const val G_JUPITER = 24.79f

    const val RHO_AIR_SEA_LEVEL = 1.225f
    const val CD_RUNNER = 0.85f
    const val AREA_BASE_M2 = 0.60f
    const val TUCK_AREA_MULTIPLIER = 0.45f // Cuts effective cross-sectional area by 55%

    // Runner physical body
    const val DEFAULT_MASS_KG = 70f
    const val RUNNER_RADIUS_M = 0.45f
    const val MAX_SPEED_MPS = 120f // Hard safety cap against corner-pinch explosions

    // Tether rules
    const val OVER_TENSION_SNAP_TICKS = 3 // 25 ms plastic-yield grace at 120 Hz
    const val MAX_REEL_RATIO_PER_TICK = 1.04f // Caps angular momentum whip gain per tick
    const val REEL_RATE_MPS = 4.8f
    const val MIN_TETHER_LENGTH_M = 2.0f
    const val MAX_ANCHOR_CAPTURE_RADIUS_M = 16.0f
    const val SAME_ANCHOR_RELATCH_COOLDOWN_S = 0.12f
    const val ANCHOR_INPUT_BUFFER_S = 0.08f

    // Surface restitution coefficients (e) & kinetic slope friction
    const val RESTITUTION_RUBBER = 0.92f
    const val RESTITUTION_STEEL = 0.75f
    const val RESTITUTION_CUSHION = 0.20f
    const val KINETIC_FRICTION_MU = 0.08f
    const val MAX_IMPULSE_VELOCITY_MPS = 90f

    // Collision stability
    const val COLLISION_ITERATIONS = 3
    const val POSITION_SLOP_M = 0.002f
    const val CHASM_FLOOR_Y_M = -16f

    // Apex release detection (degrees above +X horizontal)
    const val APEX_OPTIMAL_ANGLE_MIN_DEG = 30f
    const val APEX_OPTIMAL_ANGLE_MAX_DEG = 50f
}

/**
 * Physics-distinct tether materials with zero pay-to-win stats.
 */
enum class TetherMaterial(
    val displayName: String,
    val maxTensionNewtons: Float,
    val springStiffnessK: Float,
    val springDampingC: Float,
    val isElastic: Boolean,
    val whipFactor: Float,
    val dragAreaFactor: Float,
    val neverSnaps: Boolean,
) {
    NYLON(
        displayName = "Braided Nylon",
        maxTensionNewtons = 1_450f,
        springStiffnessK = 0f,
        springDampingC = 0f,
        isElastic = false,
        whipFactor = 1.00f,
        dragAreaFactor = 1.00f,
        neverSnaps = false,
    ),
    BUNGEE(
        displayName = "Super-Elastic Bungee",
        maxTensionNewtons = Float.MAX_VALUE,
        springStiffnessK = 42f,
        springDampingC = 4.5f,
        isElastic = true,
        whipFactor = 0.70f,
        dragAreaFactor = 1.05f,
        neverSnaps = true,
    ),
    KEVLAR(
        displayName = "High-Tension Kevlar",
        maxTensionNewtons = 2_100f,
        springStiffnessK = 0f,
        springDampingC = 0f,
        isElastic = false,
        whipFactor = 1.15f,
        dragAreaFactor = 1.00f,
        neverSnaps = false,
    ),
    GRAPHENE(
        displayName = "Graphene Micro-Wire",
        maxTensionNewtons = 1_150f,
        springStiffnessK = 0f,
        springDampingC = 0f,
        isElastic = false,
        whipFactor = 1.35f,
        dragAreaFactor = 0.90f,
        neverSnaps = false,
    ),
}

enum class SurfaceMaterial(val restitution: Float, val friction: Float, val isHazard: Boolean) {
    RUBBER(PhysicsConstants.RESTITUTION_RUBBER, PhysicsConstants.KINETIC_FRICTION_MU, false),
    STEEL(PhysicsConstants.RESTITUTION_STEEL, PhysicsConstants.KINETIC_FRICTION_MU, false),
    CUSHION(PhysicsConstants.RESTITUTION_CUSHION, PhysicsConstants.KINETIC_FRICTION_MU, false),
    HAZARD(0f, 0f, true),
}
