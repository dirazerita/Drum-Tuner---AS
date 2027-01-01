package com.jodmdia.drumtuner.engine.note

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

const val DEFAULT_A4 = 440.0
val A4_RANGE = 430..450

/** An equal-tempered note. [midi] 69 is A4. */
@JvmInline
value class Note(val midi: Int) {
    /** 0 = C … 11 = B. */
    val pitchClass: Int get() = Math.floorMod(midi, 12)

    /** Scientific octave: A4 is in octave 4. */
    val octave: Int get() = Math.floorDiv(midi, 12) - 1

    fun frequency(a4: Double = DEFAULT_A4): Double = a4 * 2.0.pow((midi - 69) / 12.0)

    fun transpose(semitones: Int) = Note(midi + semitones)
}

data class NotePosition(val note: Note, val cents: Double)

fun centsBetween(fromHz: Double, toHz: Double): Double = 1200 * ln(toHz / fromHz) / ln(2.0)

fun shiftCents(hz: Double, cents: Double): Double = hz * 2.0.pow(cents / 1200)

fun nearestNote(hz: Double, a4: Double = DEFAULT_A4): NotePosition {
    require(hz > 0) { "Frequency must be positive" }
    val exact = 69 + centsBetween(a4, hz) / 100
    val midi = exact.roundToInt()
    return NotePosition(Note(midi), (exact - midi) * 100)
}

enum class NoteNaming { LETTERS, GERMAN, SOLFEGE }

fun Note.name(naming: NoteNaming = NoteNaming.LETTERS): String = when (naming) {
    NoteNaming.LETTERS -> LETTER_NAMES
    NoteNaming.GERMAN -> GERMAN_NAMES
    NoteNaming.SOLFEGE -> SOLFEGE_NAMES
}[pitchClass]

private val LETTER_NAMES = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
private val GERMAN_NAMES = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "B", "H")
private val SOLFEGE_NAMES = listOf("Do", "Do♯", "Re", "Re♯", "Mi", "Fa", "Fa♯", "Sol", "Sol♯", "La", "La♯", "Si")

fun median(values: List<Double>): Double {
    require(values.isNotEmpty())
    val sorted = values.sorted()
    val mid = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2
}

/** Difference between the highest and the lowest pitch, in cents. Zero for fewer than two values. */
fun spreadCents(values: Collection<Double>): Double =
    if (values.size < 2) 0.0 else abs(centsBetween(values.min(), values.max()))
