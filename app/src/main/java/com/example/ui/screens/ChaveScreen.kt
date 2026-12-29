package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.detectWrongKeyProviderHint
import com.example.ai.maskApiKey
import com.example.ai.sanitizeApiKey
import com.example.config.AiProviderType
import com.example.config.RaphaelSettings
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloCrimson
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder

private val KeyPillBlue = Color(0xFF3B82F6)

private data class ChaveProviderOption(
    val type: AiProviderType,
    val chipLabel: String,
    val keyPageUrl: String?,
    val description: String,
    val placeholderHint: String
)

private val ChaveProviderOptions = listOf(
    ChaveProviderOption(
        type = AiProviderType.GEMINI_REST,
        chipLabel = "Gemini",
        keyPageUrl = "https://aistudio.google.com/apikey",
        description = "O padrão. Mesma chave das chamadas de voz, e o único que pode usar o Google Search grounding.",
        placeholderHint = "AIza..."
    ),
    ChaveProviderOption(
        type = AiProviderType.OPENAI,
        chipLabel = "OpenAI",
        keyPageUrl = "https://platform.openai.com/api-keys",
        description = "Deteção automática dos modelos atuais disponíveis na sua conta OpenAI (GPT).",
        placeholderHint = "sk-..."
    ),
    ChaveProviderOption(
        type = AiProviderType.XAI_GROK,
        chipLabel = "xAI Grok",
        keyPageUrl = "https://console.x.ai",
        description = "Deteção automática dos modelos Grok atuais disponíveis na sua chave.",
        placeholderHint = "xai-..."
    ),
    ChaveProviderOption(
        type = AiProviderType.OPENROUTER,
        chipLabel = "OpenRouter",
        keyPageUrl = "https://openrouter.ai/keys",
        description = "Usa openrouter/free e modelos :free atuais descobertos automaticamente na sua conta.",
        placeholderHint = "sk-or-v1-..."
    ),
    ChaveProviderOption(
        type = AiProviderType.GROQ,
        chipLabel = "Groq",
        keyPageUrl = "https://console.groq.com/keys",
        description = "Plano grátis ultrarrápido com modelos ativos (openai/gpt-oss-120b e lista ao vivo).",
        placeholderHint = "gsk_..."
    ),
    ChaveProviderOption(
        type = AiProviderType.POLLINATIONS,
        chipLabel = "Grátis (Sem chave)",
        keyPageUrl = "https://pollinations.ai",
        description = "Pollinations AI pronto a usar imediatamente sem qualquer chave de API.",
        placeholderHint = ""
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChaveScreen(
    settings: RaphaelSettings,
    isTesting: Boolean,
    testStatus: Pair<Boolean, String>?,
    isDiagnosing: Boolean = false,
    keyDiagnostics: Map<String, Pair<Boolean, String>> = emptyMap(),
    liveModels: Map<AiProviderType, List<String>> = emptyMap(),
    isLoadingModels: Boolean = false,
    onBack: () -> Unit,
    onSelectProvider: (AiProviderType) -> Unit,
    onSaveProviderKey: (AiProviderType, String) -> Unit,
    onSaveProviderModel: (AiProviderType, String) -> Unit = { _, _ -> },
    onRefreshLiveModels: (AiProviderType) -> Unit = {},
    onSaveWebSearchKey: (String) -> Unit,
    onTestActiveProvider: () -> Unit,
    onDiagnoseAllKeys: () -> Unit = {},
    onOpenAiCatalog: () -> Unit,
    canEditSpecializedKeys: Boolean = true,
    onSaveSpecializedAgentKey: (String, String) -> Unit = { _, _ -> },
    onRequestCreatorUnlock: () -> Unit = {}
) {
    val context = LocalContext.current
    var editingProvider by remember { mutableStateOf<AiProviderType?>(null) }
    var editingWebSearch by remember { mutableStateOf(false) }

    val openUrl: (String) -> Unit = { url ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    val selectedOption = remember(settings.activeProvider) {
        ChaveProviderOptions.find { it.type == settings.activeProvider } ?: ChaveProviderOptions.first()
    }

    val keyFor: (AiProviderType) -> String = { type ->
        when (type) {
            AiProviderType.GEMINI_REST -> settings.geminiApiKey
            AiProviderType.OPENAI -> settings.openAiApiKey
            AiProviderType.XAI_GROK -> settings.xaiApiKey
            AiProviderType.OPENROUTER -> settings.openRouterApiKey
            AiProviderType.GROQ -> settings.groqApiKey
            AiProviderType.MISTRAL -> settings.mistralApiKey
            AiProviderType.HUGGINGFACE -> settings.huggingFaceApiKey
            else -> ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C10))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Minimal top header mirroring "< Chave"
        Box(modifier = Modifier.fillMaxWidth().height(52.dp)) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .testTag("chave_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    tint = Color.White
                )
            }
            Text(
                text = "Chave",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = KeyPillBlue.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, KeyPillBlue.copy(alpha = 0.55f)),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                Text(
                    text = "v4.0",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF93C5FD),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Section 1: Sua chave (Reflects the selected main provider directly — zero confusion!)
        Text(
            text = "Sua chave principal",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(10.dp))

        val primaryCardType = if (selectedOption.type == AiProviderType.POLLINATIONS) {
            AiProviderType.GEMINI_REST
        } else {
            selectedOption.type
        }
        val primaryCardOption = ChaveProviderOptions.find { it.type == primaryCardType } ?: ChaveProviderOptions.first()
        val primaryCardKey = keyFor(primaryCardType)

        KeyPillRow(
            label = primaryCardOption.chipLabel,
            maskedValue = maskApiKey(primaryCardKey),
            hasKey = primaryCardKey.isNotBlank(),
            actionLabel = if (primaryCardKey.isNotBlank()) "Substituir" else "Adicionar",
            testTag = "chave_gemini_pill",
            onClick = { editingProvider = primaryCardType }
        )

        if (primaryCardType != AiProviderType.GEMINI_REST && settings.geminiApiKey.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            KeyPillRow(
                label = "Gemini (voz/grounding)",
                maskedValue = maskApiKey(settings.geminiApiKey),
                hasKey = true,
                actionLabel = "Editar",
                testTag = "chave_gemini_secondary_pill",
                onClick = { editingProvider = AiProviderType.GEMINI_REST }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (selectedOption.type == AiProviderType.POLLINATIONS) {
                "Sem chave ativa: o Raphael está no modo gratuito Pollinations. Adicione uma chave Gemini ou escolha outro provedor abaixo."
            } else {
                "Provedor ativo: ${primaryCardOption.chipLabel}. Ao guardar uma chave, o Raphael testa e seleciona automaticamente o melhor modelo disponível na sua conta."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFA0A8B8),
            lineHeight = 20.sp
        )

        Spacer(modifier = Modifier.height(22.dp))
        HorizontalDivider(color = Color(0xFF1F2430))
        Spacer(modifier = Modifier.height(22.dp))

        // Section 2: Provedor de modelo (opcional)
        Text(
            text = "Provedor de modelo (opcional)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Trabalho em segundo plano: memória, pesquisa, respostas por texto. Chamadas de voz são escolhidas à parte.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFA0A8B8),
            lineHeight = 20.sp
        )

        Spacer(modifier = Modifier.height(14.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ChaveProviderOptions.forEach { option ->
                val isSelected = settings.activeProvider == option.type
                Surface(
                    onClick = { onSelectProvider(option.type) },
                    shape = RoundedCornerShape(50),
                    color = if (isSelected) KeyPillBlue else Color(0xFF171A21),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) KeyPillBlue else Color(0xFF282E3A)
                    ),
                    modifier = Modifier.testTag("chave_provider_${option.type.name.lowercase()}")
                ) {
                    Text(
                        text = option.chipLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) Color.White else Color(0xFFD5DBE6),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = selectedOption.description,
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFA0A8B8),
            lineHeight = 20.sp
        )

        // Selected provider key pill is already shown prominently in "Sua chave principal" above.

        // Active current model row + live /models discovery picker
        if (selectedOption.type != AiProviderType.POLLINATIONS) {
            val activeModel = when (selectedOption.type) {
                AiProviderType.GEMINI_REST -> settings.geminiModel
                AiProviderType.OPENAI -> settings.openAiModel
                AiProviderType.XAI_GROK -> settings.xaiModel
                AiProviderType.OPENROUTER -> settings.openRouterModel
                AiProviderType.GROQ -> settings.groqModel
                AiProviderType.MISTRAL -> settings.mistralModel
                AiProviderType.HUGGINGFACE -> settings.huggingFaceModel
                else -> ""
            }
            val discovered = liveModels[selectedOption.type].orEmpty()
            val hasSelectedKey = keyFor(selectedOption.type).isNotBlank()

            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF14171D),
                border = BorderStroke(1.dp, Color(0xFF282E3A)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Modelo atual (${selectedOption.chipLabel})",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF9AA3B2)
                            )
                            Text(
                                text = activeModel.ifBlank { "Automático" },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (hasSelectedKey) {
                            TextButton(
                                onClick = { onRefreshLiveModels(selectedOption.type) },
                                enabled = !isLoadingModels,
                                modifier = Modifier.testTag("chave_refresh_models_btn")
                            ) {
                                Text(if (isLoadingModels) "A buscar..." else "Buscar atuais")
                            }
                        }
                    }
                    if (discovered.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            discovered.take(12).forEach { modelId ->
                                val selectedModel = activeModel == modelId
                                Surface(
                                    onClick = { onSaveProviderModel(selectedOption.type, modelId) },
                                    shape = RoundedCornerShape(50),
                                    color = if (selectedModel) KeyPillBlue else Color(0xFF1C212B),
                                    border = BorderStroke(1.dp, if (selectedModel) KeyPillBlue else Color(0xFF2E3545))
                                ) {
                                    Text(
                                        text = modelId.substringAfterLast("/"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onTestActiveProvider,
                enabled = !isTesting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("chave_test_connection_btn")
            ) {
                if (isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("A testar...")
                } else {
                    Icon(Icons.Default.WifiTethering, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Testar ligação")
                }
            }
            if (selectedOption.keyPageUrl != null) {
                OutlinedButton(
                    onClick = { openUrl(selectedOption.keyPageUrl) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Criar chave", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (testStatus != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = testStatus.second,
                style = MaterialTheme.typography.bodySmall,
                color = if (testStatus.first) HoloEmerald else HoloCrimson
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onDiagnoseAllKeys,
            enabled = !isDiagnosing,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("chave_diagnose_all_btn")
        ) {
            if (isDiagnosing) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("A diagnosticar todas as chaves...")
            } else {
                Text("Diagnosticar todas as chaves")
            }
        }

        if (keyDiagnostics.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                keyDiagnostics.forEach { (label, result) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (result.first) HoloEmerald.copy(alpha = 0.12f) else HoloCrimson.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, if (result.first) HoloEmerald.copy(alpha = 0.5f) else HoloCrimson.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = (if (result.first) "✓ " else "✕ ") + label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (result.first) HoloEmerald else HoloCrimson
                            )
                            Text(
                                text = result.second,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFE2E8F0)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))
        HorizontalDivider(color = Color(0xFF1F2430))
        Spacer(modifier = Modifier.height(22.dp))

        // Section 3: Busca na web (opcional)
        Text(
            text = "Busca na web (opcional)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "O plano gratuito do Gemini não faz busca na web. Adicione uma chave gratuita (Tavily ou Brave Search) e o Raphael pode buscar na web inteira; sem ela, ainda usa notícias, Wikipédia e DuckDuckGo.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFA0A8B8),
            lineHeight = 20.sp
        )
        Spacer(modifier = Modifier.height(12.dp))
        KeyPillRow(
            label = "Busca Web",
            maskedValue = maskApiKey(settings.webSearchApiKey),
            hasKey = settings.webSearchApiKey.isNotBlank(),
            actionLabel = if (settings.webSearchApiKey.isNotBlank()) "Substituir" else "Adicionar",
            testTag = "chave_websearch_pill",
            onClick = { editingWebSearch = true }
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { openUrl("https://app.tavily.com/home") }) {
                Text("Chave Tavily grátis")
            }
            TextButton(onClick = { openUrl("https://api.search.brave.com/app/keys") }) {
                Text("Chave Brave grátis")
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        com.example.ui.components.SpecializedAgentsSection(
            settings = settings,
            canEditKeys = canEditSpecializedKeys,
            onSaveAgentKey = onSaveSpecializedAgentKey,
            onRequestUnlock = onRequestCreatorUnlock
        )

        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onOpenAiCatalog,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("chave_open_catalog_btn")
        ) {
            Icon(Icons.Default.Hub, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Ver dezenas de IAs com imagens")
        }

        Spacer(modifier = Modifier.height(14.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = DeepSpaceSurface,
            border = BorderStroke(1.dp, HoloPanelBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "As chaves ficam guardadas localmente apenas no seu telemóvel. Se não colocar nenhuma, o Raphael usa automaticamente os motores gratuitos sem chave.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFA0A8B8)
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }

    // Dialog: Edit provider API key
    val targetProvider = editingProvider
    if (targetProvider != null) {
        val meta = ChaveProviderOptions.find { it.type == targetProvider }
        var draft by remember(targetProvider) { mutableStateOf(keyFor(targetProvider)) }
        var showKey by remember(targetProvider) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { editingProvider = null },
            containerColor = ElevatedHoloSurface,
            title = {
                Text(
                    text = "Chave • ${meta?.chipLabel ?: targetProvider.displayName}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = meta?.description ?: "Cole a chave de API do provedor selecionado.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA0A8B8)
                    )
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text("API Key (${meta?.placeholderHint.orEmpty().ifBlank { "cole aqui" }})") },
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showKey = !showKey },
                                modifier = Modifier.testTag("chave_dialog_visibility_toggle")
                            ) {
                                Icon(
                                    imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showKey) "Ocultar chave" else "Mostrar chave"
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("chave_dialog_input")
                    )
                    val cleanDraft = sanitizeApiKey(draft)
                    val hint = if (cleanDraft.length >= 6) detectWrongKeyProviderHint(cleanDraft) else null
                    val mismatch = when {
                        targetProvider == AiProviderType.GEMINI_REST && hint != null && hint != "Google Gemini" -> hint
                        targetProvider == AiProviderType.GROQ && hint != null && hint != "Groq" -> hint
                        targetProvider == AiProviderType.OPENROUTER && hint != null && hint != "OpenRouter" -> hint
                        targetProvider == AiProviderType.XAI_GROK && hint != null && hint != "xAI Grok" -> hint
                        targetProvider == AiProviderType.OPENAI && hint != null && hint != "OpenAI" -> hint
                        else -> null
                    }
                    if (mismatch != null) {
                        Text(
                            text = "Atenção: esta chave parece ser de $mismatch, não de ${meta?.chipLabel ?: targetProvider.displayName}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = HoloCrimson
                        )
                    }
                    if (meta?.keyPageUrl != null) {
                        TextButton(onClick = { openUrl(meta.keyPageUrl) }) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Abrir site oficial para copiar chave")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveProviderKey(targetProvider, sanitizeApiKey(draft))
                        editingProvider = null
                    },
                    modifier = Modifier.testTag("chave_dialog_save_btn")
                ) {
                    Text("Guardar e Testar")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (keyFor(targetProvider).isNotBlank()) {
                        TextButton(onClick = {
                            onSaveProviderKey(targetProvider, "")
                            editingProvider = null
                        }) {
                            Text("Limpar", color = HoloCrimson)
                        }
                    }
                    TextButton(onClick = { editingProvider = null }) {
                        Text("Cancelar")
                    }
                }
            }
        )
    }

    // Dialog: Edit Web Search API key
    if (editingWebSearch) {
        var draft by remember { mutableStateOf(settings.webSearchApiKey) }
        var showSearchKey by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { editingWebSearch = false },
            containerColor = ElevatedHoloSurface,
            title = { Text("Chave de Busca na Web", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Cole uma chave gratuita da Tavily (começa com tvly-) ou da Brave Search API para pesquisa em toda a web.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA0A8B8)
                    )
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text("Chave Tavily ou Brave") },
                        visualTransformation = if (showSearchKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showSearchKey = !showSearchKey },
                                modifier = Modifier.testTag("chave_websearch_visibility_toggle")
                            ) {
                                Icon(
                                    imageVector = if (showSearchKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showSearchKey) "Ocultar chave" else "Mostrar chave"
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("chave_websearch_input")
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveWebSearchKey(draft.trim())
                    editingWebSearch = false
                }) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                Row {
                    if (settings.webSearchApiKey.isNotBlank()) {
                        TextButton(onClick = {
                            onSaveWebSearchKey("")
                            editingWebSearch = false
                        }) {
                            Text("Limpar", color = HoloCrimson)
                        }
                    }
                    TextButton(onClick = { editingWebSearch = false }) {
                        Text("Cancelar")
                    }
                }
            }
        )
    }
}

@Composable
private fun KeyPillRow(
    label: String,
    maskedValue: String,
    hasKey: Boolean,
    actionLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF14171D),
        border = BorderStroke(1.dp, if (hasKey) Color(0xFF2E3545) else Color(0xFF242936)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$label · $maskedValue",
                style = MaterialTheme.typography.bodyLarge,
                color = if (hasKey) Color.White else Color(0xFF9AA3B2),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}
