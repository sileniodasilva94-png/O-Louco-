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

    @Test
    fun car3DModel_hasAll9SystemsAndExplodesOutward() {
        val parts = com.example.workshop.CarSystemPart.entries
        assertEquals(9, parts.size)
        val assembled = com.example.workshop.Car3DMath.explodedCenter(com.example.workshop.CarSystemPart.MOTOR, 0f)
        val exploded = com.example.workshop.Car3DMath.explodedCenter(com.example.workshop.CarSystemPart.MOTOR, 1f)
        assertEquals(com.example.workshop.CarSystemPart.MOTOR.baseX, assembled.x, 0.001f)
        assertTrue(exploded.y > assembled.y)
    }

    @Test
    fun handGestureProcessor_classifiesPointPinchOpenAndTwoHandZoom() {
        val proc = com.example.gesture.HandGestureProcessor()
        // Pointing gesture
        val p1 = com.example.gesture.TrackedHandPoint(0.5f, 0.5f, 0.4f, 0.4f, 0.6f, 0.6f, 0.35f, 0.04f)
        assertEquals(com.example.gesture.HandGestureType.POINT, proc.classifyFromHands(listOf(p1)).gesture)
        // Pinch grab triggers click
        val pinch = com.example.gesture.TrackedHandPoint(0.5f, 0.5f, 0.45f, 0.45f, 0.55f, 0.55f, 0.72f, 0.04f)
        val pinchState = proc.classifyFromHands(listOf(pinch))
        assertEquals(com.example.gesture.HandGestureType.PINCH_GRAB, pinchState.gesture)
        assertTrue(pinchState.clickTriggered)
        // Open hand release
        val open = com.example.gesture.TrackedHandPoint(0.5f, 0.5f, 0.2f, 0.2f, 0.8f, 0.8f, 0.40f, 0.16f)
        assertEquals(com.example.gesture.HandGestureType.OPEN_RELEASE, proc.classifyFromHands(listOf(open)).gesture)
        // Two hands -> ZOOM
        val hA = com.example.gesture.TrackedHandPoint(0.25f, 0.5f, 0.15f, 0.4f, 0.35f, 0.6f, 0.4f, 0.05f)
        val hB = com.example.gesture.TrackedHandPoint(0.75f, 0.5f, 0.65f, 0.4f, 0.85f, 0.6f, 0.4f, 0.05f)
        assertEquals(com.example.gesture.HandGestureType.ZOOM, proc.classifyFromHands(listOf(hA, hB)).gesture)
    }

    @Test
    fun twoResultSearch_alwaysReturnsStrictlyTwoValidLinkedImagedItems() {
        val emptyCase = com.example.ai.TwoResultSearchEngine.enforceExactlyTwo("motor v8", emptyList())
        assertEquals(2, emptyCase.size)
        emptyCase.forEach {
            assertTrue(it.linkUrl.startsWith("https://"))
            assertTrue(it.title.isNotBlank())
        }

        val many = (1..5).map { i ->
            com.example.ai.VisualSearchCardItem(
                title = "Item $i",
                summary = "Resumo $i",
                linkUrl = "https://example.com/$i",
                imageUrl = "https://example.com/img$i.jpg"
            )
        }
        val capped = com.example.ai.TwoResultSearchEngine.enforceExactlyTwo("carro", many)
        assertEquals(2, capped.size)
    }

    @Test
    fun elevenLabsClient_rejectsBlankKeyCleanly() = kotlinx.coroutines.runBlocking {
        val res = com.example.voice.ElevenLabsClient.fetchAvailableVoices("   ")
        assertFalse(res.success)
        assertTrue(res.voices.isEmpty())
        assertTrue(res.message.contains("ElevenLabs"))
    }
}
