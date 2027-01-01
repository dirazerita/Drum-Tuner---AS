package com.jodmdia.drumtuner.engine.hit

import com.jodmdia.drumtuner.engine.dsp.Biquad
import com.jodmdia.drumtuner.engine.dsp.SAMPLE_RATE
import com.jodmdia.drumtuner.engine.dsp.toDb
import kotlin.math.max
import kotlin.math.sqrt

sealed interface HitEvent {
    /** A hit just started. [strength] runs from 0 to 1. Sent before the pitch is known. */
    data class Started(val strength: Double) : HitEvent

    data class Finished(val result: HitResult) : HitEvent
}

/**
 * Streaming front end: finds hits in live audio, waits for enough decay, then analyses it.
 * Feed it consecutive chunks from one thread. It keeps about two seconds of audio in memory only.
 */
class HitDetector(
    config: AnalysisConfig,
    private val analyzer: HitAnalyzer = HitAnalyzer(),
    private val tracker: ModeTracker? = null,
) {
    var config: AnalysisConfig = config
        private set

    private val history = FloatArray(HISTORY)
    private var written = 0L
    private val highPass = Biquad.highPass(28.0)
    private val attackPass = Biquad.highPass(900.0)
    private var frameSum = 0.0
    private var attackSum = 0.0
    private var frameFill = 0
    private val recent = DoubleArray(RECENT_FRAMES) { SILENCE_DB }
    private val recentAttack = DoubleArray(RECENT_FRAMES) { SILENCE_DB }
    private var recentIndex = 0
    private var framesSeen = 0
    private var floorDb = SILENCE_DB
    private var onset = -1L
    private var onsetRiseDb = 0.0
    private var blockedUntil = 0L

    /** Smoothed level of the last frames, in dB relative to full scale. */
    var levelDb: Double = SILENCE_DB
        private set

    fun configure(next: AnalysisConfig) {
        config = next
        reset()
    }

    /** Drops a hit in progress, for example while the app itself is speaking. */
    fun reset() {
        onset = -1
        blockedUntil = 0
        framesSeen = 0
        floorDb = SILENCE_DB
        recent.fill(SILENCE_DB)
        recentAttack.fill(SILENCE_DB)
        written = 0
    }

    fun process(chunk: FloatArray, length: Int = chunk.size): List<HitEvent> {
        var events: MutableList<HitEvent>? = null
        for (i in 0 until length) {
            val sample = chunk[i]
            history[(written % HISTORY).toInt()] = sample
            written++
            val filtered = highPass.process(sample.toDouble())
            frameSum += filtered * filtered
            val attack = attackPass.process(sample.toDouble())
            attackSum += attack * attack
            if (++frameFill == FRAME) {
                val db = toDb(sqrt(frameSum / FRAME))
                val attackDb = toDb(sqrt(attackSum / FRAME))
                frameFill = 0
                frameSum = 0.0
                attackSum = 0.0
                onFrame(db, attackDb)?.let { event -> events = (events ?: ArrayList()).also { it += event } }
            }
            if (onset >= 0 && written >= onset + needed) {
                finish()?.let { event -> events = (events ?: ArrayList()).also { it += event } }
            }
        }
        return events ?: emptyList()
    }

    /** Samples needed after the onset before a hit can be analysed. */
    private val needed: Int get() = (config.skipMs + config.windowMs) * SAMPLE_RATE / 1000

    private fun onFrame(db: Double, attackDb: Double): HitEvent? {
        levelDb = if (db > levelDb) db else levelDb + 0.15 * (db - levelDb)
        val around = (1..MEAN_FRAMES).sumOf { recent[Math.floorMod(recentIndex - it, RECENT_FRAMES)] } / MEAN_FRAMES
        val rise = db - max(floorDb, around)
        val overLoudest = db - recent.max()
        val attackRise = attackDb - recentAttack.max()
        recent[recentIndex] = db
        recentAttack[recentIndex] = attackDb
        recentIndex = (recentIndex + 1) % RECENT_FRAMES
        framesSeen++
        floorDb += when {
            db < floorDb || framesSeen < WARM_UP_FRAMES -> 0.25 * (db - floorDb)
            else -> minOf(0.04 * (db - floorDb), 0.06)
        }
        if (onset >= 0 || framesSeen < WARM_UP_FRAMES || written < blockedUntil || db < config.minimumLevelDb) return null
        // A jump in level counts unless it is only the swell of two beating modes, which never gets
        // louder than what came just before and has no stick attack. On a ringing drum the attack decides.
        val louder = rise >= config.onsetThresholdDb && (overLoudest >= 3 || attackRise >= 6)
        val struck = attackRise >= config.onsetThresholdDb + 5 && attackDb > config.minimumLevelDb - 12
        if (!louder && !struck) return null
        onset = written - FRAME
        onsetRiseDb = max(rise, if (struck) attackRise else 0.0)
        // Soft triggers stay silent until the analysis confirms them: they may just be room noise.
        return if (onsetRiseDb >= CLEAR_RISE_DB) HitEvent.Started(((db + 50) / 45).coerceIn(0.15, 1.0)) else null
    }

    private fun finish(): HitEvent? {
        val length = needed
        val lead = minOf(onset, (config.windowMs + 20L) * SAMPLE_RATE / 1000, HISTORY - length.toLong() - 1).toInt()
        val samples = FloatArray(lead + length)
        val start = onset - lead
        for (i in samples.indices) samples[i] = history[((start + i) % HISTORY).toInt()]
        onset = -1
        blockedUntil = written + FRAME
        val result = analyzer.analyze(samples, lead, config, tracker)
        // A faint trigger that gives no pitch was most likely not a hit, so it is not reported.
        if (result is HitResult.Rejected && onsetRiseDb < CLEAR_RISE_DB) return null
        return HitEvent.Finished(result)
    }

    companion object {
        const val SILENCE_DB = -120.0
        private const val FRAME = SAMPLE_RATE / 200
        private const val HISTORY = SAMPLE_RATE * 2
        private const val MEAN_FRAMES = 6
        private const val RECENT_FRAMES = 40
        private const val WARM_UP_FRAMES = 20
        private const val CLEAR_RISE_DB = 14.0
    }
}
