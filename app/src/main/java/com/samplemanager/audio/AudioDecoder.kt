package com.samplemanager.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.samplemanager.saf.SafHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileDescriptor
import java.nio.ByteOrder
import kotlin.math.abs

object AudioDecoder {

    suspend fun decode(context: Context, path: String, maxBytes: Long = 96L * 1024L * 1024L): DecodedAudio? = withContext(Dispatchers.IO) {
        val uri = Uri.parse(path)
        val ext = path.substringAfterLast('.', "").lowercase()

        // Fast path for WAV files
        if (ext == "wav" || ext.isEmpty()) {
            val wavDecoded = SafHelper.openStream(context, path)?.use { input ->
                runCatching { WavParser.decodeToFloats(input, maxBytes) }.getOrNull()
            }
            if (wavDecoded != null && wavDecoded.samples.isNotEmpty()) {
                return@withContext wavDecoded
            }
        }

        // Universal fallback via MediaExtractor / MediaCodec
        decodeWithMediaCodec(context, uri, maxBytes)
    }

    private fun decodeWithMediaCodec(context: Context, uri: Uri, maxBytes: Long): DecodedAudio? {
        val pfd = SafHelper.openFileDescriptor(context, uri) ?: return null
        return pfd.use { fd ->
            decodeFromFd(fd.fileDescriptor, maxBytes)
        }
    }

    fun decodeFromFd(fileDescriptor: FileDescriptor, maxBytes: Long): DecodedAudio? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(fileDescriptor)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) return null

            extractor.selectTrack(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else 44100
            val channelCount = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 2

            val createdCodec = MediaCodec.createDecoderByType(mime)
            codec = createdCodec
            createdCodec.configure(format, null, null, 0)
            createdCodec.start()

            val info = MediaCodec.BufferInfo()
            val floatList = ArrayList<Float>(1024 * 512)
            var sawInputEOS = false
            var sawOutputEOS = false
            var peak = 0.0f
            val maxSamples = (maxBytes / 2).toInt()

            var outChannels = channelCount
            var outPcmEncoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                format.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else AudioFormat.ENCODING_PCM_16BIT

            while (!sawOutputEOS && floatList.size < maxSamples) {
                if (!sawInputEOS) {
                    val inputBufIndex = createdCodec.dequeueInputBuffer(10000L)
                    if (inputBufIndex >= 0) {
                        val inputBuf = createdCodec.getInputBuffer(inputBufIndex)
                        if (inputBuf != null) {
                            val sampleSize = extractor.readSampleData(inputBuf, 0)
                            if (sampleSize < 0) {
                                sawInputEOS = true
                                createdCodec.queueInputBuffer(inputBufIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            } else {
                                val presentationTimeUs = extractor.sampleTime
                                createdCodec.queueInputBuffer(inputBufIndex, 0, sampleSize, presentationTimeUs, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outputBufIndex = createdCodec.dequeueOutputBuffer(info, 10000L)
                if (outputBufIndex >= 0) {
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEOS = true
                    }
                    val outBuf = createdCodec.getOutputBuffer(outputBufIndex)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        outBuf.order(ByteOrder.LITTLE_ENDIAN)

                        val channels = outChannels.coerceAtLeast(1)
                        if (outPcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                            val floats = outBuf.asFloatBuffer()
                            val frameCount = floats.remaining() / channels
                            for (f in 0 until frameCount) {
                                var sum = 0f
                                for (c in 0 until channels) {
                                    sum += floats.get()
                                }
                                val mono = (sum / channels).coerceIn(-1f, 1f)
                                floatList.add(mono)
                                val absMono = abs(mono)
                                if (absMono > peak) peak = absMono
                            }
                        } else {
                            val shorts = outBuf.asShortBuffer()
                            val frameCount = shorts.remaining() / channels
                            for (f in 0 until frameCount) {
                                var sum = 0f
                                for (c in 0 until channels) {
                                    sum += shorts.get() / 32768f
                                }
                                val mono = (sum / channels).coerceIn(-1f, 1f)
                                floatList.add(mono)
                                val absMono = abs(mono)
                                if (absMono > peak) peak = absMono
                            }
                        }
                    }
                    createdCodec.releaseOutputBuffer(outputBufIndex, false)
                } else if (outputBufIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val newFormat = createdCodec.outputFormat
                    if (newFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        outChannels = newFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    if (newFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                        outPcmEncoding = newFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                    }
                }
            }

            if (floatList.isEmpty()) null
            else DecodedAudio(floatList.toFloatArray(), sampleRate, if (peak <= 0f) 1f else peak)
        } catch (e: Exception) {
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
