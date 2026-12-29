package com.example

import com.example.ai.RaphaelSmartSolver
import com.example.system.RaphaelToolbox
import com.example.system.RaphaelUiAutomationEngine
import com.example.voice.RaphaelVoiceBus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RaphaelCoreAuditTest {

    @Test
    fun smartSolver_unitConversions_mixedShortAndLongForms() {
        assertEquals("5 km = 5000 metros.", RaphaelSmartSolver.trySolve("5 km para metros"))
        assertEquals("2 m = 200 cm.", RaphaelSmartSolver.trySolve("2 m para cm"))
        assertEquals("100 centimetros = 1 metros.", RaphaelSmartSolver.trySolve("100 centimetros para m"))
        assertEquals("3 kg = 3000 gramas.", RaphaelSmartSolver.trySolve("3 kg para gramas"))
        assertEquals("30 c = 86 °F.", RaphaelSmartSolver.trySolve("30 c para fahrenheit"))
        assertEquals("86 fahrenheit = 30 °C.", RaphaelSmartSolver.trySolve("86 fahrenheit para c"))
        assertEquals("2 horas = 120 minutos.", RaphaelSmartSolver.trySolve("2 horas para minutos"))
        assertEquals("90 s = 1.5 minutos.", RaphaelSmartSolver.trySolve("90 s para min"))
        assertEquals("2 gb = 2048 MB.", RaphaelSmartSolver.trySolve("2 gb para mb"))
        assertEquals("1024 kb = 1 MB.", RaphaelSmartSolver.trySolve("1024 kb para mb"))
    }

    @Test
    fun smartSolver_mathPercentagesAndStrayX() {
        assertEquals("20% de 500 = 100.", RaphaelSmartSolver.trySolve("quanto é 20% de 500"))
        assertEquals("√81 = 9.", RaphaelSmartSolver.trySolve("raiz de 81"))
        assertEquals("Cálculo: 12 x 4 = 48.", RaphaelSmartSolver.trySolve("12 x 4"))
        assertTrue(RaphaelSmartSolver.trySolve("desconto de 10% em 200")?.contains("180") == true)
        assertTrue(RaphaelSmartSolver.trySolve("media de 10, 20 e 30")?.contains("20") == true)
        // Stray 'x' without digits flanking it must not trigger arithmetic evaluation
        assertNull(RaphaelSmartSolver.trySolve("xxx"))
        assertNull(RaphaelSmartSolver.trySolve("12x"))
    }

    @Test
    fun smartSolver_parseTeachRoutineCommand_bothPatterns() {
        val r1 = RaphaelSmartSolver.parseTeachRoutineCommand(
            "aprende que quando eu disser modo noite faz baixar volume e desligar lanterna"
        )
        assertNotNull(r1)
        assertEquals("modo noite", r1?.trigger)
        assertEquals(listOf("baixar volume", "desligar lanterna"), r1?.steps)

        val r2 = RaphaelSmartSolver.parseTeachRoutineCommand(
            "memoriza rotina trabalho: briefing e abre whatsapp"
        )
        assertNotNull(r2)
        assertEquals("trabalho", r2?.trigger)
        assertEquals(listOf("briefing", "abre whatsapp"), r2?.steps)
    }

    @Test
    fun uiAutomation_blocksSensitivePackages_andAllowsRegularApps() {
        assertTrue(RaphaelUiAutomationEngine.isPackageBlocked("com.android.settings"))
        assertTrue(RaphaelUiAutomationEngine.isPackageBlocked("com.android.vending"))
        assertTrue(RaphaelUiAutomationEngine.isPackageBlocked("com.android.permissioncontroller"))
        assertTrue(RaphaelUiAutomationEngine.isPackageBlocked("com.example.bankapp"))
        assertTrue(RaphaelUiAutomationEngine.isPackageBlocked("com.wallet.pay"))
        assertTrue(RaphaelUiAutomationEngine.isPackageBlocked("com.google.android.apps.authenticator2"))

        assertFalse(RaphaelUiAutomationEngine.isPackageBlocked("com.whatsapp"))
        assertFalse(RaphaelUiAutomationEngine.isPackageBlocked("com.android.chrome"))
        assertFalse(RaphaelUiAutomationEngine.isPackageBlocked("com.google.android.youtube"))
    }

    @Test
    fun toolbox_evaluateMath_operationsAndErrors() {
        assertEquals(14.0, RaphaelToolbox.evaluateMath("2+3*4").getOrThrow(), 0.0001)
        assertEquals(20.0, RaphaelToolbox.evaluateMath("(2+3)*4").getOrThrow(), 0.0001)
        assertEquals(5.0, RaphaelToolbox.evaluateMath("10/2").getOrThrow(), 0.0001)
        assertEquals(8.0, RaphaelToolbox.evaluateMath("2^3").getOrThrow(), 0.0001)
        assertEquals(1.0, RaphaelToolbox.evaluateMath("10%3").getOrThrow(), 0.0001)
        assertTrue(RaphaelToolbox.evaluateMath("10/0").isFailure)
        assertTrue(RaphaelToolbox.evaluateMath("  ").isFailure)
    }

    @Test
    fun voiceBus_normalizationAndEchoRejection() {
        assertEquals("raphael abre whatsapp", RaphaelVoiceBus.normalizeCommandText("  Raphael, abre WhatsApp! "))
        RaphaelVoiceBus.recordSpokenText("A bateria está em oitenta por cento e o carregador está ligado.")
        RaphaelVoiceBus.markSpeechFinished()
        assertTrue(RaphaelVoiceBus.isEchoOfLastSpeech("bateria está em oitenta por cento"))
        assertFalse(RaphaelVoiceBus.isEchoOfLastSpeech("abre o youtube agora"))
    }
}
