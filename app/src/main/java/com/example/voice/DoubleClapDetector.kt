package com.example.voice

import kotlin.math.max

/**
 * Lightweight, zero-allocation acoustic double-clap detector for 16 kHz PCM RMS frames.
 * Triggers when two sharp transient spikes separated by a quiet dip occur within [minGapMs]..[maxGapMs].
 * Safe against continuous speech/music because it requires a crisp return to quiet between claps.
 */
class DoubleClapDetector(
    private val minGapMs: Long = 180L,
    private val maxGapMs: Long = 800L,
    private val cooldownMs: Long = 1600L,
    private val minPeakRms: Double = 2600.0
) {
    private var ambientRms: Double = 260.0
    private var inSpike: Boolean = false
    private var firstClapAtMs: Long = 0L
    private var lastTriggerAtMs: Long = -cooldownMs
    private var sawQuietAfterFirst: Boolean = false

    fun reset() {
        inSpike = false
        firstClapAtMs = 0L
        sawQuietAfterFirst = false
    }

    /**
     * Feeds one RMS amplitude reading at [nowMs]. Returns true exactly once when a double-clap is confirmed.
     */
    fun onFrame(rms: Double, nowMs: Long): Boolean {
        if (nowMs - lastTriggerAtMs < cooldownMs) {
            return false
        }

        val spikeThreshold = max(ambientRms * 4.5, minPeakRms)
        val quietThreshold = max(ambientRms * 1.9, minPeakRms * 0.35)

        if (firstClapAtMs > 0L && (nowMs - firstClapAtMs) > maxGapMs) {
            firstClapAtMs = 0L
            sawQuietAfterFirst = false
        }

        if (!inSpike) {
            if (rms >= spikeThreshold) {
                inSpike = true
                if (firstClapAtMs == 0L) {
                    firstClapAtMs = nowMs
                    sawQuietAfterFirst = false
                } else if (sawQuietAfterFirst) {
                    val gap = nowMs - firstClapAtMs
                    if (gap in minGapMs..maxGapMs) {
                        firstClapAtMs = 0L
                        sawQuietAfterFirst = false
                        lastTriggerAtMs = nowMs
                        return true
                    } else {
                        firstClapAtMs = nowMs
                        sawQuietAfterFirst = false
                    }
                }
            } else {
                if (firstClapAtMs > 0L && rms <= quietThreshold) {
                    sawQuietAfterFirst = true
                }
                ambientRms = (ambientRms * 0.94 + rms * 0.06).coerceIn(150.0, 1400.0)
            }
        } else {
            if (rms <= quietThreshold) {
                inSpike = false
                if (firstClapAtMs > 0L) {
                    sawQuietAfterFirst = true
                }
            }
        }
        return false
    }
}
