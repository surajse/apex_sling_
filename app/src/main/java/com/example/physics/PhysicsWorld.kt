package com.example.physics

import kotlin.math.abs

/**
 * Pure-Kotlin events emitted by [PhysicsWorld.step] so UI/feedback layers react deterministically.
 */
sealed interface WorldEvent {
    data class TetherAttached(val anchor: AnchorNode) : WorldEvent
    data class TetherDetached(val isApexRelease: Boolean, val releaseAngleDeg: Float) : WorldEvent
    data class RopeSnapped(val anchor: AnchorNode, val peakTensionN: Float, val limitN: Float) : WorldEvent
    data class AnchorCrumbled(val anchor: AnchorNode) : WorldEvent
    data class SurfaceBounced(val segment: WorldSegment, val impulseN: Float, val contactPoint: Vec2) : WorldEvent
    data class HazardCrashed(val segment: WorldSegment, val contactPoint: Vec2) : WorldEvent
    data object ChasmCrashed : WorldEvent
}

/**
 * Pure-Kotlin fixed-timestep Velocity Verlet physics engine (120 Hz).
 * Constrained pendulums use RATTLE (SHAKE + velocity radial projection) for symplectic energy conservation.
 * Zero Android or Compose imports.
 */
class PhysicsWorld(
    var gravityMps2: Float = PhysicsConstants.G_EARTH,
    var airDensityRho: Float = PhysicsConstants.RHO_AIR_SEA_LEVEL,
    var windVelocityMps: Vec2 = Vec2.ZERO,
    var material: TetherMaterial = TetherMaterial.NYLON,
    var chasmFloorY: Float = PhysicsConstants.CHASM_FLOOR_Y_M,
) {
    val body: PhysicsBody = PhysicsBody(
        position = Vec2(0f, 4f),
        prevPosition = Vec2(0f, 4f),
        velocity = Vec2(8f, 0f),
    )

    var simulationTimeS: Float = 0f
        private set
    var tickCount: Long = 0L
        private set
    var accumulatorS: Float = 0f
        private set

    var activeTether: ActiveTether? = null
        private set

    private var lastDetachedAnchorId: Int = -1
    private var lastDetachTimeS: Float = -10f
    private var inputBufferRemainingS: Float = 0f

    // Reusable anchors and world segments managed by world/ChunkGenerator
    private val anchors = ArrayList<AnchorNode>(64)
    private val segments = ArrayList<WorldSegment>(64)
    private val pendingEvents = ArrayList<WorldEvent>(16)

    // Latest force breakdown for Physics Vision HUD (zero extra allocation)
    var lastGravityForce: Vec2 = Vec2.ZERO
        private set
    var lastDragForce: Vec2 = Vec2.ZERO
        private set
    var lastTensionForce: Vec2 = Vec2.ZERO
        private set
    var lastNetForce: Vec2 = Vec2.ZERO
        private set
    var lastProperGForce: Float = 0f
        private set
    var peakSpeedMps: Float = 0f
        private set
    var maxGForce: Float = 0f
        private set
    var peakTensionN: Float = 0f
        private set
    var maxDistanceM: Float = 0f
        private set
    var isReelingIn: Boolean = false

    fun getAnchors(): List<AnchorNode> = anchors
    fun getSegments(): List<WorldSegment> = segments

    fun setWorldGeometry(newAnchors: List<AnchorNode>, newSegments: List<WorldSegment>) {
        anchors.clear()
        anchors.addAll(newAnchors)
        segments.clear()
        segments.addAll(newSegments)
    }

    fun appendWorldGeometry(newAnchors: List<AnchorNode>, newSegments: List<WorldSegment>, pruneBeforeX: Float) {
        anchors.removeAll { it.basePosition.x < pruneBeforeX }
        segments.removeAll { it.maxX < pruneBeforeX }
        anchors.addAll(newAnchors)
        segments.addAll(newSegments)
    }

    fun reset(
        startPos: Vec2 = Vec2(0f, 4f),
        startVel: Vec2 = Vec2(9f, 0f),
        massKg: Float = PhysicsConstants.DEFAULT_MASS_KG,
    ) {
        body.reset(startPos, startVel, massKg)
        simulationTimeS = 0f
        tickCount = 0L
        accumulatorS = 0f
        activeTether = null
        lastDetachedAnchorId = -1
        lastDetachTimeS = -10f
        inputBufferRemainingS = 0f
        isReelingIn = false
        peakSpeedMps = startVel.length()
        maxGForce = 0f
        peakTensionN = 0f
        maxDistanceM = startPos.x.coerceAtLeast(0f)
        lastGravityForce = Vec2.ZERO
        lastDragForce = Vec2.ZERO
        lastTensionForce = Vec2.ZERO
        lastNetForce = Vec2.ZERO
        lastProperGForce = 0f
        pendingEvents.clear()
    }

    fun drainEvents(): List<WorldEvent> {
        if (pendingEvents.isEmpty()) return emptyList()
        val snapshot = ArrayList(pendingEvents)
        pendingEvents.clear()
        return snapshot
    }

    /** Zero-allocation event consumer for 120 FPS render loops. */
    inline fun drainEvents(consumer: (WorldEvent) -> Unit) {
        val list = pendingEventsList()
        val size = list.size
        for (i in 0 until size) {
            consumer(list[i])
        }
        if (size > 0) list.clear()
    }

    @PublishedApi
    internal fun pendingEventsList(): ArrayList<WorldEvent> = pendingEvents

    /** Checks whether any non-elastic anchor is inside capture radius right now. */
    fun hasCandidateAnchor(): Boolean = findBestCandidateAnchor() != null

    /** Zero-allocation parabolic launch trajectory preview writer into caller FloatArrays. */
    fun writeTrajectoryPreview(
        outX: FloatArray,
        outY: FloatArray,
        maxPoints: Int = outX.size.coerceAtMost(outY.size),
        stepS: Float = 0.045f,
    ): Int {
        var px = body.position.x
        var py = body.position.y
        var vx = body.velocity.x
        var vy = body.velocity.y
        val m = body.massKg
        val g = gravityMps2
        val rho = airDensityRho
        val cd = PhysicsConstants.CD_RUNNER
        val area = body.effectiveAreaM2(material.dragAreaFactor)
        val wx = windVelocityMps.x
        val wy = windVelocityMps.y

        for (i in 0 until maxPoints) {
            val rx = vx - wx
            val ry = vy - wy
            val speedSq = rx * rx + ry * ry
            var dragAx = 0f
            var dragAy = 0f
            if (rho > 0f && speedSq > Vec2.EPSILON * Vec2.EPSILON) {
                val speed = kotlin.math.sqrt(speedSq)
                val dragMag = 0.5f * rho * speedSq * cd * area / m
                dragAx = -(rx / speed) * dragMag
                dragAy = -(ry / speed) * dragMag
            }
            vx += dragAx * stepS
            vy += (-g + dragAy) * stepS
            px += vx * stepS
            py += vy * stepS
            outX[i] = px
            outY[i] = py
        }
        return maxPoints
    }

    fun requestAttach() {
        inputBufferRemainingS = PhysicsConstants.ANCHOR_INPUT_BUFFER_S
        tryAttachCandidate()
    }

    fun attachDirectly(anchor: AnchorNode, tetherLengthM: Float? = null, tetherMaterial: TetherMaterial = material) {
        val anchorPos = anchor.positionAt(simulationTimeS)
        val dist = Vec2.distance(body.position, anchorPos)
        val length = (tetherLengthM ?: dist).coerceAtLeast(PhysicsConstants.MIN_TETHER_LENGTH_M)
        activeTether = ActiveTether(anchor, tetherMaterial, length)
        inputBufferRemainingS = 0f
        pendingEvents.add(WorldEvent.TetherAttached(anchor))
    }

    fun releaseTether() {
        inputBufferRemainingS = 0f
        isReelingIn = false
        val tether = activeTether ?: return
        val isApex = tether.isOptimalApexRelease(body.velocity)
        val angleDeg = tether.releaseAngleDeg(body.velocity)
        lastDetachedAnchorId = tether.anchor.id
        lastDetachTimeS = simulationTimeS
        activeTether = null
        pendingEvents.add(WorldEvent.TetherDetached(isApex, angleDeg))
    }

    /**
     * Scores candidate anchors by forward alignment with velocity, reach radius, and height.
     */
    fun findBestCandidateAnchor(): AnchorNode? {
        var best: AnchorNode? = null
        var bestScore = Float.NEGATIVE_INFINITY
        val velDir = if (body.velocity.length() > 1f) body.velocity.normalized() else Vec2(1f, 0.25f).normalized()

        for (i in anchors.indices) {
            val anchor = anchors[i]
            if (anchor.id == lastDetachedAnchorId &&
                simulationTimeS - lastDetachTimeS < PhysicsConstants.SAME_ANCHOR_RELATCH_COOLDOWN_S
            ) {
                continue
            }
            val pos = anchor.positionAt(simulationTimeS)
            val toAnchor = pos - body.position
            val dist = toAnchor.length()
            if (dist < PhysicsConstants.MIN_TETHER_LENGTH_M || dist > anchor.captureRadiusM) continue

            // Ignore anchors clearly behind the player unless drifting backward
            if (toAnchor.x < -2.5f && body.velocity.x >= -1f) continue

            val forwardDot = (toAnchor / dist).dot(velDir)
            val heightBonus = if (pos.y > body.position.y) 0.45f else -0.6f
            val distPenalty = (dist / anchor.captureRadiusM) * 0.55f
            val score = forwardDot * 1.4f + heightBonus - distPenalty
            if (score > bestScore) {
                bestScore = score
                best = anchor
            }
        }
        return best
    }

    private fun tryAttachCandidate(): Boolean {
        if (activeTether != null) return false
        val candidate = findBestCandidateAnchor() ?: return false
        attachDirectly(candidate)
        return true
    }

    /**
     * Fixed-timestep accumulator loop with clamped frameDt <= 0.05s.
     * Returns interpolation factor alpha in [0, 1) for smooth Canvas drawing.
     */
    fun accumulateAndStep(rawFrameDtS: Float): Float {
        val clampedDt = rawFrameDtS.coerceIn(0f, PhysicsConstants.MAX_FRAME_DT)
        accumulatorS += clampedDt
        var steps = 0
        while (accumulatorS >= PhysicsConstants.FIXED_DT && steps < PhysicsConstants.MAX_SUBSTEPS_PER_FRAME) {
            step(PhysicsConstants.FIXED_DT)
            accumulatorS -= PhysicsConstants.FIXED_DT
            steps++
        }
        if (steps == PhysicsConstants.MAX_SUBSTEPS_PER_FRAME) {
            accumulatorS = accumulatorS.coerceAtMost(PhysicsConstants.FIXED_DT)
        }
        return (accumulatorS / PhysicsConstants.FIXED_DT).coerceIn(0f, 1f)
    }

    /**
     * Computes external forces: gravity + quadratic aerodynamic drag + elastic bungee force.
     */
    fun computeExternalForces(
        pos: Vec2,
        vel: Vec2,
        tether: ActiveTether?,
        anchorPos: Vec2?,
    ): Vec2 {
        val fg = Vec2(0f, -body.massKg * gravityMps2)
        val fd = computeQuadraticDrag(vel)
        val fs = if (tether != null && anchorPos != null && tether.isElasticMode()) {
            tether.computeElasticForce(pos, vel, anchorPos)
        } else {
            Vec2.ZERO
        }
        lastGravityForce = fg
        lastDragForce = fd
        if (tether != null && tether.isElasticMode()) {
            lastTensionForce = fs
        }
        return (fg + fd + fs).sanitize()
    }

    /**
     * Quadratic aerodynamic drag: F_d = -0.5 * rho * |v_rel|^2 * C_d * A_eff * v_rel_hat
     */
    fun computeQuadraticDrag(vel: Vec2): Vec2 {
        if (airDensityRho <= 0f) return Vec2.ZERO
        val relVel = vel - windVelocityMps
        val speedSq = relVel.lengthSquared()
        if (speedSq < Vec2.EPSILON * Vec2.EPSILON) return Vec2.ZERO
        val speed = kotlin.math.sqrt(speedSq)
        val area = body.effectiveAreaM2(material.dragAreaFactor)
        val dragMag = 0.5f * airDensityRho * speedSq * PhysicsConstants.CD_RUNNER * area
        return (relVel / speed) * (-dragMag)
    }

    /**
     * Advances simulation by exactly one fixed step (default 1/120 s).
     * Uses Velocity Verlet with RATTLE constraint projection for rigid tethers.
     */
    fun step(dt: Float = PhysicsConstants.FIXED_DT) {
        if (!body.isAlive) return
        val safeDt = dt.coerceIn(1e-5f, 0.02f)

        body.prevPosition = body.position

        // Handle 80 ms anchor input buffering
        if (activeTether == null && inputBufferRemainingS > 0f) {
            inputBufferRemainingS = (inputBufferRemainingS - safeDt).coerceAtLeast(0f)
            tryAttachCandidate()
        }

        val tether = activeTether
        val nextTime = simulationTimeS + safeDt
        val anchorPos = tether?.anchor?.positionAt(nextTime)

        if (tether != null && anchorPos != null && isReelingIn && !tether.isElasticMode()) {
            tether.applyReelIn(body, anchorPos, safeDt)
        }

        val startPos = body.position
        val startVel = body.velocity
        var wasTaut = false

        // Determine if a rigid tether is taut right now (at restLength with non-inward velocity and positive tension)
        val useRigidPendulumStep = if (tether != null && anchorPos != null && !tether.isElasticMode()) {
            val rVec0 = startPos - anchorPos
            val dist0 = rVec0.length()
            if (dist0 >= tether.restLengthM - 1e-3f && dist0 >= Vec2.EPSILON) {
                val rHat0 = rVec0 / dist0
                val vr0 = startVel.dot(rHat0)
                val ext0 = computeExternalForces(startPos, startVel, tether, anchorPos)
                val vtVec0 = startVel - rHat0 * vr0
                val tension0 = ext0.dot(rHat0) + body.massKg * vtVec0.lengthSquared() / tether.restLengthM
                vr0 >= -1e-3f && tension0 > 0f
            } else {
                false
            }
        } else {
            false
        }

        val extForceNext: Vec2
        if (useRigidPendulumStep && tether != null && anchorPos != null) {
            // Exact symplectic Velocity Verlet on the rigid circle S^1 (eliminates radial-projection energy loss)
            wasTaut = true
            val L = tether.restLengthM
            val rVec0 = startPos - anchorPos
            val theta0 = kotlin.math.atan2(rVec0.x.toDouble(), (-rVec0.y).toDouble())
            val tHat0 = Vec2(kotlin.math.cos(theta0).toFloat(), kotlin.math.sin(theta0).toFloat())
            var omega0 = startVel.dot(tHat0) / L

            // Tangent acceleration at t_n
            val ext0 = computeExternalForces(startPos, tHat0 * (omega0 * L), tether, anchorPos)
            val alpha0 = ext0.dot(tHat0) / (body.massKg * L)

            // Position (angle) & half-step angular velocity update
            val theta1 = theta0 + omega0 * safeDt + 0.5 * alpha0 * safeDt * safeDt
            val omegaHalf = omega0 + 0.5f * alpha0 * safeDt
            val rHat1 = Vec2(kotlin.math.sin(theta1).toFloat(), (-kotlin.math.cos(theta1)).toFloat())
            val tHat1 = Vec2(kotlin.math.cos(theta1).toFloat(), kotlin.math.sin(theta1).toFloat())

            val pos1 = anchorPos + rHat1 * L
            val velHalf = tHat1 * (omegaHalf * L)

            // Tangent acceleration at t_{n+1}
            extForceNext = computeExternalForces(pos1, velHalf, tether, anchorPos)
            val alpha1 = extForceNext.dot(tHat1) / (body.massKg * L)
            val omega1 = omegaHalf + 0.5f * alpha1 * safeDt

            body.position = pos1
            body.velocity = tHat1 * (omega1 * L)
            body.acceleration = tHat1 * (alpha1 * L)
            tether.markTautState()
        } else {
            // Free flight or Hooke's law damped elastic bungee: full Cartesian Velocity Verlet
            val extForceN = computeExternalForces(startPos, startVel, tether, anchorPos)
            val accN = extForceN / body.massKg

            body.position = startPos + startVel * safeDt + accN * (0.5f * safeDt * safeDt)
            body.velocity = startVel + accN * (0.5f * safeDt)

            // If a slack rigid tether goes taut mid-step, project cleanly onto radius L
            if (tether != null && anchorPos != null && !tether.isElasticMode()) {
                wasTaut = tether.projectRigidPosition(body, anchorPos)
            }

            extForceNext = computeExternalForces(body.position, body.velocity, tether, anchorPos)
            val accNext = extForceNext / body.massKg
            body.acceleration = accNext
            body.velocity = body.velocity + accNext * (0.5f * safeDt)

            if (tether != null && anchorPos != null && wasTaut) {
                tether.projectRigidVelocity(body, anchorPos)
            }
        }

        // 7. Continuous swept collisions against world segments
        val hits = CollisionSolver.solveBodyAgainstSegments(body, startPos, segments)
        for (hit in hits) {
            when (hit) {
                is CollisionOutcome.Bounced -> {
                    pendingEvents.add(WorldEvent.SurfaceBounced(hit.segment, hit.impulseMagnitude, hit.contactPoint))
                }
                is CollisionOutcome.HazardHit -> {
                    body.isAlive = false
                    activeTether = null
                    pendingEvents.add(WorldEvent.HazardCrashed(hit.segment, hit.contactPoint))
                }
                CollisionOutcome.None -> Unit
            }
        }

        // 8. Evaluate tether tension snap / crumble grace
        var currentTensionForce = Vec2.ZERO
        if (body.isAlive && tether != null && anchorPos != null) {
            val outcome = tether.advanceHoldAndEvaluate(
                bodyPos = body.position,
                bodyVel = body.velocity,
                anchorPos = anchorPos,
                massKg = body.massKg,
                externalForce = extForceNext,
                dt = safeDt,
                wasTaut = wasTaut,
            )
            currentTensionForce = tether.lastForceVec
            when (outcome) {
                is TetherStepOutcome.Snapped -> {
                    peakTensionN = maxOf(peakTensionN, outcome.peakTensionNewtons)
                    activeTether = null
                    pendingEvents.add(WorldEvent.RopeSnapped(tether.anchor, outcome.peakTensionNewtons, outcome.maxTensionLimit))
                }
                TetherStepOutcome.Crumbled -> {
                    activeTether = null
                    pendingEvents.add(WorldEvent.AnchorCrumbled(tether.anchor))
                }
                is TetherStepOutcome.Taut -> {
                    peakTensionN = maxOf(peakTensionN, outcome.tensionNewtons)
                }
                is TetherStepOutcome.ElasticPull -> {
                    peakTensionN = maxOf(peakTensionN, outcome.tensionNewtons)
                }
                TetherStepOutcome.Slack -> Unit
            }
        } else {
            lastTensionForce = Vec2.ZERO
        }

        lastTensionForce = currentTensionForce
        val totalForce = (extForceNext + if (tether != null && !tether.isElasticMode()) currentTensionForce else Vec2.ZERO).sanitize()
        lastNetForce = totalForce

        // Proper acceleration G-force: (F_net - F_g) / (m * g) -> 0G in freefall, 1G hanging still
        val nonGravForce = (totalForce - lastGravityForce)
        val gRef = abs(gravityMps2).coerceAtLeast(0.1f)
        val properG = (nonGravForce.length() / (body.massKg * gRef))
        lastProperGForce = if (properG.isFinite()) properG else 0f

        // Advance visual body rotation
        body.angleRad += body.angularVelocityRad * safeDt
        body.angularVelocityRad *= 0.992f

        // Chasm check
        if (body.isAlive && body.position.y < chasmFloorY) {
            body.isAlive = false
            activeTether = null
            pendingEvents.add(WorldEvent.ChasmCrashed)
        }

        // Update peaks and sanitize against any floating-point anomalies
        body.sanitizeState()
        val speed = body.velocity.length()
        if (speed > peakSpeedMps) peakSpeedMps = speed
        if (lastProperGForce > maxGForce) maxGForce = lastProperGForce
        if (body.position.x > maxDistanceM) maxDistanceM = body.position.x

        simulationTimeS = nextTime
        tickCount += 1L
    }

    fun totalMechanicalEnergyJ(referenceY: Float = 0f): Float {
        return body.kineticEnergyJ() + body.potentialEnergyJ(gravityMps2, referenceY)
    }

    fun predictTrajectory(pointsCount: Int = 8, stepS: Float = 0.045f): List<Vec2> {
        val preview = ArrayList<Vec2>(pointsCount)
        var pos = body.position
        var vel = body.velocity
        for (i in 0 until pointsCount) {
            val drag = computeQuadraticDrag(vel)
            val acc = (Vec2(0f, -body.massKg * gravityMps2) + drag) / body.massKg
            vel += acc * stepS
            pos += vel * stepS
            preview.add(pos)
        }
        return preview
    }
}
