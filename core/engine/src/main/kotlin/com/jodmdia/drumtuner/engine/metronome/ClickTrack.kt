package com.jodmdia.drumtuner.engine.metronome

import com.jodmdia.drumtuner.engine.dsp.SAMPLE_RATE
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToLong
import kotlin.math.sin

val BPM_RANGE = 30..300

data class MetronomeSettings(
    val bpm: Int = 100,
    val beatsPerBar: Int = 4,
    /** Clicks per beat: 1 = quarter notes, 2 = eighths, 3 = triplets, 4 = sixteenths. */
    val subdivision: Int = 1,
    val accentFirst: Boolean = true,
) {
    init {
        require(bpm in BPM_RANGE && beatsPerBar in 1..12 && subdivision in 1..4)
    }
}

/** A click and the exact frame it starts on, counted from the first rendered frame. */
data class Tick(val frame: Long, val beat: Int, val subdivision: Int)

/**
 * Renders the click sample by sample. Timing comes from the sample counter and never from a clock,
 * so scheduling delays on the audio thread cannot move a click.
 */
class ClickTrack(private val sampleRate: Int = SAMPLE_RATE) {
    private val accent = click(1_568.0, 0.95, 0.045)
    private val beat = click(1_046.5, 0.75, 0.040)
    private val offbeat = click(784.0, 0.38, 0.028)

    private var frame = 0L
    private var anchorFrame = 0.0
    private var clicksSinceAnchor = 0L
    private var beatIndex = 0
    private var subIndex = 0
    private var voice: FloatArray? = null
    private var voicePosition = 0
    private var applied: MetronomeSettings? = null

    fun reset() {
        frame = 0
        anchorFrame = 0.0
        clicksSinceAnchor = 0
        beatIndex = 0
        subIndex = 0
        voice = null
        applied = null
    }

    /** Fills [out] with the next frames. New settings take effect from the next click. */
    fun render(out: FloatArray, frames: Int, settings: MetronomeSettings, onTick: (Tick) -> Unit = {}) {
        if (settings != applied) apply(settings)
        for (i in 0 until frames) {
            if (frame >= nextFrame(settings)) {
                val isAccent = beatIndex == 0 && subIndex == 0 && settings.accentFirst
                voice = if (isAccent) accent else if (subIndex == 0) beat else offbeat
                voicePosition = 0
                onTick(Tick(frame, beatIndex, subIndex))
                clicksSinceAnchor++
                if (++subIndex >= settings.subdivision) {
                    subIndex = 0
                    beatIndex = (beatIndex + 1) % settings.beatsPerBar
                }
            }
            val current = voice
            out[i] = if (current != null && voicePosition < current.size) current[voicePosition++] else 0f
            frame++
        }
    }

    private fun interval(settings: MetronomeSettings) = sampleRate * 60.0 / settings.bpm / settings.subdivision

    private fun nextFrame(settings: MetronomeSettings): Long =
        (anchorFrame + clicksSinceAnchor * interval(settings)).roundToLong()

    private fun apply(settings: MetronomeSettings) {
        val old = applied
        if (old != null && clicksSinceAnchor > 0) {
            // Keep the last click as the anchor and measure the new distance from there.
            anchorFrame += (clicksSinceAnchor - 1) * interval(old)
            clicksSinceAnchor = 1
            if (anchorFrame + interval(settings) < frame) {
                anchorFrame = frame - interval(settings)
            }
        }
        if (subIndex >= settings.subdivision) subIndex = 0
        if (beatIndex >= settings.beatsPerBar) beatIndex = 0
        applied = settings
    }

    private fun click(frequencyHz: Double, level: Double, seconds: Double): FloatArray =
        FloatArray((seconds * sampleRate).toInt()) {
            val t = it.toDouble() / sampleRate
            val decay = exp(-t * 6 / seconds)
            val tail = ((seconds - t) / 0.004).coerceAtMost(1.0)
            val body = sin(2 * PI * frequencyHz * t) + 0.35 * sin(2 * PI * frequencyHz * 2.76 * t) * exp(-t * 180)
            // Cosine phase on the first partial gives a hard, exactly placed edge.
            (level * decay * tail * (0.72 * body + 0.28 * kotlin.math.cos(2 * PI * frequencyHz * t))).toFloat()
        }
}

/** Tempo from taps. Forgets old taps after a pause. */
class TapTempo {
    private val taps = ArrayDeque<Long>()

    fun tap(timeMs: Long): Int? {
        if (taps.isNotEmpty() && timeMs - taps.last() > 2_500) taps.clear()
        taps.addLast(timeMs)
        if (taps.size > 6) taps.removeFirst()
        if (taps.size < 2) return null
        val average = (taps.last() - taps.first()).toDouble() / (taps.size - 1)
        return (60_000 / average).roundToLong().toInt().coerceIn(BPM_RANGE)
    }
}
