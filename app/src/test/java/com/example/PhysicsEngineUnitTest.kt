package com.example

import com.example.physics.AnchorNode
import com.example.physics.AnchorType
import com.example.physics.CollisionOutcome
import com.example.physics.CollisionSolver
import com.example.physics.PhysicsConstants
import com.example.physics.PhysicsWorld
import com.example.physics.SurfaceMaterial
import com.example.physics.TetherMaterial
import com.example.physics.Vec2
import com.example.physics.WorldEvent
import com.example.physics.WorldSegment
import com.example.world.BiomePalette
import com.example.world.ChunkGenerator
import com.example.world.SeededRng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Deterministic pure-Kotlin verification suite for Sprint 1 Physics Core & World Generator.
 * Prints empirical measurements directly to test stdout ("Prove It Works").
 */
class PhysicsEngineUnitTest {

    @Test
    fun energyConservationTest() {
        val world = PhysicsWorld(
            gravityMps2 = PhysicsConstants.G_EARTH,
            airDensityRho = 0f, // Vacuum: zero drag
            chasmFloorY = -100f,
            material = TetherMaterial.KEVLAR,
        )
        // Start horizontal at theta = 90 deg, L = 5 m, m = 70 kg
        val anchor = AnchorNode(id = 1, basePosition = Vec2(0f, 10f), type = AnchorType.RIGID)
        world.reset(startPos = Vec2(5f, 10f), startVel = Vec2.ZERO, massKg = 70f)
        world.attachDirectly(anchor, tetherLengthM = 5f, tetherMaterial = TetherMaterial.KEVLAR)

        val initialEnergy = world.totalMechanicalEnergyJ(referenceY = 0f)
        var maxDriftPct = 0f
        var finalEnergy = initialEnergy

        repeat(1_000) {
            world.step(PhysicsConstants.FIXED_DT)
            finalEnergy = world.totalMechanicalEnergyJ(referenceY = 0f)
            val driftPct = abs(finalEnergy - initialEnergy) / abs(initialEnergy) * 100f
            if (driftPct > maxDriftPct) maxDriftPct = driftPct
            assertTrue("Non-finite position at step $it", world.body.position.isFinite())
            assertTrue("Non-finite velocity at step $it", world.body.velocity.isFinite())
        }

        val finalDriftPct = abs(finalEnergy - initialEnergy) / abs(initialEnergy) * 100f
        println(
            "METRIC energyConservationTest: initialE=${"%.2f".format(initialEnergy)} J, " +
                "finalE=${"%.2f".format(finalEnergy)} J, finalDrift=${"%.4f".format(finalDriftPct)}%, " +
                "maxDrift=${"%.4f".format(maxDriftPct)}%, peakTension=${"%.1f".format(world.peakTensionN)} N"
        )
        assertTrue(
            "Expected frictionless energy drift < 0.5%, measured maxDrift=$maxDriftPct%",
            maxDriftPct < 0.5f,
        )
    }

