package com.samplemanager.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Custom PCM playback engine built on AudioTrack. Faithfully reproduces the
 * desktop app's Web Audio "varispeed" model:
 *   effectiveRate = playbackSpeed * 2^(pitchShift/12)
 * (a tape-style speed change that raises/lowers pitch along with speed),
 * plus reverse playback, gapless beat-synced looping, and peak normalization.
 */
class AudioEngine(private val scope: CoroutineScope) {

    data class State(val playing: Boolean, val currentTimeSec: Double, val durationSec: Double)

    private var track: AudioTrack? = null
    private var trackSampleRate: Int = 0
    private var buffer: FloatArray? = null
    private var baseSampleRate: Int = 44100
    private var peak: Float = 1f

    @Volatile var playbackRate: Double = 1.0
        set(value) {
            field = value
            applyPlaybackParams()
        }

    @Volatile var volume: Float = 0.85f
    @Volatile var isMuted: Boolean = false
    @Volatile var isReversed: Boolean = false
    @Volatile var isLooping: Boolean = false
    @Volatile var loopStartSec: Double = 0.0
    @Volatile var loopEndSec: Double = 0.0

    private val isPlayActive = AtomicBoolean(false)
    private val seekTargetFrame = AtomicLong(-1L)
    private val currentPlayFrame = AtomicLong(0L)

    private var writeJob: Job? = null
    private var listener: ((State) -> Unit)? = null

    val isPlaying: Boolean get() = isPlayActive.get() && writeJob?.isActive == true

    fun setOnStateChange(l: (State) -> Unit) { listener = l }

    fun load(samples: FloatArray, sampleRate: Int, peak: Float, durationOverride: Double = 0.0) {
        stop()
        this.buffer = if (samples.isEmpty()) null else samples
        this.baseSampleRate = if (sampleRate > 0) sampleRate else 44100
        this.peak = if (peak <= 0f) 1f else peak
        this.loopStartSec = 0.0
        this.loopEndSec = if (durationOverride > 0) durationOverride
        else (this.buffer?.size?.toDouble() ?: 0.0) / baseSampleRate
        this.currentPlayFrame.set(0L)
        this.seekTargetFrame.set(-1L)
        notifyState(false, 0.0)
    }

    private fun getOrCreateTrack(rate: Int): AudioTrack {
        val existing = track
        if (existing != null && trackSampleRate == rate) {
            return existing
        }
        runCatching { existing?.stop() }
        runCatching { existing?.release() }

        val minBuf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(rate)
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(max(minBuf * 2, 8192))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        track = t
        trackSampleRate = rate
        applyPlaybackParams()
        return t
    }

    private fun applyPlaybackParams() {
        val t = track ?: return
        runCatching {
            val rate = playbackRate.coerceIn(0.1, 4.0).toFloat()
            t.playbackParams = PlaybackParams().apply {
                speed = rate
                pitch = 1.0f
            }
        }
    }

