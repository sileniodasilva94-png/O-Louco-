package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.config.RaphaelSettings
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder

data class TopAgentSpec(
    val id: String,
    val name: String,
    val category: String,
    val badge: String,
    val description: String,
    val keyUrl: String,
    val keyRequired: Boolean,
    val currentKey: (RaphaelSettings) -> String
)

object TopAgentsCatalog {
    val all: List<TopAgentSpec> = listOf(
        // Música (2 melhores)
        TopAgentSpec(
            id = "suno",
            name = "Suno AI",
            category = "Música",
            badge = "#1 Música",
            description = "Cria músicas completas com voz e instrumental realista (créditos diários grátis no site).",
            keyUrl = "https://suno.com",
            keyRequired = true,
            currentKey = { it.sunoApiKey }
        ),
        TopAgentSpec(
            id = "udio",
            name = "Udio",
            category = "Música",
            badge = "#2 Música",
            description = "Excelente qualidade de áudio, remixes e estilos musicais variados com créditos grátis.",
            keyUrl = "https://www.udio.com",
            keyRequired = true,
            currentKey = { it.udioApiKey }
        ),
        // Fotos / Imagens (2 melhores)
        TopAgentSpec(
            id = "pollinations",
            name = "Pollinations FLUX",
            category = "Fotos & Imagens",
            badge = "Grátis sem chave",
            description = "Geração instantânea de imagens FLUX sem exigir chave de API (chave opcional p/ mais limite).",
            keyUrl = "https://pollinations.ai",
            keyRequired = false,
            currentKey = { it.pollinationsApiKey }
        ),
        TopAgentSpec(
            id = "huggingface",
            name = "Hugging Face FLUX.1",
            category = "Fotos & Imagens",
            badge = "#2 Imagens",
            description = "Acesso gratuito (com limite) a modelos FLUX.1 e Stable Diffusion via token Hugging Face.",
            keyUrl = "https://huggingface.co/settings/tokens",
            keyRequired = true,
            currentKey = { it.huggingFaceApiKey }
        ),
        // Vídeo (2 melhores)
        TopAgentSpec(
            id = "kling",
            name = "Kling AI",
            category = "Vídeo",
            badge = "#1 Vídeo",
            description = "Vídeo cinematográfico com movimento fluido e física realista (créditos grátis no portal).",
            keyUrl = "https://klingai.com",
            keyRequired = true,
            currentKey = { it.klingApiKey }
        ),
        TopAgentSpec(
            id = "runway",
            name = "Runway Gen-4.5",
            category = "Vídeo",
            badge = "#2 Vídeo",
            description = "Controlo de câmara avançado, imagem-para-vídeo e efeitos visuais profissionais.",
            keyUrl = "https://app.runwayml.com",
            keyRequired = true,
            currentKey = { it.runwayApiKey }
        ),
        // Código (2 melhores)
        TopAgentSpec(
            id = "groq",
            name = "Groq Coder",
            category = "Código",
            badge = "Ultra Rápido",
            description = "Respostas em milissegundos com Llama 3.3 / Qwen Coder (camada gratuita generosa).",
            keyUrl = "https://console.groq.com/keys",
            keyRequired = true,
            currentKey = { it.groqApiKey }
        ),
        TopAgentSpec(
            id = "openrouter",
            name = "OpenRouter Coder",
            category = "Código",
            badge = "Multi-Modelos",
            description = "Acesso unificado a dezenas de modelos gratuitos para Kotlin, Python, JS e arquitetura.",
            keyUrl = "https://openrouter.ai/keys",
            keyRequired = true,
            currentKey = { it.openRouterApiKey }
        ),
        // Pesquisa (2 melhores)
        TopAgentSpec(
            id = "tavily",
            name = "Tavily Search",
            category = "Pesquisa",
            badge = "#1 Pesquisa IA",
            description = "Busca web estruturada otimizada para agentes de IA (1.000 buscas grátis/mês).",
            keyUrl = "https://app.tavily.com/home",
            keyRequired = true,
            currentKey = { it.tavilySearchApiKey }
        ),
        TopAgentSpec(
            id = "brave",
            name = "Brave Search",
            category = "Pesquisa",
            badge = "#2 Pesquisa",
            description = "Índice próprio independente da Google com API de pesquisa gratuita mensal.",
            keyUrl = "https://api.search.brave.com/app/keys",
            keyRequired = true,
            currentKey = { it.braveSearchApiKey }
        )
    )

    fun iconFor(category: String): ImageVector = when (category) {
        "Música" -> Icons.Default.MusicNote
        "Fotos & Imagens" -> Icons.Default.Image
        "Vídeo" -> Icons.Default.Videocam
        "Código" -> Icons.Default.Code
        else -> Icons.Default.Public
    }
}

@Composable
fun SpecializedAgentsSection(
    settings: RaphaelSettings,
    canEditKeys: Boolean,
    onSaveAgentKey: (String, String) -> Unit,
    onRequestUnlock: () -> Unit = {}
) {
    val context = LocalContext.current
    val grouped = remember { TopAgentsCatalog.all.groupBy { it.category } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "2 MELHORES AGENTES POR ÁREA (COM CHAVE & LINK OFICIAL)",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Música, Fotos, Vídeo, Código e Pesquisa — cada agente traz o link direto onde obter a chave gratuita/oficial.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        grouped.forEach { (category, agents) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Icon(
                    imageVector = TopAgentsCatalog.iconFor(category),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = category.uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            agents.forEach { spec ->
                val savedKey = spec.currentKey(settings)
                var draft by remember(spec.id, savedKey) { mutableStateOf(savedKey) }
                val configured = savedKey.isNotBlank() || !spec.keyRequired

                Card(
                    colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                    border = BorderStroke(
                        1.dp,
                        if (configured) HoloEmerald.copy(alpha = 0.55f) else HoloPanelBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("agent_key_card_${spec.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(spec.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(spec.badge, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = (if (configured) HoloEmerald else HoloAmber).copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, if (configured) HoloEmerald else HoloAmber)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (configured) {
                                        Icon(Icons.Default.CheckCircle, null, tint = HoloEmerald, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = when {
                                            savedKey.isNotBlank() -> "CHAVE SALVA"
                                            !spec.keyRequired -> "PRONTA"
                                            else -> "OPCIONAL"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (configured) HoloEmerald else HoloAmber
                                    )
                                }
                            }
                        }

                        Text(
                            text = spec.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = draft,
                            onValueChange = { if (canEditKeys) draft = it },
                            enabled = canEditKeys,
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            label = {
                                Text(
                                    if (!spec.keyRequired) "Chave opcional (${spec.name})"
                                    else "API Key (${spec.name})"
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.Key, null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.fillMaxWidth().testTag("agent_key_input_${spec.id}")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(spec.keyUrl))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("agent_key_link_${spec.id}")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Obter Chave", maxLines = 1)
                            }
                            if (canEditKeys) {
                                Button(
                                    onClick = { onSaveAgentKey(spec.id, draft) },
                                    modifier = Modifier.weight(1f).testTag("agent_key_save_${spec.id}")
                                ) {
                                    Icon(Icons.Default.Save, null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Guardar", maxLines = 1)
                                }
                            } else {
                                Button(
                                    onClick = onRequestUnlock,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Desbloquear", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