    @Test
    fun tensionSnapThresholdTest() {
        val mass = 70f
        val g = PhysicsConstants.G_EARTH
        val length = 5f
        val speedBottom = 10f // v_tan = 10 m/s at bottom (cos(theta) = 1)
        // Analytical: T = m*g*1 + m*v^2/L = 70*9.81 + 70*100/5 = 686.7 + 1400 = 2086.7 N
        val analyticalT = mass * g + mass * (speedBottom * speedBottom) / length

        val world = PhysicsWorld(
            gravityMps2 = g,
            airDensityRho = 0f,
            chasmFloorY = -100f,
            material = TetherMaterial.NYLON, // limit = 1450 N < 2086.7 N
        )
        val anchor = AnchorNode(id = 1, basePosition = Vec2(0f, 10f), type = AnchorType.RIGID)
        world.reset(startPos = Vec2(0f, 5f), startVel = Vec2(speedBottom, 0f), massKg = mass)
        world.attachDirectly(anchor, tetherLengthM = length, tetherMaterial = TetherMaterial.NYLON)

        val computedT = world.activeTether!!.computeRigidTension(
            bodyPos = world.body.position,
            bodyVel = world.body.velocity,
            anchorPos = anchor.basePosition,
            massKg = mass,
            externalForce = Vec2(0f, -mass * g),
        )
        val formulaDiff = abs(computedT - analyticalT)
        assertTrue("Tension formula mismatch: expected=$analyticalT, actual=$computedT", formulaDiff < 0.5f)

        // Tick 1: over-tension grace (must NOT snap)
        world.step(PhysicsConstants.FIXED_DT)
        assertNotNull("Rope must survive tick 1 (plastic-yield grace)", world.activeTether)
        assertEquals(1, world.activeTether!!.overTensionTicks)

        // Tick 2: over-tension grace (must NOT snap)
        world.step(PhysicsConstants.FIXED_DT)
        assertNotNull("Rope must survive tick 2 (plastic-yield grace)", world.activeTether)
        assertEquals(2, world.activeTether!!.overTensionTicks)

        // Tick 3: 25 ms exceeded -> MUST snap
        world.step(PhysicsConstants.FIXED_DT)
        assertTrue("Rope must snap on tick 3", world.activeTether == null)
        val events = world.drainEvents()
        val snapEvent = events.filterIsInstance<WorldEvent.RopeSnapped>().firstOrNull()
        assertNotNull("Expected RopeSnapped event on tick 3", snapEvent)

        // Verify elastic bungee NEVER snaps even under extreme tension
        val bungeeWorld = PhysicsWorld(gravityMps2 = g, airDensityRho = 0f, chasmFloorY = -100f)
        val bungeeAnchor = AnchorNode(id = 2, basePosition = Vec2(0f, 10f), type = AnchorType.ELASTIC_BUNGEE, springK = 120f, springC = 6f)
        bungeeWorld.reset(startPos = Vec2(0f, -5f), startVel = Vec2(25f, -15f), massKg = mass)
        bungeeWorld.attachDirectly(bungeeAnchor, tetherLengthM = 5f, tetherMaterial = TetherMaterial.BUNGEE)
        repeat(60) { bungeeWorld.step(PhysicsConstants.FIXED_DT) }
        assertNotNull("Elastic bungee must never snap", bungeeWorld.activeTether)

        println(
            "METRIC tensionSnapThresholdTest: analyticalT=${"%.2f".format(analyticalT)} N, " +
                "computedT=${"%.2f".format(computedT)} N, diff=${"%.4f".format(formulaDiff)} N, " +
                "snappedOnTick=3 (limit=${TetherMaterial.NYLON.maxTensionNewtons} N), bungeeSurvived60Ticks=true"
        )
    }

    @Test
    fun hookesSpringDampingTest() {
        val k = 42f
        val c = 4.5f
        val world = PhysicsWorld(gravityMps2 = 0f, airDensityRho = 0f, chasmFloorY = -100f)
        val anchor = AnchorNode(id = 1, basePosition = Vec2(0f, 10f), type = AnchorType.ELASTIC_BUNGEE, springK = k, springC = c)
        val restLen = 4f
        val stretch = 3f
        // Start straight below anchor at y = 10 - (4 + 3) = 3, moving outward (-Y) at 2 m/s
        world.reset(startPos = Vec2(0f, 3f), startVel = Vec2(0f, -2f), massKg = 10f)
        world.attachDirectly(anchor, tetherLengthM = restLen, tetherMaterial = TetherMaterial.BUNGEE)

        val force = world.activeTether!!.computeElasticForce(world.body.position, world.body.velocity, anchor.basePosition)
        // d_hat = (0, -1), v_radial = (+2), F_scalar = -k*dx - c*v_r = -42*3 - 4.5*2 = -135 N along d_hat => (0, +135)
        val expectedFy = k * stretch + c * 2f
        assertTrue("Hooke force mismatch: expectedFy=$expectedFy, actualFy=${force.y}", abs(force.y - expectedFy) < 0.01f)
        assertTrue("Elastic X force should be 0", abs(force.x) < 0.01f)

        // Verify damping dissipates mechanical energy over time (zero gravity, zero air drag)
        val initialE = world.body.kineticEnergyJ() + 0.5f * k * stretch * stretch
        repeat(600) {
            world.step(PhysicsConstants.FIXED_DT)
        }
        val finalStretch = (Vec2.distance(world.body.position, anchor.basePosition) - restLen).coerceAtLeast(0f)
        val finalE = world.body.kineticEnergyJ() + 0.5f * k * finalStretch * finalStretch

        println(
            "METRIC hookesSpringDampingTest: hookeFy=${"%.2f".format(force.y)} N (expected=${"%.2f".format(expectedFy)} N), " +
                "initialSpringE=${"%.2f".format(initialE)} J, finalSpringE=${"%.2f".format(finalE)} J, " +
                "dissipatedPct=${"%.1f".format((1f - finalE / initialE) * 100f)}%"
        )
        assertTrue("Damped spring must strictly dissipate energy", finalE < initialE * 0.5f)
    }

