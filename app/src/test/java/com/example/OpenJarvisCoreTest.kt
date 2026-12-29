package com.example

import com.example.openjarvis.JarvisAgentType
import com.example.openjarvis.JarvisEngineType
import com.example.openjarvis.JarvisPreset
import com.example.openjarvis.JarvisWorkMode
import com.example.openjarvis.OpenJarvisCatalog
import com.example.openjarvis.OpenJarvisConfigState
import com.example.openjarvis.OpenJarvisPart
import com.example.openjarvis.OpenJarvisRouter
import com.example.openjarvis.PerformanceProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenJarvisCoreTest {

    @Test
    fun catalog_hasAllRequiredOpenJarvisEntities() {
        assertEquals(5, OpenJarvisPart.entries.size)
        assertEquals(9, JarvisAgentType.entries.size) // 8 Stanford + Mecânico
        assertEquals(3, JarvisWorkMode.entries.size)
        assertEquals(6, JarvisPreset.entries.size)
        assertEquals(9, JarvisEngineType.entries.size)
        assertEquals(9, OpenJarvisCatalog.carParts.size)
        assertEquals(8, OpenJarvisCatalog.defaultSkills.size)
        assertEquals(9, OpenJarvisCatalog.defaultDataSources.size)
    }

    @Test
    fun router_scoresEasyLowerThanHard_andRoutesLocallyOnBatterySaver() {
        val easy = OpenJarvisRouter.scoreDifficulty("oi")
        val hard = OpenJarvisRouter.scoreDifficulty(
            "Escreva um algoritmo em Kotlin com arquitetura limpa e analise o erro da API SQL para pesquisa profunda"
        )
        assertTrue("Expected easy ($easy) < hard ($hard)", easy < hard)

        val batteryCfg = OpenJarvisConfigState(performanceProfile = PerformanceProfile.BATTERY_SAVER)
        val easyDecision = OpenJarvisRouter.decide("que horas sao", batteryCfg)
        assertTrue(easyDecision.useLocal)
        assertEquals(0.0, easyDecision.estimatedCostBrl, 0.0001)

        val maxCfg = OpenJarvisConfigState(performanceProfile = PerformanceProfile.MAX_PERFORMANCE)
        val hardDecision = OpenJarvisRouter.decide("Explica em detalhe a arquitetura do motor V8 biturbo e compara com codigo hibrido", maxCfg)
        assertFalse(hardDecision.useLocal)
    }

    @Test
    fun router_validatesServerUrlsSafely() {
        assertTrue(OpenJarvisRouter.isValidServerUrl("https://api.openai.com/v1"))
        assertTrue(OpenJarvisRouter.isValidServerUrl("http://127.0.0.1:11434", allowLoopbackHttp = true))
        assertTrue(OpenJarvisRouter.isValidServerUrl("http://localhost:8000/v1", allowLoopbackHttp = true))
        assertFalse(OpenJarvisRouter.isValidServerUrl("http://example.com/api", allowLoopbackHttp = true))
        assertFalse(OpenJarvisRouter.isValidServerUrl("javascript:alert(1)"))
        assertFalse(OpenJarvisRouter.isValidServerUrl(""))
    }
}
