package com.example.world

/**
 * Pure-Kotlin ARGB palette definitions for Apex Sling's 4 atmospheric biomes + OLED/Daylight themes.
 * Zero Android/Compose imports; ui/render converts Long ARGB values to Compose Color once outside draw loops.
 */
data class BiomeSpec(
    val id: String,
    val name: String,
    val startDistanceM: Float,
    val skyTopArgb: Long,
    val skyBottomArgb: Long,
    val accentArgb: Long,
    val hazardArgb: Long,
    val hasMonsoonRain: Boolean = false,
    val hasRisingEmbers: Boolean = false,
    val hasWarpStars: Boolean = false,
)

data class InterpolatedPalette(
    val skyTopArgb: Long,
    val skyBottomArgb: Long,
    val accentArgb: Long,
    val hazardArgb: Long,
    val activeBiome: BiomeSpec,
    val nextBiome: BiomeSpec,
    val blendFactor: Float,
)

object BiomePalette {
    val DAWN_CANYON = BiomeSpec(
        id = "dawn_canyon",
        name = "Dawn Canyon",
        startDistanceM = 0f,
        skyTopArgb = 0xFF141926L,
        skyBottomArgb = 0xFF2B2233L,
        accentArgb = 0xFF38BDF8L,
        hazardArgb = 0xFFFB7185L,
    )

    val NEON_MONSOON = BiomeSpec(
        id = "neon_monsoon",
        name = "Neon Monsoon",
        startDistanceM = 500f,
        skyTopArgb = 0xFF090D16L,
        skyBottomArgb = 0xFF13233AL,
        accentArgb = 0xFF22D3EEL,
        hazardArgb = 0xFFF43F5EL,
        hasMonsoonRain = true,
    )

    val SOLAR_ZENITH = BiomeSpec(
        id = "solar_zenith",
        name = "Solar Zenith",
        startDistanceM = 1000f,
        skyTopArgb = 0xFF1C1310L,
        skyBottomArgb = 0xFF3B1E14L,
        accentArgb = 0xFFFBBF24L,
        hazardArgb = 0xFFEF4444L,
        hasRisingEmbers = true,
    )

    val STRATOSPHERE = BiomeSpec(
        id = "stratosphere",
        name = "Stratosphere",
        startDistanceM = 1500f,
        skyTopArgb = 0xFF05050AL,
        skyBottomArgb = 0xFF120E24L,
        accentArgb = 0xFFA78BFAL,
        hazardArgb = 0xFFF97316L,
        hasWarpStars = true,
    )

    val VOID_OLED = BiomeSpec(
        id = "void_oled",
        name = "Void OLED",
        startDistanceM = 0f,
        skyTopArgb = 0xFF000000L,
        skyBottomArgb = 0xFF05070BL,
        accentArgb = 0xFF38BDF8L,
        hazardArgb = 0xFFFB7185L,
    )

    val HIGH_CONTRAST_DAYLIGHT = BiomeSpec(
        id = "daylight",
        name = "Daylight",
        startDistanceM = 0f,
        skyTopArgb = 0xFFF1F5F9L,
        skyBottomArgb = 0xFFE2E8F0L,
        accentArgb = 0xFF0284C7L,
        hazardArgb = 0xFFDC2626L,
    )

    val BIOMES: List<BiomeSpec> = listOf(DAWN_CANYON, NEON_MONSOON, SOLAR_ZENITH, STRATOSPHERE)

    fun sampleAtDistance(distanceM: Float, transitionWidthM: Float = 100f): InterpolatedPalette {
        val d = distanceM.coerceAtLeast(0f)
        val currentIdx = when {
            d < 500f -> 0
            d < 1000f -> 1
            d < 1500f -> 2
            else -> 3
        }
        val current = BIOMES[currentIdx]
        val next = BIOMES[(currentIdx + 1).coerceAtMost(BIOMES.lastIndex)]
        if (currentIdx == BIOMES.lastIndex) {
            return InterpolatedPalette(current.skyTopArgb, current.skyBottomArgb, current.accentArgb, current.hazardArgb, current, current, 0f)
        }
        val border = next.startDistanceM
        val blendStart = border - transitionWidthM
        val t = if (d <= blendStart) 0f else ((d - blendStart) / transitionWidthM).coerceIn(0f, 1f)
        return InterpolatedPalette(
            skyTopArgb = lerpArgb(current.skyTopArgb, next.skyTopArgb, t),
            skyBottomArgb = lerpArgb(current.skyBottomArgb, next.skyBottomArgb, t),
            accentArgb = lerpArgb(current.accentArgb, next.accentArgb, t),
            hazardArgb = lerpArgb(current.hazardArgb, next.hazardArgb, t),
            activeBiome = current,
            nextBiome = next,
            blendFactor = t,
        )
    }

    fun lerpArgb(a: Long, b: Long, t: Float): Long {
        val f = t.coerceIn(0f, 1f)
        val aa = ((a shr 24) and 0xFF).toFloat()
        val ar = ((a shr 16) and 0xFF).toFloat()
        val ag = ((a shr 8) and 0xFF).toFloat()
        val ab = (a and 0xFF).toFloat()

        val ba = ((b shr 24) and 0xFF).toFloat()
        val br = ((b shr 16) and 0xFF).toFloat()
        val bg = ((b shr 8) and 0xFF).toFloat()
        val bb = (b and 0xFF).toFloat()

        val oa = (aa + (ba - aa) * f).toLong().coerceIn(0, 255)
        val or = (ar + (br - ar) * f).toLong().coerceIn(0, 255)
        val og = (ag + (bg - ag) * f).toLong().coerceIn(0, 255)
        val ob = (ab + (bb - ab) * f).toLong().coerceIn(0, 255)

        return (oa shl 24) or (or shl 16) or (og shl 8) or ob
    }
}
