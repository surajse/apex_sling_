package com.example.state

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LocalPreferencesRepository
import com.example.data.PlayerProgress
import com.example.data.SpeedUnit
import com.example.data.TetherUnlockRules
import com.example.data.VisualTheme
import com.example.physics.AnchorNode
import com.example.physics.AnchorType
import com.example.physics.PhysicsConstants
import com.example.physics.PhysicsWorld
import com.example.physics.TetherMaterial
import com.example.physics.Vec2
import com.example.physics.WorldSegment
import com.example.ui.render.ParticlePool
import com.example.ui.render.TrailPool
import com.example.world.BiomePalette
import com.example.world.ChunkGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Coordinates game state machine, offline DataStore persistence, skill-based tether unlocks,
 * background chunk streaming (Dispatchers.Default), zero-alloc pools, and instant restarts.
 */
class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = LocalPreferencesRepository(application.applicationContext)

    val isLiteMode: Boolean = run {
        val am = application.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am?.isLowRamDevice == true
    }

    val world: PhysicsWorld = PhysicsWorld(
        gravityMps2 = PhysicsConstants.G_EARTH,
        airDensityRho = PhysicsConstants.RHO_AIR_SEA_LEVEL,
        material = TetherMaterial.NYLON,
        chasmFloorY = PhysicsConstants.CHASM_FLOOR_Y_M,
    )

    val particles: ParticlePool = ParticlePool(isLiteMode = isLiteMode)
    val trails: TrailPool = TrailPool()

    private val _gameState = MutableStateFlow<GameState>(GameState.Menu)
    val gameState: StateFlow<GameState> = _gameState.asStateFlow()

    private val _telemetry = MutableStateFlow(RunTelemetry())
    val telemetry: StateFlow<RunTelemetry> = _telemetry.asStateFlow()

    private val _physicsVisionEnabled = MutableStateFlow(false)
    val physicsVisionEnabled: StateFlow<Boolean> = _physicsVisionEnabled.asStateFlow()

    private val _progress = MutableStateFlow(PlayerProgress())
    val progress: StateFlow<PlayerProgress> = _progress.asStateFlow()

    private val _personalBestM = MutableStateFlow(0f)
    val personalBestM: StateFlow<Float> = _personalBestM.asStateFlow()

    private val _unlockToastText = MutableStateFlow<String?>(null)
    val unlockToastText: StateFlow<String?> = _unlockToastText.asStateFlow()

    private var activeSeedCode: String = "APEX-OPEN"
    private var chunkGenerator = ChunkGenerator(activeSeedCode)
    private var highestChunkGenerated = -1
    private var tailAnchor: AnchorNode? = null
    private val isStreamingChunk = AtomicBoolean(false)

    // Ephemeral visual feedback state mutated cleanly on render thread (zero allocations)
    @Volatile var hitstopRemainingS: Float = 0f
    @Volatile var slowMoRemainingS: Float = 0f
    @Volatile var shakeTrauma: Float = 0f
    @Volatile var latchWaveTimeS: Float = 0f
    @Volatile var snappedStubTimerS: Float = 0f
    @Volatile var snappedStubStartX: Float = 0f
    @Volatile var snappedStubStartY: Float = 0f
    @Volatile var snappedStubEndX: Float = 0f
    @Volatile var snappedStubEndY: Float = 0f
    @Volatile var comboCount: Int = 0
    @Volatile var apexFlashAlpha: Float = 0f
    @Volatile var isPointerHolding: Boolean = false
    @Volatile var dragStartY: Float = 0f
    @Volatile var crossedPbBannerThisRun: Boolean = false
    @Volatile var runStartPbSnapshotM: Float = 0f
    @Volatile var currentSeedLabel: String = activeSeedCode
        private set

    init {
        viewModelScope.launch {
            preferences.progressFlow.collect { saved ->
                _progress.value = saved
                _personalBestM.value = saved.personalBestM
                world.material = saved.selectedMaterial
            }
        }
        prepareStarterWorld(autoStartMenu = true)
    }

    private fun prepareStarterWorld(autoStartMenu: Boolean) {
        world.material = _progress.value.selectedMaterial
        chunkGenerator = ChunkGenerator(activeSeedCode)
        chunkGenerator.resetIds()
        highestChunkGenerated = -1
        tailAnchor = null
        isStreamingChunk.set(false)

        val starterAnchors = ArrayList<AnchorNode>(32)
        val starterSegments = ArrayList<WorldSegment>(24)

        val starterAnchor = AnchorNode(
            id = 0,
            basePosition = Vec2(0f, 9.5f),
            type = AnchorType.RIGID,
            captureRadiusM = 16.5f,
        )
        starterAnchors.add(starterAnchor)

        var prev: AnchorNode? = starterAnchor
        for (idx in 0 until INITIAL_CHUNKS) {
            val chunk = chunkGenerator.generateChunk(idx, prev, world.gravityMps2)
            starterAnchors.addAll(chunk.anchors)
            starterSegments.addAll(chunk.segments)
            prev = chunk.anchors.lastOrNull() ?: prev
            highestChunkGenerated = idx
        }
        tailAnchor = prev

        world.setWorldGeometry(starterAnchors, starterSegments)
        world.reset(startPos = Vec2(-4.2f, 5.2f), startVel = Vec2(6.5f, -1.2f))
        world.attachDirectly(starterAnchor, tetherLengthM = 6.0f, tetherMaterial = world.material)

        particles.clearSparks()
        trails.reset(world.body.position.x, world.body.position.y)
        hitstopRemainingS = 0f
        slowMoRemainingS = 0f
        shakeTrauma = 0f
        latchWaveTimeS = 0f
        snappedStubTimerS = 0f
        comboCount = 0
        apexFlashAlpha = 0f
        isPointerHolding = false
        crossedPbBannerThisRun = false
        runStartPbSnapshotM = _progress.value.personalBestM

        _gameState.value = if (autoStartMenu) GameState.Menu else GameState.Playing
        publishTelemetrySnapshot(fps = 60, frameTimeMs = 16.6f)
    }

    fun selectTetherMaterial(material: TetherMaterial) {
        val current = _progress.value
        if (material !in current.unlockedMaterials) return
        world.material = material
        _progress.value = current.copy(selectedMaterial = material)
        viewModelScope.launch { preferences.setSelectedMaterial(material) }
        if (_gameState.value is GameState.Menu) {
            prepareStarterWorld(autoStartMenu = true)
        }
    }

    fun selectVisualTheme(theme: VisualTheme) {
        _progress.value = _progress.value.copy(visualTheme = theme)
        viewModelScope.launch { preferences.setVisualTheme(theme) }
    }

    fun selectSpeedUnit(unit: SpeedUnit) {
        _progress.value = _progress.value.copy(speedUnit = unit)
        viewModelScope.launch { preferences.setSpeedUnit(unit) }
    }

    fun setAudioEnabled(enabled: Boolean) {
        _progress.value = _progress.value.copy(audioEnabled = enabled)
        viewModelScope.launch { preferences.setAudioEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        _progress.value = _progress.value.copy(hapticsEnabled = enabled)
        viewModelScope.launch { preferences.setHapticsEnabled(enabled) }
    }

    fun setReducedMotion(enabled: Boolean) {
        _progress.value = _progress.value.copy(reducedMotion = enabled)
        viewModelScope.launch { preferences.setReducedMotion(enabled) }
    }

    fun clearUnlockToast() {
        _unlockToastText.value = null
    }

    fun startRunFromMenu() {
        if (_gameState.value !is GameState.Menu) return
        runStartPbSnapshotM = _progress.value.personalBestM
        crossedPbBannerThisRun = false
        _unlockToastText.value = null
        _gameState.value = GameState.Playing
        world.body.isTucked = false
        world.releaseTether()
        world.body.velocity = Vec2(13.5f, 5.2f)
        world.requestAttach()
        particles.spawnBurst(
            x = world.body.position.x,
            y = world.body.position.y,
            count = 10,
            speedMin = 3f,
            speedMax = 9f,
            lifeMin = 0.2f,
            lifeMax = 0.4f,
            kind = 0,
        )
    }

    fun restartRun() {
        val current = _gameState.value
        val nowMs = SystemClock.elapsedRealtime()
        if (current is GameState.RopeSnapped && nowMs - current.timestampMs < GAME_OVER_TAP_GUARD_MS) {
            return
        }
        if (current is GameState.Crashed && nowMs - current.timestampMs < GAME_OVER_TAP_GUARD_MS) {
            return
        }
        _unlockToastText.value = null
        prepareStarterWorld(autoStartMenu = false)
        world.body.velocity = Vec2(11.5f, 0.5f)
    }

    fun togglePhysicsVision() {
        _physicsVisionEnabled.value = !_physicsVisionEnabled.value
    }

    fun pauseGame() {
        if (_gameState.value is GameState.Playing) {
            isPointerHolding = false
            world.isReelingIn = false
            _gameState.value = GameState.Paused(resumeCountdownS = 0f)
        }
    }

    fun resumeGame() {
        if (_gameState.value is GameState.Paused) {
            _gameState.value = GameState.Playing
        }
    }

    fun returnToMenu() {
        prepareStarterWorld(autoStartMenu = true)
    }

    fun onPointerPress(screenY: Float) {
        dragStartY = screenY
        isPointerHolding = true
        when (_gameState.value) {
            is GameState.Menu -> startRunFromMenu()
            is GameState.Playing -> {
                if (world.activeTether == null) {
                    if (world.hasCandidateAnchor()) {
                        world.requestAttach()
                    } else {
                        world.body.isTucked = true
                        world.requestAttach()
                    }
                }
            }
            is GameState.RopeSnapped, is GameState.Crashed -> restartRun()
            is GameState.Paused -> Unit
        }
    }

    fun onPointerMove(screenY: Float) {
        if (_gameState.value !is GameState.Playing || !isPointerHolding) return
        val deltaDownPx = screenY - dragStartY
        world.isReelingIn = world.activeTether != null && deltaDownPx > REEL_DRAG_THRESHOLD_PX
        if (world.activeTether == null && deltaDownPx > 0f) {
            world.body.isTucked = true
        }
    }

    fun onPointerRelease() {
        isPointerHolding = false
        world.isReelingIn = false
        world.body.isTucked = false
        if (_gameState.value is GameState.Playing) {
            world.releaseTether()
        }
    }

    fun triggerRopeSnapped(peakTensionN: Float, limitN: Float, anchorX: Float, anchorY: Float) {
        val dist = world.maxDistanceM
        recordRunCompletion(dist, world.peakSpeedMps, world.maxGForce, didSnap = true)
        snappedStubTimerS = 0.28f
        snappedStubStartX = anchorX
        snappedStubStartY = anchorY
        snappedStubEndX = world.body.position.x
        snappedStubEndY = world.body.position.y
        if (!_progress.value.reducedMotion) shakeTrauma = 1.0f
        slowMoRemainingS = 0.30f
        comboCount = 0
        isPointerHolding = false
        world.isReelingIn = false
        particles.spawnBurst(
            x = world.body.position.x,
            y = world.body.position.y,
            count = 18,
            speedMin = 4f,
            speedMax = 16f,
            lifeMin = 0.25f,
            lifeMax = 0.45f,
            kind = 3,
            biasVx = world.body.velocity.x * 0.25f,
            biasVy = world.body.velocity.y * 0.25f,
        )
        _gameState.value = GameState.RopeSnapped(
            peakTensionN = peakTensionN,
            limitN = limitN,
            distanceM = dist,
            timestampMs = SystemClock.elapsedRealtime(),
        )
    }

    fun triggerCrashed(reason: String) {
        val dist = world.maxDistanceM
        recordRunCompletion(dist, world.peakSpeedMps, world.maxGForce, didSnap = false)
        if (!_progress.value.reducedMotion) shakeTrauma = 0.85f
        slowMoRemainingS = 0.28f
        comboCount = 0
        isPointerHolding = false
        world.isReelingIn = false
        particles.spawnBurst(
            x = world.body.position.x,
            y = world.body.position.y,
            count = 16,
            speedMin = 3f,
            speedMax = 14f,
            lifeMin = 0.25f,
            lifeMax = 0.45f,
            kind = 3,
        )
        _gameState.value = GameState.Crashed(
            reason = reason,
            distanceM = dist,
            peakSpeedMps = world.peakSpeedMps,
            maxGForce = world.maxGForce,
            timestampMs = SystemClock.elapsedRealtime(),
        )
    }

    private fun recordRunCompletion(
        runDistanceM: Float,
        runPeakSpeedMps: Float,
        runMaxGForce: Float,
        didSnap: Boolean,
    ) {
        val eval = TetherUnlockRules.evaluateRunAndUnlocks(
            current = _progress.value,
            runDistanceM = runDistanceM,
            runPeakSpeedMps = runPeakSpeedMps,
            runMaxGForce = runMaxGForce,
            didSnap = didSnap,
        )
        _progress.value = eval.updatedProgress
        _personalBestM.value = eval.updatedProgress.personalBestM
        if (eval.newlyUnlocked.isNotEmpty()) {
            val names = eval.newlyUnlocked.joinToString(", ") { it.displayName }
            _unlockToastText.value = "UNLOCKED: $names"
        }
        viewModelScope.launch {
            preferences.saveProgress(eval.updatedProgress)
        }
    }

    fun maybeStreamNextChunk() {
        val loadedEndX = (highestChunkGenerated + 1) * ChunkGenerator.CHUNK_LENGTH_M
        if (world.body.position.x < loadedEndX - STREAM_LOOKAHEAD_M) return
        if (!isStreamingChunk.compareAndSet(false, true)) return

        val nextIdx = highestChunkGenerated + 1
        val prevTail = tailAnchor
        val gravity = world.gravityMps2

        viewModelScope.launch {
            try {
                val chunk = withContext(Dispatchers.Default) {
                    chunkGenerator.generateChunk(nextIdx, prevTail, gravity)
                }
                val pruneBeforeX = world.body.position.x - PRUNE_BEHIND_M
                world.appendWorldGeometry(chunk.anchors, chunk.segments, pruneBeforeX)
                tailAnchor = chunk.anchors.lastOrNull() ?: tailAnchor
                highestChunkGenerated = nextIdx
            } finally {
                isStreamingChunk.set(false)
            }
        }
    }

    fun publishTelemetrySnapshot(fps: Int, frameTimeMs: Float) {
        val d = world.maxDistanceM
        val biome = BiomePalette.sampleAtDistance(d).activeBiome.name
        val ke = world.body.kineticEnergyJ()
        val pe = world.body.potentialEnergyJ(world.gravityMps2, referenceY = PhysicsConstants.CHASM_FLOOR_Y_M)
        val tether = world.activeTether
        _telemetry.value = RunTelemetry(
            distanceMeters = d,
            speedMps = world.body.velocity.length(),
            peakSpeedMps = world.peakSpeedMps,
            tensionNewtons = tether?.currentTensionN ?: 0f,
            tensionRatio = tether?.currentTensionRatio ?: 0f,
            currentGForce = world.lastProperGForce,
            maxGForce = world.maxGForce,
            kineticEnergyJ = ke,
            potentialEnergyJ = pe,
            totalEnergyJ = ke + pe,
            elapsedSeconds = world.simulationTimeS,
            comboCount = comboCount,
            fps = fps,
            frameTimeMs = frameTimeMs,
            isTucked = world.body.isTucked,
            isReeling = world.isReelingIn,
            activeBiomeName = biome,
            activeMaterialName = world.material.displayName,
        )
    }

    companion object {
        const val GAME_OVER_TAP_GUARD_MS = 450L
        private const val INITIAL_CHUNKS = 3
        private const val STREAM_LOOKAHEAD_M = 180f
        private const val PRUNE_BEHIND_M = 80f
        private const val REEL_DRAG_THRESHOLD_PX = 48f
    }
}
