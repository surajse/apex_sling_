package com.example.physics

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class WorldSegment(
    val id: Int,
    val start: Vec2,
    val end: Vec2,
    val material: SurfaceMaterial = SurfaceMaterial.STEEL,
    val thicknessM: Float = 0.2f,
) {
    val minX: Float = min(start.x, end.x) - thicknessM
    val maxX: Float = max(start.x, end.x) + thicknessM
    val minY: Float = min(start.y, end.y) - thicknessM
    val maxY: Float = max(start.y, end.y) + thicknessM

    fun normal(): Vec2 {
        val dir = end - start
        return Vec2(-dir.y, dir.x).normalized()
    }
}

sealed interface CollisionOutcome {
    data object None : CollisionOutcome
    data class Bounced(
        val segment: WorldSegment,
        val contactPoint: Vec2,
        val normal: Vec2,
        val impulseMagnitude: Float,
    ) : CollisionOutcome
    data class HazardHit(val segment: WorldSegment, val contactPoint: Vec2) : CollisionOutcome
}

/**
 * Continuous swept circle-vs-line-segment collision solver with impulse restitution
 * j = -(1 + e) * (v · n) * m and kinetic slope friction mu_k = 0.08.
 * Prevents tunneling even at 60-120 m/s through thin bumpers.
 */
object CollisionSolver {

    fun solveBodyAgainstSegments(
        body: PhysicsBody,
        startPos: Vec2,
        segments: List<WorldSegment>,
    ): List<CollisionOutcome> {
        val outcomes = mutableListOf<CollisionOutcome>()
        val radius = body.radiusM

        repeat(PhysicsConstants.COLLISION_ITERATIONS) { pass ->
            var anyHit = false
            val moveMinX = min(startPos.x, body.position.x) - radius - 0.5f
            val moveMaxX = max(startPos.x, body.position.x) + radius + 0.5f

            for (i in segments.indices) {
                val seg = segments[i]
                if (seg.maxX < moveMinX || seg.minX > moveMaxX) continue

                val halfThick = seg.thicknessM * 0.5f
                val totalRadius = radius + halfThick

                // On first pass check continuous swept motion from startPos -> body.position
                val hitT = if (pass == 0) {
                    findSweptTimeOfImpact(startPos, body.position, seg.start, seg.end, totalRadius)
                } else null

                if (hitT != null) {
                    val impactCenter = Vec2.lerp(startPos, body.position, hitT)
                    val closest = closestPointOnSegment(impactCenter, seg.start, seg.end)
                    val n = resolveOutwardNormal(impactCenter, closest, startPos, seg)

                    if (seg.material.isHazard) {
                        body.position = closest + n * (totalRadius + PhysicsConstants.POSITION_SLOP_M)
                        outcomes.add(CollisionOutcome.HazardHit(seg, closest))
                        return outcomes
                    }

                    body.position = closest + n * (totalRadius + PhysicsConstants.POSITION_SLOP_M)
                    val impulse = applyImpulseAndFriction(body, n, seg.material)
                    outcomes.add(CollisionOutcome.Bounced(seg, closest, n, impulse))
                    anyHit = true
                } else {
                    // Static overlap resolution (handles resting, sliding, and corner pinches)
                    val closest = closestPointOnSegment(body.position, seg.start, seg.end)
                    val diff = body.position - closest
                    val dist = diff.length()
                    if (dist < totalRadius) {
                        val n = resolveOutwardNormal(body.position, closest, startPos, seg)
                        if (seg.material.isHazard) {
                            outcomes.add(CollisionOutcome.HazardHit(seg, closest))
                            return outcomes
                        }
                        val penetration = totalRadius - dist + PhysicsConstants.POSITION_SLOP_M
                        body.position = body.position + n * penetration
                        val impulse = applyImpulseAndFriction(body, n, seg.material)
                        if (pass == 0 || impulse > 0f) {
                            outcomes.add(CollisionOutcome.Bounced(seg, closest, n, impulse))
                        }
                        anyHit = true
                    }
                }
            }
            if (!anyHit) return outcomes
        }

        // Guard velocity magnitude after multi-contact corner pinches
        clampSpeed(body)
        return outcomes
    }

    private fun resolveOutwardNormal(
        pos: Vec2,
        closest: Vec2,
        startPos: Vec2,
        seg: WorldSegment,
    ): Vec2 {
        val diff = pos - closest
        val segNormal = seg.normal()
        val approachDir = startPos - closest
        val preferred = if (approachDir.lengthSquared() >= Vec2.EPSILON) {
            if (segNormal.dot(approachDir) >= 0f) segNormal else -segNormal
        } else {
            segNormal
        }
        return if (diff.length() >= Vec2.EPSILON) {
            val dNorm = diff / diff.length()
            if (dNorm.dot(preferred) >= -0.1f) dNorm else preferred
        } else {
            preferred
        }
    }

