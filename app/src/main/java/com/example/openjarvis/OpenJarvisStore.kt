package com.example.openjarvis

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local-first persistent store for all OpenJarvis state, mechanical car projects,
 * skills, learning history/rollback snapshots, telemetry, data sources, conversation
 * threads, WhatsApp task queue, and channel audit log.
 * Secrets (API keys/tokens) are NEVER stored here — they live in RaphaelSecretVault.
 */
class OpenJarvisStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("raphael_openjarvis_store_v1", Context.MODE_PRIVATE)

    fun loadConfig(): OpenJarvisConfigState {
        val raw = prefs.getString(KEY_CONFIG, null) ?: return OpenJarvisConfigState()
        return runCatching {
            val o = JSONObject(raw)
            val engineUrls = mutableMapOf<String, String>()
            JarvisEngineType.entries.forEach { engineUrls[it.id] = it.defaultUrl }
            o.optJSONObject("engineUrls")?.let { uObj ->
                uObj.keys().forEach { k -> engineUrls[k] = uObj.optString(k, engineUrls[k] ?: "") }
            }
            val engineModels = mutableMapOf<String, String>()
            JarvisEngineType.entries.forEach { engineModels[it.id] = it.defaultModel }
            o.optJSONObject("engineModels")?.let { mObj ->
                mObj.keys().forEach { k -> engineModels[k] = mObj.optString(k, engineModels[k] ?: "") }
            }
            OpenJarvisConfigState(
                activePart = OpenJarvisPart.entries.firstOrNull { it.id == o.optString("activePart") } ?: OpenJarvisPart.INTELLIGENCE,
                activeAgent = JarvisAgentType.fromId(o.optString("activeAgent")),
                activeWorkMode = JarvisWorkMode.fromId(o.optString("activeWorkMode")),
                activeEngine = JarvisEngineType.fromId(o.optString("activeEngine")),
                activeModelId = o.optString("activeModelId", "gemini-4-hydrogen"),
                temperature = o.optDouble("temperature", 0.6).toFloat().coerceIn(0f, 1.5f),
                fastMode = o.optBoolean("fastMode", false),
                routingThreshold = o.optDouble("routingThreshold", 0.45).toFloat().coerceIn(0.1f, 0.9f),
                performanceProfile = PerformanceProfile.fromId(o.optString("performanceProfile")),
                telemetryOptIn = o.optBoolean("telemetryOptIn", false),
                wakeWordEnabled = o.optBoolean("wakeWordEnabled", true),
                liveConversationEnabled = o.optBoolean("liveConversationEnabled", false),
                usePulsingSphere = o.optBoolean("usePulsingSphere", true),
                handGestureEnabled = o.optBoolean("handGestureEnabled", false),
                briefingHour = o.optInt("briefingHour", 6).coerceIn(0, 23),
                briefingMinute = o.optInt("briefingMinute", 0).coerceIn(0, 59),
                briefingScheduled = o.optBoolean("briefingScheduled", false),
                mcpServerUrl = o.optString("mcpServerUrl", ""),
                serveHost = o.optString("serveHost", "127.0.0.1"),
                servePort = o.optInt("servePort", 8765).coerceIn(1025, 65535),
                serveRunning = false,
                remoteJarvisUrl = o.optString("remoteJarvisUrl", ""),
                engineUrls = engineUrls,
                engineModels = engineModels,
                elevenLabsVoiceId = o.optString("elevenLabsVoiceId", ""),
                elevenLabsVoiceName = o.optString("elevenLabsVoiceName", ""),
                elevenLabsConnected = o.optBoolean("elevenLabsConnected", false),
                waConnected = o.optBoolean("waConnected", false),
                waVerifiedName = o.optString("waVerifiedName", ""),
                waDisplayPhone = o.optString("waDisplayPhone", ""),
                waRequireConfirmImportant = o.optBoolean("waRequireConfirmImportant", true),
                waAuthorizedNumbers = o.optString("waAuthorizedNumbers", ""),
                waWebhookUrl = o.optString("waWebhookUrl", "https://seu-servidor-openjarvis.example/webhook/whatsapp"),
                telegramConnected = o.optBoolean("telegramConnected", false),
                discordConnected = o.optBoolean("discordConnected", false),
                preferredStyle = o.optString("preferredStyle", "Direto e prático em português"),
                lastDoctorRunMs = o.optLong("lastDoctorRunMs", 0L),
                onboardingCompleted = o.optBoolean("onboardingCompleted", false)
            )
        }.getOrDefault(OpenJarvisConfigState())
    }

    fun saveConfig(c: OpenJarvisConfigState) {
        val o = JSONObject().apply {
            put("activePart", c.activePart.id)
            put("activeAgent", c.activeAgent.id)
            put("activeWorkMode", c.activeWorkMode.id)
            put("activeEngine", c.activeEngine.id)
            put("activeModelId", c.activeModelId)
            put("temperature", c.temperature.toDouble())
            put("fastMode", c.fastMode)
            put("routingThreshold", c.routingThreshold.toDouble())
            put("performanceProfile", c.performanceProfile.id)
            put("telemetryOptIn", c.telemetryOptIn)
            put("wakeWordEnabled", c.wakeWordEnabled)
            put("liveConversationEnabled", c.liveConversationEnabled)
            put("usePulsingSphere", c.usePulsingSphere)
            put("handGestureEnabled", c.handGestureEnabled)
            put("briefingHour", c.briefingHour)
            put("briefingMinute", c.briefingMinute)
            put("briefingScheduled", c.briefingScheduled)
            put("mcpServerUrl", c.mcpServerUrl)
            put("serveHost", c.serveHost)
            put("servePort", c.servePort)
            put("remoteJarvisUrl", c.remoteJarvisUrl)
            put("engineUrls", JSONObject(c.engineUrls))
            put("engineModels", JSONObject(c.engineModels))
            put("elevenLabsVoiceId", c.elevenLabsVoiceId)
            put("elevenLabsVoiceName", c.elevenLabsVoiceName)
            put("elevenLabsConnected", c.elevenLabsConnected)
            put("waConnected", c.waConnected)
            put("waVerifiedName", c.waVerifiedName)
            put("waDisplayPhone", c.waDisplayPhone)
            put("waRequireConfirmImportant", c.waRequireConfirmImportant)
            put("waAuthorizedNumbers", c.waAuthorizedNumbers)
            put("waWebhookUrl", c.waWebhookUrl)
            put("telegramConnected", c.telegramConnected)
            put("discordConnected", c.discordConnected)
            put("preferredStyle", c.preferredStyle)
            put("lastDoctorRunMs", c.lastDoctorRunMs)
            put("onboardingCompleted", c.onboardingCompleted)
        }
        prefs.edit().putString(KEY_CONFIG, o.toString()).apply()
    }

    fun loadSkills(): List<JarvisSkill> {
        val raw = prefs.getString(KEY_SKILLS, null) ?: return OpenJarvisCatalog.defaultSkills
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                JarvisSkill(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    description = o.optString("description"),
                    category = o.optString("category", "Geral"),
                    enabled = o.optBoolean("enabled", true),
                    builtIn = o.optBoolean("builtIn", false),
                    sourceUrl = o.optString("sourceUrl", "")
                )
            }.ifEmpty { OpenJarvisCatalog.defaultSkills }
        }.getOrDefault(OpenJarvisCatalog.defaultSkills)
    }

    fun saveSkills(skills: List<JarvisSkill>) {
        val arr = JSONArray()
        skills.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id); put("name", s.name); put("description", s.description)
                put("category", s.category); put("enabled", s.enabled)
                put("builtIn", s.builtIn); put("sourceUrl", s.sourceUrl)
            })
        }
        prefs.edit().putString(KEY_SKILLS, arr.toString()).apply()
    }

    fun loadDataSources(): List<DataSourceConnector> {
        val raw = prefs.getString(KEY_DATA_SOURCES, null) ?: return OpenJarvisCatalog.defaultDataSources
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                DataSourceConnector(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    category = o.optString("category"),
                    description = o.optString("description"),
                    connected = o.optBoolean("connected", false),
                    lastSyncMs = o.optLong("lastSyncMs", 0L),
                    endpointOrAccount = o.optString("endpointOrAccount", ""),
                    supportsLocalRead = o.optBoolean("supportsLocalRead", false)
                )
            }.ifEmpty { OpenJarvisCatalog.defaultDataSources }
        }.getOrDefault(OpenJarvisCatalog.defaultDataSources)
    }

    fun saveDataSources(sources: List<DataSourceConnector>) {
        val arr = JSONArray()
        sources.forEach { d ->
            arr.put(JSONObject().apply {
                put("id", d.id); put("name", d.name); put("category", d.category)
                put("description", d.description); put("connected", d.connected)
                put("lastSyncMs", d.lastSyncMs); put("endpointOrAccount", d.endpointOrAccount)
                put("supportsLocalRead", d.supportsLocalRead)
            })
        }
        prefs.edit().putString(KEY_DATA_SOURCES, arr.toString()).apply()
    }

    fun loadTelemetry(): List<TelemetrySample> {
        val raw = prefs.getString(KEY_TELEMETRY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                TelemetrySample(
                    id = o.optString("id"),
                    timestampMs = o.optLong("timestampMs"),
                    modelName = o.optString("modelName"),
                    agentId = o.optString("agentId"),
                    isLocal = o.optBoolean("isLocal"),
                    latencyMs = o.optLong("latencyMs"),
                    promptTokens = o.optInt("promptTokens"),
                    completionTokens = o.optInt("completionTokens"),
                    estimatedCostBrl = o.optDouble("estimatedCostBrl"),
                    estimatedEnergyMwh = o.optDouble("estimatedEnergyMwh"),
                    difficultyScore = o.optDouble("difficultyScore", 0.3).toFloat()
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveTelemetry(items: List<TelemetrySample>) {
        val arr = JSONArray()
        items.takeLast(120).forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id); put("timestampMs", t.timestampMs); put("modelName", t.modelName)
                put("agentId", t.agentId); put("isLocal", t.isLocal); put("latencyMs", t.latencyMs)
                put("promptTokens", t.promptTokens); put("completionTokens", t.completionTokens)
                put("estimatedCostBrl", t.estimatedCostBrl); put("estimatedEnergyMwh", t.estimatedEnergyMwh)
                put("difficultyScore", t.difficultyScore.toDouble())
            })
        }
        prefs.edit().putString(KEY_TELEMETRY, arr.toString()).apply()
    }

    fun loadLearningEvents(): List<LearningEvent> {
        val raw = prefs.getString(KEY_LEARNING, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                LearningEvent(
                    id = o.optString("id"),
                    timestampMs = o.optLong("timestampMs"),
                    kind = o.optString("kind"),
                    summary = o.optString("summary"),
                    detail = o.optString("detail", "")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveLearningEvents(items: List<LearningEvent>) {
        val arr = JSONArray()
        items.takeLast(100).forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id); put("timestampMs", e.timestampMs)
                put("kind", e.kind); put("summary", e.summary); put("detail", e.detail)
            })
        }
        prefs.edit().putString(KEY_LEARNING, arr.toString()).apply()
    }

    fun saveLearningSnapshot(snapshot: LearningSnapshot) {
        val o = JSONObject().apply {
            put("preferredResponseStyle", snapshot.preferredResponseStyle)
            put("favoriteCarPart", snapshot.favoriteCarPart)
            put("favoriteCarColor", snapshot.favoriteCarColor)
            put("temperature", snapshot.temperature.toDouble())
            put("fastMode", snapshot.fastMode)
            put("createdAtMs", snapshot.createdAtMs)
        }
        prefs.edit().putString(KEY_LEARNING_SNAPSHOT, o.toString()).apply()
    }

    fun loadLearningSnapshot(): LearningSnapshot? {
        val raw = prefs.getString(KEY_LEARNING_SNAPSHOT, null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            LearningSnapshot(
                preferredResponseStyle = o.optString("preferredResponseStyle"),
                favoriteCarPart = o.optString("favoriteCarPart"),
                favoriteCarColor = o.optString("favoriteCarColor"),
                temperature = o.optDouble("temperature", 0.6).toFloat(),
                fastMode = o.optBoolean("fastMode", false),
                createdAtMs = o.optLong("createdAtMs")
            )
        }.getOrNull()
    }

    fun loadProjects(): List<MechanicalProject> {
        val raw = prefs.getString(KEY_PROJECTS, null)
            ?: return listOf(
                MechanicalProject(
                    id = "proj_default_gt",
                    name = "Raphael GT-01",
                    carColorHex = "#00D9FF",
                    wheelStyle = "Esportiva 5 Raios",
                    engineType = "V8 Biturbo",
                    notes = "Projeto inicial pronto para montar e desmontar em 3D."
                )
            )
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                MechanicalProject(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    carColorHex = o.optString("carColorHex", "#00D9FF"),
                    wheelStyle = o.optString("wheelStyle", "Esportiva 5 Raios"),
                    engineType = o.optString("engineType", "V8 Biturbo"),
                    explodedAmount = o.optDouble("explodedAmount", 0.0).toFloat(),
                    xRayEnabled = o.optBoolean("xRayEnabled", false),
                    notes = o.optString("notes", ""),
                    updatedAtMs = o.optLong("updatedAtMs")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveProjects(projects: List<MechanicalProject>) {
        val arr = JSONArray()
        projects.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id); put("name", p.name); put("carColorHex", p.carColorHex)
                put("wheelStyle", p.wheelStyle); put("engineType", p.engineType)
                put("explodedAmount", p.explodedAmount.toDouble())
                put("xRayEnabled", p.xRayEnabled); put("notes", p.notes)
                put("updatedAtMs", p.updatedAtMs)
            })
        }
        prefs.edit().putString(KEY_PROJECTS, arr.toString()).apply()
    }

    fun loadTasks(): List<ScheduledTaskItem> {
        val raw = prefs.getString(KEY_TASKS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ScheduledTaskItem(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    channel = o.optString("channel", "APP"),
                    command = o.optString("command"),
                    status = o.optString("status", "PENDENTE"),
                    scheduleLabel = o.optString("scheduleLabel", "Agora"),
                    result = o.optString("result", ""),
                    createdAtMs = o.optLong("createdAtMs")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveTasks(tasks: List<ScheduledTaskItem>) {
        val arr = JSONArray()
        tasks.takeLast(80).forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id); put("title", t.title); put("channel", t.channel)
                put("command", t.command); put("status", t.status)
                put("scheduleLabel", t.scheduleLabel); put("result", t.result)
                put("createdAtMs", t.createdAtMs)
            })
        }
        prefs.edit().putString(KEY_TASKS, arr.toString()).apply()
    }

    fun loadAuditLog(): List<ChannelAuditEntry> {
        val raw = prefs.getString(KEY_AUDIT, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ChannelAuditEntry(
                    id = o.optString("id"),
                    timestampMs = o.optLong("timestampMs"),
                    channel = o.optString("channel"),
                    direction = o.optString("direction"),
                    target = o.optString("target"),
                    summary = o.optString("summary")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveAuditLog(items: List<ChannelAuditEntry>) {
        val arr = JSONArray()
        items.takeLast(100).forEach { a ->
            arr.put(JSONObject().apply {
                put("id", a.id); put("timestampMs", a.timestampMs)
                put("channel", a.channel); put("direction", a.direction)
                put("target", a.target); put("summary", a.summary)
            })
        }
        prefs.edit().putString(KEY_AUDIT, arr.toString()).apply()
    }

    fun loadThreads(): List<ConversationThread> {
        val raw = prefs.getString(KEY_THREADS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ConversationThread(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    agentId = o.optString("agentId"),
                    preview = o.optString("preview"),
                    messageCount = o.optInt("messageCount", 1),
                    updatedAtMs = o.optLong("updatedAtMs")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveThreads(items: List<ConversationThread>) {
        val arr = JSONArray()
        items.takeLast(30).forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id); put("title", t.title); put("agentId", t.agentId)
                put("preview", t.preview); put("messageCount", t.messageCount)
                put("updatedAtMs", t.updatedAtMs)
            })
        }
        prefs.edit().putString(KEY_THREADS, arr.toString()).apply()
    }

    /**
     * Exports all non-secret OpenJarvis data to JSON for safe backup and portability.
     * API keys/tokens are intentionally excluded so backups can never leak credentials.
     */
    fun exportBackupJson(memoriesJsonArray: JSONArray = JSONArray()): String {
        val root = JSONObject().apply {
            put("format", "raphael_openjarvis_backup_v4")
            put("exportedAtMs", System.currentTimeMillis())
            put("config", prefs.getString(KEY_CONFIG, "{}"))
            put("skills", prefs.getString(KEY_SKILLS, "[]"))
            put("dataSources", prefs.getString(KEY_DATA_SOURCES, "[]"))
            put("projects", prefs.getString(KEY_PROJECTS, "[]"))
            put("learning", prefs.getString(KEY_LEARNING, "[]"))
            put("tasks", prefs.getString(KEY_TASKS, "[]"))
            put("threads", prefs.getString(KEY_THREADS, "[]"))
            put("memories", memoriesJsonArray)
            put("note", "Chaves de API e tokens permanecem protegidos no cofre do aparelho e não são exportados.")
        }
        return root.toString(2)
    }

    fun importBackupJson(rawJson: String): Result<JSONArray> = runCatching {
        val root = JSONObject(rawJson)
        require(root.optString("format").startsWith("raphael_openjarvis_backup")) {
            "Arquivo de backup inválido."
        }
        val editor = prefs.edit()
        if (root.has("config")) editor.putString(KEY_CONFIG, root.optString("config"))
        if (root.has("skills")) editor.putString(KEY_SKILLS, root.optString("skills"))
        if (root.has("dataSources")) editor.putString(KEY_DATA_SOURCES, root.optString("dataSources"))
        if (root.has("projects")) editor.putString(KEY_PROJECTS, root.optString("projects"))
        if (root.has("learning")) editor.putString(KEY_LEARNING, root.optString("learning"))
        if (root.has("tasks")) editor.putString(KEY_TASKS, root.optString("tasks"))
        if (root.has("threads")) editor.putString(KEY_THREADS, root.optString("threads"))
        editor.apply()
        root.optJSONArray("memories") ?: JSONArray()
    }

    fun clearAllData() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_CONFIG = "cfg"
        private const val KEY_SKILLS = "skills"
        private const val KEY_DATA_SOURCES = "data_sources"
        private const val KEY_TELEMETRY = "telemetry"
        private const val KEY_LEARNING = "learning"
        private const val KEY_LEARNING_SNAPSHOT = "learning_snapshot"
        private const val KEY_PROJECTS = "projects"
        private const val KEY_TASKS = "tasks"
        private const val KEY_AUDIT = "audit"
        private const val KEY_THREADS = "threads"
    }
}
