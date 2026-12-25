package com.example.physics

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class AnchorType {
    RIGID,
    ELASTIC_BUNGEE,
    TIMED_CRUMBLE,
    OSCILLATING,
}

data class AnchorNode(
    val id: Int,
    val basePosition: Vec2,
    val type: AnchorType = AnchorType.RIGID,
    val captureRadiusM: Float = PhysicsConstants.MAX_ANCHOR_CAPTURE_RADIUS_M,
    val springK: Float = 42f,
    val springC: Float = 4.5f,
    val crumbleDurationS: Float = 1.5f,
    val oscAmplitudeM: Float = 0f,
    val oscFrequencyHz: Float = 0.5f,
    val oscPhaseRad: Float = 0f,
) {
    fun positionAt(timeS: Float): Vec2 {
        if (type != AnchorType.OSCILLATING || oscAmplitudeM == 0f) return basePosition
        val offset = sin(2.0 * PI * oscFrequencyHz * timeS + oscPhaseRad).toFloat() * oscAmplitudeM
        return Vec2(basePosition.x, basePosition.y + offset)
    }
}

sealed interface TetherStepOutcome {
    data object Slack : TetherStepOutcome
    data class Taut(val tensionNewtons: Float, val tensionRatio: Float, val isOverTension: Boolean) : TetherStepOutcome
    data class ElasticPull(val force: Vec2, val stretchM: Float, val tensionNewtons: Float) : TetherStepOutcome
    data class Snapped(val peakTensionNewtons: Float, val maxTensionLimit: Float) : TetherStepOutcome
    data object Crumbled : TetherStepOutcome
}

/**
 * Handles rigid pendulum radial projection, centripetal tension snap with 3-tick plastic-yield grace,
 * angular-momentum reel-in, and Hooke's law damped bungee forces.
 * Pure Kotlin: zero Android or Compose imports.
 */
