package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.physics.AnchorNode
import com.example.physics.AnchorType
import com.example.physics.PhysicsConstants
import com.example.physics.PhysicsWorld
import com.example.physics.Vec2
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DawnSkyBottom
import com.example.ui.theme.DawnSkyTop
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.SolarAmber
import com.example.world.ChunkGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Sprint1HostShell()
            }
        }
    }
}

private data class EngineSelfCheck(
    val ready: Boolean = false,
    val energyDriftPercent: Float = 0f,
    val maxTensionSampleN: Float = 0f,
    val seedAnchorCount: Int = 0,
    val allChunksReachable: Boolean = false,
)

@Composable
private fun Sprint1HostShell() {
    var check by remember { mutableStateOf(EngineSelfCheck()) }

    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.Default) {
            runPhysicsBootVerification()
        }
        check = result
    }

    val backgroundBrush = remember {
        Brush.verticalGradient(colors = listOf(DawnSkyTop, DawnSkyBottom))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "APEX SLING",
                style = MaterialTheme.typography.labelLarge.copy(
                    color = CyanAccent,
                    letterSpacing = 3.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Text(
                text = "Physics Core Ready",
                style = MaterialTheme.typography.headlineLarge.copy(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = Modifier.testTag("sprint1_title"),
            )
            Text(
                text = "Sprint 1 pure-Kotlin Velocity Verlet (120 Hz) engine, RATTLE tether constraint, swept collision solver, and deterministic world generator are active.",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 22.sp,
                ),
            )

            Spacer(modifier = Modifier.height(4.dp))

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = CyanAccent.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(16.dp),
                    )
                    .testTag("engine_telemetry_card"),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = if (check.ready) "LIVE ENGINE BOOT CHECK" else "RUNNING VERIFICATION...",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (check.ready) EmeraldSafe else SolarAmber,
                            letterSpacing = 1.8.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    TelemetryRow(
                        label = "Fixed Timestep",
                        value = "120 Hz (8.33 ms)",
                    )
                    TelemetryRow(
                        label = "1,000-Step Energy Drift",
                        value = if (check.ready) String.format(Locale.US, "%.4f%%", check.energyDriftPercent) else "—",
                    )
                    TelemetryRow(
                        label = "Peak Swing Tension",
                        value = if (check.ready) String.format(Locale.US, "%.1f N", check.maxTensionSampleN) else "—",
                    )
                    TelemetryRow(
                        label = "Seed SLING-7K4M (1.2 km)",
                        value = if (check.ready) "${check.seedAnchorCount} anchors" else "—",
                    )
                    TelemetryRow(
                        label = "Reachability Validator",
                        value = if (check.ready) (if (check.allChunksReachable) "VERIFIED" else "FAIL") else "—",
                    )
                }
            }

            Text(
                text = "Next milestone: Sprint 2 interactive zero-allocation Compose Canvas, raw touch controls, and Physics Vision HUD.",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

@Composable
private fun TelemetryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
        Text(
            text = value,
            style = TextStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}

private fun runPhysicsBootVerification(): EngineSelfCheck {
    // 1,000-step frictionless rigid pendulum drift check
    val world = PhysicsWorld(airDensityRho = 0f, chasmFloorY = -100f)
    val anchor = AnchorNode(id = 1, basePosition = Vec2(0f, 10f), type = AnchorType.RIGID)
    world.reset(startPos = Vec2(5f, 10f), startVel = Vec2.ZERO)
    world.attachDirectly(anchor, tetherLengthM = 5f)
    val initialE = world.totalMechanicalEnergyJ(referenceY = 0f)
    var maxDrift = 0f
    repeat(1_000) {
        world.step(PhysicsConstants.FIXED_DT)
        val e = world.totalMechanicalEnergyJ(referenceY = 0f)
        val drift = abs(e - initialE) / abs(initialE).coerceAtLeast(1f) * 100f
        if (drift > maxDrift) maxDrift = drift
    }

    // Seeded reachability check across 10 chunks (1,200 m)
    val generator = ChunkGenerator("SLING-7K4M")
    var prevTail: AnchorNode? = null
    var totalAnchors = 0
    var allReachable = true
    for (idx in 0 until 10) {
        val chunk = generator.generateChunk(idx, prevTail)
        totalAnchors += chunk.anchors.size
        if (!chunk.reachability.isReachable) allReachable = false
        prevTail = chunk.anchors.lastOrNull()
    }

    return EngineSelfCheck(
        ready = true,
        energyDriftPercent = maxDrift,
        maxTensionSampleN = world.peakTensionN,
        seedAnchorCount = totalAnchors,
        allChunksReachable = allReachable,
    )
}
