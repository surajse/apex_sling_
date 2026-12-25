package com.example.ui.screens

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SpeedUnit
import com.example.data.VisualTheme
import com.example.feedback.HapticEngine
import com.example.feedback.ProceduralAudio
import com.example.state.GameState
import com.example.state.GameViewModel
import com.example.state.RunTelemetry
import com.example.ui.render.GameCanvas
import com.example.ui.render.PhysicsVisionHudPanel
import com.example.ui.theme.CoralHazard
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DawnSkyTop
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StarlightText
import java.util.Locale

/**
 * Full-bleed edge-to-edge Apex Sling game screen with raw pointerInput, Keyboard Spacebar/Gamepad A,
 * BackHandler pause guard, ProceduralAudio & HapticEngine lifecycle cleanup, and Tether/Settings sheet.
 */
@Composable
fun GameScreen(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val physicsVisionEnabled by viewModel.physicsVisionEnabled.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val personalBestM by viewModel.personalBestM.collectAsStateWithLifecycle()
    val unlockToastText by viewModel.unlockToastText.collectAsStateWithLifecycle()

    var showSettingsSheet by remember { mutableStateOf(false) }

    val audioEngine = remember { ProceduralAudio(context.applicationContext) }
    val hapticEngine = remember { HapticEngine(context.applicationContext) }

    // Keep feedback engines synced strictly to persisted toggles
    LaunchedEffect(progress.audioEnabled) {
        audioEngine.setEnabled(progress.audioEnabled)
    }
    LaunchedEffect(progress.hapticsEnabled) {
        hapticEngine.isEnabled = progress.hapticsEnabled
    }

    val focusRequester = remember { FocusRequester() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.pauseGame()
                    audioEngine.onPause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    audioEngine.onResume()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            audioEngine.release()
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    BackHandler(enabled = showSettingsSheet || gameState is GameState.Playing || gameState is GameState.Paused) {
        when {
            showSettingsSheet -> showSettingsSheet = false
            gameState is GameState.Playing -> viewModel.pauseGame()
            gameState is GameState.Paused -> viewModel.resumeGame()
            else -> Unit
        }
    }

    val isDaylight = progress.visualTheme == VisualTheme.DAYLIGHT

    Box(
        modifier = modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event ->
                if (showSettingsSheet) return@onKeyEvent false
                val code = event.nativeKeyEvent.keyCode
                val isActionKey = code == KeyEvent.KEYCODE_SPACE ||
                    code == KeyEvent.KEYCODE_ENTER ||
                    code == KeyEvent.KEYCODE_BUTTON_A
                if (!isActionKey) return@onKeyEvent false
                when (event.type) {
                    KeyEventType.KeyDown -> {
                        if (event.nativeKeyEvent.repeatCount == 0) {
                            viewModel.onPointerPress(0f)
                        }
                        true
                    }
                    KeyEventType.KeyUp -> {
                        viewModel.onPointerRelease()
                        true
                    }
                    else -> false
                }
            },
    ) {
        // Layer 1: Full-bleed hardware-accelerated Canvas (raw whole-screen touch input)
        GameCanvas(
            viewModel = viewModel,
            gameState = gameState,
            physicsVisionEnabled = physicsVisionEnabled,
            visualTheme = progress.visualTheme,
            reducedMotion = progress.reducedMotion,
            audioEngine = audioEngine,
            hapticEngine = hapticEngine,
            modifier = Modifier
                .fillMaxSize()
                .testTag("game_canvas")
                .pointerInput(viewModel) {
                    awaitEachGesture {
                        while (true) {
                            val event = awaitPointerEvent()
                            val firstChange = event.changes.firstOrNull() ?: break
                            when (event.type) {
                                PointerEventType.Press -> {
                                    viewModel.onPointerPress(firstChange.position.y)
                                }
                                PointerEventType.Move -> {
                                    viewModel.onPointerMove(firstChange.position.y)
                                }
                                PointerEventType.Release -> {
                                    viewModel.onPointerRelease()
                                    break
                                }
                                else -> Unit
                            }
                        }
                    }
                },
        )

        // Layer 2: Safe-area HUD & Overlays
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            TopHudBar(
                gameState = gameState,
                telemetry = telemetry,
                speedUnit = progress.speedUnit,
                isDaylight = isDaylight,
                physicsVisionEnabled = physicsVisionEnabled,
                onPauseClick = { viewModel.pauseGame() },
                onOpenSettings = { showSettingsSheet = true },
                onTogglePhysicsVision = { viewModel.togglePhysicsVision() },
            )

            if (physicsVisionEnabled && (gameState is GameState.Playing || gameState is GameState.Paused || gameState is GameState.Menu)) {
                PhysicsVisionHudPanel(
                    telemetry = telemetry,
                    speedUnit = progress.speedUnit,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .testTag("physics_vision_panel"),
                )
            }

            if (unlockToastText != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(EmeraldSafe.copy(alpha = 0.22f))
                        .border(1.dp, EmeraldSafe, RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("unlock_toast_banner"),
                ) {
                    Text(
                        text = unlockToastText ?: "",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (isDaylight) Color(0xFF065F46) else EmeraldSafe,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            when (gameState) {
                is GameState.Menu -> {
                    MenuOverlay(
                        isLiteMode = viewModel.isLiteMode,
                        isDaylight = isDaylight,
                        materialName = progress.selectedMaterial.displayName,
                        seedLabel = viewModel.currentSeedLabel,
                    )
                }
                is GameState.Playing -> {
                    if (telemetry.isTucked || telemetry.isReeling) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(bottom = 12.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0x990E1420))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = if (telemetry.isReeling) "REELING IN • ANGULAR WHIP" else "AERO TUCK • -55% DRAG",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = CyanAccent,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp,
                                ),
                            )
                        }
                    }
                }
                is GameState.Paused, is GameState.RopeSnapped, is GameState.Crashed -> Unit
            }
        }

        // Centered modal overlays for Paused / Game Over
        when (val state = gameState) {
            is GameState.Paused -> {
                PausedOverlay(
                    onResume = { viewModel.resumeGame() },
                    onRestart = { viewModel.restartRun() },
                    onOpenSettings = { showSettingsSheet = true },
                    onQuit = { viewModel.returnToMenu() },
                )
            }
            is GameState.RopeSnapped -> {
                GameOverOverlay(
                    epitaph = "OVER-TENSIONED!",
                    subtitle = String.format(Locale.US, "Peak %.0f N exceeded %.0f N limit", state.peakTensionN, state.limitN),
                    distanceM = state.distanceM,
                    personalBestM = personalBestM,
                    peakSpeedMps = telemetry.peakSpeedMps,
                    maxGForce = telemetry.maxGForce,
                    speedUnit = progress.speedUnit,
                    unlockNotice = unlockToastText,
                    onRestart = { viewModel.restartRun() },
                )
            }
            is GameState.Crashed -> {
                GameOverOverlay(
                    epitaph = state.reason.uppercase(Locale.US),
                    subtitle = "Newton wins this round — launch cleaner on the upswing.",
                    distanceM = state.distanceM,
                    personalBestM = personalBestM,
                    peakSpeedMps = state.peakSpeedMps,
                    maxGForce = state.maxGForce,
                    speedUnit = progress.speedUnit,
                    unlockNotice = unlockToastText,
                    onRestart = { viewModel.restartRun() },
                )
            }
            else -> Unit
        }

        if (showSettingsSheet) {
            TetherAndSettingsSheet(
                progress = progress,
                physicsVisionEnabled = physicsVisionEnabled,
                onSelectMaterial = { viewModel.selectTetherMaterial(it) },
                onSelectTheme = { viewModel.selectVisualTheme(it) },
                onSelectSpeedUnit = { viewModel.selectSpeedUnit(it) },
                onToggleAudio = { viewModel.setAudioEnabled(it) },
                onToggleHaptics = { viewModel.setHapticsEnabled(it) },
                onToggleReducedMotion = { viewModel.setReducedMotion(it) },
                onTogglePhysicsVision = { viewModel.togglePhysicsVision() },
                onDismiss = { showSettingsSheet = false },
            )
        }
    }
}

