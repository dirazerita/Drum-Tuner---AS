package com.jodmdia.drumtuner.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import com.jodmdia.drumtuner.engine.dsp.SAMPLE_RATE
import com.jodmdia.drumtuner.engine.metronome.ClickTrack
import com.jodmdia.drumtuner.engine.metronome.MetronomeSettings
import com.jodmdia.drumtuner.engine.metronome.Tick
import com.jodmdia.drumtuner.engine.tone.renderTargetTone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where rendered audio goes. [write] blocks until there is room, which paces the audio thread. */
interface AudioSink {
    fun start()
    fun write(block: FloatArray, frames: Int)

    /** Frames that have really left the speaker so far. */
    val framesPlayed: Long
    fun release()
}

fun interface AudioSinkFactory {
    fun create(): AudioSink
}

class TrackSink : AudioSink {
    private val track = buildTrack(AudioTrack.MODE_STREAM, maxOf(AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT) * 2, SAMPLE_RATE / 10 * 4))

    override fun start() = track.play()

    override fun write(block: FloatArray, frames: Int) {
        track.write(block, 0, frames, AudioTrack.WRITE_BLOCKING)
    }

    override val framesPlayed: Long get() = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL

    override fun release() {
        runCatching {
            track.pause()
            track.flush()
        }
        track.release()
    }
}

private fun buildTrack(mode: Int, bytes: Int): AudioTrack = AudioTrack.Builder()
    .setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(),
    )
    .setAudioFormat(
        AudioFormat.Builder().setSampleRate(SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).build(),
    )
    .setTransferMode(mode)
    .setBufferSizeInBytes(bytes)
    .build()

/** Runs the click on its own audio thread. Every click position comes from [ClickTrack]'s sample counter. */
class MetronomePlayer(private val sinks: AudioSinkFactory) {
    @Volatile
    private var settings = MetronomeSettings()

    @Volatile
    private var running = false
    private var thread: Thread? = null
    private val tickState = MutableStateFlow<Tick?>(null)

    /** The click that is sounding right now, in step with the speaker. Null while stopped. */
    val tick: StateFlow<Tick?> = tickState.asStateFlow()

    fun update(next: MetronomeSettings) {
        settings = next
    }

    fun start() {
        if (running) return
        running = true
        thread = Thread({ loop() }, "metronome").apply { start() }
    }

    fun stop() {
        running = false
        thread?.join(500)
        thread = null
        tickState.value = null
    }

    private fun loop() {
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }
        val sink = sinks.create()
        val track = ClickTrack()
        val block = FloatArray(BLOCK)
        val upcoming = ArrayDeque<Tick>()
        try {
            sink.start()
            while (running) {
                track.render(block, BLOCK, settings, upcoming::addLast)
                sink.write(block, BLOCK)
                val played = sink.framesPlayed
                var current: Tick? = null
                while (upcoming.isNotEmpty() && upcoming.first().frame <= played) current = upcoming.removeFirst()
                if (current != null && running) tickState.value = current
            }
        } finally {
            sink.release()
        }
    }

    private companion object {
        const val BLOCK = SAMPLE_RATE / 100
    }
}

/** Plays one target tone at a time. */
class TonePlayer(private val scope: CoroutineScope) {
    private var track: AudioTrack? = null
    private var job: Job? = null
    private val playingState = MutableStateFlow<Double?>(null)

    /** Frequency of the tone that is sounding. */
    val playing: StateFlow<Double?> = playingState.asStateFlow()

    fun toggle(frequencyHz: Double) {
        val same = playingState.value == frequencyHz
        stop()
        if (same) return
        playingState.value = frequencyHz
        job = scope.launch {
            try {
                val tone = withContext(Dispatchers.Default) { renderTargetTone(frequencyHz) }
                val player = buildTrack(AudioTrack.MODE_STATIC, tone.size * 4)
                track = player
                player.write(tone, 0, tone.size, AudioTrack.WRITE_BLOCKING)
                player.play()
                delay(tone.size * 1_000L / SAMPLE_RATE + 50)
                playingState.value = null
            } finally {
                track?.release()
                track = null
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        playingState.value = null
    }
}
