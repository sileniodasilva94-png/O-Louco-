package com.example.openjarvis

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agenda.RaphaelLembreteReceiver
import com.example.security.RaphaelSecretVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

class OpenJarvisViewModel(application: Application) : AndroidViewModel(application) {
    private val appCtx = application.applicationContext
    private val store = OpenJarvisStore(appCtx)
    val elevenLabs = ElevenLabsVoiceManager(appCtx)
    val whatsapp = WhatsAppBusinessManager(appCtx)
    val cloudBrain = OpenJarvisCloudBrain(appCtx)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val _config = MutableStateFlow(store.loadConfig())
    val config: StateFlow<OpenJarvisConfigState> = _config.asStateFlow()

    private val _skills = MutableStateFlow(store.loadSkills())
    val skills: StateFlow<List<JarvisSkill>> = _skills.asStateFlow()

    private val _dataSources = MutableStateFlow(store.loadDataSources())
    val dataSources: StateFlow<List<DataSourceConnector>> = _dataSources.asStateFlow()

    private val _telemetry = MutableStateFlow(store.loadTelemetry())
    val telemetry: StateFlow<List<TelemetrySample>> = _telemetry.asStateFlow()

    private val _learningEvents = MutableStateFlow(store.loadLearningEvents())
    val learningEvents: StateFlow<List<LearningEvent>> = _learningEvents.asStateFlow()

    private val _learningProposal = MutableStateFlow<LearningProposal?>(null)
    val learningProposal: StateFlow<LearningProposal?> = _learningProposal.asStateFlow()

    private val _hasRollbackSnapshot = MutableStateFlow(store.loadLearningSnapshot() != null)
    val hasRollbackSnapshot: StateFlow<Boolean> = _hasRollbackSnapshot.asStateFlow()

    private val _projects = MutableStateFlow(store.loadProjects())
    val projects: StateFlow<List<MechanicalProject>> = _projects.asStateFlow()

    private val _activeProjectId = MutableStateFlow(_projects.value.firstOrNull()?.id ?: "")
    val activeProjectId: StateFlow<String> = _activeProjectId.asStateFlow()

    private val _tasks = MutableStateFlow(store.loadTasks())
    val tasks: StateFlow<List<ScheduledTaskItem>> = _tasks.asStateFlow()

    private val _auditLog = MutableStateFlow(store.loadAuditLog())
    val auditLog: StateFlow<List<ChannelAuditEntry>> = _auditLog.asStateFlow()

    private val _threads = MutableStateFlow(store.loadThreads())
    val threads: StateFlow<List<ConversationThread>> = _threads.asStateFlow()

    private val _voices = MutableStateFlow<List<ElevenLabsVoice>>(ElevenLabsVoiceManager.freeTierVoices)
    val voices: StateFlow<List<ElevenLabsVoice>> = _voices.asStateFlow()

    private val _waTemplates = MutableStateFlow<List<WhatsAppTemplateItem>>(emptyList())
    val waTemplates: StateFlow<List<WhatsAppTemplateItem>> = _waTemplates.asStateFlow()

    private val _diagnostics = MutableStateFlow<List<DiagnosticItem>>(emptyList())
    val diagnostics: StateFlow<List<DiagnosticItem>> = _diagnostics.asStateFlow()

    private val _benchmarks = MutableStateFlow<List<BenchmarkItem>>(emptyList())
    val benchmarks: StateFlow<List<BenchmarkItem>> = _benchmarks.asStateFlow()

    private val _weatherSummary = MutableStateFlow("Clima aguardando atualização")
    val weatherSummary: StateFlow<String> = _weatherSummary.asStateFlow()

    private val _batteryPercent = MutableStateFlow(100)
    val batteryPercent: StateFlow<Int> = _batteryPercent.asStateFlow()

    private val _thermalStatus = MutableStateFlow("Frio (28.0°C)")
    val thermalStatus: StateFlow<String> = _thermalStatus.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _reactSteps = MutableStateFlow<List<String>>(emptyList())
    val reactSteps: StateFlow<List<String>> = _reactSteps.asStateFlow()

    init {
        refreshDeviceTelemetry()
        val existingKey = RaphaelSecretVault.getSecret(appCtx, RaphaelSecretVault.ELEVENLABS_API_KEY)
        if (existingKey.isNotBlank()) {
            _config.update { it.copy(elevenLabsConnected = true) }
        }
        val waKey = RaphaelSecretVault.getSecret(appCtx, RaphaelSecretVault.WA_ACCESS_TOKEN)
        if (waKey.isNotBlank() && _config.value.waDisplayPhone.isNotBlank()) {
            _config.update { it.copy(waConnected = true) }
        }
    }

    fun clearBanner() { _bannerMessage.value = null }
    fun postBanner(msg: String) { _bannerMessage.value = msg }

    fun refreshDeviceTelemetry() {
        val (pct, temp) = OpenJarvisRouter.readBatteryInfo(appCtx)
        _batteryPercent.value = pct
        _thermalStatus.value = OpenJarvisRouter.thermalLabel(temp)
    }

    private fun updateConfig(transform: (OpenJarvisConfigState) -> OpenJarvisConfigState) {
        _config.update { current ->
            val updated = transform(current)
            store.saveConfig(updated)
            updated
        }
    }