@Composable
private fun TopHudBar(
    gameState: GameState,
    telemetry: RunTelemetry,
    speedUnit: SpeedUnit,
    isDaylight: Boolean,
    physicsVisionEnabled: Boolean,
    onPauseClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onTogglePhysicsVision: () -> Unit,
) {
    val hudChipBg = if (isDaylight) Color(0xCCFFFFFF) else Color(0x880E1420)
    val hudPrimaryText = if (isDaylight) Color(0xFF0F172A) else StarlightText
    val accentText = if (isDaylight) Color(0xFF0284C7) else CyanAccent

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (gameState is GameState.Playing) {
            IconButton(
                onClick = onPauseClick,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(hudChipBg)
                    .testTag("pause_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Pause,
                    contentDescription = "Pause game",
                    tint = hudPrimaryText,
                    modifier = Modifier.size(22.dp),
                )
            }
        } else {
            Text(
                text = "APEX SLING",
                style = MaterialTheme.typography.labelLarge.copy(
                    color = accentText,
                    letterSpacing = 2.6.sp,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = Modifier.padding(start = 4.dp),
            )
        }

        if (gameState !is GameState.Menu) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = String.format(Locale.US, "%.0f m", telemetry.distanceMeters),
                    style = TextStyle(
                        color = hudPrimaryText,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    modifier = Modifier.testTag("distance_readout"),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = speedUnit.format(telemetry.speedMps),
                        style = TextStyle(
                            color = if (isDaylight) Color(0xFF059669) else EmeraldSafe,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    if (telemetry.comboCount > 0) {
                        Text(
                            text = "APEX ×${telemetry.comboCount}",
                            style = TextStyle(
                                color = if (isDaylight) Color(0xFFB45309) else SolarAmber,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                }
            }
        }

        // Right cluster: Settings (Menu/Paused only) + Physics Vision toggle (always free, 48dp each)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (gameState is GameState.Menu || gameState is GameState.Paused) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(hudChipBg)
                        .testTag("open_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "Open Tethers and Settings",
                        tint = hudPrimaryText,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            IconButton(
                onClick = onTogglePhysicsVision,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (physicsVisionEnabled) CyanAccent.copy(alpha = 0.24f) else hudChipBg)
                    .border(
                        width = 1.dp,
                        color = if (physicsVisionEnabled) accentText else Color.Transparent,
                        shape = RoundedCornerShape(14.dp),
                    )
                    .testTag("physics_vision_toggle"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Science,
                    contentDescription = "Toggle Physics Vision HUD",
                    tint = if (physicsVisionEnabled) accentText else hudPrimaryText,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun MenuOverlay(
    isLiteMode: Boolean,
    isDaylight: Boolean,
    materialName: String,
    seedLabel: String,
) {
    val primaryText = if (isDaylight) Color(0xFF0F172A) else StarlightText
    val secondaryText = if (isDaylight) Color(0xFF475569) else MutedSlateText
    val accentText = if (isDaylight) Color(0xFF0284C7) else CyanAccent

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "HOLD ANYWHERE TO SLING",
            style = MaterialTheme.typography.titleMedium.copy(
                color = primaryText,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
            ),
            modifier = Modifier.testTag("menu_cta_hint"),
        )
        Text(
            text = "Release on upswing • Drag down to reel • Hold mid-air to tuck",
            style = MaterialTheme.typography.bodySmall.copy(color = secondaryText),
        )
        Text(
            text = if (isLiteMode) "$materialName • $seedLabel • LITE" else "$materialName • $seedLabel",
            style = MaterialTheme.typography.labelSmall.copy(
                color = accentText.copy(alpha = 0.9f),
                letterSpacing = 1.2.sp,
            ),
        )
    }
}

@Composable
private fun PausedOverlay(
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onOpenSettings: () -> Unit,
    onQuit: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x9905070D)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xF0182030))
                .border(1.dp, CyanAccent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "PAUSED",
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = StarlightText,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.4.sp,
                ),
            )
            Button(
                onClick = onResume,
                colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = DawnSkyTop),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("resume_button"),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Text("  RESUME", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pause_settings_button"),
            ) {
                Text("TETHERS & SETTINGS", color = CyanAccent, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onRestart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pause_restart_button"),
            ) {
                Text("RESTART RUN", color = StarlightText, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onQuit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("quit_menu_button"),
            ) {
                Text("MENU", color = MutedSlateText)
            }
        }
    }
}