class ActiveTether(
    val anchor: AnchorNode,
    val material: TetherMaterial,
    initialLengthM: Float,
) {
    var restLengthM: Float = initialLengthM.coerceAtLeast(PhysicsConstants.MIN_TETHER_LENGTH_M)
        private set
    var holdTimeS: Float = 0f
        private set
    var overTensionTicks: Int = 0
        private set
    var currentTensionN: Float = 0f
        private set
    var currentTensionRatio: Float = 0f
        private set
    var lastForceVec: Vec2 = Vec2.ZERO
        private set
    var isSlack: Boolean = false
        private set

    fun isElasticMode(): Boolean = anchor.type == AnchorType.ELASTIC_BUNGEE || material.isElastic

    fun effectiveSpringK(): Float = if (anchor.type == AnchorType.ELASTIC_BUNGEE) anchor.springK else material.springStiffnessK
    fun effectiveSpringC(): Float = if (anchor.type == AnchorType.ELASTIC_BUNGEE) anchor.springC else material.springDampingC
    fun neverSnaps(): Boolean = isElasticMode() || material.neverSnaps

    /**
     * Pure Hooke's Law damped spring force: F_s = (-k * deltaX - c * v_radial) * d_hat.
     * Returned vector points in world coordinates acting on the body.
     */
    fun computeElasticForce(
        bodyPos: Vec2,
        bodyVel: Vec2,
        anchorPos: Vec2,
    ): Vec2 {
        val displacement = bodyPos - anchorPos
        val dist = displacement.length()
        val stretch = dist - restLengthM
        if (stretch <= 0f || dist < Vec2.EPSILON) {
            return Vec2.ZERO
        }
        val dHat = displacement / dist
        val radialVel = bodyVel.dot(dHat)
        val k = effectiveSpringK()
        val c = effectiveSpringC()
        val scalarForce = -k * stretch - c * radialVel
        // A rope/bungee can only pull (tension), never push when compressed back inward fast.
        val pullMagnitude = scalarForce.coerceAtMost(0f)
        return dHat * pullMagnitude
    }

    /**
     * Shortens tether length L and boosts tangential speed proportionally (L = m * r * v),
     * strictly clamped per tick to prevent infinite energy exploits.
     */
    fun applyReelIn(body: PhysicsBody, anchorPos: Vec2, dt: Float) {
        if (dt <= 0f || isElasticMode()) return
        val oldL = restLengthM
        val pullDelta = PhysicsConstants.REEL_RATE_MPS * material.whipFactor * dt
        val newL = (oldL - pullDelta).coerceAtLeast(PhysicsConstants.MIN_TETHER_LENGTH_M)
        if (newL >= oldL) return

        restLengthM = newL
        val rVec = body.position - anchorPos
        val dist = rVec.length()
        if (dist < Vec2.EPSILON) return
        val rHat = rVec / dist
        val radialVel = body.velocity.dot(rHat)
        val tanVelVec = body.velocity - rHat * radialVel
        val boost = (oldL / newL).coerceIn(1f, PhysicsConstants.MAX_REEL_RATIO_PER_TICK)
        body.velocity = tanVelVec * boost + rHat * radialVel
    }

    /**
     * Exact centripetal + external tension formula for a rigid tether:
     * T = F_ext · r_hat + m * v_tan^2 / L
     * For Earth gravity pointing -Y and anchor directly above (+Y), F_ext · r_hat = m * g * cos(theta).
     */
    fun computeRigidTension(
        bodyPos: Vec2,
        bodyVel: Vec2,
        anchorPos: Vec2,
        massKg: Float,
        externalForce: Vec2,
    ): Float {
        val rVec = bodyPos - anchorPos
        val dist = rVec.length()
        if (dist < Vec2.EPSILON) return 0f
        val rHat = rVec / dist
        val radialVel = bodyVel.dot(rHat)
        val tanVelSq = (bodyVel.lengthSquared() - radialVel * radialVel).coerceAtLeast(0f)
        val radialExternal = externalForce.dot(rHat)
        val centripetal = massKg * tanVelSq / restLengthM.coerceAtLeast(PhysicsConstants.MIN_TETHER_LENGTH_M)
        return (radialExternal + centripetal).coerceAtLeast(0f)
    }

    /**
     * Computes angle (in radians) between the downward vertical (0, -1) and the tether vector.
     */
    fun swingAngleRad(bodyPos: Vec2, anchorPos: Vec2): Float {
        val rVec = bodyPos - anchorPos
        val dist = rVec.length()
        if (dist < Vec2.EPSILON) return 0f
        val rHat = rVec / dist
        val cosTheta = (-rHat.y).coerceIn(-1f, 1f)
        return kotlin.math.acos(cosTheta)
    }

    /**
     * Projects body onto the rigid circle of radius [restLengthM] and cancels outward radial velocity only.
     * Preserves full tangential velocity for symplectic energy conservation.
     */
    fun projectRigidPosition(body: PhysicsBody, anchorPos: Vec2): Boolean {
        val rVec = body.position - anchorPos
        val dist = rVec.length()
        if (dist <= restLengthM || dist < Vec2.EPSILON) {
            isSlack = true
            return false
        }
        val rHat = rVec / dist
        body.position = anchorPos + rHat * restLengthM
        isSlack = false
        return true
    }

    fun projectRigidVelocity(body: PhysicsBody, anchorPos: Vec2) {
        val rVec = body.position - anchorPos
        val dist = rVec.length()
        if (dist < Vec2.EPSILON) return
        val rHat = rVec / dist
        val radialVel = body.velocity.dot(rHat)
        if (radialVel > 0f) {
            body.velocity = body.velocity - rHat * radialVel
        }
    }

    fun markTautState() {
        isSlack = false
    }

    fun advanceHoldAndEvaluate(
        bodyPos: Vec2,
        bodyVel: Vec2,
        anchorPos: Vec2,
        massKg: Float,
        externalForce: Vec2,
        dt: Float,
        wasTaut: Boolean,
    ): TetherStepOutcome {
        holdTimeS += dt
        if (anchor.type == AnchorType.TIMED_CRUMBLE && holdTimeS >= anchor.crumbleDurationS) {
            return TetherStepOutcome.Crumbled
        }

        if (isElasticMode()) {
            val stretch = (Vec2.distance(bodyPos, anchorPos) - restLengthM).coerceAtLeast(0f)
            val elasticForce = computeElasticForce(bodyPos, bodyVel, anchorPos)
            val mag = elasticForce.length()
            currentTensionN = mag
            currentTensionRatio = (mag / 1800f).coerceIn(0f, 1f)
            lastForceVec = elasticForce
            isSlack = stretch <= 0f
            overTensionTicks = 0
            return TetherStepOutcome.ElasticPull(elasticForce, stretch, mag)
        }

        if (!wasTaut) {
            currentTensionN = 0f
            currentTensionRatio = 0f
            lastForceVec = Vec2.ZERO
            overTensionTicks = 0
            return TetherStepOutcome.Slack
        }

        val rHat = (bodyPos - anchorPos).normalized()
        val tension = computeRigidTension(bodyPos, bodyVel, anchorPos, massKg, externalForce)
        val limit = material.maxTensionNewtons
        val ratio = if (limit.isFinite() && limit > 0f) tension / limit else 0f

        currentTensionN = tension
        currentTensionRatio = ratio.coerceIn(0f, 1.5f)
        lastForceVec = rHat * (-tension)

        val isOver = !neverSnaps() && tension > limit
        if (isOver) {
            overTensionTicks += 1
            if (overTensionTicks >= PhysicsConstants.OVER_TENSION_SNAP_TICKS) {
                return TetherStepOutcome.Snapped(tension, limit)
            }
        } else {
            overTensionTicks = 0
        }
        return TetherStepOutcome.Taut(tension, currentTensionRatio, isOver)
    }

    /**
     * Exact launch angle in degrees above +X horizontal for the runner's current velocity vector.
     */
    fun releaseAngleDeg(bodyVel: Vec2): Float {
        if (bodyVel.lengthSquared() < Vec2.EPSILON) return 0f
        return Math.toDegrees(kotlin.math.atan2(bodyVel.y.toDouble(), bodyVel.x.toDouble())).toFloat()
    }

    fun isOptimalApexRelease(bodyVel: Vec2): Boolean {
        if (bodyVel.x <= 0f) return false
        val deg = releaseAngleDeg(bodyVel)
        return deg in PhysicsConstants.APEX_OPTIMAL_ANGLE_MIN_DEG..PhysicsConstants.APEX_OPTIMAL_ANGLE_MAX_DEG
    }
}
