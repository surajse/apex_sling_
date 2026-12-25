package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.physics.TetherMaterial
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.apexSlingDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "apex_sling_prefs"
)

enum class VisualTheme(val displayName: String) {
    BIOMES("Biomes"),
    VOID_OLED("Void OLED"),
    DAYLIGHT("Daylight"),
}

enum class SpeedUnit(val label: String, val suffix: String, private val multiplier: Float) {
    MPS("m/s", "m/s", 1f),
    KMH("km/h", "km/h", 3.6f),
    MPH("mph", "mph", 2.2369363f);

    fun convertFromMps(speedMps: Float): Float = speedMps * multiplier

    fun format(speedMps: Float, decimals: Int = 1): String {
        val converted = convertFromMps(speedMps)
        return String.format(Locale.US, "%.${decimals}f %s", converted, suffix)
    }

    fun formatCompact(speedMps: Float): String {
        val converted = convertFromMps(speedMps)
        return String.format(Locale.US, "%.1f", converted)
    }
}

data class TetherStatBars(
    val gripStrength: Float,
    val elasticity: Float,
    val whipSpeed: Float,
)

data class PlayerProgress(
    val personalBestM: Float = 0f,
    val peakSpeedMps: Float = 0f,
    val maxGForceSurvived: Float = 0f,
    val totalRuns: Int = 0,
    val qualifying300mRuns: Int = 0,
    val unlockedMaterials: Set<TetherMaterial> = setOf(TetherMaterial.NYLON),
    val selectedMaterial: TetherMaterial = TetherMaterial.NYLON,
    val visualTheme: VisualTheme = VisualTheme.BIOMES,
    val speedUnit: SpeedUnit = SpeedUnit.MPS,
    val audioEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
)

data class UnlockEvaluationResult(
    val updatedProgress: PlayerProgress,
    val newlyUnlocked: List<TetherMaterial>,
)

/**
 * Pure deterministic unlock & stat-bar rules (zero pay-to-win).
 */
object TetherUnlockRules {
    const val BUNGEE_UNLOCK_DISTANCE_M = 500f
    const val KEVLAR_UNLOCK_G_FORCE = 5.5f
    const val GRAPHENE_UNLOCK_RUNS_AT_300M = 3
    const val GRAPHENE_QUALIFYING_DISTANCE_M = 300f

    fun unlockRequirementLabel(material: TetherMaterial, progress: PlayerProgress): String {
        return when (material) {
            TetherMaterial.NYLON -> "Default"
            TetherMaterial.BUNGEE -> "Reach 500 m (best ${progress.personalBestM.toInt()} m)"
            TetherMaterial.KEVLAR -> "Survive 5.5 G un-snapped (best ${String.format(Locale.US, "%.1f", progress.maxGForceSurvived)} G)"
            TetherMaterial.GRAPHENE -> "Complete 3 runs ≥ 300 m (${progress.qualifying300mRuns}/3)"
        }
    }

    fun statBars(material: TetherMaterial): TetherStatBars {
        return when (material) {
            TetherMaterial.NYLON -> TetherStatBars(gripStrength = 0.65f, elasticity = 0.25f, whipSpeed = 0.58f)
            TetherMaterial.BUNGEE -> TetherStatBars(gripStrength = 1.00f, elasticity = 1.00f, whipSpeed = 0.35f)
            TetherMaterial.KEVLAR -> TetherStatBars(gripStrength = 0.92f, elasticity = 0.08f, whipSpeed = 0.74f)
            TetherMaterial.GRAPHENE -> TetherStatBars(gripStrength = 0.48f, elasticity = 0.05f, whipSpeed = 1.00f)
        }
    }

    fun evaluateRunAndUnlocks(
        current: PlayerProgress,
        runDistanceM: Float,
        runPeakSpeedMps: Float,
        runMaxGForce: Float,
        didSnap: Boolean,
        isDailySeedRun: Boolean = false,
    ): UnlockEvaluationResult {
        val safeDist = runDistanceM.coerceAtLeast(0f)
        val safeSpeed = runPeakSpeedMps.coerceAtLeast(0f)
        val safeG = runMaxGForce.coerceAtLeast(0f)

        val newBestM = maxOf(current.personalBestM, safeDist)
        val newPeakSpeed = maxOf(current.peakSpeedMps, safeSpeed)
        val newMaxG = if (!didSnap) maxOf(current.maxGForceSurvived, safeG) else current.maxGForceSurvived
        val newQualifying = current.qualifying300mRuns +
            if (safeDist >= GRAPHENE_QUALIFYING_DISTANCE_M || isDailySeedRun) 1 else 0

        val updatedUnlocked = current.unlockedMaterials.toMutableSet()
        updatedUnlocked.add(TetherMaterial.NYLON)
        val newlyUnlocked = ArrayList<TetherMaterial>(3)

        if (newBestM >= BUNGEE_UNLOCK_DISTANCE_M && updatedUnlocked.add(TetherMaterial.BUNGEE)) {
            newlyUnlocked.add(TetherMaterial.BUNGEE)
        }
        if (newMaxG >= KEVLAR_UNLOCK_G_FORCE && updatedUnlocked.add(TetherMaterial.KEVLAR)) {
            newlyUnlocked.add(TetherMaterial.KEVLAR)
        }
        if (newQualifying >= GRAPHENE_UNLOCK_RUNS_AT_300M && updatedUnlocked.add(TetherMaterial.GRAPHENE)) {
            newlyUnlocked.add(TetherMaterial.GRAPHENE)
        }

        val updated = current.copy(
            personalBestM = newBestM,
            peakSpeedMps = newPeakSpeed,
            maxGForceSurvived = newMaxG,
            totalRuns = current.totalRuns + 1,
            qualifying300mRuns = newQualifying,
            unlockedMaterials = updatedUnlocked,
        )
        return UnlockEvaluationResult(updated, newlyUnlocked)
    }
}

