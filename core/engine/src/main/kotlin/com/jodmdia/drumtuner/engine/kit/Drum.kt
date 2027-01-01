package com.jodmdia.drumtuner.engine.kit

import kotlin.math.pow

enum class DrumType { KICK, FLOOR_TOM, RACK_TOM, SNARE }

enum class Head { BATTER, RESONANT }

/** Where the stick lands. Centre hits excite the fundamental, hits near a lug the edge modes. */
enum class Strike { CENTER, EDGE }

data class SearchRange(val lowHz: Double, val highHz: Double) {
    init {
        require(lowHz > 0 && highHz > lowHz)
    }
}

/**
 * Typical drum pitch for a size, in Hz. These are smooth curves through commonly published tuning
 * ranges and only serve as starting points and as the centre of the search range.
 */
fun typicalPitchHz(type: DrumType, diameterInches: Double): Double = when (type) {
    DrumType.KICK -> 42.0 * (22.0 / diameterInches).pow(1.0)
    DrumType.SNARE -> 195.0 * (14.0 / diameterInches).pow(1.0)
    DrumType.FLOOR_TOM, DrumType.RACK_TOM -> 185.0 * (8.0 / diameterInches).pow(1.4)
}

/** The part of the spectrum searched for the drum's pitch. The user can override it. */
fun defaultRange(type: DrumType, diameterInches: Double, strike: Strike): SearchRange {
    val pitch = typicalPitchHz(type, diameterInches)
    return when (strike) {
        Strike.CENTER -> when (type) {
            DrumType.KICK -> SearchRange(30.0, 130.0)
            DrumType.SNARE -> SearchRange(100.0, 450.0)
            else -> SearchRange((pitch * 0.5).coerceIn(38.0, 90.0), (pitch * 2.3).coerceIn(150.0, 450.0))
        }
        Strike.EDGE -> when (type) {
            DrumType.KICK -> SearchRange(35.0, 220.0)
            DrumType.SNARE -> SearchRange(150.0, 700.0)
            else -> SearchRange((pitch * 0.8).coerceIn(45.0, 140.0), (pitch * 3.6).coerceIn(220.0, 700.0))
        }
    }
}

val LUG_COUNTS = listOf(4, 5, 6, 8, 10, 12)

fun typicalLugCount(type: DrumType, diameterInches: Double): Int = when (type) {
    DrumType.KICK -> if (diameterInches >= 20) 8 else 6
    DrumType.SNARE -> if (diameterInches >= 13) 10 else 6
    DrumType.FLOOR_TOM -> if (diameterInches >= 16) 8 else 6
    DrumType.RACK_TOM -> if (diameterInches >= 12) 6 else 5
}

fun diameterChoices(type: DrumType): List<Int> = when (type) {
    DrumType.KICK -> listOf(16, 18, 20, 22, 24, 26)
    DrumType.FLOOR_TOM -> listOf(13, 14, 15, 16, 18)
    DrumType.RACK_TOM -> listOf(6, 8, 10, 12, 13, 14, 15)
    DrumType.SNARE -> listOf(10, 12, 13, 14, 15)
}
