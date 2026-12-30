package com.example

import com.example.openjarvis.JarvisAgentType
import com.example.openjarvis.JarvisEngineType
import com.example.openjarvis.JarvisPreset
import com.example.openjarvis.JarvisWorkMode
import com.example.openjarvis.OpenJarvisActionPlanner
import com.example.openjarvis.OpenJarvisCatalog
import com.example.openjarvis.OpenJarvisConfigState
import com.example.openjarvis.OpenJarvisPart
import com.example.openjarvis.OpenJarvisRouter
import com.example.openjarvis.PerformanceProfile
import com.example.openjarvis.RaphaelUniversalDownloader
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
        assertFalse(OpenJarvisRouter.isValidServerUrl("http://localhost.evil.com/api", allowLoopbackHttp = true))
        assertFalse(OpenJarvisRouter.isValidServerUrl("javascript:alert(1)"))
        assertFalse(OpenJarvisRouter.isValidServerUrl(""))
    }

    @Test
    fun actionPlanner_detectsIntentsAndDownloadRequests() {
        assertTrue(OpenJarvisActionPlanner.isDownloadRequest("baixa https://example.com/video.mp4"))
        assertEquals("DOWNLOAD", OpenJarvisActionPlanner.detectIntent("baixa https://example.com/foto.png"))
        assertEquals("MECHANIC_3D", OpenJarvisActionPlanner.detectIntent("como desmontar o motor do carro"))
        assertEquals("CODE_ACT", OpenJarvisActionPlanner.detectIntent("corrige esse bug em kotlin"))
        assertEquals("DEEP_RESEARCH", OpenJarvisActionPlanner.detectIntent("pesquisa noticias sobre energia"))
        assertEquals("BRIEFING", OpenJarvisActionPlanner.detectIntent("bom dia faz meu briefing"))
        assertEquals("CHAT", OpenJarvisActionPlanner.detectIntent("olá tudo bem?"))
        assertEquals(
            "https://example.com/a.mp4",
            OpenJarvisActionPlanner.extractFirstHttpsUrl("por favor baixa https://example.com/a.mp4.")
        )
    }

    @Test
    fun universalDownloader_enforcesSafeHttpsAndSanitizesNames() {
        assertTrue(RaphaelUniversalDownloader.isSafeDownloadUrl("https://cdn.example.com/clip.mp4"))
        assertFalse(RaphaelUniversalDownloader.isSafeDownloadUrl("http://cdn.example.com/clip.mp4"))
        assertFalse(RaphaelUniversalDownloader.isSafeDownloadUrl("https://127.0.0.1/secret.pdf"))
        assertFalse(RaphaelUniversalDownloader.isSafeDownloadUrl("https://192.168.1.5/file.zip"))
        assertFalse(RaphaelUniversalDownloader.isSafeDownloadUrl("https://169.254.169.254/latest/meta-data"))
        assertEquals(
            "video_legal.mp4",
            RaphaelUniversalDownloader.sanitizeFileName("https://cdn.example.com/dir/video legal.mp4?token=123#top")
        )
        assertEquals(
            "arquivo_seguro.pdf",
            RaphaelUniversalDownloader.sanitizeFileName("../../arquivo:seguro.pdf")
        )
    }

    @Test
    fun enginesAndElevenLabs_exposeConditionalKeysOfficialLinksAndFreeVoices() {
        assertFalse(JarvisEngineType.GEMINI_CLOUD.requiresApiKey)
        assertTrue(JarvisEngineType.GEMINI_CLOUD.officialKeyUrl.isBlank())
        assertFalse(JarvisEngineType.OLLAMA.requiresApiKey)
        assertTrue(JarvisEngineType.OLLAMA.officialKeyUrl.startsWith("https://"))
        listOf(
            JarvisEngineType.OPENAI,
            JarvisEngineType.ANTHROPIC,
            JarvisEngineType.OPENROUTER,
            JarvisEngineType.MINIMAX
        ).forEach { eng ->
            assertTrue("${eng.name} should require API key", eng.requiresApiKey)
            assertTrue("${eng.name} should have HTTPS official URL", eng.officialKeyUrl.startsWith("https://"))
        }
        assertEquals("https://api.anthropic.com/v1", JarvisEngineType.ANTHROPIC.defaultUrl)
        assertTrue(com.example.openjarvis.ElevenLabsVoiceManager.freeTierVoices.size >= 8)
    }

    @Test
    fun serverTemplates_exposeAllLiveServersWithSafeCode() {
        val templates = com.example.openjarvis.OpenJarvisServerTemplates.all
        assertEquals(5, templates.size)
        templates.forEach { tpl ->
            assertTrue("${tpl.id} should have HTTPS officialUrl", tpl.officialUrl.startsWith("https://"))
            assertTrue("${tpl.id} should have non-blank code", tpl.code.isNotBlank())
            assertFalse("${tpl.id} must not hardcode sk- keys", tpl.code.contains("sk-"))
        }
        val oj = templates.first { it.id == "openjarvis_py" }
        assertTrue(oj.code.contains("/health"))
        assertTrue(oj.code.contains("/v1/chat/completions"))
        assertTrue(oj.code.contains("OPENJARVIS_TOKEN"))
    }
}