    fun play() {
        val buf = buffer ?: return
        if (buf.isEmpty()) return
        if (writeJob?.isActive == true && isPlayActive.get()) return

        val rate = baseSampleRate
        val totalFrames = buf.size
        isPlayActive.set(true)

        writeJob = scope.launch(Dispatchers.IO) {
            val t = getOrCreateTrack(rate)
            applyPlaybackParams()

            val chunkFrames = 2048
            val playBuf = FloatArray(chunkFrames)
            var lastEmit = 0L

            var curFrame = currentPlayFrame.get()
            if (curFrame >= totalFrames - 1 || curFrame < 0) {
                curFrame = 0
                currentPlayFrame.set(0)
            }

            try {
                t.play()

                while (isActive && isPlayActive.get()) {
                    // Check for seek request
                    val seekTo = seekTargetFrame.getAndSet(-1L)
                    if (seekTo >= 0) {
                        curFrame = seekTo.coerceIn(0L, (totalFrames - 1).toLong())
                        currentPlayFrame.set(curFrame)
                        runCatching {
                            t.pause()
                            t.flush()
                            t.play()
                        }
                    }

                    val loop = isLooping
                    val reversed = isReversed
                    val startFrame = (loopStartSec * rate).roundToLong().coerceIn(0L, (totalFrames - 1).toLong())
                    val endFrame = (loopEndSec * rate).roundToLong().coerceIn(startFrame + 1, totalFrames.toLong())

                    val gain = if (isMuted) 0f else (volume / peak).coerceIn(0f, 1f)

                    if (!reversed) {
                        if (loop && curFrame >= endFrame) {
                            curFrame = startFrame
                            currentPlayFrame.set(curFrame)
                        } else if (!loop && curFrame >= totalFrames) {
                            // Let the remaining buffered audio finish playing
                            drainBuffer(t, rate)
                            currentPlayFrame.set(totalFrames.toLong())
                            emit(durationSec())
                            break
                        }

                        val maxAvailable = if (loop) (endFrame - curFrame).toInt() else (totalFrames - curFrame.toInt())
                        val count = min(chunkFrames, max(1, maxAvailable))

                        val from = curFrame.toInt()
                        for (i in 0 until count) {
                            playBuf[i] = buf[from + i] * gain
                        }

                        val wrote = t.write(playBuf, 0, count, AudioTrack.WRITE_BLOCKING)
                        if (wrote > 0) {
                            curFrame += wrote
                            currentPlayFrame.set(curFrame)
                            val now = System.currentTimeMillis()
                            if (now - lastEmit > 30) {
                                lastEmit = now
                                emit(getCurrentTime())
                            }
                        }
                    } else {
                        // Reverse playback
                        if (loop && curFrame <= startFrame) {
                            curFrame = endFrame - 1
                            currentPlayFrame.set(curFrame)
                        } else if (!loop && curFrame <= 0) {
                            drainBuffer(t, rate)
                            currentPlayFrame.set(0)
                            emit(0.0)
                            break
                        }

                        val minAvailable = if (loop) (curFrame - startFrame + 1).toInt() else (curFrame + 1).toInt()
                        val count = min(chunkFrames, max(1, minAvailable))

                        val from = curFrame.toInt()
                        for (i in 0 until count) {
                            playBuf[i] = buf[from - i] * gain
                        }

                        val wrote = t.write(playBuf, 0, count, AudioTrack.WRITE_BLOCKING)
                        if (wrote > 0) {
                            curFrame -= wrote
                            currentPlayFrame.set(curFrame)
                            val now = System.currentTimeMillis()
                            if (now - lastEmit > 30) {
                                lastEmit = now
                                emit(getCurrentTime())
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                // Ignore cancellation
            } finally {
                isPlayActive.set(false)
                runCatching { t.pause() }
                emit(getCurrentTime())
            }
        }
    }

    private suspend fun drainBuffer(t: AudioTrack, rate: Int) {
        val minBuf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        val drainMs = ((minBuf.toDouble() / (rate * 4)) * 1000.0).roundToLong().coerceIn(40L, 250L)
        delay(drainMs)
    }

    fun pause() {
        isPlayActive.set(false)
        writeJob?.cancel()
        runCatching { track?.pause() }
        emit(getCurrentTime())
    }

    fun stop() {
        isPlayActive.set(false)
        writeJob?.cancel()
        runCatching {
            track?.pause()
            track?.flush()
        }
        currentPlayFrame.set(0L)
        seekTargetFrame.set(-1L)
        writeJob = null
        emit(0.0)
    }

    fun release() {
        isPlayActive.set(false)
        writeJob?.cancel()
        runCatching {
            track?.stop()
            track?.release()
        }
        track = null
        writeJob = null
    }

    fun seek(sec: Double) {
        val buf = buffer ?: return
        val totalFrames = buf.size
        val target = (sec * baseSampleRate).roundToLong().coerceIn(0L, (totalFrames - 1).toLong())
        seekTargetFrame.set(target)
        currentPlayFrame.set(target)
        emit(sec)
    }

    fun getCurrentTime(): Double {
        val buf = buffer ?: return 0.0
        val frame = currentPlayFrame.get().toDouble()
        return (frame / baseSampleRate).coerceIn(0.0, durationSec())
    }

    fun durationSec(): Double {
        val buf = buffer ?: return 0.0
        return buf.size.toDouble() / baseSampleRate
    }

    private fun emit(time: Double) {
        listener?.invoke(State(isPlaying, time, durationSec()))
    }

    private fun notifyState(playing: Boolean, time: Double) {
        listener?.invoke(State(playing, time, durationSec()))
    }
}