    private fun applyImpulseAndFriction(
        body: PhysicsBody,
        normal: Vec2,
        material: SurfaceMaterial,
    ): Float {
        val vDotN = body.velocity.dot(normal)
        if (vDotN >= 0f) return 0f

        val e = material.restitution
        val j = -(1f + e) * vDotN * body.massKg
        val dvNormal = normal * (j / body.massKg)
        var newVel = body.velocity + dvNormal

        // Low kinetic friction along tangent so ramps feel smooth
        val tangent = Vec2(-normal.y, normal.x)
        val vt = newVel.dot(tangent)
        val maxFrictionDv = abs(material.friction * j / body.massKg)
        val frictionDv = vt.coerceIn(-maxFrictionDv, maxFrictionDv)
        newVel = newVel - tangent * frictionDv

        // Off-center impulse induces gentle tumble spin for wipeout/ricochet feel
        val torque = tangent.dot(newVel) * 0.08f
        body.angularVelocityRad = (body.angularVelocityRad + torque).coerceIn(-18f, 18f)

        val speed = newVel.length()
        body.velocity = if (speed > PhysicsConstants.MAX_IMPULSE_VELOCITY_MPS) {
            newVel.normalized() * PhysicsConstants.MAX_IMPULSE_VELOCITY_MPS
        } else {
            newVel
        }
        return j
    }

    private fun clampSpeed(body: PhysicsBody) {
        val s = body.velocity.length()
        if (s > PhysicsConstants.MAX_SPEED_MPS) {
            body.velocity = body.velocity.normalized() * PhysicsConstants.MAX_SPEED_MPS
        }
    }

    fun closestPointOnSegment(p: Vec2, a: Vec2, b: Vec2): Vec2 {
        val ab = b - a
        val abSq = ab.lengthSquared()
        if (abSq < Vec2.EPSILON * Vec2.EPSILON) return a
        val t = ((p - a).dot(ab) / abSq).coerceIn(0f, 1f)
        return a + ab * t
    }

    /**
     * Finds the earliest t in [0, 1] where moving circle [p0 -> p1] touches segment [a, b]
     * (either centerline crossing or swept capsule proximity within [radius]).
     */
    fun findSweptTimeOfImpact(
        p0: Vec2,
        p1: Vec2,
        a: Vec2,
        b: Vec2,
        radius: Float,
    ): Float? {
        // 1. Exact segment-vs-segment intersection catches any high-speed pass-through
        val crossT = segmentIntersectT(p0, p1, a, b)
        if (crossT != null) {
            // Step slightly back along travel direction by radius / |p1 - p0| if possible
            val travelLen = Vec2.distance(p0, p1)
            val back = if (travelLen > Vec2.EPSILON) (radius / travelLen) else 0f
            return (crossT - back).coerceIn(0f, 1f)
        }

        // 2. Check endpoints and continuous sub-sampling proportional to distance/radius
        val travel = Vec2.distance(p0, p1)
        val steps = max(2, (travel / max(radius * 0.45f, 0.08f)).toInt()).coerceAtMost(64)
        for (i in 0..steps) {
            val t = i.toFloat() / steps.toFloat()
            val sample = Vec2.lerp(p0, p1, t)
            val closest = closestPointOnSegment(sample, a, b)
            if (Vec2.distance(sample, closest) <= radius) {
                return t
            }
        }
        return null
    }

    private fun segmentIntersectT(p0: Vec2, p1: Vec2, a: Vec2, b: Vec2): Float? {
        val r = p1 - p0
        val s = b - a
        val denom = r.cross(s)
        if (abs(denom) < 1e-6f) return null
        val qp = a - p0
        val t = qp.cross(s) / denom
        val u = qp.cross(r) / denom
        return if (t in 0f..1f && u in 0f..1f) t else null
    }

    /**
     * Analytic distance between a point and segment.
     */
    fun distancePointToSegment(p: Vec2, a: Vec2, b: Vec2): Float {
        return Vec2.distance(p, closestPointOnSegment(p, a, b))
    }

    /**
     * Computes true distance for checking quadratic drag or terminal velocity utilities.
     */
    fun terminalVelocityMps(massKg: Float, gravityMps2: Float, rho: Float, cd: Float, areaM2: Float): Float {
        val denom = rho * cd * areaM2
        if (denom < Vec2.EPSILON || gravityMps2 <= 0f) return Float.POSITIVE_INFINITY
        return sqrt((2f * massKg * gravityMps2) / denom)
    }
}
