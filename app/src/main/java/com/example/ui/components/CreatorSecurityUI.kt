package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.config.RaphaelSettings
import com.example.security.CreatorSecurityManager
import com.example.security.CreatorSecurityState
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloCrimson
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder

@Composable
fun CreatorCodeUnlockDialog(
    onDismiss: () -> Unit,
    onVerifyCode: (String) -> Boolean
) {
    var code by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Security, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Verificação do Criador")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Digite o código secreto do Criador para ativar lealdade absoluta e desbloquear controlos avançados.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        code = it.filter { ch -> ch.isDigit() }.take(10)
                        errorMsg = null
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text("Código do Criador") },
                    modifier = Modifier.fillMaxWidth().testTag("creator_code_input")
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg!!, color = HoloCrimson, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (onVerifyCode(code)) {
                        onDismiss()
                    } else {
                        errorMsg = "Código incorreto. Identidade não confirmada."
                    }
                },
                modifier = Modifier.testTag("creator_code_confirm_btn")
            ) {
                Text("Confirmar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun CopyBlockedFullScreenOverlay(
    instanceId: String,
    onVerifyCreatorCode: (String) -> Boolean,
    onUnlockCopy: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssalVoid)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
            border = BorderStroke(1.5.dp, HoloCrimson),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.Lock, null, tint = HoloCrimson, modifier = Modifier.size(48.dp))
                Text(
                    "CÓPIA BLOQUEADA PELO CRIADOR",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = HoloCrimson
                )
                Text(
                    "Esta instalação do RAPHAEL AI foi suspensa remotamente ou localmente pelo seu Criador exclusivo (Silenio da Silva).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = AbyssalVoid,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, HoloPanelBorder)
                ) {
                    Text(
                        text = "ID da Cópia: ${instanceId.ifBlank { "RPH-BLOCKED" }}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        code = it.filter { ch -> ch.isDigit() }.take(10)
                        err = null
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text("Código do Criador para desbloquear") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (!err.isNullOrBlank()) {
                    Text(err!!, color = HoloCrimson, style = MaterialTheme.typography.labelSmall)
                }
                Button(
                    onClick = {
                        if (onVerifyCreatorCode(code)) {
                            onUnlockCopy()
                        } else {
                            err = "Código inválido."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.LockOpen, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Autorizar e Desbloquear")
                }
            }
        }
    }
}

@Composable
fun CreatorControlPanelCard(
    settings: RaphaelSettings,
    securityState: CreatorSecurityState,
    onRequestUnlock: () -> Unit,
    onLockSession: () -> Unit,
    onSaveRemoteUrl: (String) -> Unit,
    onCheckRemoteNow: () -> Unit,
    onSetLocalBlocked: (Boolean) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var remoteUrl by remember(settings.remoteBlocklistUrl) { mutableStateOf(settings.remoteBlocklistUrl) }
    val jsonSample = remember(securityState.instanceId) {
        CreatorSecurityManager.buildBlocklistTemplate(securityState.instanceId, blockThisCopy = true)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
        border = BorderStroke(1.dp, if (securityState.creatorVerified) HoloEmerald else HoloAmber.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (securityState.creatorVerified) Icons.Default.VerifiedUser else Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (securityState.creatorVerified) HoloEmerald else HoloAmber
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            "CONTROLO DO CRIADOR & CÓPIAS",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (securityState.creatorVerified) "Criador verificado — lealdade absoluta ativa"
                            else "Modo não verificado — requer código secreto",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (securityState.creatorVerified) HoloEmerald else HoloAmber
                        )
                    }
                }
            }

            if (!securityState.creatorVerified) {
                Text(
                    "As configurações de bloqueio remoto, chaves de agentes e identificação de cópias estão protegidas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onRequestUnlock,
                    modifier = Modifier.fillMaxWidth().testTag("creator_unlock_panel_btn")
                ) {
                    Icon(Icons.Default.LockOpen, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Inserir Código do Criador")
                }
            } else {
                Surface(
                    color = AbyssalVoid,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, HoloPanelBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("ID ÚNICO DESTA INSTALAÇÃO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                securityState.instanceId.ifBlank { "A gerar..." },
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedButton(
                            onClick = { clipboard.setText(AnnotatedString(securityState.instanceId)) }
                        ) {
                            Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copiar")
                        }
                    }
                }

                OutlinedTextField(
                    value = remoteUrl,
                    onValueChange = { remoteUrl = it },
                    singleLine = true,
                    label = { Text("URL HTTPS de Lista de Bloqueio Remota (GitHub/Gist JSON)") },
                    placeholder = { Text("https://raw.githubusercontent.com/.../blocklist.json") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSaveRemoteUrl(remoteUrl) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Save, null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Guardar URL", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onCheckRemoteNow,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Refresh, null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Verificar Agora", maxLines = 1)
                    }
                }

                if (securityState.lastBlockCheckMessage.isNotBlank()) {
                    Text(
                        securityState.lastBlockCheckMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedButton(
                    onClick = { clipboard.setText(AnnotatedString(jsonSample)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copiar Modelo JSON p/ Bloquear Cópias no GitHub")
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSetLocalBlocked(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = HoloCrimson),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Lock, null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Bloquear Cópia", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onLockSession,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Trancar Sessão", maxLines = 1)
                    }
                }
            }
        }
    }
}