    // --- 5 Pillars, Agents, Presets, Modes ---
    fun selectPart(part: OpenJarvisPart) = updateConfig { it.copy(activePart = part) }
    fun selectAgent(agent: JarvisAgentType) {
        updateConfig { it.copy(activeAgent = agent) }
        recordLearning("PREFERENCIA", "Agente ativado: ${agent.title}")
    }
    fun selectWorkMode(mode: JarvisWorkMode) = updateConfig { it.copy(activeWorkMode = mode) }
    fun selectEngine(engine: JarvisEngineType) = updateConfig { it.copy(activeEngine = engine, activeModelId = it.engineModels[engine.id] ?: engine.defaultModel) }
    fun selectModel(model: JarvisModelSpec) = updateConfig {
        it.copy(
            activeEngine = model.engine,
            activeModelId = model.id,
            engineModels = it.engineModels + (model.engine.id to model.id)
        )
    }
    fun setTemperature(temp: Float) = updateConfig { it.copy(temperature = temp.coerceIn(0f, 1.5f)) }
    fun setFastMode(fast: Boolean) = updateConfig { it.copy(fastMode = fast) }
    fun setRoutingThreshold(t: Float) = updateConfig { it.copy(routingThreshold = t.coerceIn(0.1f, 0.9f)) }
    fun setPerformanceProfile(profile: PerformanceProfile) = updateConfig { it.copy(performanceProfile = profile) }
    fun setTelemetryOptIn(enabled: Boolean) = updateConfig { it.copy(telemetryOptIn = enabled) }
    fun setWakeWordEnabled(enabled: Boolean) = updateConfig { it.copy(wakeWordEnabled = enabled) }
    fun setLiveConversationEnabled(enabled: Boolean) = updateConfig { it.copy(liveConversationEnabled = enabled) }
    fun setUsePulsingSphere(enabled: Boolean) = updateConfig { it.copy(usePulsingSphere = enabled) }
    fun setHandGestureEnabled(enabled: Boolean) = updateConfig { it.copy(handGestureEnabled = enabled) }
    fun markOnboardingCompleted() = updateConfig { it.copy(onboardingCompleted = true) }

    fun applyPreset(preset: JarvisPreset) {
        updateConfig {
            it.copy(
                activeAgent = preset.agent,
                activeWorkMode = preset.workMode,
                fastMode = preset.fastMode,
                temperature = preset.temperature
            )
        }
        recordLearning("PREFERENCIA", "Preset aplicado: ${preset.title}", "Memória e projetos preservados")
        postBanner("Preset '${preset.title}' ativado sem apagar memória ou projetos.")
    }

    // --- Routing & Telemetry ---
    fun analyzePromptBeforeSend(prompt: String): RoutingDecision {
        val decision = OpenJarvisRouter.decide(prompt, _config.value)
        updateConfig { it.copy(lastRoutingDecision = decision) }
        if (_config.value.activeAgent == JarvisAgentType.NATIVE_REACT || _config.value.activeAgent == JarvisAgentType.ORCHESTRATOR) {
            _reactSteps.value = listOf(
                "1. Pensar: Analisando dificuldade (${String.format(Locale.ROOT, "%.2f", decision.difficultyScore)})",
                "2. Agir: Selecionado ${decision.selectedModel} (${if (decision.useLocal) "Local" else "Nuvem"})",
                "3. Observar: Aplicando agente ${_config.value.activeAgent.shortTitle} + skills ativas",
                "4. Responder: Registrando telemetria e custo estimado"
            )
        }
        return decision
    }

    fun recordRequestTelemetry(prompt: String, responseText: String, latencyMs: Long, isLocalOverride: Boolean? = null) {
        val decision = _config.value.lastRoutingDecision ?: OpenJarvisRouter.decide(prompt, _config.value)
        val isLocal = isLocalOverride ?: decision.useLocal
        val pTokens = (prompt.length / 4).coerceAtLeast(4)
        val cTokens = (responseText.length / 4).coerceAtLeast(8)
        val cost = if (isLocal) 0.0 else decision.estimatedCostBrl
        val energy = OpenJarvisRouter.estimateEnergyMwh(latencyMs, isLocal, pTokens + cTokens)
        val sample = TelemetrySample(
            modelName = decision.selectedModel,
            agentId = _config.value.activeAgent.id,
            isLocal = isLocal,
            latencyMs = latencyMs.coerceAtLeast(15L),
            promptTokens = pTokens,
            completionTokens = cTokens,
            estimatedCostBrl = cost,
            estimatedEnergyMwh = energy,
            difficultyScore = decision.difficultyScore
        )
        _telemetry.update { list ->
            val next = (list + sample).takeLast(120)
            store.saveTelemetry(next)
            next
        }
        refreshDeviceTelemetry()
        saveThreadPreview(prompt, responseText)
    }

    private fun saveThreadPreview(prompt: String, reply: String) {
        val title = prompt.trim().take(34).ifBlank { "Conversa" }
        _threads.update { list ->
            val existing = list.firstOrNull { it.title == title }
            val updated = if (existing != null) {
                list.map {
                    if (it.id == existing.id) it.copy(preview = reply.take(80), messageCount = it.messageCount + 2, updatedAtMs = System.currentTimeMillis())
                    else it
                }
            } else {
                listOf(ConversationThread(title = title, agentId = _config.value.activeAgent.id, preview = reply.take(80), messageCount = 2)) + list
            }.take(30)
            store.saveThreads(updated)
            updated
        }
    }

    fun startNewConversationThread() {
        _reactSteps.value = emptyList()
        postBanner("Nova conversa pronta — memória permanente preservada.")
    }

