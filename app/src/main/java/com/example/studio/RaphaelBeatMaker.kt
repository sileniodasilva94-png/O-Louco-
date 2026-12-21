package com.example.studio

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

data class GeneratedMediaResult(
    val uriString: String,
    val displayName: String,
    val summary: String,
    val isVideo: Boolean
)

/**
 * Pure on-device WAV beat & instrumental synthesizer (16-bit PCM, 22050 Hz, mono).
 * Zero external dependencies, zero API keys, works completely offline on 32-bit Android.
 */
object RaphaelBeatMaker {

    private const val SAMPLE_RATE = 22050

    suspend fun generateInstrumentalWav(
        context: Context,
        title: String,
        genre: String,
        mood: String,
        bpmText: String,
        bars: Int = 8
    ): Result<GeneratedMediaResult> = withContext(Dispatchers.IO) {
        runCatching {
            val bpm = Regex("\\d+").find(bpmText)?.value?.toIntOrNull()?.coerceIn(65, 160) ?: 115
            val secondsPerBeat = 60.0 / bpm
            val totalBeats = bars * 4
            val totalSeconds = (totalBeats * secondsPerBeat).coerceIn(8.0, 28.0)
            val totalSamples = (totalSeconds * SAMPLE_RATE).toInt()
            val samples = DoubleArray(totalSamples)

            val rng = Random(title.hashCode() xor genre.hashCode())
            val isMinor = mood.contains("Melanc", true) || mood.contains("Motiv", true) ||
                genre.contains("Trap", true) || genre.contains("Rap", true)
            val rootFreq = when {
                genre.contains("Kizomba", true) -> 130.81 // C3
                genre.contains("Afro", true) -> 146.83 // D3
                genre.contains("Lo-Fi", true) -> 138.59 // C#3
                genre.contains("Rock", true) -> 110.00 // A2
                else -> 130.81
            }
            val chordProg = if (isMinor) {
                arrayOf(
                    intArrayOf(0, 3, 7),    // i
                    intArrayOf(8, 12, 15),  // VI
                    intArrayOf(3, 7, 10),   // III
                    intArrayOf(10, 14, 17)  // VII
                )
            } else {
                arrayOf(
                    intArrayOf(0, 4, 7),    // I
                    intArrayOf(7, 11, 14),  // V
                    intArrayOf(9, 12, 16),  // vi
                    intArrayOf(5, 9, 12)    // IV
                )
            }

            // 1. Drums & percussion patterns (16th-note grid per bar)
            val sixteenthSec = secondsPerBeat / 4.0
            val kickSteps = when {
                genre.contains("Kizomba", true) -> setOf(0, 3, 6, 8, 11, 14)
                genre.contains("Afro", true) -> setOf(0, 3, 6, 10, 12)
                genre.contains("Eletr", true) || genre.contains("Pop", true) -> setOf(0, 4, 8, 12)
                else -> setOf(0, 6, 10)
            }
            val snareSteps = when {
                genre.contains("Kizomba", true) -> setOf(4, 12)
                genre.contains("Afro", true) -> setOf(4, 11, 14)
                else -> setOf(4, 12)
            }
            val hatSteps = if (genre.contains("Trap", true) || genre.contains("Rap", true)) {
                (0 until 16).filter { it % 2 == 0 || it == 13 || it == 15 }.toSet()
            } else {
                setOf(0, 2, 4, 6, 8, 10, 12, 14)
            }

            val totalSteps = bars * 16
            for (step in 0 until totalSteps) {
                val stepInBar = step % 16
                val startSample = (step * sixteenthSec * SAMPLE_RATE).toInt()
                if (startSample >= totalSamples) break

                if (stepInBar in kickSteps) {
                    addKick(samples, startSample, if (genre.contains("Trap", true)) 0.72 else 0.62)
                }
                if (stepInBar in snareSteps) {
                    addSnare(samples, startSample, rng, 0.34)
                }
                if (stepInBar in hatSteps) {
                    addHat(samples, startSample, rng, if (stepInBar % 4 == 2) 0.14 else 0.09)
                }
            }

            // 2. Warm chord pad + bassline per bar
            for (bar in 0 until bars) {
                val chord = chordProg[bar % chordProg.size]
                val barStartSec = bar * 4.0 * secondsPerBeat
                val barStartSample = (barStartSec * SAMPLE_RATE).toInt()
                val barLenSamples = (4.0 * secondsPerBeat * SAMPLE_RATE).toInt()

                val bassFreq = semitone(rootFreq, chord[0]) * 0.5
                addBassBar(samples, barStartSample, barLenSamples, bassFreq, 0.36)

                for (semi in chord) {
                    val f = semitone(rootFreq, semi) * 2.0
                    addPadTone(samples, barStartSample, barLenSamples, f, 0.10)
                }

                // Light top melody arpeggio
                val arpStepSamples = (secondsPerBeat * 0.5 * SAMPLE_RATE).toInt()
                for (n in 0 until 8) {
                    val noteSemi = chord[n % chord.size] + if (n % 4 == 3) 12 else 0
                    val noteFreq = semitone(rootFreq, noteSemi) * 4.0
                    val ns = barStartSample + n * arpStepSamples
                    if (ns < totalSamples) {
                        addPluck(samples, ns, arpStepSamples, noteFreq, 0.09)
                    }
                }
            }

            // 3. Soft limiter & convert to 16-bit PCM WAV bytes
            val pcmBytes = ByteArray(totalSamples * 2)
            for (i in 0 until totalSamples) {
                val limited = tanh(samples[i] * 0.92).coerceIn(-0.98, 0.98)
                val s = (limited * 32767.0).toInt().toShort()
                pcmBytes[i * 2] = (s.toInt() and 0xFF).toByte()
                pcmBytes[i * 2 + 1] = ((s.toInt() shr 8) and 0xFF).toByte()
            }

            val safeTitle = title.replace(Regex("[^a-zA-Z0-9_]"), "_").take(24).ifBlank { "Beat" }
            val fileName = "Raphael_${safeTitle}_${bpm}BPM_${System.currentTimeMillis()}.wav"
            val savedUri = saveWav(context, fileName, pcmBytes)

            GeneratedMediaResult(
                uriString = savedUri.toString(),
                displayName = "$title ($genre • $bpm BPM)",
                summary = "Instrumental WAV criado (${totalSeconds.toInt()}s • $genre • $bpm BPM) e guardado em Música/RaphaelAI.",
                isVideo = false
            )
        }
    }

