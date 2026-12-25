package com.example.ui.render

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.physics.PhysicsWorld
import com.example.state.RunTelemetry
import com.example.ui.theme.CoralHazard
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StarlightText
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

// Pre-allocated vector colors (no allocations inside Canvas draw lambda)
private val VecColorVelocity = Color(0xFF34D399) // Emerald v
private val VecColorTension = Color(0xFF38BDF8)  // Cyan T
private val VecColorGravity = Color(0xFFFBBF24)  // Amber Fg
private val VecColorDrag = Color(0xFFFB7185)     // Coral Fd
private val VectorHaloAlpha = 0.24f

/**
 * Draws compact, logarithmically scaled live force vectors (Fg, T, v, Fd) directly on the runner.
 * Guaranteed zero heap allocations per frame (uses inline Offset/Color value classes only).
 */
fun DrawScope.drawPhysicsVectors(
    world: PhysicsWorld,
    originX: Float,
    originY: Float,
    maxArrowPx: Float,
) {
    // Velocity vector (m/s -> log scaled)
    drawLogArrow(
        ox = originX,
        oy = originY,
        vx = world.body.velocity.x,
        vy = -world.body.velocity.y, // Flip physics +Y up to screen +Y down
        scaleDivisor = 6f,
        maxLenPx = maxArrowPx,
        color = VecColorVelocity,
    )
    // Gravity force (N -> log scaled)
    drawLogArrow(
        ox = originX,
        oy = originY,
        vx = world.lastGravityForce.x,
        vy = -world.lastGravityForce.y,
        scaleDivisor = 220f,
        maxLenPx = maxArrowPx * 0.85f,
        color = VecColorGravity,
    )
    // Tether tension force (N -> log scaled)
    drawLogArrow(
        ox = originX,
        oy = originY,
        vx = world.lastTensionForce.x,
        vy = -world.lastTensionForce.y,
        scaleDivisor = 220f,
        maxLenPx = maxArrowPx,
        color = VecColorTension,
    )
    // Quadratic aerodynamic drag (N -> log scaled)
    drawLogArrow(
        ox = originX,
        oy = originY,
        vx = world.lastDragForce.x,
        vy = -world.lastDragForce.y,
        scaleDivisor = 120f,
        maxLenPx = maxArrowPx * 0.78f,
        color = VecColorDrag,
    )
}

private fun DrawScope.drawLogArrow(
    ox: Float,
    oy: Float,
    vx: Float,
    vy: Float,
    scaleDivisor: Float,
    maxLenPx: Float,
    color: Color,
) {
    val magSq = vx * vx + vy * vy
    if (magSq < 1e-4f) return
    val mag = sqrt(magSq)
    // Logarithmic scaling keeps both gentle swings and 50 m/s dives readable without covering anchors
    val normLen = (ln(1f + mag / scaleDivisor) / ln(1f + 12f)).coerceIn(0.14f, 1f)
    val lenPx = normLen * maxLenPx
    if (lenPx < 10f) return

    val ux = vx / mag
    val uy = vy / mag
    val ex = ox + ux * lenPx
    val ey = oy + uy * lenPx

    // Cheap 2-layer glow stroke (no BlurMaskFilter)
    drawLine(
        color = color.copy(alpha = VectorHaloAlpha),
        start = Offset(ox, oy),
        end = Offset(ex, ey),
        strokeWidth = 7.5f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(ox, oy),
        end = Offset(ex, ey),
        strokeWidth = 2.6f,
        cap = StrokeCap.Round,
    )

    val angle = atan2(uy, ux)
    val headLen = 11f
    val spread = 0.50f
    drawLine(
        color = color,
        start = Offset(ex, ey),
        end = Offset(ex - cos(angle - spread) * headLen, ey - sin(angle - spread) * headLen),
        strokeWidth = 2.4f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(ex, ey),
        end = Offset(ex - cos(angle + spread) * headLen, ey - sin(angle + spread) * headLen),
        strokeWidth = 2.4f,
        cap = StrokeCap.Round,
    )
}

/**
 * Compact free Physics Vision telemetry overlay: KE | PE conservation bar + tabular numerals.
 */
@Composable
fun PhysicsVisionHudPanel(
    telemetry: RunTelemetry,
    modifier: Modifier = Modifier,
    speedUnit: com.example.data.SpeedUnit = com.example.data.SpeedUnit.MPS,
) {
    val totalE = telemetry.totalEnergyJ.coerceAtLeast(1f)
    val keFraction = (telemetry.kineticEnergyJ / totalE).coerceIn(0f, 1f)
    val tensionColor = when {
        telemetry.tensionRatio >= 0.85f -> CoralHazard
        telemetry.tensionRatio >= 0.60f -> SolarAmber
        else -> CyanAccent
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xB80E1420))
            .border(1.dp, CyanAccent.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Empirical telemetry strip (tabular numerals prevent horizontal jitter at 120 FPS)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MetricCell("FPS", "${telemetry.fps}", EmeraldSafe)
            MetricCell("FRAME", String.format(Locale.US, "%.1fms", telemetry.frameTimeMs), StarlightText)
            MetricCell(speedUnit.label.uppercase(Locale.US), speedUnit.formatCompact(telemetry.speedMps), EmeraldSafe)
            MetricCell("TENSION", String.format(Locale.US, "%.0fN", telemetry.tensionNewtons), tensionColor)
            MetricCell("G-FORCE", String.format(Locale.US, "%.1fG", telemetry.currentGForce), SolarAmber)
        }

        // KE | PE Energy conservation dual bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "KE",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = CyanAccent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                ),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(SolarAmber.copy(alpha = 0.72f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(keFraction)
                        .fillMaxHeight()
                        .background(CyanAccent),
                )
            }
            Text(
                text = "PE",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = SolarAmber,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                ),
            )
            Text(
                text = String.format(Locale.US, "%.0fJ", telemetry.totalEnergyJ),
                style = TextStyle(
                    color = MutedSlateText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
            )
        }

        // Vector color legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VectorLegendDot("v", VecColorVelocity)
            VectorLegendDot("T", VecColorTension)
            VectorLegendDot("Fg", VecColorGravity)
            VectorLegendDot("Fd", VecColorDrag)
            Text(
                text = if (telemetry.isTucked) "TUCK -55% A" else if (telemetry.isReeling) "REEL L=mrv" else telemetry.activeBiomeName,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (telemetry.isTucked || telemetry.isReeling) CyanAccent else MutedSlateText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}

@Composable
private fun MetricCell(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = MutedSlateText,
                fontSize = 9.sp,
                letterSpacing = 0.6.sp,
            ),
        )
        Text(
            text = value,
            style = TextStyle(
                color = valueColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}

@Composable
private fun VectorLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .width(7.dp)
                .height(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = TextStyle(
                color = StarlightText.copy(alpha = 0.85f),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            ),
        )
    }
}
