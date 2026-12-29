package com.example.openjarvis

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import com.example.security.RaphaelSecretVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Local/Cloud difficulty router (0.0 - 1.0), real device telemetry reader,
 * diagnostic Doctor, performance Bench, and loopback status server (Serve).
 */
object OpenJarvisRouter {

    private val hardKeywords = listOf(
        "codigo", "código", "kotlin", "python", "arquitetura", "algoritmo", "debug", "erro",
        "pesquisa profunda", "comparar", "analise", "análise", "explica em detalhe", "contrato",
        "matematica avancada", "equacao", "projeto completo", "motor", "esquema", "api", "sql"
    )
    private val easyKeywords = listOf(
        "oi", "ola", "olá", "bom dia", "boa tarde", "boa noite", "hora", "horas", "data",
        "bateria", "obrigado", "valeu", "status", "ok", "sim", "nao", "não", "piada",
        "lanterna", "volume", "desmontar", "montar"
    )

    fun scoreDifficulty(prompt: String): Float {
        val text = prompt.trim().lowercase(Locale.ROOT)
        if (text.isBlank()) return 0.1f
        var score = 0.25f
        when {
            text.length > 260 -> score += 0.35f
            text.length > 120 -> score += 0.22f
            text.length > 50 -> score += 0.10f
            text.length <= 20 -> score -= 0.12f
        }
        val hardHits = hardKeywords.count { text.contains(it) }
        val easyHits = easyKeywords.count { text == it || text.startsWith("$it ") }
        score += (hardHits * 0.16f).coerceAtMost(0.45f)
        if (easyHits > 0 && hardHits == 0) score -= 0.20f
        if (text.contains("```") || text.contains("http")) score += 0.18f
        if (text.count { it == '?' } >= 2) score += 0.10f
        return score.coerceIn(0.05f, 0.99f)
    }

    fun decide(prompt: String, config: OpenJarvisConfigState): RoutingDecision {
        val difficulty = scoreDifficulty(prompt)
        val effectiveThreshold = when (config.performanceProfile) {
            PerformanceProfile.BATTERY_SAVER -> (config.routingThreshold + 0.20f).coerceAtMost(0.85f)
            PerformanceProfile.BALANCED -> config.routingThreshold
            PerformanceProfile.MAX_PERFORMANCE -> (config.routingThreshold - 0.20f).coerceAtLeast(0.15f)
        }
        val forceLocal = config.fastMode && difficulty < 0.72f && config.activeEngine.isLocal
        val useLocal = forceLocal || (difficulty < effectiveThreshold && config.performanceProfile != PerformanceProfile.MAX_PERFORMANCE)
        val modelSpec = OpenJarvisCatalog.models.firstOrNull { it.id == config.activeModelId }
        val chosenModel = if (useLocal && modelSpec?.engine?.isLocal != true) {
            "Local Solver / ${config.activeModelId}"
        } else {
            modelSpec?.name ?: config.activeModelId
        }
        val estCost = if (useLocal) 0.0 else (modelSpec?.relativeCostPer1kBrl ?: 0.002) * (1.0 + difficulty)
        val reason = when {
            useLocal -> "Dificuldade %.2f < %.2f (%s): resposta rápida econômica".format(Locale.ROOT, difficulty, effectiveThreshold, config.performanceProfile.label)
            else -> "Dificuldade %.2f ≥ %.2f: modelo avançado na nuvem".format(Locale.ROOT, difficulty, effectiveThreshold)
        }
        return RoutingDecision(
            difficultyScore = difficulty,
            useLocal = useLocal,
            routeLabel = if (useLocal) "LOCAL • R$0,00" else "NUVEM • ${config.activeEngine.label}",
            selectedModel = chosenModel,
            estimatedCostBrl = estCost,
            reason = reason
        )
    }

