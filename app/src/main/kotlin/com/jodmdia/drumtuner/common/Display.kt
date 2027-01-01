package com.jodmdia.drumtuner.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.jodmdia.drumtuner.R
import com.jodmdia.drumtuner.core.data.AppSettings
import com.jodmdia.drumtuner.core.data.NoteNameSetting
import com.jodmdia.drumtuner.engine.hit.ConfidenceLevel
import com.jodmdia.drumtuner.engine.kit.DrumType
import com.jodmdia.drumtuner.engine.kit.Head
import com.jodmdia.drumtuner.engine.note.Note
import com.jodmdia.drumtuner.engine.note.NoteNaming
import com.jodmdia.drumtuner.engine.note.name
import com.jodmdia.drumtuner.engine.note.nearestNote
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** How notes and numbers are written. Provided once at the top of the app. */
@Immutable
data class NoteDisplay(val a4: Double = 440.0, val naming: NoteNaming = NoteNaming.LETTERS)

val LocalNoteDisplay = staticCompositionLocalOf { NoteDisplay() }

/** German players read H for B. Everyone else gets letters, as printed on most tuners. */
fun AppSettings.noteDisplay(locale: Locale) = NoteDisplay(
    a4 = a4.toDouble(),
    naming = when (noteNames) {
        NoteNameSetting.AUTO -> if (locale.language == "de") NoteNaming.GERMAN else NoteNaming.LETTERS
        NoteNameSetting.LETTERS -> NoteNaming.LETTERS
        NoteNameSetting.GERMAN -> NoteNaming.GERMAN
        NoteNameSetting.SOLFEGE -> NoteNaming.SOLFEGE
    },
)

@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

fun formatHz(hz: Double, locale: Locale): String = NumberFormat.getNumberInstance(locale).run {
    minimumFractionDigits = 1
    maximumFractionDigits = 1
    isGroupingUsed = false
    format(hz)
}

fun formatSigned(cents: Double, locale: Locale): String {
    val value = cents.roundToInt()
    val digits = NumberFormat.getIntegerInstance(locale).format(kotlin.math.abs(value))
    return if (value > 0) "+$digits" else if (value < 0) "\u2212$digits" else digits
}

fun formatDate(at: Long, locale: Locale): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(at))

fun noteLabel(note: Note, display: NoteDisplay) = note.name(display.naming) + note.octave

fun noteLabel(hz: Double, display: NoteDisplay) = noteLabel(nearestNote(hz, display.a4).note, display)

@Composable
@ReadOnlyComposable
fun hz(value: Double): String = stringResource(R.string.value_hz, formatHz(value, currentLocale()))

@Composable
@ReadOnlyComposable
fun cents(value: Double): String = stringResource(R.string.value_cents, formatSigned(value, currentLocale()))

/** A distance without direction, such as the spread between lugs. */
@Composable
@ReadOnlyComposable
fun spread(value: Double): String =
    stringResource(R.string.value_cents, NumberFormat.getIntegerInstance(currentLocale()).format(value.roundToInt()))

@get:StringRes
val DrumType.label: Int
    get() = when (this) {
        DrumType.KICK -> R.string.drum_kick
        DrumType.FLOOR_TOM -> R.string.drum_floor_tom
        DrumType.RACK_TOM -> R.string.drum_rack_tom
        DrumType.SNARE -> R.string.drum_snare
    }

@get:StringRes
val Head.label: Int
    get() = when (this) {
        Head.BATTER -> R.string.head_batter
        Head.RESONANT -> R.string.head_resonant
    }

@get:StringRes
val ConfidenceLevel.label: Int
    get() = when (this) {
        ConfidenceLevel.LOW -> R.string.confidence_low
        ConfidenceLevel.MEDIUM -> R.string.confidence_medium
        ConfidenceLevel.HIGH -> R.string.confidence_high
    }

@Composable
@ReadOnlyComposable
fun drumName(type: DrumType, diameter: Double): String =
    stringResource(R.string.drum_with_size, NumberFormat.getNumberInstance(currentLocale()).format(diameter), stringResource(type.label))
