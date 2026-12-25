package com.example.world

import kotlin.random.Random

/**
 * Deterministic 64-bit FNV-1a string hash -> kotlin.random.Random.
 * Guarantees identical levels across all Android/ARM devices for custom seed codes
 * (e.g. "SLING-7K4M", "ROHIT", "PI-314") and daily UTC date strings ("2026-12-24").
 * Pure Kotlin: zero Android or Compose imports.
 */
object SeededRng {
    private const val FNV_OFFSET_BASIS = -3750763034362895579L // 0xcbf29ce484222325L
    private const val FNV_PRIME = 1099511628211L               // 0x100000001b3L

    fun hashSeed(seedText: String): Long {
        val normalized = seedText.trim().uppercase()
        var hash = FNV_OFFSET_BASIS
        for (i in normalized.indices) {
            hash = hash xor normalized[i].code.toLong()
            hash *= FNV_PRIME
        }
        return hash
    }

    fun fromCode(seedText: String): Random = Random(hashSeed(seedText))

    fun dailySeedCode(utcDateIso: String): String = "DAILY-${utcDateIso.trim()}"

    fun chunkSeed(worldSeed: Long, chunkIndex: Int): Long {
        var h = worldSeed xor (chunkIndex.toLong() * -7046029254386353131L)
        h = (h xor (h ushr 30)) * -4658895280553007687L
        h = (h xor (h ushr 27)) * -7723592293110705685L
        return h xor (h ushr 31)
    }

    fun forChunk(worldSeed: Long, chunkIndex: Int): Random = Random(chunkSeed(worldSeed, chunkIndex))
}
