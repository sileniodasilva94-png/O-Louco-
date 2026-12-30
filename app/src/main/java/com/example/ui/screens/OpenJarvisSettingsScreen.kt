package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.openjarvis.BenchmarkItem
import com.example.openjarvis.DiagnosticItem
import com.example.openjarvis.ElevenLabsVoice
import com.example.openjarvis.ElevenLabsVoiceManager
import com.example.openjarvis.OpenJarvisServerTemplates
import com.example.openjarvis.JarvisEngineType
import com.example.openjarvis.JarvisModelSpec
import com.example.openjarvis.LearningEvent
import com.example.openjarvis.LearningProposal
import com.example.openjarvis.OpenJarvisCatalog
import com.example.openjarvis.OpenJarvisConfigState
import com.example.openjarvis.OpenJarvisPart
import com.example.openjarvis.OpenJarvisRouter
import com.example.openjarvis.PerformanceProfile
import com.example.security.RaphaelSecretVault
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloCrimson
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder
import com.example.ui.theme.HoloViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun OpenJarvisSettingsScreen(
    config: OpenJarvisConfigState,
    voices: List<ElevenLabsVoice>,
    learningEvents: List<LearningEvent>,
    learningProposal: LearningProposal?,
    hasRollbackSnapshot: Boolean,
    diagnostics: List<DiagnosticItem>,
    benchmarks: List<BenchmarkItem>,
    memoryCount: Int,
    projectCount: Int,
    onOpenDrawer: () -> Unit,
    onSelectPart: (OpenJarvisPart) -> Unit,
    onSelectModel: (JarvisModelSpec) -> Unit,
    onSetTemperature: (Float) -> Unit,
    onSetFastMode: (Boolean) -> Unit,
    onSetRoutingThreshold: (Float) -> Unit,
    onSetPerformanceProfile: (PerformanceProfile) -> Unit,
    onSaveEngineConfig: (JarvisEngineType, url: String, model: String, key: String) -> Unit,
    onTestRemoteServer: (url: String, token: String, isMcp: Boolean) -> Unit,
    onToggleServe: (Int) -> Unit,
    onSaveElevenLabsKey: (String) -> Unit,
    onPreviewVoice: (ElevenLabsVoice) -> Unit,
    onSelectVoice: (ElevenLabsVoice) -> Unit,
    onGenerateProposal: () -> Unit,
    onAcceptProposal: () -> Unit,
    onDismissProposal: () -> Unit,
    onRollbackLearning: () -> Unit,
    onSetTelemetryOptIn: (Boolean) -> Unit,
    onSetWakeWord: (Boolean) -> Unit,
    onSetLiveConv: (Boolean) -> Unit,
    onSetPulsingSphere: (Boolean) -> Unit,
    onRunDoctor: () -> Unit,
    onRunBench: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onWipeAll: () -> Unit,
    onOpenLegacySettings: () -> Unit,
    onEnqueueDownload: (String) -> Unit = {},
    onScheduleBgTask: (title: String, cmd: String, delayMin: Int) -> Unit = { _, _, _ -> },
    onOpenBatterySettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    var selectedTemplate by remember { mutableStateOf(OpenJarvisServerTemplates.all.first()) }
    var copiedFeedback by remember { mutableStateOf("") }
    val ramGb = remember { OpenJarvisRouter.availableRamGb(context) }

    var elevenKey by remember { mutableStateOf(RaphaelSecretVault.getSecret(context, RaphaelSecretVault.ELEVENLABS_API_KEY)) }
    var showElevenKey by remember { mutableStateOf(false) }

    var selectedEngine by remember(config.activeEngine) { mutableStateOf(config.activeEngine) }
    var pendingTemplateUrl by remember { mutableStateOf<String?>(null) }
    var engineUrl by remember(selectedEngine, pendingTemplateUrl) {
        mutableStateOf(pendingTemplateUrl ?: config.engineUrls[selectedEngine.id] ?: selectedEngine.defaultUrl)
    }
    var engineModel by remember(selectedEngine) { mutableStateOf(config.engineModels[selectedEngine.id] ?: selectedEngine.defaultModel) }
    var engineKey by remember(selectedEngine) { mutableStateOf(if (selectedEngine.secretKeyName.isNotBlank()) RaphaelSecretVault.getSecret(context, selectedEngine.secretKeyName) else "") }
    var showEngineKey by remember { mutableStateOf(false) }

    var mcpUrl by remember(config.mcpServerUrl) { mutableStateOf(config.mcpServerUrl) }
    var mcpToken by remember { mutableStateOf(RaphaelSecretVault.getSecret(context, RaphaelSecretVault.MCP_SERVER_TOKEN)) }
    var remoteJarvisUrl by remember(config.remoteJarvisUrl) { mutableStateOf(config.remoteJarvisUrl) }
    var servePortText by remember(config.servePort) { mutableStateOf(config.servePort.toString()) }
    var downloadUrlInput by remember { mutableStateOf("") }
    var bgTaskInput by remember { mutableStateOf("") }
    var bgDelayMin by remember { mutableStateOf(1) }
    var confirmWipe by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssalVoid)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onOpenDrawer) { Icon(Icons.Default.Menu, contentDescription = "Menu", tint = TextPrimary) }
            Column(modifier = Modifier.weight(1f)) {
                Text("CONFIGURAÇÕES • 5 PARTES", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                Text("OpenJarvis Stanford • Voz ElevenLabs • Privacidade • Doctor", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }

        // 5-Part Selector Pills
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp)
        ) {
            OpenJarvisPart.entries.forEach { part ->
                FilterChip(
                    selected = config.activePart == part,
                    onClick = { onSelectPart(part) },
                    label = { Text(part.title) },
                    modifier = Modifier.testTag("oj_part_${part.id}")
                )
            }
        }

        Text(config.activePart.subtitle, color = HoloCyan, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 10.dp))

        when (config.activePart) {
            OpenJarvisPart.INTELLIGENCE -> {
                Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Temperatura: %.2f".format(Locale.ROOT, config.temperature), color = TextPrimary, fontWeight = FontWeight.Bold)
                        Slider(value = config.temperature, onValueChange = onSetTemperature, valueRange = 0f..1.5f)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("Modo Rápido (menos custo)", color = TextPrimary, modifier = Modifier.weight(1f))
                            Switch(checked = config.fastMode, onCheckedChange = onSetFastMode)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Limiar de Roteamento Local/Nuvem: %.2f".format(Locale.ROOT, config.routingThreshold), color = TextPrimary, fontWeight = FontWeight.Bold)
                        Slider(value = config.routingThreshold, onValueChange = onSetRoutingThreshold, valueRange = 0.1f..0.9f)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                            PerformanceProfile.entries.forEach { prof ->
                                FilterChip(
                                    selected = config.performanceProfile == prof,
                                    onClick = { onSetPerformanceProfile(prof) },
                                    label = { Text(prof.label) }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Experiência Raphael (Esfera, Ativação e Conversa ao Vivo)", color = HoloCyan, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        ToggleRow("Esfera colorida pulsante no centro", config.usePulsingSphere, onSetPulsingSphere)
                        ToggleRow("Palavra de ativação \"Raphael\"", config.wakeWordEnabled, onSetWakeWord)
                        ToggleRow("Conversa ao vivo (interromper falando)", config.liveConversationEnabled, onSetLiveConv)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Catálogo de Modelos (RAM do aparelho: %.1f GB)".format(Locale.ROOT, ramGb), color = HoloEmerald, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                OpenJarvisCatalog.models.forEach { m ->
                    val fits = m.minRamGb <= ramGb + 0.5
                    val active = config.activeModelId == m.id
                    Surface(
                        onClick = { onSelectModel(m) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) HoloCyan.copy(alpha = 0.2f) else DeepSpaceSurface,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).border(1.dp, if (active) HoloCyan else HoloPanelBorder, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${m.name} • ${m.speedLabel}", color = TextPrimary, fontWeight = FontWeight.Bold)
                            Text(m.description, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                            val sizeLabel = if (m.sizeGb == 0.0) "Nuvem (0 GB no celular)" else "${m.sizeGb} GB • ${if (fits) "Cabe no aparelho" else "Exige servidor/PC"}"
                            Text("${m.engine.label} • $sizeLabel", color = if (fits) HoloEmerald else HoloAmber, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            OpenJarvisPart.ENGINE -> {
                Text("Motores de Resposta (Local & Nuvem)", color = HoloCyan, fontWeight = FontWeight.Bold)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp)
                ) {
                    JarvisEngineType.entries.forEach { eng ->
                        FilterChip(
                            selected = selectedEngine == eng,
                            onClick = { selectedEngine = eng },
                            label = { Text(eng.label) }
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(selectedEngine.label, color = HoloCyan, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(
                            selectedEngine.keyHelpLabel.ifBlank { "Configure o endereço e o modelo." },
                            color = if (selectedEngine.requiresApiKey) HoloAmber else HoloEmerald,
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (selectedEngine.officialKeyUrl.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { runCatching { uriHandler.openUri(selectedEngine.officialKeyUrl) } },
                                modifier = Modifier.fillMaxWidth().testTag("btn_engine_official_link")
                            ) {
                                Text(
                                    if (selectedEngine.requiresApiKey) "Abrir link oficial para obter chave API"
                                    else "Abrir link oficial do servidor gratuito"
                                )
                            }
                        }
                        if (selectedEngine != JarvisEngineType.GEMINI_CLOUD) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(value = engineUrl, onValueChange = { engineUrl = it }, label = { Text("Endereço do servidor") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = engineModel, onValueChange = { engineModel = it }, label = { Text("Nome do modelo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        if (selectedEngine != JarvisEngineType.GEMINI_CLOUD) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = engineKey,
                                onValueChange = { engineKey = it },
                                label = {
                                    Text(
                                        if (selectedEngine.requiresApiKey) "Chave API (obrigatória — cofre seguro)"
                                        else "Token Bearer (opcional — ex: OPENJARVIS_TOKEN)"
                                    )
                                },
                                visualTransformation = if (showEngineKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showEngineKey = !showEngineKey }) {
                                        Icon(if (showEngineKey) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Mostrar chave")
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("engine_key_or_token_input")
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { onSaveEngineConfig(selectedEngine, engineUrl, engineModel, engineKey) },
                            colors = ButtonDefaults.buttonColors(containerColor = HoloCyan, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Salvar e ativar ${selectedEngine.label}", fontWeight = FontWeight.Bold) }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Ready-to-run Server Code & Commands (NO old key-based system)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = DeepSpaceSurface,
                    modifier = Modifier.fillMaxWidth().border(1.dp, HoloEmerald.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Servidores no Ar & Código Pronto", color = HoloEmerald, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Copie o código real abaixo para subir seu próprio servidor OpenJarvis, Ollama, vLLM, SGLang ou llama.cpp e cole o endereço acima. Sem chaves hardcoded!",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp)
                        ) {
                            OpenJarvisServerTemplates.all.forEach { tpl ->
                                FilterChip(
                                    selected = selectedTemplate.id == tpl.id,
                                    onClick = { selectedTemplate = tpl; copiedFeedback = "" },
                                    label = { Text(tpl.title.substringBefore(" (")) },
                                    modifier = Modifier.testTag("chip_srv_${tpl.id}")
                                )
                            }
                        }
                        Text(selectedTemplate.title, color = HoloCyan, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                        Text(selectedTemplate.subtitle, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AbyssalVoid,
                            modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(12.dp))
                        ) {
                            Text(
                                text = selectedTemplate.code,
                                color = HoloEmerald,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(10.dp).horizontalScroll(rememberScrollState())
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    clipboard.setText(AnnotatedString(selectedTemplate.code))
                                    copiedFeedback = "Copiado!"
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = HoloEmerald, contentColor = Color.Black),
                                modifier = Modifier.weight(1f).testTag("btn_copy_server_code")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (copiedFeedback.isNotBlank()) copiedFeedback else "Copiar", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    val targetEngine = when (selectedTemplate.id) {
                                        "ollama" -> JarvisEngineType.OLLAMA
                                        "sglang" -> JarvisEngineType.SGLANG
                                        "llamacpp" -> JarvisEngineType.LLAMACPP
                                        else -> JarvisEngineType.VLLM
                                    }
                                    pendingTemplateUrl = selectedTemplate.defaultUrl
                                    selectedEngine = targetEngine
                                    engineUrl = selectedTemplate.defaultUrl
                                    copiedFeedback = "URL aplicada!"
                                },
                                modifier = Modifier.weight(0.9f).testTag("btn_apply_server_url")
                            ) { Text("Usar URL") }
                            OutlinedButton(
                                onClick = { runCatching { uriHandler.openUri(selectedTemplate.officialUrl) } },
                                modifier = Modifier.weight(0.8f)
                            ) { Text("Docs") }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                // ElevenLabs FREE Voice Config
                Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloAmber.copy(alpha = 0.6f), RoundedCornerShape(18.dp))) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Voz ElevenLabs (Versão Grátis)", color = HoloAmber, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (config.elevenLabsVoiceName.isNotBlank()) "Voz oficial: ${config.elevenLabsVoiceName}"
                            else "Escolha uma voz grátis abaixo. Sem chave ou créditos, usa automaticamente a voz normal do Android.",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { runCatching { uriHandler.openUri(ElevenLabsVoiceManager.API_KEYS_URL) } },
                                modifier = Modifier.weight(1f).testTag("btn_elevenlabs_key_link")
                            ) { Text("Obter chave") }
                            OutlinedButton(
                                onClick = { runCatching { uriHandler.openUri(ElevenLabsVoiceManager.VOICE_LIBRARY_URL) } },
                                modifier = Modifier.weight(1f).testTag("btn_elevenlabs_voices_link")
                            ) { Text("Vozes grátis") }
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = elevenKey,
                            onValueChange = { elevenKey = it },
                            label = { Text("Chave API ElevenLabs (opcional para voz realista)") },
                            visualTransformation = if (showElevenKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showElevenKey = !showElevenKey }) {
                                    Icon(if (showElevenKey) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Mostrar/Ocultar chave")
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("elevenlabs_key_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { onSaveElevenLabsKey(elevenKey) },
                            colors = ButtonDefaults.buttonColors(containerColor = HoloAmber, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Salvar e Testar Chave / Atualizar Vozes", fontWeight = FontWeight.Bold) }
                        if (voices.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text("Vozes disponíveis (${voices.size})", color = HoloEmerald, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(4.dp))
                            voices.forEach { v ->
                                val isOfficial = config.elevenLabsVoiceId == v.voiceId
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isOfficial) HoloEmerald.copy(alpha = 0.2f) else ElevatedHoloSurface,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(v.name, color = TextPrimary, fontWeight = FontWeight.Bold)
                                            Text("${v.category} ${v.accent}".trim(), color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                                        }
                                        IconButton(onClick = { onPreviewVoice(v) }) { Icon(Icons.Default.PlayArrow, contentDescription = "Ouvir", tint = HoloCyan) }
                                        OutlinedButton(onClick = { onSelectVoice(v) }) { Text(if (isOfficial) "Ativa" else "Escolher") }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OpenJarvisPart.AGENTS -> {
                Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Agente ativo: ${config.activeAgent.title}", color = config.activeAgent.color, fontWeight = FontWeight.Bold)
                        Text("Modo: ${config.activeWorkMode.label}", color = TextSecondary)
                        Spacer(Modifier.height(6.dp))
                        Text("Use o menu lateral > 'Agentes' para alternar entre os 8 agentes de Stanford, Mecânico 3D e presets de 1 clique.", color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            OpenJarvisPart.TOOLS_MEMORY -> {
                // MCP + Real OpenJarvis Server + Local Serve
                Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("MCP & Servidor OpenJarvis Real", color = HoloCyan, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = mcpUrl, onValueChange = { mcpUrl = it }, label = { Text("URL MCP / OpenAI-compatible (HTTPS)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = mcpToken, onValueChange = { mcpToken = it }, label = { Text("Token Bearer (opcional)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { onTestRemoteServer(mcpUrl, mcpToken, true) }, modifier = Modifier.fillMaxWidth()) { Text("Testar e Salvar MCP") }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(value = remoteJarvisUrl, onValueChange = { remoteJarvisUrl = it }, label = { Text("Conectar num servidor OpenJarvis") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { onTestRemoteServer(remoteJarvisUrl, "", false) }, modifier = Modifier.fillMaxWidth()) { Text("Conectar OpenJarvis Server") }
                    }
                }
                Spacer(Modifier.height(10.dp))
                // Serve local loopback
                Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Serve Local (127.0.0.1)", color = HoloEmerald, fontWeight = FontWeight.Bold)
                        Text("Status: ${if (config.serveRunning) "LIGADO em http://127.0.0.1:${config.servePort}" else "DESLIGADO"}", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = servePortText, onValueChange = { servePortText = it.filter { c -> c.isDigit() } }, label = { Text("Porta local (ex: 8765)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { onToggleServe(servePortText.toIntOrNull() ?: 8765) },
                            colors = ButtonDefaults.buttonColors(containerColor = if (config.serveRunning) HoloCrimson else HoloEmerald, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (config.serveRunning) "Desligar Servidor" else "Ligar Servidor", fontWeight = FontWeight.Bold) }
                    }
                }
            }

            OpenJarvisPart.LEARNING -> {
                Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloViolet.copy(alpha = 0.6f), RoundedCornerShape(18.dp))) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Aprendizagem Contínua (Reversível)", color = HoloViolet, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text("Estilo atual: ${config.preferredStyle}", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onGenerateProposal, colors = ButtonDefaults.buttonColors(containerColor = HoloViolet), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Melhorar Raphael")
                            }
                            if (hasRollbackSnapshot) {
                                OutlinedButton(onClick = onRollbackLearning) {
                                    Icon(Icons.Default.Restore, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reverter")
                                }
                            }
                        }
                        if (learningProposal != null) {
                            Spacer(Modifier.height(10.dp))
                            Surface(shape = RoundedCornerShape(12.dp), color = ElevatedHoloSurface, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(learningProposal.title, color = HoloCyan, fontWeight = FontWeight.Bold)
                                    Text(learningProposal.description, color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = onAcceptProposal, modifier = Modifier.weight(1f)) { Text("Aceitar") }
                                        OutlinedButton(onClick = onDismissProposal, modifier = Modifier.weight(1f)) { Text("Ignorar") }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Histórico recente (${learningEvents.size})", color = TextPrimary, fontWeight = FontWeight.Bold)
                learningEvents.take(12).forEach { e ->
                    Surface(shape = RoundedCornerShape(12.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text("[${e.kind}] ${e.summary}", color = TextSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Downloads Universais, Tarefas em Segundo Plano & Escuta Sempre Ativa
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = DeepSpaceSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    "Downloads, Segundo Plano & Escuta Ativa",
                    color = HoloEmerald,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "Baixe vídeos, fotos, músicas, PDFs ou qualquer ficheiro HTTPS direto para o aparelho, agende tarefas fora do app e mantenha o microfone ativo sem cortes.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(10.dp))
                Text("Download Universal (HTTPS)", color = TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = downloadUrlInput,
                    onValueChange = { downloadUrlInput = it },
                    placeholder = { Text("https://exemplo.com/video.mp4") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag("input_universal_download")
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        onEnqueueDownload(downloadUrlInput)
                        if (downloadUrlInput.trim().startsWith("https://", ignoreCase = true)) {
                            downloadUrlInput = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HoloCyan, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth().testTag("btn_universal_download")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Baixar Agora")
                }

                Spacer(Modifier.height(12.dp))
                Text("Tarefa em Segundo Plano (fora do app)", color = TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = bgTaskInput,
                    onValueChange = { bgTaskInput = it },
                    placeholder = { Text("Ex: Faz um resumo das novidades de tecnologia") },
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag("input_bg_task")
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                ) {
                    listOf(1, 5, 15, 30).forEach { min ->
                        FilterChip(
                            selected = bgDelayMin == min,
                            onClick = { bgDelayMin = min },
                            label = { Text("${min}m") },
                            modifier = Modifier.testTag("chip_bg_delay_${min}m")
                        )
                    }
                }
                Button(
                    onClick = {
                        val cmd = bgTaskInput.trim()
                        if (cmd.isNotBlank()) {
                            onScheduleBgTask(cmd.take(36), cmd, bgDelayMin)
                            bgTaskInput = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HoloViolet, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().testTag("btn_schedule_bg_task")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Agendar Tarefa (${bgDelayMin} min)")
                }

                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenBatterySettings,
                    modifier = Modifier.fillMaxWidth().testTag("btn_battery_always_on")
                ) {
                    Text("Permitir Escuta Sempre Ativa (Sem restrição de bateria)")
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Diagnostics: Doctor, Bench, Privacy & Backup (always accessible)
        Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Eficiência, Privacidade, Doctor & Bench", color = HoloCyan, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text("Local-first: $memoryCount memórias e $projectCount projetos salvos no aparelho.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                ToggleRow("Telemetria externa (desligada por padrão)", config.telemetryOptIn, onSetTelemetryOptIn)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRunDoctor, modifier = Modifier.weight(1f).testTag("btn_doctor")) {
                        Icon(Icons.Default.HealthAndSafety, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Doctor")
                    }
                    Button(onClick = onRunBench, colors = ButtonDefaults.buttonColors(containerColor = HoloEmerald, contentColor = Color.Black), modifier = Modifier.weight(1f).testTag("btn_bench")) {
                        Icon(Icons.Default.Speed, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Bench")
                    }
                }
                if (diagnostics.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    diagnostics.forEach { d ->
                        val dc = if (d.status == "OK") HoloEmerald else HoloAmber
                        Text("• [${d.status}] ${d.name}: ${d.detail}", color = dc, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
                if (benchmarks.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    benchmarks.forEach { b ->
                        Text("• ${b.name}: ${b.valueText} (${b.rating})", color = HoloCyan, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onExportBackup, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Upload, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Backup")
                    }
                    OutlinedButton(onClick = onImportBackup, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Restaurar")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onOpenLegacySettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Abrir Configurações Avançadas Raphael (Permissões / Voz Offline)")
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { confirmWipe = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, tint = HoloCrimson)
                    Spacer(Modifier.width(6.dp))
                    Text("Apagar todos os dados locais", color = HoloCrimson)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text("Apagar dados locais?") },
            text = { Text("Isso removerá configurações OpenJarvis, chaves salvas no cofre, projetos locais, histórico e tarefas.") },
            confirmButton = {
                Button(
                    onClick = { confirmWipe = false; onWipeAll() },
                    colors = ButtonDefaults.buttonColors(containerColor = HoloCrimson)
                ) { Text("Apagar tudo") }
            },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, color = TextPrimary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