    private fun semitone(base: Double, semitones: Int): Double =
        base * Math.pow(2.0, semitones / 12.0)

    private fun addKick(buf: DoubleArray, start: Int, amp: Double) {
        val len = (SAMPLE_RATE * 0.28).toInt()
        var phase = 0.0
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= buf.size) break
            val t = i.toDouble() / SAMPLE_RATE
            val freq = 48.0 + 135.0 * exp(-t * 28.0)
            phase += 2.0 * PI * freq / SAMPLE_RATE
            buf[idx] += sin(phase) * exp(-t * 9.5) * amp
        }
    }

    private fun addSnare(buf: DoubleArray, start: Int, rng: Random, amp: Double) {
        val len = (SAMPLE_RATE * 0.16).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= buf.size) break
            val t = i.toDouble() / SAMPLE_RATE
            val noise = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 22.0)
            val body = sin(2.0 * PI * 185.0 * t) * exp(-t * 32.0)
            buf[idx] += (noise * 0.72 + body * 0.35) * amp
        }
    }

    private fun addHat(buf: DoubleArray, start: Int, rng: Random, amp: Double) {
        val len = (SAMPLE_RATE * 0.055).toInt()
        var prev = 0.0
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= buf.size) break
            val t = i.toDouble() / SAMPLE_RATE
            val raw = rng.nextDouble() * 2.0 - 1.0
            val hp = raw - prev * 0.85
            prev = raw
            buf[idx] += hp * exp(-t * 58.0) * amp
        }
    }

    private fun addBassBar(buf: DoubleArray, start: Int, len: Int, freq: Double, amp: Double) {
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= buf.size) break
            val t = i.toDouble() / SAMPLE_RATE
            val env = (t * 20.0).coerceAtMost(1.0) * exp(-t * 0.85)
            val wave = sin(2.0 * PI * freq * t) + 0.25 * sin(2.0 * PI * freq * 2.0 * t)
            buf[idx] += wave * env * amp
        }
    }

    private fun addPadTone(buf: DoubleArray, start: Int, len: Int, freq: Double, amp: Double) {
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= buf.size) break
            val p = i.toDouble() / len.coerceAtLeast(1)
            val env = sin(p * PI).coerceAtLeast(0.0)
            val t = i.toDouble() / SAMPLE_RATE
            buf[idx] += sin(2.0 * PI * freq * t) * env * amp
        }
    }

    private fun addPluck(buf: DoubleArray, start: Int, len: Int, freq: Double, amp: Double) {
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= buf.size) break
            val t = i.toDouble() / SAMPLE_RATE
            val env = (t * 80.0).coerceAtMost(1.0) * exp(-t * 7.2)
            buf[idx] += (sin(2.0 * PI * freq * t) + 0.2 * sin(2.0 * PI * freq * 3.0 * t)) * env * amp
        }
    }

    private fun saveWav(context: Context, fileName: String, pcmData: ByteArray): Uri {
        val header = buildWavHeader(pcmData.size, SAMPLE_RATE, 1, 16)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/RaphaelAI")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(header)
                    out.write(pcmData)
                }
                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                return uri
            }
        }
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "RaphaelAI").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(pcmData)
        }
        return Uri.fromFile(file)
    }

    private fun buildWavHeader(dataSize: Int, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val totalDataLen = dataSize + 36
        val h = ByteArray(44)
        fun writeAscii(offset: Int, text: String) = text.toByteArray().copyInto(h, offset)
        fun writeIntLE(offset: Int, v: Int) {
            h[offset] = (v and 0xFF).toByte()
            h[offset + 1] = ((v shr 8) and 0xFF).toByte()
            h[offset + 2] = ((v shr 16) and 0xFF).toByte()
            h[offset + 3] = ((v shr 24) and 0xFF).toByte()
        }
        fun writeShortLE(offset: Int, v: Int) {
            h[offset] = (v and 0xFF).toByte()
            h[offset + 1] = ((v shr 8) and 0xFF).toByte()
        }
        writeAscii(0, "RIFF")
        writeIntLE(4, totalDataLen)
        writeAscii(8, "WAVE")
        writeAscii(12, "fmt ")
        writeIntLE(16, 16)
        writeShortLE(20, 1) // PCM
        writeShortLE(22, channels)
        writeIntLE(24, sampleRate)
        writeIntLE(28, byteRate)
        writeShortLE(32, channels * bitsPerSample / 8)
        writeShortLE(34, bitsPerSample)
        writeAscii(36, "data")
        writeIntLE(40, dataSize)
        return h
    }
}
