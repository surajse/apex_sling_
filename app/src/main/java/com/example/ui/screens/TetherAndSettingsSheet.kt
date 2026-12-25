package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PlayerProgress
import com.example.data.SpeedUnit
import com.example.data.TetherUnlockRules
import com.example.data.VisualTheme
import com.example.physics.TetherMaterial
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DawnSurface
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StarlightText
import java.util.Locale

/**
 * Compact Tether Material selector + Theme / Speed Unit / Accessibility settings bottom sheet.
 * Every interactive chip, row, button, and toggle enforces >= 48dp touch targets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TetherAndSettingsSheet(
    progress: PlayerProgress,
    physicsVisionEnabled: Boolean,
    onSelectMaterial: (TetherMaterial) -> Unit,
    onSelectTheme: (VisualTheme) -> Unit,
    onSelectSpeedUnit: (SpeedUnit) -> Unit,
    onToggleAudio: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleReducedMotion: (Boolean) -> Unit,
    onTogglePhysicsVision: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF151B2A),
        contentColor = StarlightText,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "TETHERS & SETTINGS",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = StarlightText,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                        ),
                    )
                    Text(
                        text = "Skill-unlocked physics gear • Offline saved",
                        style = MaterialTheme.typography.bodySmall.copy(color = MutedSlateText),
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close settings",
                        tint = StarlightText,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Career Stats mini strip (tnum)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(DawnSurface)
                    .padding(vertical = 10.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                CareerStat("BEST", String.format(Locale.US, "%.0f m", progress.personalBestM), CyanAccent)
                CareerStat("PEAK", progress.speedUnit.format(progress.peakSpeedMps), EmeraldSafe)
                CareerStat("MAX G", String.format(Locale.US, "%.1f G", progress.maxGForceSurvived), SolarAmber)
                CareerStat("RUNS", "${progress.totalRuns}", StarlightText)
            }

            // 4 Skill-Unlocked Tether Materials
            SectionLabel("TETHER MATERIAL")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TetherMaterial.entries.forEach { mat ->
                    val unlocked = mat in progress.unlockedMaterials
                    val selected = mat == progress.selectedMaterial
                    TetherMaterialCard(
                        material = mat,
                        progress = progress,
                        unlocked = unlocked,
                        selected = selected,
                        onClick = { if (unlocked) onSelectMaterial(mat) },
                    )
                }
            }

            HorizontalDivider(color = Color(0x22FFFFFF))

            // Visual Theme Selector
            SectionLabel("VISUAL THEME")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VisualTheme.entries.forEach { theme ->
                    SelectablePill(
                        label = theme.displayName,
                        selected = progress.visualTheme == theme,
                        onClick = { onSelectTheme(theme) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_chip_${theme.name.lowercase(Locale.US)}"),
                    )
                }
            }

            // Speed Unit Selector
            SectionLabel("SPEED DISPLAY UNIT")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SpeedUnit.entries.forEach { unit ->
                    SelectablePill(
                        label = unit.label,
                        selected = progress.speedUnit == unit,
                        onClick = { onSelectSpeedUnit(unit) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("unit_chip_${unit.name.lowercase(Locale.US)}"),
                    )
                }
            }

            HorizontalDivider(color = Color(0x22FFFFFF))

            // Audio, Haptics, Reduced Motion & Physics Vision toggles
            SectionLabel("AUDIO & ACCESSIBILITY")
            SettingSwitchRow(
                title = "Procedural Audio",
                subtitle = "Tension pitch creak & v² wind (ducks Spotify)",
                checked = progress.audioEnabled,
                onCheckedChange = onToggleAudio,
                testTag = "toggle_audio",
            )
            SettingSwitchRow(
                title = "Haptic Feedback",
                subtitle = "Crisp latch ticks & redline pulse",
                checked = progress.hapticsEnabled,
                onCheckedChange = onToggleHaptics,
                testTag = "toggle_haptics",
            )
            SettingSwitchRow(
                title = "Reduced Motion",
                subtitle = "Disables screen shake & impact flashes",
                checked = progress.reducedMotion,
                onCheckedChange = onToggleReducedMotion,
                testTag = "toggle_reduced_motion",
            )
            SettingSwitchRow(
                title = "Physics Vision HUD",
                subtitle = "Always free force vectors & KE | PE bar",
                checked = physicsVisionEnabled,
                onCheckedChange = { onTogglePhysicsVision() },
                testTag = "toggle_physics_vision_sheet",
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            color = CyanAccent,
            letterSpacing = 1.6.sp,
            fontWeight = FontWeight.Bold,
        ),
    )
}

@Composable
private fun CareerStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = MutedSlateText, fontSize = 9.sp),
        )
        Text(
            text = value,
            style = TextStyle(
                color = color,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}

@Composable
private fun TetherMaterialCard(
    material: TetherMaterial,
    progress: PlayerProgress,
    unlocked: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bars = TetherUnlockRules.statBars(material)
    val borderColor = when {
        selected -> CyanAccent
        unlocked -> Color(0x28FFFFFF)
        else -> Color(0x16FFFFFF)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color(0xFF1D2D44) else DawnSurface.copy(alpha = if (unlocked) 0.95f else 0.55f))
            .border(width = if (selected) 1.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(14.dp))
            .clickable(enabled = unlocked, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("tether_card_${material.name.lowercase(Locale.US)}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = material.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = if (unlocked) StarlightText else MutedSlateText,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    text = if (unlocked) {
                        if (material.neverSnaps) "Elastic Hooke's Law • Never snaps" else String.format(Locale.US, "Tmax %.0f N • %.2fx whip", material.maxTensionNewtons, material.whipFactor)
                    } else {
                        TetherUnlockRules.unlockRequirementLabel(material, progress)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (unlocked) EmeraldSafe else SolarAmber,
                        fontSize = 11.sp,
                    ),
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Equipped",
                    tint = CyanAccent,
                    modifier = Modifier.size(22.dp),
                )
            } else if (!unlocked) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Locked",
                    tint = MutedSlateText,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // 3 clear visual stat bars: Grip, Elasticity, Whip Speed
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatMiniBar("GRIP", bars.gripStrength, CyanAccent, Modifier.weight(1f))
            StatMiniBar("ELASTIC", bars.elasticity, EmeraldSafe, Modifier.weight(1f))
            StatMiniBar("WHIP", bars.whipSpeed, SolarAmber, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatMiniBar(label: String, value: Float, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = MutedSlateText,
                fontSize = 9.sp,
                letterSpacing = 0.6.sp,
            ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0x33FFFFFF)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(value.coerceIn(0.04f, 1f))
                    .fillMaxHeight()
                    .background(color),
            )
        }
    }
}

@Composable
private fun SelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) CyanAccent.copy(alpha = 0.22f) else DawnSurface)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) CyanAccent else Color(0x22FFFFFF),
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = if (selected) CyanAccent else StarlightText,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = StarlightText,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(color = MutedSlateText),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF0B1120),
                checkedTrackColor = CyanAccent,
            ),
        )
    }
}
