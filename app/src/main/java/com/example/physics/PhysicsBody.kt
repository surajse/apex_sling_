package com.example.physics

/**
 * Mutable physical runner body updated exclusively inside [PhysicsWorld].
 * Stores previous and current state for fixed-timestep alpha interpolation.
 */
class PhysicsBody(
    var position: Vec2 = Vec2.ZERO,
    var prevPosition: Vec2 = Vec2.ZERO,
    var velocity: Vec2 = Vec2.ZERO,
    var acceleration: Vec2 = Vec2.ZERO,
    var massKg: Float = PhysicsConstants.DEFAULT_MASS_KG,
    var radiusM: Float = PhysicsConstants.RUNNER_RADIUS_M,
    var isTucked: Boolean = false,
    var angularVelocityRad: Float = 0f,
    var angleRad: Float = 0f,
    var isAlive: Boolean = true,
) {
    fun reset(startPos: Vec2, startVel: Vec2 = Vec2.ZERO, mass: Float = PhysicsConstants.DEFAULT_MASS_KG) {
        position = startPos.sanitize()
        prevPosition = position
        velocity = startVel.sanitize()
        acceleration = Vec2.ZERO
        massKg = mass.coerceAtLeast(1f)
        isTucked = false
        angularVelocityRad = 0f
        angleRad = 0f
        isAlive = true
    }

    fun effectiveAreaM2(dragAreaFactor: Float = 1f): Float {
        val tuckScale = if (isTucked) PhysicsConstants.TUCK_AREA_MULTIPLIER else 1f
        return PhysicsConstants.AREA_BASE_M2 * tuckScale * dragAreaFactor
    }

    fun kineticEnergyJ(): Float {
        val vSq = velocity.lengthSquared()
        return 0.5f * massKg * vSq
    }

    fun potentialEnergyJ(gravityMps2: Float, referenceY: Float = 0f): Float {
        return massKg * gravityMps2 * (position.y - referenceY)
    }

    fun sanitizeState() {
        if (!position.isFinite()) position = prevPosition.sanitize()
        if (!prevPosition.isFinite()) prevPosition = position
        if (!velocity.isFinite()) velocity = Vec2.ZERO
        if (!acceleration.isFinite()) acceleration = Vec2.ZERO
        if (!angularVelocityRad.isFinite()) angularVelocityRad = 0f
        if (!angleRad.isFinite()) angleRad = 0f
    }
}