    fun readBatteryInfo(context: Context): Pair<Int, Float> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else 100
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 280) ?: 280
        return pct to (tempTenths / 10f)
    }

    fun thermalLabel(tempC: Float): String = when {
        tempC >= 40f -> "Quente (%.1f°C)".format(Locale.ROOT, tempC)
        tempC >= 35f -> "Morno (%.1f°C)".format(Locale.ROOT, tempC)
        else -> "Frio (%.1f°C)".format(Locale.ROOT, tempC)
    }

    fun availableRamGb(context: Context): Double {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 4.0
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return info.totalMem / (1024.0 * 1024.0 * 1024.0)
    }

    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun estimateEnergyMwh(latencyMs: Long, isLocal: Boolean, tokens: Int): Double {
        val base = if (isLocal) 0.18 else 0.09
        return base + (latencyMs / 1000.0) * (if (isLocal) 0.42 else 0.12) + tokens * 0.00025
    }

    fun isValidServerUrl(raw: String, allowLoopbackHttp: Boolean = true): Boolean {
        val url = raw.trim()
        if (url.isBlank()) return false
        return runCatching {
            val uri = java.net.URI(url)
            val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
            val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
            when (scheme) {
                "https" -> host.isNotBlank()
                "http" -> allowLoopbackHttp && (host == "127.0.0.1" || host == "localhost")
                else -> false
            }
        }.getOrDefault(false)
    }

    suspend fun runDoctor(context: Context, config: OpenJarvisConfigState, memoryCount: Int, projectCount: Int): List<DiagnosticItem> =
        withContext(Dispatchers.Default) {
            val online = isOnline(context)
            val (battery, tempC) = readBatteryInfo(context)
            val ramGb = availableRamGb(context)
            val hasEleven = RaphaelSecretVault.hasSecret(context, RaphaelSecretVault.ELEVENLABS_API_KEY)
            val hasWa = RaphaelSecretVault.hasSecret(context, RaphaelSecretVault.WA_ACCESS_TOKEN)
            val micGranted = context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            val camGranted = context.checkSelfPermission(android.Manifest.permission.CAMERA) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED

            listOf(
                DiagnosticItem("Voz / Microfone", if (micGranted) "OK" else "AVISO", if (micGranted) "Permissão concedida e pronta" else "Ative permissão de Microfone"),
                DiagnosticItem("Câmera / Gesto de mão", if (camGranted) "OK" else "AVISO", if (camGranted) "Pronta para rastreamento e visão" else "Ative permissão de Câmera"),
                DiagnosticItem("Internet", if (online) "OK" else "AVISO", if (online) "Conexão ativa" else "Modo offline (memória e 3D disponíveis)"),
                DiagnosticItem("Chave ElevenLabs", if (hasEleven && config.elevenLabsConnected) "OK" else if (hasEleven) "AVISO" else "AVISO", if (hasEleven) "Chave salva no cofre seguro" else "Usando voz normal do Android como reserva"),
                DiagnosticItem("WhatsApp Cloud API", if (hasWa && config.waConnected) "OK" else if (hasWa) "AVISO" else "AVISO", if (hasWa) "Token salvo • teste na tela Canais" else "Não configurado (opcional)"),
                DiagnosticItem("Memória permanente", "OK", "$memoryCount registros e $projectCount projetos mecânicos salvos"),
                DiagnosticItem("Oficina 3D & Esfera", "OK", "RAM %.1f GB • Bateria %d%% • %s".format(Locale.ROOT, ramGb, battery, thermalLabel(tempC))),
                DiagnosticItem("Telemetria externa", "OK", if (config.telemetryOptIn) "Ativada por escolha" else "Desligada por padrão (privado)")
            )
        }

    suspend fun runBenchmark(): List<BenchmarkItem> = withContext(Dispatchers.Default) {
        // 1. Router scoring latency
        val t0 = System.nanoTime()
        var acc = 0f
        repeat(500) { i -> acc += scoreDifficulty("Explica o sistema de motor V8 biturbo e compara com híbrido #$i") }
        val routerUs = (System.nanoTime() - t0) / 1000L / 500L

        // 2. Sphere math budget (trig waves)
        val t1 = System.nanoTime()
        var wave = 0.0
        repeat(10_000) { i -> wave += sin(i * 0.05) * cos(i * 0.03) }
        val sphereMs = (System.nanoTime() - t1) / 1_000_000.0

        // 3. 3D car projection math (9 parts x 1000 frames)
        val t2 = System.nanoTime()
        var proj = 0.0
        repeat(1000) { frame ->
            val a = frame * 0.01
            val ca = cos(a); val sa = sin(a)
            OpenJarvisCatalog.carParts.forEach { p ->
                val x = p.explodeOffsetX * ca - p.explodeOffsetZ * sa
                val z = p.explodeOffsetX * sa + p.explodeOffsetZ * ca
                proj += sqrt(x * x + z * z + 1.0)
            }
        }
        val carMs = (System.nanoTime() - t2) / 1_000_000.0

        // 4. Gesture centroid math
        val t3 = System.nanoTime()
        var g = 0.0
        repeat(10_000) { i -> g += (i % 64) * 0.0156 }
        val gestureMs = (System.nanoTime() - t3) / 1_000_000.0 + (acc * 0.0 + wave * 0.0 + proj * 0.0)

        listOf(
            BenchmarkItem("Roteador local", "${routerUs.coerceAtLeast(1)} µs/req", if (routerUs < 500) "Excelente" else "Bom"),
            BenchmarkItem("Esfera pulsante", "%.2f ms / 10k ondas".format(Locale.ROOT, sphereMs), if (sphereMs < 20) "Fluido 60fps" else "OK"),
            BenchmarkItem("Carro 3D (9 sistemas)", "%.2f ms / 1k quadros".format(Locale.ROOT, carMs), if (carMs < 35) "Fluido 60fps" else "OK"),
            BenchmarkItem("Cálculo de gesto", "%.2f ms".format(Locale.ROOT, gestureMs), "Rápido")
        )
    }
}

