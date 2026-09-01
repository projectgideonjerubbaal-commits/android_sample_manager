package com.samplemanager.audio

import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Minimal WAV (RIFF) parser capable of reading header metadata and decoding
 * PCM (8/16/24/32-bit int, 32-bit float) sample data into normalized floats.
 */
object WavParser {

    data class Info(
        val sampleRate: Int,
        val bitDepth: Int,
        val channels: Int,
        val byteRate: Int,
        val dataBytes: Long,
        val audioFormat: Int = 1 // 1 = PCM, 3 = IEEE Float, 65534 = Extensible
    )

    private val RIFF = byteArrayOf('R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte())
    private val WAVE = byteArrayOf('W'.code.toByte(), 'A'.code.toByte(), 'V'.code.toByte(), 'E'.code.toByte())

    /** Reads header info from a WAV stream positioned at the start. Leaves the stream at the data payload. */
    @Throws(IOException::class, IllegalArgumentException::class)
    fun readInfo(input: InputStream): Info {
        val riffHeader = input.readExact(4) ?: throw IllegalArgumentException("Unexpected EOF reading RIFF")
        if (!riffHeader.contentEquals(RIFF)) throw IllegalArgumentException("Not a RIFF file")
        input.skipLE(4) // riff size
        val waveHeader = input.readExact(4) ?: throw IllegalArgumentException("Unexpected EOF reading WAVE")
        if (!waveHeader.contentEquals(WAVE)) throw IllegalArgumentException("Not a WAV file")

        var sampleRate = 44100
        var bitDepth = 16
        var channels = 2
        var byteRate = 44100 * 4
        var dataBytes: Long = 0
        var audioFormat = 1
        var sawFmt = false

        while (true) {
            val header = input.readExact(8) ?: break
            val id = String(header, 0, 4, Charsets.US_ASCII)
            val size = ByteBuffer.wrap(header, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL

            when (id) {
                "fmt " -> {
                    val fmtLen = size.coerceAtMost(64).toInt()
                    val fmt = input.readExact(fmtLen) ?: break
                    val bb = ByteBuffer.wrap(fmt).order(ByteOrder.LITTLE_ENDIAN)

                    if (fmtLen >= 16) {
                        audioFormat = bb.getShort(0).toInt() and 0xFFFF
                        channels = bb.getShort(2).toInt() and 0xFFFF
                        sampleRate = bb.getInt(4)
                        byteRate = bb.getInt(8)
                        val blockAlign = bb.getShort(12).toInt() and 0xFFFF
                        bitDepth = bb.getShort(14).toInt() and 0xFFFF

                        // Handle WAVE_FORMAT_EXTENSIBLE (0xFFFE = 65534)
                        if (audioFormat == 0xFFFE && fmtLen >= 40) {
                            val subFormat = bb.getShort(24).toInt() and 0xFFFF
                            audioFormat = subFormat
                        }
                    }

                    // Skip any extra bytes in fmt chunk if size > fmtLen
                    if (size > fmtLen) {
                        input.skipLE(size - fmtLen)
                    }
                    // Handle padding byte if chunk size is odd
                    if (size % 2L == 1L) {
                        input.read()
                    }
                    sawFmt = true
                }
                "data" -> {
                    dataBytes = size
                    if (!sawFmt) throw IllegalArgumentException("Data chunk found before fmt chunk")
                    return Info(sampleRate, bitDepth, channels, byteRate, dataBytes, audioFormat)
                }
                else -> {
                    input.skipPad(size)
                }
            }
        }
        throw IllegalArgumentException("No data chunk found")
    }

    /**
     * Decodes an entire PCM wav (mono-mixed normalized float buffer).
     * `maxBytes` caps memory on very long files. Also returns the absolute peak.
     */
    @Throws(IOException::class)
    fun decodeToFloats(input: InputStream, maxBytes: Long = 96L * 1024L * 1024L): DecodedAudio {
        val info = readInfo(input)
        val channels = info.channels.coerceAtLeast(1)
        val bytesPerSample = (info.bitDepth / 8).coerceAtLeast(1)
        val bytesPerFrame = channels * bytesPerSample
        val isFloat = info.audioFormat == 3

        val effectiveMax = if (info.dataBytes in 1..maxBytes) info.dataBytes else maxBytes
        val out = ArrayList<Float>((effectiveMax / bytesPerFrame).toInt().coerceIn(1024, 8 * 1024 * 1024))
        val frameBuf = ByteArray(bytesPerFrame * 4096)
        var peak = 0.0f
        var decodedBytes = 0L

        while (decodedBytes < effectiveMax) {
            val toRead = frameBuf.size.toLong().coerceAtMost(effectiveMax - decodedBytes).toInt()
            if (toRead <= 0) break
            val read = input.read(frameBuf, 0, toRead)
            if (read < 0) break
            val validBytes = read - (read % bytesPerFrame)
            if (validBytes == 0) break
            decodedBytes += validBytes

            var i = 0
            while (i + bytesPerFrame <= validBytes) {
                var sum = 0.0f
                for (ch in 0 until channels) {
                    val off = i + ch * bytesPerSample
                    val sampleVal: Float = when {
                        isFloat && info.bitDepth == 32 -> {
                            val raw = (frameBuf[off].toInt() and 0xFF) or
                                    ((frameBuf[off + 1].toInt() and 0xFF) shl 8) or
                                    ((frameBuf[off + 2].toInt() and 0xFF) shl 16) or
                                    ((frameBuf[off + 3].toInt() and 0xFF) shl 24)
                            java.lang.Float.intBitsToFloat(raw)
                        }
                        info.bitDepth == 8 -> {
                            ((frameBuf[off].toInt() and 0xFF) - 128) / 128f
                        }
                        info.bitDepth == 16 -> {
                            val raw = (frameBuf[off].toInt() and 0xFF) or ((frameBuf[off + 1].toInt() and 0xFF) shl 8)
                            raw.toShort() / 32768f
                        }
                        info.bitDepth == 24 -> {
                            val raw = (frameBuf[off].toInt() and 0xFF) or
                                    ((frameBuf[off + 1].toInt() and 0xFF) shl 8) or
                                    ((frameBuf[off + 2].toInt() and 0xFF) shl 16)
                            val signed = (raw shl 8) shr 8
                            signed / 8388608f
                        }
                        info.bitDepth == 32 -> {
                            val raw = (frameBuf[off].toLong() and 0xFF) or
                                    ((frameBuf[off + 1].toLong() and 0xFF) shl 8) or
                                    ((frameBuf[off + 2].toLong() and 0xFF) shl 16) or
                                    ((frameBuf[off + 3].toLong() and 0xFF) shl 24)
                            (raw.toInt() / 2147483648.0).toFloat()
                        }
                        else -> 0f
                    }
                    sum += sampleVal
                }
                val mono = (sum / channels).coerceIn(-1.0f, 1.0f)
                out.add(mono)
                val absMono = kotlin.math.abs(mono)
                if (absMono > peak) peak = absMono
                i += bytesPerFrame
            }
        }
        return DecodedAudio(out.toFloatArray(), info.sampleRate, if (peak <= 0f) 1f else peak)
    }

    private fun InputStream.readExact(n: Int): ByteArray? {
        val buf = ByteArray(n)
        var off = 0
        while (off < n) {
            val r = read(buf, off, n - off)
            if (r < 0) return if (off == 0) null else buf.copyOf(off)
            off += r
        }
        return buf
    }

    private fun InputStream.skipLE(n: Long) {
        var rem = n
        while (rem > 0) {
            val s = skip(rem)
            if (s <= 0) { if (read() == -1) return; rem-- } else rem -= s
        }
    }

    private fun InputStream.skipPad(n: Long) {
        skipLE(n)
        if (n % 2L == 1L) {
            read()
        }
    }
}
