package com.example.voice

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure-Kotlin, ultra-lightweight 32-bit-safe DSP processor that converts a synthesized
 * TTS WAV file into a crisp, intelligible sci-fi robotic AI voice using ring modulation,
 * metallic comb resonance, and soft gain normalization.
 */
object RoboticAudioProcessor {

    fun applyRoboticEffect(inputWav: File, outputWav: File): Boolean {
        return runCatching {
            if (!inputWav.exists() || inputWav.length() < 48L) return false
            val bytes = inputWav.readBytes()
            if (bytes.size < 44) return false

            val header = parseWavHeader(bytes) ?: return false
            if (header.bitsPerSample != 16 || header.channels !in 1..2 || header.sampleRate < 8000) {
                return false
            }

            val totalSamples = header.dataSize / 2
            if (totalSamples < 100) return false

            val sampleCountMono = totalSamples / header.channels
            val inBuf = ByteBuffer.wrap(bytes, header.dataOffset, header.dataSize)
                .order(ByteOrder.LITTLE_ENDIAN)

            val mono = FloatArray(sampleCountMono)
            for (i in 0 until sampleCountMono) {
                var sum = 0f
                for (c in 0 until header.channels) {
                    sum += inBuf.short.toFloat() / 32768f
                }
                mono[i] = sum / header.channels
            }

            // 1. Metallic comb/flange delay taps (creates unmistakable synthetic android resonance)
            val sr = header.sampleRate.toFloat()
            val delay1 = (sr * 0.0085f).toInt().coerceAtLeast(16) // ~8.5 ms metallic ring
            val delay2 = (sr * 0.0155f).toInt().coerceAtLeast(32) // ~15.5 ms subtle chorus
            val carrierFreq1 = 64.0 // Subtle robotic ring-modulator (keeps PT speech super clear!)
            val carrierFreq2 = 128.0
            val outSamples = ShortArray(sampleCountMono)
            val comb = FloatArray(sampleCountMono)

            for (i in 0 until sampleCountMono) {
                val dry = mono[i]
                val d1 = if (i >= delay1) comb[i - delay1] else 0f
                val d2 = if (i >= delay2) mono[i - delay2] else 0f
                val resonated = dry + 0.34f * d1 + 0.16f * d2
                comb[i] = resonated.coerceIn(-1.2f, 1.2f)

                val t = i.toDouble() / header.sampleRate.toDouble()
                val mod = 0.66 * sin(2.0 * PI * carrierFreq1 * t) +
                    0.34 * sin(2.0 * PI * carrierFreq2 * t)
                // Mix 48% dry + 52% ring-modulated so words stay crystal clear while sounding robotic
                val ring = resonated * (0.48f + 0.52f * mod.toFloat())
                // Slight soft saturation + clean speaker boost
                val shaped = tanh((ring * 1.45f).toDouble()).toFloat()
                outSamples[i] = (shaped * 30500f).toInt().coerceIn(-32767, 32767).toShort()
            }

            writeMono16BitWav(outputWav, header.sampleRate, outSamples)
            outputWav.exists() && outputWav.length() > 44L
        }.getOrDefault(false)
    }

    private data class WavHeader(
        val sampleRate: Int,
        val channels: Int,
        val bitsPerSample: Int,
        val dataOffset: Int,
        val dataSize: Int
    )

    private fun parseWavHeader(bytes: ByteArray): WavHeader? {
        if (String(bytes, 0, 4, Charsets.US_ASCII) != "RIFF" ||
            String(bytes, 8, 4, Charsets.US_ASCII) != "WAVE"
        ) {
            return null
        }

        var pos = 12
        var sampleRate = 0
        var channels = 0
        var bitsPerSample = 0
        var dataOffset = -1
        var dataSize = 0

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = buf.getInt(pos + 4)
            if (chunkSize < 0 || pos + 8 + chunkSize > bytes.size) break

            when (id) {
                "fmt " -> if (chunkSize >= 16) {
                    val audioFormat = buf.getShort(pos + 8).toInt() and 0xFFFF
                    if (audioFormat != 1) return null // PCM only
                    channels = buf.getShort(pos + 10).toInt() and 0xFFFF
                    sampleRate = buf.getInt(pos + 12)
                    bitsPerSample = buf.getShort(pos + 22).toInt() and 0xFFFF
                }
                "data" -> {
                    dataOffset = pos + 8
                    dataSize = chunkSize
                    break
                }
            }
            pos += 8 + chunkSize + (chunkSize and 1)
        }

        return if (sampleRate > 0 && channels > 0 && bitsPerSample > 0 && dataOffset >= 0 && dataSize > 0) {
            WavHeader(sampleRate, channels, bitsPerSample, dataOffset, dataSize)
        } else {
            null
        }
    }

    private fun writeMono16BitWav(outFile: File, sampleRate: Int, samples: ShortArray) {
        val dataSize = samples.size * 2
        val totalSize = 36 + dataSize
        val out = ByteArrayOutputStream(44 + dataSize)

        fun writeStr(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }

        writeStr("RIFF")
        writeIntLE(totalSize)
        writeStr("WAVE")
        writeStr("fmt ")
        writeIntLE(16)
        writeShortLE(1) // PCM
        writeShortLE(1) // Mono
        writeIntLE(sampleRate)
        writeIntLE(sampleRate * 2)
        writeShortLE(2)
        writeShortLE(16)
        writeStr("data")
        writeIntLE(dataSize)
        for (s in samples) {
            writeShortLE(s.toInt())
        }
        outFile.writeBytes(out.toByteArray())
    }
}