/**
 * Lightweight local loopback-only HTTP health/status server (`127.0.0.1:port`)
 * for the OpenJarvis "Serve" screen. Strictly bound to loopback so no external
 * network device can reach it without an explicit secure reverse proxy/tunnel.
 */
object OpenJarvisLocalServer {
    @Volatile private var serverSocket: ServerSocket? = null
    @Volatile private var runningThread: Thread? = null
    @Volatile var activePort: Int = 0
        private set

    fun isRunning(): Boolean = serverSocket?.isClosed == false

    fun start(port: Int, statusProvider: () -> String): Result<String> = runCatching {
        stop()
        val safePort = port.coerceIn(1025, 65535)
        val socket = ServerSocket(safePort, 8, InetAddress.getByName("127.0.0.1"))
        serverSocket = socket
        activePort = safePort
        val t = Thread {
            while (!socket.isClosed) {
                try {
                    val client: Socket = socket.accept()
                    client.soTimeout = 2000
                    handleClient(client, statusProvider)
                } catch (_: Exception) {
                    break
                }
            }
        }.apply {
            isDaemon = true
            name = "OpenJarvisLocalServe"
            start()
        }
        runningThread = t
        "http://127.0.0.1:$safePort"
    }

    private fun handleClient(client: Socket, statusProvider: () -> String) {
        try {
            val reader = BufferedReader(InputStreamReader(client.getInputStream()))
            val reqLine = reader.readLine() ?: ""
            val body = if (reqLine.contains("/v1/models")) {
                """{"object":"list","data":[{"id":"raphael-openjarvis-4","object":"model","owned_by":"raphael-local"}]}"""
            } else {
                statusProvider()
            }
            val writer = OutputStreamWriter(client.getOutputStream())
            writer.write("HTTP/1.1 200 OK\r\n")
            writer.write("Content-Type: application/json; charset=utf-8\r\n")
            writer.write("Content-Length: ${body.toByteArray().size}\r\n")
            writer.write("Connection: close\r\n\r\n")
            writer.write(body)
            writer.flush()
        } catch (_: Exception) {
            // Client disconnected early
        } finally {
            runCatching { client.close() }
        }
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        runningThread = null
        activePort = 0
    }
}
