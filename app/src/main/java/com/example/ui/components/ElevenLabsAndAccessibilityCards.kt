package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.config.RaphaelSettings
import com.example.voice.ElevenLabsVoiceItem

/**
 * ElevenLabs Free Tier API Key + automatic voice browser & selector card.
 */
@Composable
fun ElevenLabsVoiceCard(
    settings: RaphaelSettings,
    voices: List<ElevenLabsVoiceItem>,
    statusMessage: String,
    isLoading: Boolean,
    onSaveAndTestKey: (String) -> Unit,
    onPreviewVoice: (ElevenLabsVoiceItem) -> Unit,
    onChooseVoice: (ElevenLabsVoiceItem) -> Unit,
    onUsePhoneVoiceFallback: () -> Unit,
    modifier: Modifier = Modifier
) {
    var keyInput by remember(settings.elevenLabsApiKey) { mutableStateOf(settings.elevenLabsApiKey) }
    var showKey by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(2.dp, Color(0xFF00E5FF)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("elevenlabs_voice_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = Color(0xFF00E5FF))
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "VOZ REALISTA ELEVENLABS (VERSÃO GRÁTIS)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF00E5FF)
                    )
                    val activeLabel = if (settings.elevenLabsVoiceName.isNotBlank()) {
                        "Voz escolhida: ${settings.elevenLabsVoiceName}"
                    } else {
                        "Cole a chave e escolha qualquer voz da sua conta"
                    }
                    Text(activeLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it },
                label = { Text("Chave API ElevenLabs (salva automaticamente)") },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = { showKey = !showKey },
                        modifier = Modifier.testTag("elevenlabs_toggle_visibility_btn")
                    ) {
                        Icon(
                            imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (showKey) "Ocultar chave" else "Mostrar chave"
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("elevenlabs_api_key_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onSaveAndTestKey(keyInput) },
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853), contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("elevenlabs_save_test_btn")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Text("Salvar & Testar Chave", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = onUsePhoneVoiceFallback,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(50.dp)
                ) {
                    Text("Voz Celular")
                }
            }

            if (statusMessage.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (voices.isNotEmpty()) {
                Text(
                    text = "VOZES DISPONÍVEIS NA SUA CONTA (${voices.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                val rowColors = listOf(Color(0xFF0EA5E9), Color(0xFFA855F7), Color(0xFFEC4899), Color(0xFF10B981), Color(0xFFF59E0B))
                voices.forEachIndexed { idx, voice ->
                    val accent = rowColors[idx % rowColors.size]
                    val isSelected = settings.elevenLabsVoiceId == voice.voiceId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(if (isSelected) 2.dp else 1.dp, accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("elevenlabs_voice_row_${voice.voiceId}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = voice.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = listOf(voice.category, voice.accentHint).filter { it.isNotBlank() }.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            OutlinedButton(
                                onClick = { onPreviewVoice(voice) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Ouvir ${voice.name}", modifier = Modifier.size(18.dp))
                                Text("Ouvir")
                            }

                            Button(
                                onClick = { onChooseVoice(voice) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) Color(0xFF00C853) else accent,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                if (isSelected) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Voz escolhida", modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Ativa")
                                } else {
                                    Text("Escolher")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Colorful accessibility & display controls: Light/Dark mode, Large Text, Live Captions, and Read Screen.
 */
@Composable
fun AccessibilityVisualCard(
    settings: RaphaelSettings,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleLargeText: (Boolean) -> Unit,
    onToggleLiveCaptions: (Boolean) -> Unit,
    onReadScreenAloud: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(2.dp, Color(0xFFA855F7)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("accessibility_visual_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "VISUAL COLORIDO & ACESSIBILIDADE",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFA855F7)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (settings.darkModeEnabled) Icons.Default.DarkMode else Icons.Default.LightMode,
                        contentDescription = null,
                        tint = if (settings.darkModeEnabled) Color(0xFF00E5FF) else Color(0xFFF59E0B)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (settings.darkModeEnabled) "Modo Escuro (toque para Claro)" else "Modo Claro (toque para Escuro)",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                Switch(
                    checked = settings.darkModeEnabled,
                    onCheckedChange = onToggleDarkMode,
                    modifier = Modifier.testTag("dark_mode_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Letras Grandes (mais fácil de ler)", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(
                    checked = settings.largeTextEnabled,
                    onCheckedChange = onToggleLargeText,
                    modifier = Modifier.testTag("large_text_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Legendas ao Vivo na tela principal", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(
                    checked = settings.liveCaptionsEnabled,
                    onCheckedChange = onToggleLiveCaptions,
                    modifier = Modifier.testTag("live_captions_switch")
                )
            }

            Button(
                onClick = onReadScreenAloud,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFA855F7), contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("read_screen_aloud_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Ler Ecrã em Voz Alta", fontWeight = FontWeight.Bold)
            }
        }
    }
}
