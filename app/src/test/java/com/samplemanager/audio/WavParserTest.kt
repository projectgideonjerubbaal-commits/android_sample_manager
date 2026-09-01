package com.samplemanager.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WavParserTest {

    private fun createWavBytes(
        channels: Short,
        sampleRate: Int,
        bitDepth: Short,
        audioFormat: Short,
        samples: List<Float>
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        val bytesPerSample = bitDepth / 8
        val blockAlign = (channels * bytesPerSample).toShort()
        val byteRate = sampleRate * blockAlign
        val pcmDataSize = samples.size * bytesPerSample * (if (channels.toInt() == 2) 2 else 1) / (if (channels.toInt() == 2) 2 else 1)

        val rawPcm = ByteArrayOutputStream()
        for (sample in samples) {
            val clamped = sample.coerceIn(-1f, 1f)
            when (audioFormat.toInt()) {
                1 -> { // PCM
                    when (bitDepth.toInt()) {
                        8 -> {
                            val v = ((clamped * 128f) + 128f).toInt().coerceIn(0, 255)
                            rawPcm.write(v)
                            if (channels.toInt() == 2) rawPcm.write(v)
                        }
                        16 -> {
                            val v = (clamped * 32767f).toInt().toShort()
                            val bb = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(v)
                            rawPcm.write(bb.array())
                            if (channels.toInt() == 2) rawPcm.write(bb.array())
                        }
                        24 -> {
                            val v = (clamped * 8388607f).toInt()
                            rawPcm.write(v and 0xFF)
                            rawPcm.write((v shr 8) and 0xFF)
                            rawPcm.write((v shr 16) and 0xFF)
                            if (channels.toInt() == 2) {
                                rawPcm.write(v and 0xFF)
                                rawPcm.write((v shr 8) and 0xFF)
                                rawPcm.write((v shr 16) and 0xFF)
                            }
                        }
                        32 -> {
                            val v = (clamped * 2147483647.0).toInt()
                            val bb = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v)
                            rawPcm.write(bb.array())
                            if (channels.toInt() == 2) rawPcm.write(bb.array())
                        }
                    }
                }
                3 -> { // IEEE Float 32-bit
                    val bb = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putFloat(clamped)
                    rawPcm.write(bb.array())
                    if (channels.toInt() == 2) rawPcm.write(bb.array())
                }
            }
        }

        val pcmBytes = rawPcm.toByteArray()
        val totalRiffSize = 36 + pcmBytes.size

        // RIFF header
        baos.write("RIFF".toByteArray(Charsets.US_ASCII))
        baos.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(totalRiffSize).array())
        baos.write("WAVE".toByteArray(Charsets.US_ASCII))

        // fmt chunk (standard 16-byte PCM chunk)
        baos.write("fmt ".toByteArray(Charsets.US_ASCII))
        baos.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(16).array())
        val fmtPayload = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(audioFormat)
            .putShort(channels)
            .putInt(sampleRate)
            .putInt(byteRate)
            .putShort(blockAlign)
            .putShort(bitDepth)
            .array()
        baos.write(fmtPayload)

        // data chunk
        baos.write("data".toByteArray(Charsets.US_ASCII))
        baos.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(pcmBytes.size).array())
        baos.write(pcmBytes)

        return baos.toByteArray()
    }

    @Test
    fun testParseAndDecodeMono16Bit() {
        val testSamples = listOf(0.0f, 0.5f, -0.5f, 1.0f, -1.0f)
        val wavBytes = createWavBytes(
            channels = 1,
            sampleRate = 48000,
            bitDepth = 16,
            audioFormat = 1,
            samples = testSamples
        )

        val info = WavParser.readInfo(ByteArrayInputStream(wavBytes))
        assertEquals(1, info.channels)
        assertEquals(48000, info.sampleRate)
        assertEquals(16, info.bitDepth)
        assertEquals(1, info.audioFormat)

        val decoded = WavParser.decodeToFloats(ByteArrayInputStream(wavBytes))
        assertEquals(48000, decoded.sampleRate)
        assertEquals(5, decoded.samples.size)
        assertEquals(0.0f, decoded.samples[0], 0.01f)
        assertEquals(0.5f, decoded.samples[1], 0.01f)
        assertEquals(-0.5f, decoded.samples[2], 0.01f)
        assertEquals(1.0f, decoded.samples[3], 0.01f)
        assertEquals(-1.0f, decoded.samples[4], 0.01f)
    }

    @Test
    fun testParseAndDecodeStereo24Bit() {
        val testSamples = listOf(0.25f, -0.75f, 0.9f)
        val wavBytes = createWavBytes(
            channels = 2,
            sampleRate = 44100,
            bitDepth = 24,
            audioFormat = 1,
            samples = testSamples
        )

        val info = WavParser.readInfo(ByteArrayInputStream(wavBytes))
        assertEquals(2, info.channels)
        assertEquals(44100, info.sampleRate)
        assertEquals(24, info.bitDepth)

        val decoded = WavParser.decodeToFloats(ByteArrayInputStream(wavBytes))
        assertEquals(3, decoded.samples.size)
        assertEquals(0.25f, decoded.samples[0], 0.001f)
        assertEquals(-0.75f, decoded.samples[1], 0.001f)
        assertEquals(0.9f, decoded.samples[2], 0.001f)
    }

    @Test
    fun testParseAndDecode32BitFloat() {
        val testSamples = listOf(0.123f, -0.456f, 0.789f)
        val wavBytes = createWavBytes(
            channels = 1,
            sampleRate = 96000,
            bitDepth = 32,
            audioFormat = 3,
            samples = testSamples
        )

        val info = WavParser.readInfo(ByteArrayInputStream(wavBytes))
        assertEquals(1, info.channels)
        assertEquals(96000, info.sampleRate)
        assertEquals(32, info.bitDepth)
        assertEquals(3, info.audioFormat)

        val decoded = WavParser.decodeToFloats(ByteArrayInputStream(wavBytes))
        assertEquals(96000, decoded.sampleRate)
        assertEquals(3, decoded.samples.size)
        assertEquals(0.123f, decoded.samples[0], 0.0001f)
        assertEquals(-0.456f, decoded.samples[1], 0.0001f)
        assertEquals(0.789f, decoded.samples[2], 0.0001f)
    }
}
