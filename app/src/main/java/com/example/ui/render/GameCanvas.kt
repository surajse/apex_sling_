package com.example.ui.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.physics.AnchorType
import com.example.physics.PhysicsConstants
import com.example.physics.SurfaceMaterial
import com.example.physics.WorldEvent
import com.example.state.GameState
import com.example.state.GameViewModel
import com.example.ui.theme.SolarAmber
import com.example.world.BiomePalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// Pre-allocated visual constants (zero per-frame heap allocations inside Canvas draw block)
private val RunnerCoreColor = Color(0xFFF8FAFC)
private val RunnerTuckTint = Color(0xFF38BDF8)
private val ScarfColor = Color(0xFF38BDF8)
private val TensionSafeColor = Color(0xFF38BDF8)
private val TensionAmberColor = Color(0xFFFBBF24)
private val TensionCriticalColor = Color(0xFFFB7185)
private val RubberColor = Color(0xFF34D399)
private val SteelColor = Color(0xFF94A3B8)
private val CushionColor = Color(0xFFFBBF24)
private val ReticleColor = Color(0xFF38BDF8)
private val ApexGlowColor = Color(0xFFFBBF24)
private val RidgeBackColor = Color(0x22000000)
private val RidgeMidColor = Color(0x38000000)
private val GridMarkerColor = Color(0x24F1F5F9)
private val TrackDotColor = Color(0x6638BDF8)
private val StrokeHexHalo = Stroke(width = 9f, join = StrokeJoin.Round)
private val StrokeHexCore = Stroke(width = 3.2f, join = StrokeJoin.Round)
private val StrokeReticle = Stroke(width = 2.6f)
private val StrokeBungeeRing = Stroke(width = 2.8f)
private val StrokeScarfHalo = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val StrokeScarfCore = Stroke(width = 4.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val StrokeRopeBuckets: Array<Stroke> = Array(6) { idx ->
    Stroke(width = 3.0f + idx * 0.7f, cap = StrokeCap.Round)
}
private val StrokeTrailHaloBuckets: Array<Stroke> = Array(6) { idx ->
    Stroke(width = (2.8f + idx * 1.2f) * 2.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
}
private val StrokeTrailCoreBuckets: Array<Stroke> = Array(6) { idx ->
    Stroke(width = (2.8f + idx * 1.2f) * 0.65f, cap = StrokeCap.Round, join = StrokeJoin.Round)
}

private const val TRAJECTORY_POINTS = 8
private const val BUNGEE_COIL_SEGMENTS = 18
private const val BASE_VISIBLE_HEIGHT_M = 20f

/**
 * Reusable pre-allocated mutable camera and scratch buffers owned by [GameCanvas].
 * Guarantees ZERO Offset, Path, Paint, Brush, or List allocations inside Canvas { ... }.
 */
private class RenderScratch {
    var camX: Float = 0f
    var camY: Float = 3.5f
    var zoomMeters: Float = BASE_VISIBLE_HEIGHT_M
    var shakePhase: Float = 0f
    var lastFrameNanos: Long = 0L
    var smoothedFrameMs: Float = 16.6f
    var lastHudPublishMs: Long = 0L
    var alpha: Float = 0f

    // Cached biome sky Brush (rebuilt only when distance bucket shifts by >= 10m)
    var cachedBiomeBucket: Int = -1
    var cachedSkyTop: Color = Color(0xFF141926)
    var cachedSkyBottom: Color = Color(0xFF2B2233)
    var cachedAccent: Color = Color(0xFF38BDF8)
    var cachedHazard: Color = Color(0xFFFB7185)
    var cachedSkyBrush: Brush = Brush.verticalGradient(listOf(cachedSkyTop, cachedSkyBottom))
    var cachedIsRain: Boolean = false
    var cachedIsEmbers: Boolean = false
    var cachedIsWarpStars: Boolean = false

    // Pre-allocated Path objects reused via reset()
    val hexPath: Path = Path()
    val trailPath: Path = Path()
    val scarfPath: Path = Path()
    val springPath: Path = Path()
    val hazardPath: Path = Path()
    val ridgePath: Path = Path()

    // Pre-allocated primitive arrays for parabolic preview
    val previewX: FloatArray = FloatArray(TRAJECTORY_POINTS)
    val previewY: FloatArray = FloatArray(TRAJECTORY_POINTS)
}

/**
 * Full-bleed hardware-accelerated Compose Canvas driving the fixed-timestep 120 Hz simulation loop
 * inside LaunchedEffect + withFrameNanos. Reads only [frameTick] in draw scope to avoid recomposition.
 */
@Composable
fun GameCanvas(
    viewModel: GameViewModel,
    gameState: GameState,
    physicsVisionEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val scratch = remember { RenderScratch() }
    var frameTick by remember { mutableLongStateOf(0L) }

    // Fixed-timestep simulation loop tied strictly to composition lifecycle
    LaunchedEffect(viewModel) {
        scratch.lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                val rawDt = if (scratch.lastFrameNanos == 0L) {
                    PhysicsConstants.FIXED_DT
                } else {
                    ((frameNanos - scratch.lastFrameNanos) * 1e-9).toFloat()
                }
                scratch.lastFrameNanos = frameNanos
                val clampedDt = rawDt.coerceIn(0f, PhysicsConstants.MAX_FRAME_DT)
                val frameMs = (rawDt * 1000f).coerceIn(1f, 100f)
                scratch.smoothedFrameMs = scratch.smoothedFrameMs * 0.9f + frameMs * 0.1f

                val state = viewModel.gameState.value
                val world = viewModel.world
                val simTimeScale = when {
                    state is GameState.Paused -> 0f
                    viewModel.hitstopRemainingS > 0f -> {
                        viewModel.hitstopRemainingS = (viewModel.hitstopRemainingS - clampedDt).coerceAtLeast(0f)
                        0f
                    }
                    viewModel.slowMoRemainingS > 0f -> {
                        viewModel.slowMoRemainingS = (viewModel.slowMoRemainingS - clampedDt).coerceAtLeast(0f)
                        0.32f
                    }
                    else -> 1f
                }

                // Step simulation strictly when active or idling on live Menu pendulum
                if (simTimeScale > 0f && (state is GameState.Menu || state is GameState.Playing || !world.body.isAlive)) {
                    val effectiveDt = clampedDt * simTimeScale
                    if (state is GameState.Menu) {
                        // Gently keep starter pendulum gracefully swinging on the launch screen
                        val tether = world.activeTether
                        if (tether != null) {
                            val speed = world.body.velocity.length()
                            if (speed < 4.5f && abs(world.body.position.x) < 1.2f) {
                                val sign = if (world.body.velocity.x >= 0f) 1f else -1f
                                world.body.velocity = com.example.physics.Vec2(sign * 7.8f, 0f)
                            }
                        }
                        scratch.alpha = world.accumulateAndStep(effectiveDt)
                        // Ignore accidental snap/events during idle Menu
                        world.drainEvents { }
                    } else if (state is GameState.Playing) {
                        scratch.alpha = world.accumulateAndStep(effectiveDt)
                        consumePhysicsEvents(viewModel)
                        viewModel.maybeStreamNextChunk()
                    }

                    // Decay transient juice timers
                    if (viewModel.latchWaveTimeS > 0f) {
                        viewModel.latchWaveTimeS = (viewModel.latchWaveTimeS - clampedDt).coerceAtLeast(0f)
                    }
                    if (viewModel.snappedStubTimerS > 0f) {
                        viewModel.snappedStubTimerS = (viewModel.snappedStubTimerS - clampedDt).coerceAtLeast(0f)
                    }
                    if (viewModel.shakeTrauma > 0f) {
                        viewModel.shakeTrauma = (viewModel.shakeTrauma - clampedDt * 5.5f).coerceAtLeast(0f)
                    }
                    if (viewModel.apexFlashAlpha > 0f) {
                        viewModel.apexFlashAlpha = (viewModel.apexFlashAlpha - clampedDt * 3.5f).coerceAtLeast(0f)
                    }
                    scratch.shakePhase += clampedDt * 68f

                    // Update particles, ribbon trail, and 6-node Verlet scarf
                    val speed = world.body.velocity.length()
                    viewModel.particles.update(effectiveDt, world.gravityMps2)
                    viewModel.particles.updateAmbient(
                        dt = clampedDt,
                        playerVx = world.body.velocity.x,
                        playerVy = world.body.velocity.y,
                        isRain = scratch.cachedIsRain,
                        isEmbers = scratch.cachedIsEmbers,
                    )
                    viewModel.trails.recordTrailSample(effectiveDt, world.body.position.x, world.body.position.y, speed)
                    viewModel.trails.updateScarf(
                        dt = effectiveDt,
                        anchorX = world.body.position.x,
                        anchorY = world.body.position.y + 0.16f,
                        runnerVx = world.body.velocity.x,
                        runnerVy = world.body.velocity.y,
                        gravityMps2 = world.gravityMps2,
                    )

                    // Emit tension sparks when approaching snap limit (>82%)
                    val tether = world.activeTether
                    if (state is GameState.Playing && tether != null && !tether.neverSnaps() && tether.currentTensionRatio >= 0.82f) {
                        viewModel.particles.spawnBurst(
                            x = world.body.position.x,
                            y = world.body.position.y,
                            count = 2,
                            speedMin = 3f,
                            speedMax = 9f,
                            lifeMin = 0.16f,
                            lifeMax = 0.30f,
                            kind = 1,
                        )
                    }

                    // Dynamic velocity-based camera zoom-out & forward look-ahead
                    val targetCamX = if (state is GameState.Menu) {
                        3.5f
                    } else {
                        world.body.position.x + (world.body.velocity.x * 0.28f).coerceIn(2.0f, 11.5f)
                    }
                    val targetCamY = if (state is GameState.Menu) {
                        4.8f
                    } else {
                        (world.body.position.y * 0.52f + 2.2f).coerceIn(-4.5f, 10.5f)
                    }
                    val targetZoom = if (state is GameState.Menu) {
                        19.5f
                    } else {
                        (BASE_VISIBLE_HEIGHT_M + (speed - 10f).coerceAtLeast(0f) * 0.28f).coerceIn(19.5f, 34f)
                    }
                    val camLerp = (clampedDt * 5.2f).coerceIn(0f, 1f)
                    scratch.camX += (targetCamX - scratch.camX) * camLerp
                    scratch.camY += (targetCamY - scratch.camY) * camLerp
                    scratch.zoomMeters += (targetZoom - scratch.zoomMeters) * (clampedDt * 3.2f).coerceIn(0f, 1f)
                }

                // Update biome palette cache only on 10m bucket change (zero per-frame Brush allocs)
                val distBucket = (world.maxDistanceM / 10f).toInt().coerceAtLeast(0)
                if (distBucket != scratch.cachedBiomeBucket) {
                    scratch.cachedBiomeBucket = distBucket
                    val p = BiomePalette.sampleAtDistance(world.maxDistanceM)
                    scratch.cachedSkyTop = Color(p.skyTopArgb)
                    scratch.cachedSkyBottom = Color(p.skyBottomArgb)
                    scratch.cachedAccent = Color(p.accentArgb)
                    scratch.cachedHazard = Color(p.hazardArgb)
                    scratch.cachedSkyBrush = Brush.verticalGradient(listOf(scratch.cachedSkyTop, scratch.cachedSkyBottom))
                    scratch.cachedIsRain = p.activeBiome.hasMonsoonRain
                    scratch.cachedIsEmbers = p.activeBiome.hasRisingEmbers
                    scratch.cachedIsWarpStars = p.activeBiome.hasWarpStars
                }

                // Throttle Compose StateFlow telemetry updates to ~16 Hz (zero UI recomposition stutter)
                val nowMs = frameNanos / 1_000_000L
                if (nowMs - scratch.lastHudPublishMs >= 60L) {
                    scratch.lastHudPublishMs = nowMs
                    val fps = (1000f / scratch.smoothedFrameMs.coerceAtLeast(1f)).toInt().coerceIn(1, 240)
                    viewModel.publishTelemetrySnapshot(fps = fps, frameTimeMs = scratch.smoothedFrameMs)
                }

                frameTick = frameNanos
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Reading frameTick invalidates ONLY the draw phase (never layout or composition!)
        val tickRead = frameTick
        if (tickRead < 0L) return@Canvas

        val w = size.width
        val h = size.height
        val pxPerM = (minOf(w, h) / scratch.zoomMeters).coerceAtLeast(12f)
        val shakeMag = (viewModel.shakeTrauma * viewModel.shakeTrauma * 6f).coerceAtMost(6f)
        val shakeX = sin(scratch.shakePhase) * shakeMag
        val shakeY = cos(scratch.shakePhase * 1.37f) * shakeMag
        val originScreenX = w * 0.38f + shakeX
        val originScreenY = h * 0.56f + shakeY

        val world = viewModel.world
        val body = world.body
        val alpha = scratch.alpha
        val interpX = body.prevPosition.x + (body.position.x - body.prevPosition.x) * alpha
        val interpY = body.prevPosition.y + (body.position.y - body.prevPosition.y) * alpha
        val speed = body.velocity.length()

        // 1. Biome sky gradient (cached Brush)
        drawRect(brush = scratch.cachedSkyBrush)

        // 2. Parallax ridges & 50m world markers
        drawParallaxLayers(w, h, scratch.camX, pxPerM, originScreenX, scratch.ridgePath)

        // 3. Weather particles (dust motes, Galilean rain, rising embers, warp starlight >45 m/s)
        drawAmbientWeather(w, h, viewModel.particles, scratch, body.velocity.x, body.velocity.y, speed)

        // 4. World segments (angled bounce bumpers & jagged pulsing hazards)
        val segments = world.getSegments()
        val pulseTime = world.simulationTimeS
        for (i in segments.indices) {
            val seg = segments[i]
            val sx1 = originScreenX + (seg.start.x - scratch.camX) * pxPerM
            val sy1 = originScreenY - (seg.start.y - scratch.camY) * pxPerM
            val sx2 = originScreenX + (seg.end.x - scratch.camX) * pxPerM
            val sy2 = originScreenY - (seg.end.y - scratch.camY) * pxPerM
            if (maxOf(sx1, sx2) < -60f || minOf(sx1, sx2) > w + 60f) continue

            if (seg.material.isHazard) {
                drawHazardSegment(sx1, sy1, sx2, sy2, seg.thicknessM * pxPerM, scratch.cachedHazard, pulseTime, scratch.hazardPath)
            } else {
                val barColor = when (seg.material) {
                    SurfaceMaterial.RUBBER -> RubberColor
                    SurfaceMaterial.STEEL -> SteelColor
                    SurfaceMaterial.CUSHION -> CushionColor
                    SurfaceMaterial.HAZARD -> scratch.cachedHazard
                }
                val thickPx = (seg.thicknessM * pxPerM).coerceAtLeast(6f)
                drawLine(barColor.copy(alpha = 0.22f), Offset(sx1, sy1), Offset(sx2, sy2), strokeWidth = thickPx + 8f, cap = StrokeCap.Round)
                drawLine(barColor, Offset(sx1, sy1), Offset(sx2, sy2), strokeWidth = thickPx, cap = StrokeCap.Round)
            }
        }

        // 5. Anchors + live candidate target reticle
        val candidate = if (gameState is GameState.Playing && world.activeTether == null) world.findBestCandidateAnchor() else null
        val anchors = world.getAnchors()
        for (i in anchors.indices) {
            val anchor = anchors[i]
            val pos = anchor.positionAt(pulseTime)
            val ax = originScreenX + (pos.x - scratch.camX) * pxPerM
            val ay = originScreenY - (pos.y - scratch.camY) * pxPerM
            if (ax < -80f || ax > w + 80f) continue

            // Oscillating track dotted line
            if (anchor.type == AnchorType.OSCILLATING && anchor.oscAmplitudeM > 0f) {
                val baseAy = originScreenY - (anchor.basePosition.y - scratch.camY) * pxPerM
                val ampPx = anchor.oscAmplitudeM * pxPerM
                drawLine(TrackDotColor, Offset(ax, baseAy - ampPx), Offset(ax, baseAy + ampPx), strokeWidth = 2f)
            }

            when (anchor.type) {
                AnchorType.ELASTIC_BUNGEE -> {
                    drawCircle(RubberColor.copy(alpha = 0.18f), radius = 20f, center = Offset(ax, ay))
                    drawCircle(RubberColor, radius = 13f, center = Offset(ax, ay), style = StrokeBungeeRing)
                    drawCircle(RubberColor, radius = 6f, center = Offset(ax, ay))
                }
                AnchorType.TIMED_CRUMBLE -> {
                    drawHexagonAnchor(ax, ay, 14f, SolarAmber, scratch.hexPath)
                    val active = world.activeTether
                    if (active != null && active.anchor.id == anchor.id) {
                        val rem = (1f - (active.holdTimeS / anchor.crumbleDurationS)).coerceIn(0f, 1f)
                        drawArc(
                            color = SolarAmber,
                            startAngle = -90f,
                            sweepAngle = rem * 360f,
                            useCenter = false,
                            topLeft = Offset(ax - 22f, ay - 22f),
                            size = Size(44f, 44f),
                            style = StrokeReticle,
                        )
                    }
                }
                else -> {
                    drawHexagonAnchor(ax, ay, 13.5f, scratch.cachedAccent, scratch.hexPath)
                }
            }

            if (candidate != null && candidate.id == anchor.id) {
                val pulseR = 23f + sin(pulseTime * 8f) * 3.5f
                drawCircle(ReticleColor.copy(alpha = 0.25f), radius = pulseR + 4f, center = Offset(ax, ay))
                drawCircle(ReticleColor, radius = pulseR, center = Offset(ax, ay), style = StrokeReticle)
            }
        }

        // 6. Subtle 0.35s parabolic trajectory preview (during swing or Physics Vision)
        val runnerSX = originScreenX + (interpX - scratch.camX) * pxPerM
        val runnerSY = originScreenY - (interpY - scratch.camY) * pxPerM
        if (gameState is GameState.Playing && (world.activeTether != null || physicsVisionEnabled) && speed > 3f) {
            val count = world.writeTrajectoryPreview(scratch.previewX, scratch.previewY, TRAJECTORY_POINTS, stepS = 0.044f)
            for (i in 0 until count) {
                val px = originScreenX + (scratch.previewX[i] - scratch.camX) * pxPerM
                val py = originScreenY - (scratch.previewY[i] - scratch.camY) * pxPerM
                val dotAlpha = (1f - i.toFloat() / count.toFloat()) * if (physicsVisionEnabled) 0.72f else 0.36f
                drawCircle(scratch.cachedAccent.copy(alpha = dotAlpha), radius = 3.2f, center = Offset(px, py))
            }
        }

        // 7. Velocity motion ribbon (64-vertex FloatArray pool, 2-layer glow)
        drawTrailRibbon(viewModel.trails, originScreenX, originScreenY, scratch.camX, scratch.camY, pxPerM, speed, scratch.cachedAccent, scratch.trailPath)

        // 8. Active tether or broken recoil stub
        val activeTether = world.activeTether
        if (activeTether != null) {
            val aPos = activeTether.anchor.positionAt(pulseTime)
            val ax = originScreenX + (aPos.x - scratch.camX) * pxPerM
            val ay = originScreenY - (aPos.y - scratch.camY) * pxPerM
            val ratio = activeTether.currentTensionRatio
            val ropeColor = when {
                activeTether.isElasticMode() -> RubberColor
                ratio >= 0.85f -> TensionCriticalColor
                ratio >= 0.58f -> TensionAmberColor
                else -> TensionSafeColor
            }
            val thickCore = 3.2f + if (ratio > 0.7f) sin(pulseTime * 48f) * 1.1f + 1.2f else 0f

            if (activeTether.isElasticMode()) {
                drawSpringCoil(ax, ay, runnerSX, runnerSY, ropeColor, scratch.springPath)
            } else {
                drawRigidTether(
                    ax = ax,
                    ay = ay,
                    rx = runnerSX,
                    ry = runnerSY,
                    isSlack = activeTether.isSlack,
                    latchWaveS = viewModel.latchWaveTimeS,
                    tensionRatio = ratio,
                    pulseTime = pulseTime,
                    color = ropeColor,
                    coreStrokeWidth = thickCore,
                    path = scratch.springPath,
                )
            }
        } else if (viewModel.snappedStubTimerS > 0f) {
            val decay = (viewModel.snappedStubTimerS / 0.28f).coerceIn(0f, 1f)
            val sx = originScreenX + (viewModel.snappedStubStartX - scratch.camX) * pxPerM
            val sy = originScreenY - (viewModel.snappedStubStartY - scratch.camY) * pxPerM
            val ex = sx + (originScreenX + (viewModel.snappedStubEndX - scratch.camX) * pxPerM - sx) * (0.4f + decay * 0.4f)
            val ey = sy + (originScreenY - (viewModel.snappedStubEndY - scratch.camY) * pxPerM - sy) * (0.4f + decay * 0.4f) + sin(pulseTime * 55f) * 18f * decay
            drawLine(TensionCriticalColor.copy(alpha = decay), Offset(sx, sy), Offset(ex, ey), strokeWidth = 3.5f, cap = StrokeCap.Round)
        }

        // 9. 6-node Verlet runner scarf
        drawScarf(viewModel.trails, originScreenX, originScreenY, scratch.camX, scratch.camY, pxPerM, if (viewModel.apexFlashAlpha > 0.1f) ApexGlowColor else ScarfColor, scratch.scarfPath)

        // 10. Articulated runner silhouette (leans into velocity, compresses when tucked)
        drawRunner(
            rx = runnerSX,
            ry = runnerSY,
            vx = body.velocity.x,
            vy = body.velocity.y,
            isTucked = body.isTucked,
            angleRad = body.angleRad,
            apexFlash = viewModel.apexFlashAlpha,
        )

        // 11. Spark particles (128 pool / 32 Lite Mode)
        drawSparks(viewModel.particles, originScreenX, originScreenY, scratch.camX, scratch.camY, pxPerM)

        // 12. Optional Physics Vision force vectors directly on the runner
        if (physicsVisionEnabled) {
            drawPhysicsVectors(
                world = world,
                originX = runnerSX,
                originY = runnerSY,
                maxArrowPx = (w * 0.15f).coerceIn(52f, 110f),
            )
        }

        // 13. High-speed subtle edge wind streaks (>25 m/s)
        if (speed > 25f) {
            val streakAlpha = ((speed - 25f) / 35f).coerceIn(0f, 0.28f)
            for (i in 0 until 8) {
                val yNorm = (i * 0.123f + 0.06f)
                val xOff = ((pulseTime * 1900f + i * 310f) % (w + 180f))
                val sx = w - xOff
                drawLine(
                    color = RunnerCoreColor.copy(alpha = streakAlpha),
                    start = Offset(sx, h * yNorm),
                    end = Offset(sx + 75f, h * yNorm),
                    strokeWidth = 1.6f,
                )
            }
        }
    }
}

private fun consumePhysicsEvents(viewModel: GameViewModel) {
    val world = viewModel.world
    world.drainEvents { event ->
        when (event) {
            is WorldEvent.TetherAttached -> {
                viewModel.latchWaveTimeS = 0.16f
                viewModel.particles.spawnBurst(
                    x = event.anchor.basePosition.x,
                    y = event.anchor.basePosition.y,
                    count = 6,
                    speedMin = 2f,
                    speedMax = 7f,
                    lifeMin = 0.15f,
                    lifeMax = 0.30f,
                    kind = 0,
                )
            }
            is WorldEvent.TetherDetached -> {
                if (event.isApexRelease) {
                    viewModel.comboCount += 1
                    viewModel.hitstopRemainingS = 0.024f // Crisp 24ms apex micro-hitstop
                    viewModel.apexFlashAlpha = 1f
                    viewModel.particles.spawnBurst(
                        x = world.body.position.x,
                        y = world.body.position.y,
                        count = 12,
                        speedMin = 3f,
                        speedMax = 11f,
                        lifeMin = 0.20f,
                        lifeMax = 0.38f,
                        kind = 2,
                    )
                }
            }
            is WorldEvent.RopeSnapped -> {
                viewModel.triggerRopeSnapped(
                    peakTensionN = event.peakTensionN,
                    limitN = event.limitN,
                    anchorX = event.anchor.basePosition.x,
                    anchorY = event.anchor.basePosition.y,
                )
            }
            is WorldEvent.AnchorCrumbled -> {
                viewModel.particles.spawnBurst(
                    x = event.anchor.basePosition.x,
                    y = event.anchor.basePosition.y,
                    count = 10,
                    speedMin = 2f,
                    speedMax = 8f,
                    lifeMin = 0.22f,
                    lifeMax = 0.42f,
                    kind = 1,
                )
            }
            is WorldEvent.SurfaceBounced -> {
                viewModel.shakeTrauma = (viewModel.shakeTrauma + 0.25f).coerceAtMost(0.55f)
                viewModel.particles.spawnBurst(
                    x = event.contactPoint.x,
                    y = event.contactPoint.y,
                    count = 8,
                    speedMin = 2f,
                    speedMax = 8f,
                    lifeMin = 0.18f,
                    lifeMax = 0.32f,
                    kind = 2,
                )
            }
            is WorldEvent.HazardCrashed -> {
                viewModel.triggerCrashed("Hazard Impact!")
            }
            WorldEvent.ChasmCrashed -> {
                viewModel.triggerCrashed("Chasm Drop!")
            }
        }
    }
}

private fun DrawScope.drawParallaxLayers(
    w: Float,
    h: Float,
    camX: Float,
    pxPerM: Float,
    originScreenX: Float,
    path: Path,
) {
    // Distant mountain ridge (0.1x parallax)
    path.reset()
    val backOffset = camX * 0.10f * pxPerM
    path.moveTo(0f, h)
    var x = 0f
    while (x <= w + 120f) {
        val wx = (x + backOffset) * 0.0045f
        val y = h * 0.68f - sin(wx) * 58f - sin(wx * 2.3f + 1.2f) * 26f
        path.lineTo(x, y)
        x += 60f
    }
    path.lineTo(w, h)
    path.close()
    drawPath(path, RidgeBackColor)

    // Mid pillars (0.3x parallax)
    val midStepPx = 220f
    val midScroll = (camX * 0.30f * pxPerM) % midStepPx
    var mx = -midScroll
    while (mx < w + midStepPx) {
        val pillarH = h * (0.28f + 0.10f * sin((mx + midScroll) * 0.02f))
        drawRect(RidgeMidColor, topLeft = Offset(mx, h - pillarH), size = Size(24f, pillarH))
        mx += midStepPx
    }

    // Subtle foreground 50m marker lines (1.0x world space)
    val firstMarker = ((camX - 40f) / 50f).toInt().coerceAtLeast(0) * 50
    for (m in firstMarker..(firstMarker + 200) step 50) {
        val sx = originScreenX + (m - camX) * pxPerM
        if (sx < 0f || sx > w) continue
        drawLine(GridMarkerColor, Offset(sx, 0f), Offset(sx, h), strokeWidth = 1.5f)
    }
}

private fun DrawScope.drawAmbientWeather(
    w: Float,
    h: Float,
    pool: ParticlePool,
    scratch: RenderScratch,
    vx: Float,
    vy: Float,
    speed: Float,
) {
    val count = pool.maxAmbient
    for (i in 0 until count) {
        val x = pool.ambientNormX(i) * w
        val y = pool.ambientNormY(i) * h
        val sz = pool.ambientSize(i)
        when {
            scratch.cachedIsRain -> {
                // Galilean diagonal rain aligned to relative velocity (v_rain - v_player)
                val dx = (-vx * 0.45f).coerceIn(-28f, 28f) - 4f
                val dy = (22f - vy * 0.18f).coerceIn(10f, 36f)
                drawLine(scratch.cachedAccent.copy(alpha = 0.24f), Offset(x, y), Offset(x + dx, y + dy), strokeWidth = 1.5f)
            }
            scratch.cachedIsWarpStars && speed > 45f -> {
                val len = ((speed - 40f) * 1.4f).coerceIn(8f, 65f)
                drawLine(RunnerCoreColor.copy(alpha = 0.48f), Offset(x, y), Offset(x + len, y), strokeWidth = sz * 0.7f)
            }
            scratch.cachedIsEmbers -> {
                drawCircle(SolarAmberColorOrHazard(scratch.cachedAccent, 0.35f), radius = sz * 1.3f, center = Offset(x, y))
            }
            else -> {
                drawCircle(RunnerCoreColor.copy(alpha = 0.16f), radius = sz, center = Offset(x, y))
            }
        }
    }
}

private fun SolarAmberColorOrHazard(color: Color, alpha: Float): Color = color.copy(alpha = alpha)

private fun DrawScope.drawHexagonAnchor(cx: Float, cy: Float, radius: Float, color: Color, path: Path) {
    path.reset()
    for (i in 0 until 6) {
        val angle = (PI / 3.0 * i - PI / 6.0).toFloat()
        val px = cx + cos(angle) * radius
        val py = cy + sin(angle) * radius
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path, color.copy(alpha = 0.22f), style = StrokeHexHalo)
    drawPath(path, color, style = StrokeHexCore)
    drawCircle(color, radius = 3.6f, center = Offset(cx, cy))
}

private fun DrawScope.drawHazardSegment(
    x1: Float,
    y1: Float,
    x2: Float,
    y2: Float,
    thickPx: Float,
    color: Color,
    pulseTime: Float,
    path: Path,
) {
    val alphaPulse = 0.78f + sin(pulseTime * 9f) * 0.20f
    drawLine(color.copy(alpha = 0.25f), Offset(x1, y1), Offset(x2, y2), strokeWidth = thickPx + 10f, cap = StrokeCap.Round)
    drawLine(color.copy(alpha = alphaPulse), Offset(x1, y1), Offset(x2, y2), strokeWidth = thickPx, cap = StrokeCap.Round)

    // Jagged edge triangles along segment
    path.reset()
    val dx = x2 - x1
    val dy = y2 - y1
    val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
    val nx = -dy / len
    val ny = dx / len
    val spikes = (len / 22f).toInt().coerceIn(3, 12)
    path.moveTo(x1, y1)
    for (i in 1..spikes) {
        val tMid = (i - 0.5f) / spikes
        val tEnd = i.toFloat() / spikes
        path.lineTo(x1 + dx * tMid + nx * 10f, y1 + dy * tMid + ny * 10f)
        path.lineTo(x1 + dx * tEnd, y1 + dy * tEnd)
    }
    drawPath(path, color.copy(alpha = alphaPulse))
}

private fun DrawScope.drawSpringCoil(
    ax: Float,
    ay: Float,
    rx: Float,
    ry: Float,
    color: Color,
    path: Path,
) {
    val dx = rx - ax
    val dy = ry - ay
    val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
    val nx = -dy / len
    val ny = dx / len
    path.reset()
    path.moveTo(ax, ay)
    for (i in 1 until BUNGEE_COIL_SEGMENTS) {
        val t = i.toFloat() / BUNGEE_COIL_SEGMENTS
        val amp = sin(t * PI.toFloat()) * 11f
        val side = if (i % 2 == 0) amp else -amp
        path.lineTo(ax + dx * t + nx * side, ay + dy * t + ny * side)
    }
    path.lineTo(rx, ry)
    drawPath(path, color.copy(alpha = 0.22f), style = StrokeHexHalo)
    drawPath(path, color, style = StrokeHexCore)
}

private fun DrawScope.drawRigidTether(
    ax: Float,
    ay: Float,
    rx: Float,
    ry: Float,
    isSlack: Boolean,
    latchWaveS: Float,
    tensionRatio: Float,
    pulseTime: Float,
    color: Color,
    coreStrokeWidth: Float,
    path: Path,
) {
    if (isSlack || latchWaveS > 0f || tensionRatio > 0.72f) {
        val midX = (ax + rx) * 0.5f
        val midY = (ay + ry) * 0.5f
        val sag = if (isSlack) 24f else 0f
        val pluck = if (latchWaveS > 0f) sin(pulseTime * 95f) * 14f * (latchWaveS / 0.16f) else 0f
        val jitter = if (tensionRatio > 0.72f) sin(pulseTime * 110f) * 4.5f * tensionRatio else 0f
        path.reset()
        path.moveTo(ax, ay)
        path.quadraticTo(midX + jitter, midY + sag + pluck, rx, ry)
        drawPath(path, color.copy(alpha = 0.22f), style = StrokeHexHalo)
        val bucket = ((coreStrokeWidth - 3.0f) / 0.7f).toInt().coerceIn(0, StrokeRopeBuckets.lastIndex)
        drawPath(path, color, style = StrokeRopeBuckets[bucket])
    } else {
        drawLine(color.copy(alpha = 0.22f), Offset(ax, ay), Offset(rx, ry), strokeWidth = coreStrokeWidth + 6.5f, cap = StrokeCap.Round)
        drawLine(color, Offset(ax, ay), Offset(rx, ry), strokeWidth = coreStrokeWidth, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawTrailRibbon(
    pool: TrailPool,
    originScreenX: Float,
    originScreenY: Float,
    camX: Float,
    camY: Float,
    pxPerM: Float,
    speed: Float,
    accent: Color,
    path: Path,
) {
    val count = pool.trailSize()
    if (count < 2) return
    path.reset()
    for (i in 0 until count) {
        val sx = originScreenX + (pool.getTrailX(i) - camX) * pxPerM
        val sy = originScreenY - (pool.getTrailY(i) - camY) * pxPerM
        if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
    }
    val bucket = (((speed - 10f).coerceAtLeast(0f)) / 9f).toInt().coerceIn(0, StrokeTrailHaloBuckets.lastIndex)
    drawPath(path, accent.copy(alpha = 0.18f), style = StrokeTrailHaloBuckets[bucket])
    drawPath(path, accent.copy(alpha = 0.65f), style = StrokeTrailCoreBuckets[bucket])
}

private fun DrawScope.drawScarf(
    pool: TrailPool,
    originScreenX: Float,
    originScreenY: Float,
    camX: Float,
    camY: Float,
    pxPerM: Float,
    color: Color,
    path: Path,
) {
    val count = pool.scarfCount()
    if (count < 2) return
    path.reset()
    for (i in 0 until count) {
        val sx = originScreenX + (pool.getScarfX(i) - camX) * pxPerM
        val sy = originScreenY - (pool.getScarfY(i) - camY) * pxPerM
        if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
    }
    drawPath(path, color.copy(alpha = 0.25f), style = StrokeScarfHalo)
    drawPath(path, color, style = StrokeScarfCore)
}

private fun DrawScope.drawRunner(
    rx: Float,
    ry: Float,
    vx: Float,
    vy: Float,
    isTucked: Boolean,
    angleRad: Float,
    apexFlash: Float,
) {
    val core = if (apexFlash > 0.2f) ApexGlowColor else if (isTucked) RunnerTuckTint else RunnerCoreColor
    val lean = (atan2(vx, 14f)).coerceIn(-0.6f, 0.7f) + angleRad * 0.25f
    val torsoLen = if (isTucked) 12f else 20f
    val headOffsetX = sin(lean) * torsoLen * 0.6f
    val headOffsetY = -cos(lean) * torsoLen * 0.65f

    // Subtle aura halo (no BlurMaskFilter)
    val haloRadius = if (isTucked) 20f else 24f + apexFlash * 14f
    drawCircle(core.copy(alpha = 0.16f + apexFlash * 0.28f), radius = haloRadius, center = Offset(rx, ry))

    if (isTucked) {
        // Aerodynamic teardrop tuck silhouette
        drawCircle(core, radius = 11.5f, center = Offset(rx, ry))
    } else {
        // Articulated minimalist runner (torso + head + legs swept opposite velocity)
        val tailX = rx - sin(lean) * torsoLen * 0.55f
        val tailY = ry + cos(lean) * torsoLen * 0.55f
        drawLine(core, Offset(tailX, tailY), Offset(rx + headOffsetX * 0.7f, ry + headOffsetY * 0.7f), strokeWidth = 5.5f, cap = StrokeCap.Round)
        drawCircle(core, radius = 6.2f, center = Offset(rx + headOffsetX, ry + headOffsetY))
        val legSweepX = (-vx * 0.35f).coerceIn(-10f, 10f)
        val legSweepY = (vy * 0.18f).coerceIn(-6f, 10f)
        drawLine(core, Offset(tailX, tailY), Offset(tailX + legSweepX, tailY + 11f + legSweepY), strokeWidth = 4f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawSparks(
    pool: ParticlePool,
    originScreenX: Float,
    originScreenY: Float,
    camX: Float,
    camY: Float,
    pxPerM: Float,
) {
    val max = pool.maxSparks
    for (i in 0 until max) {
        val alpha = pool.sparkAlpha(i)
        if (alpha <= 0.01f) continue
        val sx = originScreenX + (pool.sparkX(i) - camX) * pxPerM
        val sy = originScreenY - (pool.sparkY(i) - camY) * pxPerM
        val r = (pool.sparkSizeM(i) * pxPerM).coerceAtLeast(2.2f)
        val c = when (pool.sparkKind(i)) {
            0 -> TensionSafeColor
            1 -> TensionAmberColor
            2 -> ApexGlowColor
            else -> TensionCriticalColor
        }
        drawCircle(c.copy(alpha = alpha * 0.9f), radius = r, center = Offset(sx, sy))
    }
}