@Composable
private fun GameOverOverlay(
    epitaph: String,
    subtitle: String,
    distanceM: Float,
    personalBestM: Float,
    peakSpeedMps: Float,
    maxGForce: Float,
    speedUnit: SpeedUnit,
    unlockNotice: String?,
    onRestart: () -> Unit,
) {
    val gapToBest = (personalBestM - distanceM).coerceAtLeast(0f)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x9A05070D)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xF2182030))
                .border(1.dp, CoralHazard.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = epitaph,
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = CoralHazard,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.6.sp,
                ),
                modifier = Modifier.testTag("gameover_epitaph"),
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(color = MutedSlateText),
            )
            Text(
                text = String.format(Locale.US, "%.0f m", distanceM),
                style = TextStyle(
                    color = StarlightText,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
            )
            Text(
                text = if (gapToBest < 1f && distanceM > 1f) {
                    "NEW PERSONAL BEST!"
                } else {
                    String.format(Locale.US, "%.0f m from Personal Best (%.0f m)", gapToBest, personalBestM)
                },
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (gapToBest < 1f && distanceM > 1f) EmeraldSafe else SolarAmber,
                    fontWeight = FontWeight.Bold,
                ),
            )
            if (unlockNotice != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(EmeraldSafe.copy(alpha = 0.2f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = unlockNotice,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = EmeraldSafe,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x660B1120))
                    .padding(vertical = 10.dp, horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                SummaryStat("PEAK SPEED", speedUnit.format(peakSpeedMps), EmeraldSafe)
                SummaryStat("MAX G-FORCE", String.format(Locale.US, "%.1f G", maxGForce), SolarAmber)
            }
            Spacer(modifier = Modifier.height(2.dp))
            Button(
                onClick = onRestart,
                colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = DawnSkyTop),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("instant_restart_button"),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                Text("  INSTANT RESTART", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = MutedSlateText, fontSize = 10.sp),
        )
        Text(
            text = value,
            style = TextStyle(
                color = color,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}
