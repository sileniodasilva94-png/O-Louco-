package com.example

import android.speech.SpeechRecognizer
import com.example.ai.RaphaelSmartSolver
import com.example.config.HologramThemePalette
import com.example.notifications.RaphaelNotificationStore
import com.example.system.RaphaelUiAutomationEngine
import com.example.voice.DoubleClapDetector
import com.example.voice.RaphaelVoiceBus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RaphaelCoreTests {

    @Test
    fun doubleClapDetector_triggersOnTwoSharpClaps() {
        val detector = DoubleClapDetector(minGapMs = 180L, maxGapMs = 800L, cooldownMs = 1500L, minPeakRms = 2500.0)
        // Ambient quiet
        assertFalse(detector.onFrame(200.0, 100L))
        // First clap spike
        assertFalse(detector.onFrame(4200.0, 200L))
        // Quiet gap between claps
        assertFalse(detector.onFrame(180.0, 320L))
        assertFalse(detector.onFrame(180.0, 400L))
        // Second clap spike inside 180..800ms window -> TRUE
        assertTrue(detector.onFrame(4500.0, 520L))
        // Immediate third clap inside cooldown -> FALSE
        assertFalse(detector.onFrame(180.0, 620L))
        assertFalse(detector.onFrame(4500.0, 750L))
    }

    @Test
    fun doubleClapDetector_ignoresSustainedLoudSpeechOrNoise() {
        val detector = DoubleClapDetector()
        var triggered = false
        for (i in 0 until 20) {
            if (detector.onFrame(3500.0, 100L + i * 50L)) triggered = true
        }
        assertFalse("Sustained loud sound must never trigger double-clap wake", triggered)
    }

    @Test
    fun notificationPrivacyFilter_blocksPasswordsAndOtps() {
        assertTrue(RaphaelNotificationStore.isSensitiveNotificationText("O seu código de verificação é 123456"))
        assertTrue(RaphaelNotificationStore.isSensitiveNotificationText("Your OTP passcode is 9988"))
        assertTrue(RaphaelNotificationStore.isSensitiveNotificationText("Não partilhe a sua senha bancária"))
        assertFalse(RaphaelNotificationStore.isSensitiveNotificationText("Reunião às 15h na sala principal"))
        assertFalse(RaphaelNotificationStore.isSensitiveNotificationText("Bom dia! Cheguei ao trabalho."))
    }

    @Test
    fun uiAutomationEngine_blocksSensitivePackagesAndTracksDisconnected() {
        assertTrue(RaphaelUiAutomationEngine.isPackageBlocked("com.android.settings"))
        assertTrue(RaphaelUiAutomationEngine.isPackageBlocked("com.google.android.permissioncontroller"))
        assertTrue(RaphaelUiAutomationEngine.isPackageBlocked("com.android.packageinstaller"))
        assertTrue(RaphaelUiAutomationEngine.isPackageBlocked("com.example.mybank.app"))
        assertTrue(RaphaelUiAutomationEngine.isPackageBlocked("com.google.android.apps.walletnfcrel"))
        assertFalse(RaphaelUiAutomationEngine.isPackageBlocked("com.whatsapp"))
        assertFalse(RaphaelUiAutomationEngine.isPackageBlocked("com.spotify.music"))
        assertFalse(RaphaelUiAutomationEngine.isConnected())
    }

    @Test
    fun voiceBus_resetsCleanlyAndFormatsErrorLabels() {
        RaphaelVoiceBus.setProcessing(true)
        assertTrue(RaphaelVoiceBus.isProcessing())
        RaphaelVoiceBus.resetForDirectMicTap()
        assertFalse(RaphaelVoiceBus.isProcessing())

        assertTrue(RaphaelVoiceBus.speechErrorLabel(SpeechRecognizer.ERROR_AUDIO).contains("áudio"))
        assertTrue(RaphaelVoiceBus.speechErrorLabel(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS).contains("Permissão"))
        assertEquals("olá raphael abrir whatsapp", RaphaelVoiceBus.normalizeCommandText("  Olá, Raphael! Abrir WhatsApp? "))
    }

    @Test
    fun themePalettes_includeChatGptAndAmberWithValidHex() {
        val entries = HologramThemePalette.entries
        assertTrue(entries.contains(HologramThemePalette.CHATGPT_DARK))
        assertTrue(entries.contains(HologramThemePalette.AMBER_JARVIS))
        entries.forEach { palette ->
            assertTrue("Palette ${palette.name} must have valid #RRGGBB hex", palette.hex.matches(Regex("^#[0-9A-Fa-f]{6}$")))
        }
    }

    @Test
    fun smartSolver_handlesMathAndDiscounts() {
        val calc = RaphaelSmartSolver.trySolve("quanto é 25 * 4")
        assertNotNull(calc)
        assertTrue(calc!!.contains("100"))

        val pct = RaphaelSmartSolver.trySolve("20% de 500")
        assertNotNull(pct)
        assertTrue(pct!!.contains("100"))
    }
}
