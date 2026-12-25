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
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
 * Full-bleed edge-to-edge Apex Sling game screen with raw pointerInput (zero clickable lag),
 * Keyboard Spacebar / Gamepad A support, BackHandler pause guard, and WindowInsets.safeDrawing HUD.
 */
@Composable
fun GameScreen(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier,
) {
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val physicsVisionEnabled by viewModel.physicsVisionEnabled.collectAsStateWithLifecycle()
    val personalBestM by viewModel.personalBestM.collectAsStateWithLifecycle()

    val focusRequester = remember { FocusRequester() }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Auto-pause gracefully when user switches apps or receives a call
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                viewModel.pauseGame()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    // Intercept Android Back button during Playing -> Pause instead of closing the activity
    BackHandler(enabled = gameState is GameState.Playing || gameState is GameState.Paused) {
        when (gameState) {
            is GameState.Playing -> viewModel.pauseGame()
            is GameState.Paused -> viewModel.resumeGame()
            else -> Unit
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event ->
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
            // Top bar: Pause (48dp), Distance/Speed (tnum), Physics Vision toggle (48dp)
            TopHudBar(
                gameState = gameState,
                telemetry = telemetry,
                physicsVisionEnabled = physicsVisionEnabled,
                onPauseClick = { viewModel.pauseGame() },
                onTogglePhysicsVision = { viewModel.togglePhysicsVision() },
            )

            // Expandable free Physics Vision panel
            if (physicsVisionEnabled && (gameState is GameState.Playing || gameState is GameState.Paused || gameState is GameState.Menu)) {
                PhysicsVisionHudPanel(
                    telemetry = telemetry,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .testTag("physics_vision_panel"),
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Bottom subtle live hints / state overlays
            when (gameState) {
                is GameState.Menu -> {
                    MenuOverlay(
                        isLiteMode = viewModel.isLiteMode,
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
                is GameState.Paused -> Unit
                is GameState.RopeSnapped, is GameState.Crashed -> Unit
            }
        }

        // Centered modal overlays for Paused / Game Over (only when state matches)
        when (val state = gameState) {
            is GameState.Paused -> {
                PausedOverlay(
                    onResume = { viewModel.resumeGame() },
                    onRestart = { viewModel.restartRun() },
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
                    onRestart = { viewModel.restartRun() },
                )
            }
            else -> Unit
        }
    }
}

@Composable
private fun TopHudBar(
    gameState: GameState,
    telemetry: RunTelemetry,
    physicsVisionEnabled: Boolean,
    onPauseClick: () -> Unit,
    onTogglePhysicsVision: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left: Pause button (full 48dp touch target) during active play, or compact brand on Menu
        if (gameState is GameState.Playing) {
            IconButton(
                onClick = onPauseClick,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x880E1420))
                    .testTag("pause_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Pause,
                    contentDescription = "Pause game",
                    tint = StarlightText,
                    modifier = Modifier.size(22.dp),
                )
            }
        } else {
            Text(
                text = "APEX SLING",
                style = MaterialTheme.typography.labelLarge.copy(
                    color = CyanAccent,
                    letterSpacing = 2.6.sp,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = Modifier.padding(start = 4.dp),
            )
        }

        // Center: Distance + Speed + Combo (tabular numerals)
        if (gameState !is GameState.Menu) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = String.format(Locale.US, "%.0f m", telemetry.distanceMeters),
                    style = TextStyle(
                        color = StarlightText,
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
                        text = String.format(Locale.US, "%.1f m/s", telemetry.speedMps),
                        style = TextStyle(
                            color = EmeraldSafe,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    if (telemetry.comboCount > 0) {
                        Text(
                            text = "APEX ×${telemetry.comboCount}",
                            style = TextStyle(
                                color = SolarAmber,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                }
            }
        }

        // Right: Physics Vision toggle (always free, full 48dp touch target)
        IconButton(
            onClick = onTogglePhysicsVision,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(if (physicsVisionEnabled) CyanAccent.copy(alpha = 0.24f) else Color(0x880E1420))
                .border(
                    width = 1.dp,
                    color = if (physicsVisionEnabled) CyanAccent else Color.Transparent,
                    shape = RoundedCornerShape(14.dp),
                )
                .testTag("physics_vision_toggle"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Science,
                contentDescription = "Toggle Physics Vision HUD",
                tint = if (physicsVisionEnabled) CyanAccent else StarlightText,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun MenuOverlay(
    isLiteMode: Boolean,
    seedLabel: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "HOLD ANYWHERE TO SLING",
            style = MaterialTheme.typography.titleMedium.copy(
                color = StarlightText,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
            ),
            modifier = Modifier.testTag("menu_cta_hint"),
        )
        Text(
            text = "Release on the upswing • Drag down to reel • Hold mid-air to tuck",
            style = MaterialTheme.typography.bodySmall.copy(
                color = MutedSlateText,
            ),
        )
        Text(
            text = if (isLiteMode) "$seedLabel • LITE MODE (32 SPARKS)" else "$seedLabel • 120 HZ VERLET",
            style = MaterialTheme.typography.labelSmall.copy(
                color = CyanAccent.copy(alpha = 0.85f),
                letterSpacing = 1.2.sp,
            ),
        )
    }
}

@Composable
private fun PausedOverlay(
    onResume: () -> Unit,
    onRestart: () -> Unit,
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x660B1120))
                    .padding(vertical = 10.dp, horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                SummaryStat("PEAK SPEED", String.format(Locale.US, "%.1f m/s", peakSpeedMps), EmeraldSafe)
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
