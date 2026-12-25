package com.example

import com.example.data.PlayerProgress
import com.example.data.SpeedUnit
import com.example.data.TetherUnlockRules
import com.example.physics.TetherMaterial
import com.example.world.BiomePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Unit tests for Sprint 3 tether unlock rules, SI-to-display unit conversion, and theme palettes.
 */
class Sprint3ProgressionUnitTest {

    @Test
    fun tetherUnlockProgressionTest() {
        var progress = PlayerProgress()
        assertEquals(setOf(TetherMaterial.NYLON), progress.unlockedMaterials)

        // Run 1: 320m, 6.2G BUT snapped -> Kevlar must NOT unlock! Graphene count -> 1/3
        val r1 = TetherUnlockRules.evaluateRunAndUnlocks(
            current = progress,
            runDistanceM = 320f,
            runPeakSpeedMps = 30f,
            runMaxGForce = 6.2f,
            didSnap = true,
        )
        progress = r1.updatedProgress
        assertFalse("Kevlar must not unlock when rope snapped", TetherMaterial.KEVLAR in progress.unlockedMaterials)
        assertFalse("Bungee must not unlock under 500m", TetherMaterial.BUNGEE in progress.unlockedMaterials)
        assertEquals(1, progress.qualifying300mRuns)

        // Run 2: 515m, 5.7G survived without snapping -> BOTH Bungee and Kevlar unlock! Graphene -> 2/3
        val r2 = TetherUnlockRules.evaluateRunAndUnlocks(
            current = progress,
            runDistanceM = 515f,
            runPeakSpeedMps = 42f,
            runMaxGForce = 5.7f,
            didSnap = false,
        )
        progress = r2.updatedProgress
        assertTrue(TetherMaterial.BUNGEE in progress.unlockedMaterials)
        assertTrue(TetherMaterial.KEVLAR in progress.unlockedMaterials)
        assertTrue(r2.newlyUnlocked.containsAll(listOf(TetherMaterial.BUNGEE, TetherMaterial.KEVLAR)))
        assertEquals(2, progress.qualifying300mRuns)

        // Run 3: 300m exact -> Graphene unlocks!
        val r3 = TetherUnlockRules.evaluateRunAndUnlocks(
            current = progress,
            runDistanceM = 300f,
            runPeakSpeedMps = 28f,
            runMaxGForce = 3.2f,
            didSnap = false,
        )
        progress = r3.updatedProgress
        assertEquals(
            setOf(TetherMaterial.NYLON, TetherMaterial.BUNGEE, TetherMaterial.KEVLAR, TetherMaterial.GRAPHENE),
            progress.unlockedMaterials,
        )
        assertEquals(listOf(TetherMaterial.GRAPHENE), r3.newlyUnlocked)

        // Run 4: repeat should NOT re-report already unlocked materials
        val r4 = TetherUnlockRules.evaluateRunAndUnlocks(
            current = progress,
            runDistanceM = 600f,
            runPeakSpeedMps = 44f,
            runMaxGForce = 6.0f,
            didSnap = false,
        )
        assertTrue("Re-running after unlock must report empty newlyUnlocked", r4.newlyUnlocked.isEmpty())
        assertEquals(4, r4.updatedProgress.totalRuns)

        println("METRIC tetherUnlockProgressionTest: all4Unlocked=true, snapBlockedKevlar=true, runs=4")
    }

    @Test
    fun siToDisplaySpeedUnitConversionTest() {
        val mps = 10f
        assertTrue(abs(SpeedUnit.MPS.convertFromMps(mps) - 10f) < 1e-4f)
        assertTrue(abs(SpeedUnit.KMH.convertFromMps(mps) - 36f) < 1e-4f)
        assertTrue(abs(SpeedUnit.MPH.convertFromMps(mps) - 22.369364f) < 1e-3f)

        assertEquals("10.0 m/s", SpeedUnit.MPS.format(mps))
        assertEquals("36.0 km/h", SpeedUnit.KMH.format(mps))
        assertEquals("22.4 mph", SpeedUnit.MPH.format(mps))

        println("METRIC siToDisplaySpeedUnitConversionTest: 10m/s -> 36.0 km/h / 22.4 mph")
    }

    @Test
    fun themeAndStatBarBoundsTest() {
        assertEquals(0xFF000000L, BiomePalette.VOID_OLED.skyTopArgb)
        assertTrue(BiomePalette.HIGH_CONTRAST_DAYLIGHT.skyTopArgb != BiomePalette.VOID_OLED.skyTopArgb)
        for (mat in TetherMaterial.entries) {
            val bars = TetherUnlockRules.statBars(mat)
            assertTrue(bars.gripStrength in 0f..1f)
            assertTrue(bars.elasticity in 0f..1f)
            assertTrue(bars.whipSpeed in 0f..1f)
        }
        println("METRIC themeAndStatBarBoundsTest: oled=#000000, materialsChecked=4")
    }
}
