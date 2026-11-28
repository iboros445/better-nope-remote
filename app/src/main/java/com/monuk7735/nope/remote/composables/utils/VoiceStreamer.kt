package com.monuk7735.nope.remote.composables.utils

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import com.monuk7735.nope.remote.androidtv.protocol.AndroidTvClient
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Push-to-talk: records the phone microphone and streams it to the TV's voice search /
 * Assistant over the Android TV remote protocol (16-bit mono PCM, 8 kHz).
 *
 * Recording starts immediately on [start] while the voice session is being opened, and
 * audio captured before the TV is ready is buffered, so the first word is not cut off.
 */
class VoiceStreamer(
    private val client: AndroidTvClient,
    private val scope: CoroutineScope,
) {
    sealed class State {
        object Idle : State()
        object Starting : State()
        data class Listening(val level: Float) : State()
        data class Failed(val message: String) : State()
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    @Volatile
    private var stopRequested = false
    private var job: Job? = null

    val isActive: Boolean get() = job?.isActive == true

    /** Caller must already hold RECORD_AUDIO permission. */
    fun start(bigEndian: Boolean) {
        if (isActive) return
        stopRequested = false
        _state.value = State.Starting
        job = scope.launch(Dispatchers.IO) { run(bigEndian) }
    }

    fun stop() {
        stopRequested = true
    }

    fun clearError() {
        if (_state.value is State.Failed) _state.value = State.Idle
    }

    @SuppressLint("MissingPermission") // checked by the UI before start()
    private suspend fun run(bigEndian: Boolean) {
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                CHANNEL,
                ENCODING,
                maxOf(minBuf, CHUNK_BYTES * 2),
            )
        } catch (e: Exception) {
            fail("Microphone unavailable", e)
            return
        }
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            fail("Microphone unavailable", null)
            return
        }

        var sessionId: Int? = null
        try {
            recorder.startRecording()
            val sessionDeferred = scope.async(Dispatchers.IO) { client.startVoice() }

            val readBuf = ShortArray(READ_SAMPLES)
            val pending = ByteArrayOutputStream()
            val startedAt = System.currentTimeMillis()

            while (scope.isActive && !stopRequested &&
                System.currentTimeMillis() - startedAt < MAX_DURATION_MS
            ) {
                val n = recorder.read(readBuf, 0, readBuf.size)
                if (n <= 0) continue
                pending.write(toBytes(readBuf, n, bigEndian))

                var peak = 0
                for (i in 0 until n) peak = maxOf(peak, abs(readBuf[i].toInt()))

                if (sessionId == null && sessionDeferred.isCompleted) {
                    sessionId = sessionDeferred.await()
                    if (sessionId == null) {
                        fail("The TV didn't start voice search. Is the remote connected?", null)
                        return
                    }
                }
                if (sessionId != null) {
                    _state.value = State.Listening(peak / 32768f)
                    if (pending.size() >= CHUNK_BYTES) {
                        if (!client.sendVoiceAudio(sessionId, pending.toByteArray())) {
                            fail("Connection to the TV was lost", null)
                            return
                        }
                        pending.reset()
                    }
                }
            }

            // Released before the TV answered: still wait for the session so the words count.
            if (sessionId == null) sessionId = sessionDeferred.await()
            if (sessionId == null) {
                fail("The TV didn't start voice search. Is the remote connected?", null)
                return
            }
            if (pending.size() > 0) client.sendVoiceAudio(sessionId, pending.toByteArray())
            client.endVoice(sessionId)
            sessionId = null
            _state.value = State.Idle
        } catch (e: Exception) {
            fail("Voice input failed", e)
        } finally {
            sessionId?.let { client.endVoice(it) }
            try {
                recorder.stop()
            } catch (_: Exception) {}
            recorder.release()
        }
    }

    private fun fail(message: String, e: Exception?) {
        Log.w(TAG, message, e)
        _state.value = State.Failed(message)
    }

    private fun toBytes(samples: ShortArray, count: Int, bigEndian: Boolean): ByteArray {
        val out = ByteArray(count * 2)
        for (i in 0 until count) {
            val v = samples[i].toInt()
            val hi = (v shr 8).toByte()
            val lo = v.toByte()
            if (bigEndian) {
                out[2 * i] = hi
                out[2 * i + 1] = lo
            } else {
                out[2 * i] = lo
                out[2 * i + 1] = hi
            }
        }
        return out
    }

    companion object {
        private const val TAG = "VoiceStreamer"
        const val SAMPLE_RATE = 8000
        private const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        private const val ENCODING = AudioFormat.ENCODING_PCM_16BIT

        /** 0.1 s per read, so releasing the button stops quickly. */
        private const val READ_SAMPLES = SAMPLE_RATE / 10

        /** 0.5 s of audio per network chunk (8 KB, the minimum some TVs accept). */
        private const val CHUNK_BYTES = AndroidTvClient.VOICE_CHUNK_MIN_BYTES

        /** Safety limit for one push-to-talk press. */
        const val MAX_DURATION_MS = 15_000L
    }
}