/**
 * Offline-first Jetpack DataStore persistence for high scores, unlocks, themes, and accessibility settings.
 */
class LocalPreferencesRepository(private val context: Context) {
    private object Keys {
        val PERSONAL_BEST_M = floatPreferencesKey("personal_best_m")
        val PEAK_SPEED_MPS = floatPreferencesKey("peak_speed_mps")
        val MAX_G_SURVIVED = floatPreferencesKey("max_g_survived")
        val TOTAL_RUNS = intPreferencesKey("total_runs")
        val QUALIFYING_300M_RUNS = intPreferencesKey("qualifying_300m_runs")
        val UNLOCKED_MATERIALS = stringSetPreferencesKey("unlocked_materials")
        val SELECTED_MATERIAL = stringPreferencesKey("selected_material")
        val VISUAL_THEME = stringPreferencesKey("visual_theme")
        val SPEED_UNIT = stringPreferencesKey("speed_unit")
        val AUDIO_ENABLED = booleanPreferencesKey("audio_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
    }

    val progressFlow: Flow<PlayerProgress> = context.apexSlingDataStore.data.map { prefs ->
        val rawUnlocked = prefs[Keys.UNLOCKED_MATERIALS]
        val unlockedSet = rawUnlocked
            ?.mapNotNull { name -> runCatching { TetherMaterial.valueOf(name) }.getOrNull() }
            ?.toMutableSet()
            ?.apply { add(TetherMaterial.NYLON) }
            ?: setOf(TetherMaterial.NYLON)

        val selected = prefs[Keys.SELECTED_MATERIAL]
            ?.let { runCatching { TetherMaterial.valueOf(it) }.getOrNull() }
            ?.takeIf { it in unlockedSet }
            ?: TetherMaterial.NYLON

        val theme = prefs[Keys.VISUAL_THEME]
            ?.let { runCatching { VisualTheme.valueOf(it) }.getOrNull() }
            ?: VisualTheme.BIOMES

        val speedUnit = prefs[Keys.SPEED_UNIT]
            ?.let { runCatching { SpeedUnit.valueOf(it) }.getOrNull() }
            ?: SpeedUnit.MPS

        PlayerProgress(
            personalBestM = prefs[Keys.PERSONAL_BEST_M] ?: 0f,
            peakSpeedMps = prefs[Keys.PEAK_SPEED_MPS] ?: 0f,
            maxGForceSurvived = prefs[Keys.MAX_G_SURVIVED] ?: 0f,
            totalRuns = prefs[Keys.TOTAL_RUNS] ?: 0,
            qualifying300mRuns = prefs[Keys.QUALIFYING_300M_RUNS] ?: 0,
            unlockedMaterials = unlockedSet,
            selectedMaterial = selected,
            visualTheme = theme,
            speedUnit = speedUnit,
            audioEnabled = prefs[Keys.AUDIO_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
        )
    }

    suspend fun saveProgress(progress: PlayerProgress) {
        context.apexSlingDataStore.edit { prefs ->
            prefs[Keys.PERSONAL_BEST_M] = progress.personalBestM
            prefs[Keys.PEAK_SPEED_MPS] = progress.peakSpeedMps
            prefs[Keys.MAX_G_SURVIVED] = progress.maxGForceSurvived
            prefs[Keys.TOTAL_RUNS] = progress.totalRuns
            prefs[Keys.QUALIFYING_300M_RUNS] = progress.qualifying300mRuns
            prefs[Keys.UNLOCKED_MATERIALS] = progress.unlockedMaterials.map { it.name }.toSet()
            prefs[Keys.SELECTED_MATERIAL] = progress.selectedMaterial.name
            prefs[Keys.VISUAL_THEME] = progress.visualTheme.name
            prefs[Keys.SPEED_UNIT] = progress.speedUnit.name
            prefs[Keys.AUDIO_ENABLED] = progress.audioEnabled
            prefs[Keys.HAPTICS_ENABLED] = progress.hapticsEnabled
            prefs[Keys.REDUCED_MOTION] = progress.reducedMotion
        }
    }

    suspend fun setSelectedMaterial(material: TetherMaterial) {
        context.apexSlingDataStore.edit { prefs ->
            prefs[Keys.SELECTED_MATERIAL] = material.name
        }
    }

    suspend fun setVisualTheme(theme: VisualTheme) {
        context.apexSlingDataStore.edit { prefs ->
            prefs[Keys.VISUAL_THEME] = theme.name
        }
    }

    suspend fun setSpeedUnit(unit: SpeedUnit) {
        context.apexSlingDataStore.edit { prefs ->
            prefs[Keys.SPEED_UNIT] = unit.name
        }
    }

    suspend fun setAudioEnabled(enabled: Boolean) {
        context.apexSlingDataStore.edit { prefs ->
            prefs[Keys.AUDIO_ENABLED] = enabled
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.apexSlingDataStore.edit { prefs ->
            prefs[Keys.HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.apexSlingDataStore.edit { prefs ->
            prefs[Keys.REDUCED_MOTION] = enabled
        }
    }
}