    @Test
    fun sweptCollisionNoTunnelingTest() {
        val thinWall = WorldSegment(
            id = 1,
            start = Vec2(10f, -5f),
            end = Vec2(10f, 5f),
            material = SurfaceMaterial.RUBBER,
            thicknessM = 0.05f,
        )

        // 60 m/s fast test (single step moves 0.5 m, which is 10x wall thickness!)
        val worldFast = PhysicsWorld(gravityMps2 = 0f, airDensityRho = 0f, chasmFloorY = -100f)
        worldFast.setWorldGeometry(emptyList(), listOf(thinWall))
        worldFast.reset(startPos = Vec2(9.4f, 0f), startVel = Vec2(60f, 0f), massKg = 70f)
        worldFast.step(PhysicsConstants.FIXED_DT)
        assertTrue("Body tunneled past x=10 at 60 m/s! pos.x=${worldFast.body.position.x}", worldFast.body.position.x < 10f)
        assertTrue("Body must rebound leftward (-X) at 60 m/s", worldFast.body.velocity.x < 0f)
        val expectedRubberVx = -60f * PhysicsConstants.RESTITUTION_RUBBER
        assertTrue(
            "Rubber restitution mismatch: expected=$expectedRubberVx, actual=${worldFast.body.velocity.x}",
            abs(worldFast.body.velocity.x - expectedRubberVx) < 0.5f,
        )

        // Verify Steel (0.75) and Cushion (0.20) + 120 m/s extreme speed
        val steelWall = thinWall.copy(material = SurfaceMaterial.STEEL)
        val bodySteel = PhysicsWorld(gravityMps2 = 0f, airDensityRho = 0f).apply {
            setWorldGeometry(emptyList(), listOf(steelWall))
            reset(startPos = Vec2(9.2f, 0f), startVel = Vec2(120f, 0f), massKg = 70f)
            step(PhysicsConstants.FIXED_DT)
        }
        assertTrue("Body tunneled past x=10 at 120 m/s!", bodySteel.body.position.x < 10f)
        val steelRebound = bodySteel.body.velocity.x

        val cushionWall = thinWall.copy(material = SurfaceMaterial.CUSHION)
        val bodyCushion = PhysicsWorld(gravityMps2 = 0f, airDensityRho = 0f).apply {
            setWorldGeometry(emptyList(), listOf(cushionWall))
            reset(startPos = Vec2(9.3f, 0f), startVel = Vec2(40f, 0f), massKg = 70f)
            step(PhysicsConstants.FIXED_DT)
        }
        val expectedCushionVx = -40f * PhysicsConstants.RESTITUTION_CUSHION
        assertTrue(
            "Cushion restitution mismatch: expected=$expectedCushionVx, actual=${bodyCushion.body.velocity.x}",
            abs(bodyCushion.body.velocity.x - expectedCushionVx) < 0.5f,
        )

        println(
            "METRIC sweptCollisionNoTunnelingTest: rubber60=${"%.2f".format(worldFast.body.velocity.x)} m/s " +
                "(exp ${"%.2f".format(expectedRubberVx)}), steel120=${"%.2f".format(steelRebound)} m/s, " +
                "cushion40=${"%.2f".format(bodyCushion.body.velocity.x)} m/s (exp ${"%.2f".format(expectedCushionVx)})"
        )
    }

    @Test
    fun deterministicSeedReachabilityTest() {
        val codes = listOf("SLING-7K4M", SeededRng.dailySeedCode("2026-12-24"), "ROHIT")
        var totalChunksChecked = 0
        var totalAnchorsChecked = 0

        for (code in codes) {
            val genA = ChunkGenerator(code)
            val genB = ChunkGenerator(code)
            var prevA: AnchorNode? = null
            var prevB: AnchorNode? = null

            // Generate > 2,400 m (20 chunks * 120 m) covering all biomes and anchor types
            for (chunkIdx in 0 until 20) {
                val cA = genA.generateChunk(chunkIdx, prevA)
                val cB = genB.generateChunk(chunkIdx, prevB)

                assertEquals("Determinism failed for seed=$code chunk=$chunkIdx anchors", cA.anchors, cB.anchors)
                assertEquals("Determinism failed for seed=$code chunk=$chunkIdx segments", cA.segments, cB.segments)
                assertTrue(
                    "Unreachable gap in seed=$code chunk=$chunkIdx: ${cA.reachability.reason}",
                    cA.reachability.isReachable,
                )

                prevA = cA.anchors.lastOrNull()
                prevB = cB.anchors.lastOrNull()
                totalChunksChecked++
                totalAnchorsChecked += cA.anchors.size
            }
        }

        // Also assert biome interpolation covers all 4 biomes cleanly
        val b0 = BiomePalette.sampleAtDistance(100f).activeBiome.name
        val b1 = BiomePalette.sampleAtDistance(750f).activeBiome.name
        val b2 = BiomePalette.sampleAtDistance(1250f).activeBiome.name
        val b3 = BiomePalette.sampleAtDistance(1800f).activeBiome.name
        assertEquals(listOf("Dawn Canyon", "Neon Monsoon", "Solar Zenith", "Stratosphere"), listOf(b0, b1, b2, b3))

        println(
            "METRIC deterministicSeedReachabilityTest: seeds=${codes.size}, " +
                "chunksVerified=$totalChunksChecked, anchorsVerified=$totalAnchorsChecked, unreachableCount=0"
        )
    }