    // --- Engine URLs, Keys & MCP ---
    fun saveEngineConfig(engine: JarvisEngineType, url: String, model: String, apiKey: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isNotBlank() && !OpenJarvisRouter.isValidServerUrl(cleanUrl, allowLoopbackHttp = engine.isLocal)) {
            postBanner("URL inválida. Use https:// (ou http://127.0.0.1 para servidor local).")
            return
        }
        if (engine.secretKeyName.isNotBlank() && apiKey.isNotBlank()) {
            RaphaelSecretVault.putSecret(appCtx, engine.secretKeyName, apiKey)
        }
        val cleanModel = model.trim().ifBlank { engine.defaultModel }
        updateConfig {
            it.copy(
                activeEngine = engine,
                activeModelId = cleanModel,
                engineUrls = it.engineUrls + (engine.id to cleanUrl.ifBlank { engine.defaultUrl }),
                engineModels = it.engineModels + (engine.id to cleanModel)
            )
        }
        postBanner("${engine.label} ($cleanModel) salvo e definido como motor ativo.")
    }

    fun testRemoteServer(urlRaw: String, token: String = "", isMcp: Boolean = false) {
        val url = urlRaw.trim()
        if (!OpenJarvisRouter.isValidServerUrl(url, allowLoopbackHttp = true)) {
            postBanner("Use https:// para servidores externos (ou http://127.0.0.1 local).")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val target = if (url.endsWith("/")) "${url}health" else "$url/health"
                    val b = Request.Builder().url(target).get()
                    if (token.isNotBlank()) b.addHeader("Authorization", "Bearer $token")
                    httpClient.newCall(b.build()).execute().use { r ->
                        "HTTP ${r.code} • ${if (r.isSuccessful) "Servidor online!" else "Respondeu com aviso"}"
                    }
                }
            }
            if (isMcp) {
                if (token.isNotBlank()) RaphaelSecretVault.putSecret(appCtx, RaphaelSecretVault.MCP_SERVER_TOKEN, token)
                updateConfig { it.copy(mcpServerUrl = url) }
            } else {
                updateConfig { it.copy(remoteJarvisUrl = url) }
            }
            _isBusy.value = false
            postBanner(result.getOrElse { "Não foi possível conectar: ${it.message?.take(70) ?: "verifique endereço e HTTPS"}" })
        }
    }

    fun toggleLocalServe(portRaw: Int) {
        if (OpenJarvisLocalServer.isRunning()) {
            OpenJarvisLocalServer.stop()
            updateConfig { it.copy(serveRunning = false) }
            postBanner("Servidor local desligado.")
        } else {
            val port = portRaw.coerceIn(1025, 65535)
            val res = OpenJarvisLocalServer.start(port) {
                JSONObject().apply {
                    put("status", "ok")
                    put("app", "RAPHAEL AI 4")
                    put("agent", _config.value.activeAgent.id)
                    put("model", _config.value.activeModelId)
                    put("requests", _telemetry.value.size)
                }.toString()
            }
            res.onSuccess { addr ->
                updateConfig { it.copy(servePort = port, serveRunning = true) }
                postBanner("Servidor local ativo em $addr (acesso interno no aparelho).")
            }.onFailure {
                postBanner("Não foi possível iniciar na porta $port: ${it.message}")
            }
        }
    }

    // --- Skills ---
    fun toggleSkill(id: String) {
        _skills.update { list ->
            val next = list.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
            store.saveSkills(next)
            next
        }
    }

    fun addSkill(name: String, description: String, category: String = "Personalizada", sourceUrl: String = "") {
        if (name.isBlank() || description.isBlank()) {
            postBanner("Preencha nome e descrição da skill.")
            return
        }
        val skill = JarvisSkill(name = name.trim(), description = description.trim(), category = category, enabled = true, builtIn = false, sourceUrl = sourceUrl)
        _skills.update { list ->
            val next = listOf(skill) + list
            store.saveSkills(next)
            next
        }
        recordLearning("PREFERENCIA", "Nova skill adicionada: ${skill.name}")
        postBanner("Skill '${skill.name}' adicionada e ativada.")
    }

    fun deleteSkill(id: String) {
        _skills.update { list ->
            val next = list.filterNot { it.id == id && !it.builtIn }
            store.saveSkills(next)
            next
        }
    }

    fun importSkillFromUrlOrText(input: String) {
        val clean = input.trim()
        if (clean.isEmpty()) return
        if (clean.startsWith("https://")) {
            viewModelScope.launch {
                _isBusy.value = true
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        httpClient.newCall(Request.Builder().url(clean).get().build()).execute().use { resp ->
                            require(resp.isSuccessful) { "HTTP ${resp.code}" }
                            val body = resp.body?.string().orEmpty().take(4000)
                            val title = Regex("(?i)(?:name|title|#)[\\s:\"']+([^\\n\"',]{3,40})").find(body)?.groupValues?.get(1)?.trim()
                                ?: clean.substringAfterLast("/").take(32).ifBlank { "Skill Importada" }
                            title to body.take(260).replace(Regex("\\s+"), " ")
                        }
                    }
                }
                _isBusy.value = false
                res.onSuccess { (t, d) -> addSkill(t, d, "Importada", clean) }
                    .onFailure { postBanner("Falha ao importar link HTTPS: ${it.message}") }
            }
        } else {
            val parts = clean.split(":", "|", limit = 2)
            val name = parts.firstOrNull()?.trim().orEmpty().ifBlank { "Skill Colada" }
            val desc = parts.getOrNull(1)?.trim().orEmpty().ifBlank { clean }
            addSkill(name, desc, "Importada")
        }
    }

    // --- Learning (safe, reversible) ---
    fun recordLearning(kind: String, summary: String, detail: String = "") {
        val evt = LearningEvent(kind = kind, summary = summary.take(120), detail = detail.take(200))
        _learningEvents.update { list ->
            val next = (listOf(evt) + list).take(100)
            store.saveLearningEvents(next)
            next
        }
    }

    fun generateImprovementProposal() {
        val samples = _telemetry.value
        val avgLatency = if (samples.isEmpty()) 0L else samples.map { it.latencyMs }.average().toLong()
        val mechHits = _learningEvents.value.count { it.kind == "MECANICA" }
        val proposal = when {
            avgLatency > 4500L -> LearningProposal(
                title = "Acelerar respostas",
                description = "Média recente alta (${avgLatency}ms). Ativar Modo Rápido e temperatura 0.45 para respostas mais diretas.",
                recommendedTemperature = 0.45f,
                recommendedFastMode = true,
                recommendedStyle = "Objetivo e rápido em tópicos curtos"
            )
            mechHits >= 2 -> LearningProposal(
                title = "Priorizar modo Mecânico",
                description = "Você usou bastante peças e projetos 3D. Ajustar estilo técnico simples com foco automotivo.",
                recommendedTemperature = 0.5f,
                recommendedFastMode = false,
                recommendedStyle = "Técnico simples com foco em mecânica automotiva"
            )
            else -> LearningProposal(
                title = "Equilíbrio inteligente",
                description = "Ajustar temperatura para 0.55 mantendo precisão em pesquisa, código e projetos 3D.",
                recommendedTemperature = 0.55f,
                recommendedFastMode = _config.value.fastMode,
                recommendedStyle = "Direto, claro e prático em português"
            )
        }
        _learningProposal.value = proposal
    }

    fun acceptLearningProposal() {
        val proposal = _learningProposal.value ?: return
        val activeProj = getActiveProject()
        store.saveLearningSnapshot(
            LearningSnapshot(
                preferredResponseStyle = _config.value.preferredStyle,
                favoriteCarPart = "Motor",
                favoriteCarColor = activeProj.carColorHex,
                temperature = _config.value.temperature,
                fastMode = _config.value.fastMode
            )
        )
        _hasRollbackSnapshot.value = true
        updateConfig {
            it.copy(
                temperature = proposal.recommendedTemperature,
                fastMode = proposal.recommendedFastMode,
                preferredStyle = proposal.recommendedStyle
            )
        }
        _learningProposal.value = null
        recordLearning("MELHORIA", "Melhoria aceita: ${proposal.title}")
        postBanner("Melhoria aplicada! Você pode reverter a qualquer momento.")
    }

    fun dismissLearningProposal() { _learningProposal.value = null }

    fun rollbackLearningSnapshot() {
        val snap = store.loadLearningSnapshot() ?: return
        updateConfig {
            it.copy(
                temperature = snap.temperature,
                fastMode = snap.fastMode,
                preferredStyle = snap.preferredResponseStyle
            )
        }
        recordLearning("MELHORIA", "Configuração restaurada ao ponto anterior.")
        postBanner("Raphael voltou para a configuração anterior segura.")
    }

    // --- Data Sources ---
    fun toggleDataSource(id: String, accountNote: String = "") {
        _dataSources.update { list ->
            val next = list.map { ds ->
                if (ds.id == id) {
                    val willConnect = !ds.connected
                    ds.copy(
                        connected = willConnect,
                        lastSyncMs = if (willConnect) System.currentTimeMillis() else ds.lastSyncMs,
                        endpointOrAccount = accountNote.ifBlank { ds.endpointOrAccount }
                    )
                } else ds
            }
            store.saveDataSources(next)
            next
        }
    }

    fun syncDataSource(id: String) {
        _dataSources.update { list ->
            val next = list.map { if (it.id == id) it.copy(lastSyncMs = System.currentTimeMillis()) else it }
            store.saveDataSources(next)
            next
        }
        postBanner("Sincronização local atualizada.")
    }

    // --- Morning Briefing Weather & Schedule ---
    fun refreshWeather() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    // Open-Meteo free no-key weather API (São Paulo default coordinates when GPS not granted)
                    val req = Request.Builder()
                        .url("https://api.open-meteo.com/v1/forecast?latitude=-23.55&longitude=-46.63&current=temperature_2m,wind_speed_10m,relative_humidity_2m")
                        .get()
                        .build()
                    httpClient.newCall(req).execute().use { r ->
                        require(r.isSuccessful) { "Clima indisponível" }
                        val cur = JSONObject(r.body?.string().orEmpty()).optJSONObject("current")
                            ?: throw IllegalStateException("Sem dados")
                        val t = cur.optDouble("temperature_2m")
                        val w = cur.optDouble("wind_speed_10m")
                        val h = cur.optInt("relative_humidity_2m")
                        "%.1f°C • Umidade %d%% • Vento %.0f km/h".format(Locale.ROOT, t, h, w)
                    }
                }
            }
            _weatherSummary.value = result.getOrElse { "Sem internet para clima ao vivo (use modo offline)." }
        }
    }

    fun scheduleMorningBriefing(hour: Int, minute: Int, enabled: Boolean) {
        updateConfig { it.copy(briefingHour = hour.coerceIn(0, 23), briefingMinute = minute.coerceIn(0, 59), briefingScheduled = enabled) }
        val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(appCtx, RaphaelLembreteReceiver::class.java).apply {
            putExtra("titulo", "Briefing da Manhã Raphael")
            putExtra("mensagem", "Seu resumo diário está pronto para ouvir.")
        }
        val pi = PendingIntent.getBroadcast(
            appCtx, 4901, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (enabled) {
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
                set(Calendar.MINUTE, minute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
            }
            runCatching { am.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, pi) }
            postBanner(String.format(Locale.ROOT, "Briefing agendado para %02d:%02d diariamente.", hour, minute))
        } else {
            runCatching { am.cancel(pi) }
            postBanner("Agendamento do briefing desativado.")
        }
    }

    // --- ElevenLabs Voices ---
    fun saveAndTestElevenLabsKey(apiKey: String) {
        val clean = apiKey.trim()
        RaphaelSecretVault.putSecret(appCtx, RaphaelSecretVault.ELEVENLABS_API_KEY, clean)
        if (clean.isEmpty()) {
            _voices.value = ElevenLabsVoiceManager.freeTierVoices
            updateConfig { it.copy(elevenLabsConnected = false, elevenLabsVoiceId = "", elevenLabsVoiceName = "") }
            postBanner("Chave ElevenLabs removida. Mostrando vozes grátis e usando voz normal do celular.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = elevenLabs.fetchVoices(clean)
            _isBusy.value = false
            res.onSuccess { list ->
                _voices.value = list
                updateConfig { it.copy(elevenLabsConnected = true) }
                postBanner("ElevenLabs conectada! ${list.size} vozes carregadas.")
            }.onFailure { err ->
                updateConfig { it.copy(elevenLabsConnected = false) }
                postBanner(err.message ?: "Erro ElevenLabs — usando voz normal do celular.")
            }
        }
    }

    fun selectElevenLabsVoice(voice: ElevenLabsVoice) {
        val hasKey = RaphaelSecretVault.getSecret(appCtx, RaphaelSecretVault.ELEVENLABS_API_KEY).isNotBlank()
        updateConfig { it.copy(elevenLabsVoiceId = voice.voiceId, elevenLabsVoiceName = voice.name, elevenLabsConnected = hasKey) }
        recordLearning("PREFERENCIA", "Voz ElevenLabs escolhida: ${voice.name}")
        postBanner(
            if (hasKey) "Voz oficial definida: ${voice.name}"
            else "Voz ${voice.name} selecionada. Cole uma chave grátis ElevenLabs para áudio realista (usando voz do Android até lá)."
        )
    }

    fun speakWithElevenLabs(text: String) {
        viewModelScope.launch {
            elevenLabs.speak(text, _config.value.elevenLabsVoiceId) { status -> postBanner(status) }
        }
    }

    // --- WhatsApp Business Cloud API & Channels ---
    fun saveWhatsAppCredentials(token: String, phoneId: String, wabaId: String, verifyToken: String, webhookUrl: String, authorizedNumbers: String, requireConfirm: Boolean) {
        if (token.isNotBlank()) RaphaelSecretVault.putSecret(appCtx, RaphaelSecretVault.WA_ACCESS_TOKEN, token)
        if (phoneId.isNotBlank()) RaphaelSecretVault.putSecret(appCtx, RaphaelSecretVault.WA_PHONE_NUMBER_ID, phoneId)
        if (wabaId.isNotBlank()) RaphaelSecretVault.putSecret(appCtx, RaphaelSecretVault.WA_WABA_ID, wabaId)
        if (verifyToken.isNotBlank()) RaphaelSecretVault.putSecret(appCtx, RaphaelSecretVault.WA_VERIFY_TOKEN, verifyToken)
        updateConfig {
            it.copy(
                waWebhookUrl = webhookUrl.trim().ifBlank { it.waWebhookUrl },
                waAuthorizedNumbers = authorizedNumbers.trim(),
                waRequireConfirmImportant = requireConfirm
            )
        }
        postBanner("Credenciais WhatsApp salvas no cofre criptografado.")
    }

    fun testWhatsAppConnection() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = whatsapp.testConnection()
            _isBusy.value = false
            res.onSuccess { (phone, name) ->
                updateConfig { it.copy(waConnected = true, waDisplayPhone = phone, waVerifiedName = name) }
                appendAudit("WHATSAPP", "RECEBIDA", phone, "Conexão verificada: $name")
                postBanner("WhatsApp Business conectado: $name ($phone)")
            }.onFailure { err ->
                updateConfig { it.copy(waConnected = false) }
                appendAudit("WHATSAPP", "ERRO", "-", err.message ?: "Falha")
                postBanner(err.message ?: "Falha ao testar WhatsApp Business.")
            }
        }
    }

    fun loadWhatsAppTemplates() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = whatsapp.listTemplates()
            _isBusy.value = false
            res.onSuccess { list ->
                _waTemplates.value = list
                postBanner("${list.size} modelo(s) carregado(s).")
            }.onFailure { postBanner(it.message ?: "Erro ao listar templates.") }
        }
    }

    fun sendWhatsAppText(toRaw: String, message: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = whatsapp.sendTextMessage(toRaw, message)
            _isBusy.value = false
            res.onSuccess { msg ->
                appendAudit("WHATSAPP", "ENVIADA", toRaw, message.take(80))
                addTask("WhatsApp para $toRaw", "WHATSAPP", message, "FEITO", msg)
                postBanner(msg)
            }.onFailure { err ->
                appendAudit("WHATSAPP", "ERRO", toRaw, err.message ?: "Erro")
                postBanner(err.message ?: "Erro ao enviar WhatsApp.")
            }
        }
    }

    fun sendWhatsAppTemplate(toRaw: String, template: WhatsAppTemplateItem, params: List<String>) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = whatsapp.sendTemplateMessage(toRaw, template, params)
            _isBusy.value = false
            res.onSuccess { msg ->
                appendAudit("WHATSAPP", "ENVIADA", toRaw, "Template: ${template.name}")
                postBanner(msg)
            }.onFailure { err ->
                appendAudit("WHATSAPP", "ERRO", toRaw, err.message ?: "Erro template")
                postBanner(err.message ?: "Erro ao enviar template.")
            }
        }
    }

    fun sendWhatsAppImage(toRaw: String, imageUrl: String, caption: String = "") {
        viewModelScope.launch {
            _isBusy.value = true
            val res = whatsapp.sendImageMessage(toRaw, imageUrl, caption)
            _isBusy.value = false
            res.onSuccess { msg ->
                appendAudit("WHATSAPP", "ENVIADA", toRaw, "Imagem HTTPS")
                addTask("WhatsApp Imagem para $toRaw", "WHATSAPP", imageUrl, "FEITO", msg)
                postBanner(msg)
            }.onFailure { err ->
                appendAudit("WHATSAPP", "ERRO", toRaw, err.message ?: "Erro imagem")
                postBanner(err.message ?: "Erro ao enviar imagem.")
            }
        }
    }

    fun sendWhatsAppDocument(toRaw: String, docUrl: String, filename: String, caption: String = "") {
        viewModelScope.launch {
            _isBusy.value = true
            val res = whatsapp.sendDocumentMessage(toRaw, docUrl, filename, caption)
            _isBusy.value = false
            res.onSuccess { msg ->
                appendAudit("WHATSAPP", "ENVIADA", toRaw, "Documento: $filename")
                addTask("WhatsApp Doc para $toRaw", "WHATSAPP", docUrl, "FEITO", msg)
                postBanner(msg)
            }.onFailure { err ->
                appendAudit("WHATSAPP", "ERRO", toRaw, err.message ?: "Erro documento")
                postBanner(err.message ?: "Erro ao enviar documento.")
            }
        }
    }

    fun sendWhatsAppInteractive(toRaw: String, bodyText: String, buttonLabels: List<String>) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = whatsapp.sendInteractiveButtons(toRaw, bodyText, buttonLabels)
            _isBusy.value = false
            res.onSuccess { msg ->
                appendAudit("WHATSAPP", "ENVIADA", toRaw, "Interativa (${buttonLabels.size} botões)")
                addTask("WhatsApp Botões para $toRaw", "WHATSAPP", bodyText, "FEITO", msg)
                postBanner(msg)
            }.onFailure { err ->
                appendAudit("WHATSAPP", "ERRO", toRaw, err.message ?: "Erro interativa")
                postBanner(err.message ?: "Erro ao enviar botões.")
            }
        }
    }

    fun openDirectWhatsApp(toRaw: String, message: String) {
        whatsapp.openDirectWhatsAppChat(toRaw, message)
            .onSuccess { msg ->
                appendAudit("WHATSAPP", "ENVIADA", toRaw.ifBlank { "App direto" }, message.take(60))
                postBanner(msg)
            }
            .onFailure { postBanner("Não foi possível abrir o WhatsApp neste aparelho.") }
    }

    fun simulateIncomingWhatsAppCommand(senderPhone: String, commandText: String) {
        if (!whatsapp.isSenderAuthorized(senderPhone, _config.value.waAuthorizedNumbers)) {
            appendAudit("WHATSAPP", "BLOQUEADA", senderPhone, "Número fora da lista autorizada")
            postBanner("Bloqueado por segurança: adicione $senderPhone na lista de números autorizados.")
            return
        }
        val (kind, payload) = whatsapp.classifyIncomingCommand(commandText)
        val task = addTask("[$kind] $payload", "WHATSAPP", payload, "PENDENTE", "Na fila de execução")
        appendAudit("WHATSAPP", "RECEBIDA", senderPhone, "Comando autorizado: $kind")
        postBanner("Tarefa '$kind' enfileirada a partir de $senderPhone.")
        // Mark completed locally for instant feedback (real replies go via Cloud API)
        updateTaskStatus(task.id, "FEITO", "Classificada como $kind. Resposta pronta para envio.")
    }

    fun saveAndTestTelegram(token: String, chatId: String) {
        if (token.isNotBlank()) RaphaelSecretVault.putSecret(appCtx, RaphaelSecretVault.TELEGRAM_BOT_TOKEN, token)
        if (chatId.isNotBlank()) RaphaelSecretVault.putSecret(appCtx, RaphaelSecretVault.TELEGRAM_CHAT_ID, chatId)
        viewModelScope.launch {
            val res = whatsapp.testTelegram()
            res.onSuccess { msg ->
                updateConfig { it.copy(telegramConnected = true) }
                postBanner(msg)
            }.onFailure { err ->
                updateConfig { it.copy(telegramConnected = false) }
                postBanner(err.message ?: "Erro Telegram.")
            }
        }
    }

    fun sendTelegramTestMessage(text: String) {
        viewModelScope.launch {
            whatsapp.sendTelegramMessage(text)
                .onSuccess { appendAudit("TELEGRAM", "ENVIADA", "Chat", text.take(60)); postBanner(it) }
                .onFailure { postBanner(it.message ?: "Erro Telegram") }
        }
    }

    fun saveAndTestDiscord(webhookUrl: String) {
        if (webhookUrl.isNotBlank()) RaphaelSecretVault.putSecret(appCtx, RaphaelSecretVault.DISCORD_WEBHOOK_URL, webhookUrl)
        viewModelScope.launch {
            whatsapp.sendDiscordWebhook("RAPHAEL AI 4 conectado com sucesso!")
                .onSuccess {
                    updateConfig { it.copy(discordConnected = true) }
                    appendAudit("DISCORD", "ENVIADA", "Webhook", "Teste de conexão")
                    postBanner(it)
                }
                .onFailure {
                    updateConfig { it.copy(discordConnected = false) }
                    postBanner(it.message ?: "Erro Discord.")
                }
        }
    }

    fun addTask(title: String, channel: String, command: String, status: String = "PENDENTE", result: String = "", schedule: String = "Agora"): ScheduledTaskItem {
        val item = ScheduledTaskItem(title = title.take(80), channel = channel, command = command, status = status, scheduleLabel = schedule, result = result)
        _tasks.update { list ->
            val next = (listOf(item) + list).take(80)
            store.saveTasks(next)
            next
        }
        return item
    }

    fun updateTaskStatus(id: String, status: String, result: String = "") {
        _tasks.update { list ->
            val next = list.map { if (it.id == id) it.copy(status = status, result = result.ifBlank { it.result }) else it }
            store.saveTasks(next)
            next
        }
    }

    fun cancelTask(id: String) = updateTaskStatus(id, "CANCELADO", "Cancelada pelo usuário")

    private fun appendAudit(channel: String, direction: String, target: String, summary: String) {
        val entry = ChannelAuditEntry(channel = channel, direction = direction, target = target, summary = summary)
        _auditLog.update { list ->
            val next = (listOf(entry) + list).take(100)
            store.saveAuditLog(next)
            next
        }
    }

    // --- Mechanical 3D Workshop ---
    fun getActiveProject(): MechanicalProject =
        _projects.value.firstOrNull { it.id == _activeProjectId.value } ?: _projects.value.firstOrNull() ?: MechanicalProject(name = "Raphael GT-01")

    fun selectProject(id: String) { _activeProjectId.value = id }

    fun updateActiveProject(transform: (MechanicalProject) -> MechanicalProject) {
        val currentId = getActiveProject().id
        _projects.update { list ->
            val exists = list.any { it.id == currentId }
            val next = if (exists) {
                list.map { if (it.id == currentId) transform(it).copy(updatedAtMs = System.currentTimeMillis()) else it }
            } else {
                list + transform(MechanicalProject(id = currentId, name = "Raphael GT-01"))
            }
            store.saveProjects(next)
            next
        }
        recordLearning("MECANICA", "Projeto atualizado: ${getActiveProject().name}")
    }

    fun createNewProject(name: String) {
        val clean = name.trim().ifBlank { "Projeto ${_projects.value.size + 1}" }
        val proj = MechanicalProject(name = clean, carColorHex = "#00D9FF")
        _projects.update { list ->
            val next = listOf(proj) + list
            store.saveProjects(next)
            next
        }
        _activeProjectId.value = proj.id
        postBanner("Projeto '$clean' criado e salvo no aparelho.")
    }

    fun deleteProject(id: String) {
        if (_projects.value.size <= 1) {
            postBanner("Mantenha pelo menos um projeto mecânico salvo.")
            return
        }
        _projects.update { list ->
            val next = list.filterNot { it.id == id }
            store.saveProjects(next)
            if (_activeProjectId.value == id) _activeProjectId.value = next.first().id
            next
        }
    }

    // --- Doctor & Bench ---
    fun runDoctor(memoryCount: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            val items = OpenJarvisRouter.runDoctor(appCtx, _config.value, memoryCount, _projects.value.size)
            _diagnostics.value = items
            updateConfig { it.copy(lastDoctorRunMs = System.currentTimeMillis()) }
            _isBusy.value = false
            postBanner("Doctor concluído: ${items.count { it.status == "OK" }}/${items.size} itens OK.")
        }
    }

    fun runBench() {
        viewModelScope.launch {
            _isBusy.value = true
            _benchmarks.value = OpenJarvisRouter.runBenchmark()
            _isBusy.value = false
            postBanner("Benchmark concluído!")
        }
    }

    // --- Backup / Export / Import ---
    fun exportBackupJson(memories: List<Pair<String, String>>): String {
        val memArr = JSONArray()
        memories.forEach { (title, content) ->
            memArr.put(JSONObject().put("title", title).put("content", content))
        }
        return store.exportBackupJson(memArr)
    }

    fun importBackupJson(rawJson: String, onMemoryImported: (String, String) -> Unit) {
        store.importBackupJson(rawJson).onSuccess { memArr ->
            _config.value = store.loadConfig()
            _skills.value = store.loadSkills()
            _dataSources.value = store.loadDataSources()
            _projects.value = store.loadProjects()
            _learningEvents.value = store.loadLearningEvents()
            _tasks.value = store.loadTasks()
            _threads.value = store.loadThreads()
            for (i in 0 until memArr.length()) {
                val m = memArr.optJSONObject(i) ?: continue
                onMemoryImported(m.optString("title"), m.optString("content"))
            }
            postBanner("Backup restaurado com sucesso (chaves protegidas mantidas).")
        }.onFailure {
            postBanner("Erro ao restaurar backup: ${it.message}")
        }
    }

    fun wipeAllOpenJarvisData() {
        store.clearAllData()
        RaphaelSecretVault.clearAll(appCtx)
        OpenJarvisLocalServer.stop()
        _config.value = OpenJarvisConfigState()
        _skills.value = OpenJarvisCatalog.defaultSkills
        _dataSources.value = OpenJarvisCatalog.defaultDataSources
        _telemetry.value = emptyList()
        _learningEvents.value = emptyList()
        _projects.value = store.loadProjects()
        _tasks.value = emptyList()
        _auditLog.value = emptyList()
        _threads.value = emptyList()
        _voices.value = ElevenLabsVoiceManager.freeTierVoices
        _waTemplates.value = emptyList()
        postBanner("Dados locais e chaves do cofre apagados.")
    }

    // --- Unified OpenJarvis Cloud Brain, Universal Downloads & Background Tasks ---
    fun enqueueUniversalDownload(rawUrl: String, preferredName: String = ""): DownloadEnqueueResult {
        val result = RaphaelUniversalDownloader.enqueueDownload(appCtx, rawUrl, preferredName)
        addTask(
            title = if (result.success) "Download: ${result.fileName}" else "Download recusado",
            channel = "DOWNLOAD",
            command = rawUrl.trim().take(180),
            status = if (result.success) "FEITO" else "ERRO",
            result = result.message,
            schedule = result.destinationLabel.ifBlank { "Downloads" }
        )
        appendAudit(
            channel = "DOWNLOAD",
            direction = if (result.success) "ENVIADA" else "ERRO",
            target = result.destinationLabel.ifBlank { "HTTPS" },
            summary = result.fileName.ifBlank { rawUrl.take(60) }
        )
        postBanner(result.message)
        return result
    }

    fun scheduleBackgroundTask(
        title: String,
        command: String,
        taskType: String = "AI",
        delayMinutes: Int = 1
    ) {
        val cleanCmd = command.trim()
        if (cleanCmd.isBlank()) {
            postBanner("Escreva o comando da tarefa em segundo plano.")
            return
        }
        val cleanTitle = title.trim().ifBlank { cleanCmd.take(40) }
        val safeDelay = delayMinutes.coerceIn(1, 1440)
        val item = addTask(
            title = cleanTitle,
            channel = "SEGUNDO_PLANO",
            command = cleanCmd,
            status = "AGENDADA",
            result = "Aguardando execução em $safeDelay min (mesmo fora do app)",
            schedule = "Em $safeDelay min"
        )
        RaphaelBackgroundScheduler.scheduleTask(
            context = appCtx,
            taskId = item.id,
            title = cleanTitle,
            command = cleanCmd,
            taskType = taskType,
            delayMinutes = safeDelay
        ).onSuccess { msg ->
            appendAudit("SEGUNDO_PLANO", "AGENDADA", "${safeDelay}m", cleanTitle)
            postBanner(msg)
        }.onFailure { err ->
            updateTaskStatus(item.id, "ERRO", err.message ?: "Falha ao agendar")
            postBanner(err.message ?: "Não foi possível agendar a tarefa.")
        }
    }

    fun askWithOpenJarvis(
        prompt: String,
        memoriesSummary: List<String>,
        recentHistory: List<Pair<String, String>>,
        onUserMessage: (String) -> Unit,
        onReply: (replyText: String, agentTag: String, engineTag: String) -> Unit
    ) {
        val clean = prompt.trim()
        if (clean.isBlank()) return
        onUserMessage(clean)

        viewModelScope.launch {
            _isBusy.value = true
            try {
                val cfg = _config.value
                val enabledSkills = _skills.value.filter { it.enabled }
                val activeProj = getActiveProject()
                val plan = OpenJarvisActionPlanner.plan(
                    prompt = clean,
                    config = cfg,
                    enabledSkills = enabledSkills,
                    memoriesSummary = memoriesSummary,
                    activeProject = activeProj
                )
                _reactSteps.value = plan.steps
                updateConfig {
                    it.copy(
                        lastRoutingDecision = RoutingDecision(
                            difficultyScore = plan.difficultyScore,
                            useLocal = plan.useLocal,
                            routeLabel = if (plan.useLocal) "LOCAL" else "NUVEM",
                            selectedModel = plan.selectedModel,
                            estimatedCostBrl = plan.estimatedCostBrl,
                            reason = "Plano ${plan.intent} • Agente ${plan.optimalAgent.shortTitle}"
                        )
                    )
                }

                if (plan.intent == "DOWNLOAD" && plan.extractedUrl != null) {
                    val dlRes = enqueueUniversalDownload(plan.extractedUrl)
                    recordRequestTelemetry(clean, dlRes.message, 40L, isLocalOverride = true)
                    recordLearning("DOWNLOAD", "Download solicitado: ${dlRes.fileName.ifBlank { plan.extractedUrl.take(40) }}")
                    onReply(dlRes.message, "DOWNLOAD", "ANDROID MANAGER")
                    return@launch
                }

                val reply = cloudBrain.ask(
                    prompt = clean,
                    plan = plan,
                    config = cfg,
                    recentHistory = recentHistory
                )
                recordRequestTelemetry(
                    prompt = clean,
                    responseText = reply.text,
                    latencyMs = reply.latencyMs,
                    isLocalOverride = reply.isLocal
                )
                recordLearning(
                    kind = plan.intent,
                    summary = "${plan.optimalAgent.shortTitle} respondeu em ${reply.latencyMs}ms via ${reply.engineUsed}",
                    detail = clean.take(60)
                )
                if (reply.errorNote.isNotBlank()) {
                    postBanner(reply.errorNote)
                }
                onReply(
                    reply.text,
                    plan.optimalAgent.shortTitle,
                    "${reply.engineUsed} • ${reply.modelUsed}"
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        elevenLabs.release()
    }
}
