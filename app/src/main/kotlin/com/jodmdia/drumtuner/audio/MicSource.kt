package com.jodmdia.drumtuner.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AudioEffect
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Process
import androidx.core.content.ContextCompat
import com.jodmdia.drumtuner.engine.dsp.SAMPLE_RATE
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import java.util.concurrent.Executors

class MicUnavailableException(message: String) : Exception(message)

/** Live audio at 48 kHz, mono, full scale 1.0. The microphone is open exactly while this is collected. */
interface MicSource {
    fun frames(): Flow<FloatArray>
}

/** Audio stays in memory. Nothing is written to storage or sent anywhere. */
class AndroidMicSource(private val context: Context) : MicSource {
    private val dispatcher = Executors.newSingleThreadExecutor { task ->
        Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            task.run()
        }, "microphone")
    }.asCoroutineDispatcher()

    override fun frames(): Flow<FloatArray> = flow {
        val record = open()
        val effects = disableProcessing(record.audioSessionId)
        try {
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) throw MicUnavailableException("Recording did not start")
            val asFloat = record.audioFormat == AudioFormat.ENCODING_PCM_FLOAT
            val shorts = if (asFloat) null else ShortArray(FRAMES)
            while (currentCoroutineContext().isActive) {
                val block = FloatArray(FRAMES)
                val read = if (shorts == null) {
                    record.read(block, 0, FRAMES, AudioRecord.READ_BLOCKING)
                } else {
                    record.read(shorts, 0, FRAMES).also { for (i in 0 until it) block[i] = shorts[i] / 32_768f }
                }
                if (read < 0) throw MicUnavailableException("Read failed with $read")
                if (read > 0) emit(if (read == FRAMES) block else block.copyOf(read))
            }
        } finally {
            effects.forEach(AudioEffect::release)
            runCatching { record.stop() }
            record.release()
        }
    }.flowOn(dispatcher)

    @SuppressLint("MissingPermission") // Checked in the first line.
    private fun open(): AudioRecord {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            throw MicUnavailableException("No permission")
        }
        val manager = context.getSystemService(AudioManager::class.java)
        val raw = manager.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
        val sources = listOfNotNull(
            MediaRecorder.AudioSource.UNPROCESSED.takeIf { raw },
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC,
        )
        for (source in sources) for (encoding in listOf(AudioFormat.ENCODING_PCM_FLOAT, AudioFormat.ENCODING_PCM_16BIT)) {
            val minimum = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, encoding)
            if (minimum <= 0) continue
            val bytes = if (encoding == AudioFormat.ENCODING_PCM_FLOAT) 4 else 2
            val record = runCatching {
                AudioRecord(source, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, encoding, maxOf(minimum, FRAMES * bytes * 8))
            }.getOrNull() ?: continue
            if (record.state == AudioRecord.STATE_INITIALIZED) return record
            record.release()
        }
        throw MicUnavailableException("No usable audio source")
    }

    /** Gain control and noise suppression would bend the decay of a drum. */
    private fun disableProcessing(session: Int): List<AudioEffect> = buildList {
        if (AutomaticGainControl.isAvailable()) AutomaticGainControl.create(session)?.let(::add)
        if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(session)?.let(::add)
        if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(session)?.let(::add)
    }.onEach { effect -> runCatching { effect.enabled = false } }

    private companion object {
        const val FRAMES = SAMPLE_RATE / 100
    }
}