    @Test
    fun angularMomentumReelInAndTuckDragTest() {
        val world = PhysicsWorld(gravityMps2 = 0f, airDensityRho = PhysicsConstants.RHO_AIR_SEA_LEVEL)
        // Compare drag force untucked vs tucked at 30 m/s
        world.body.isTucked = false
        val dragOpen = world.computeQuadraticDrag(Vec2(30f, 0f)).length()
        world.body.isTucked = true
        val dragTucked = world.computeQuadraticDrag(Vec2(30f, 0f)).length()
        val ratio = dragTucked / dragOpen
        assertTrue("Expected tuck drag ratio ~0.45 (55% reduction), got $ratio", abs(ratio - 0.45f) < 0.01f)

        // Compare angular momentum reel-in tangential speed increase
        val anchor = AnchorNode(id = 1, basePosition = Vec2(0f, 10f), type = AnchorType.RIGID)
        world.reset(startPos = Vec2(0f, 2f), startVel = Vec2(10f, 0f))
        world.attachDirectly(anchor, tetherLengthM = 8f, tetherMaterial = TetherMaterial.NYLON)
        val initialSpeed = world.body.velocity.length()
        world.activeTether!!.applyReelIn(world.body, anchor.basePosition, dt = PhysicsConstants.FIXED_DT)
        val reeledSpeed = world.body.velocity.length()
        assertTrue("Reel-in must increase tangential speed: $initialSpeed -> $reeledSpeed", reeledSpeed > initialSpeed)
        assertTrue(
            "Reel-in boost must stay clamped <= 1.04x per tick",
            reeledSpeed <= initialSpeed * PhysicsConstants.MAX_REEL_RATIO_PER_TICK + 1e-4f,
        )

        println(
            "METRIC angularMomentumReelInAndTuckDragTest: dragOpen=${"%.2f".format(dragOpen)} N, " +
                "dragTucked=${"%.2f".format(dragTucked)} N (ratio=${"%.2f".format(ratio)}), " +
                "reelSpeed=${"%.2f".format(initialSpeed)}->${"%.2f".format(reeledSpeed)} m/s"
        )
    }

    @Test
    fun nanAndZeroVectorGuardTest() {
        assertEquals(Vec2.ZERO, Vec2(0f, 0f).normalized())
        assertEquals(Vec2.ZERO, Vec2(1e-7f, 1e-7f).normalized())
        assertEquals(Vec2.ZERO, Vec2(Float.NaN, 1f).normalized())
        assertEquals(Vec2.ZERO, Vec2(Float.POSITIVE_INFINITY, 0f).normalized())
        assertEquals(Vec2.ZERO, Vec2(3f, 4f) / 0f)
        assertFalse(Vec2(Float.NaN, 0f).isFinite())

        val body = PhysicsWorld().body
        body.position = Vec2(Float.NaN, Float.POSITIVE_INFINITY)
        body.velocity = Vec2(Float.NEGATIVE_INFINITY, Float.NaN)
        body.sanitizeState()
        assertTrue(body.position.isFinite())
        assertTrue(body.velocity.isFinite())

        val vt = CollisionSolver.terminalVelocityMps(
            massKg = PhysicsConstants.DEFAULT_MASS_KG,
            gravityMps2 = PhysicsConstants.G_EARTH,
            rho = PhysicsConstants.RHO_AIR_SEA_LEVEL,
            cd = PhysicsConstants.CD_RUNNER,
            areaM2 = PhysicsConstants.AREA_BASE_M2,
        )
        println("METRIC nanAndZeroVectorGuardTest: allGuardsPassed=true, runnerTerminalVel=${"%.2f".format(vt)} m/s")
        assertTrue("Expected finite positive terminal velocity", vt.isFinite() && vt > 30f && vt < 70f)
    }
}
