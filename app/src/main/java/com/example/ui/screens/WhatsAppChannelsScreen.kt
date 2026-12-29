package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.openjarvis.ChannelAuditEntry
import com.example.openjarvis.OpenJarvisConfigState
import com.example.openjarvis.ScheduledTaskItem
import com.example.openjarvis.WhatsAppTemplateItem
import com.example.security.RaphaelSecretVault
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloCrimson
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WhatsAppChannelsScreen(
    config: OpenJarvisConfigState,
    templates: List<WhatsAppTemplateItem>,
    tasks: List<ScheduledTaskItem>,
    auditLog: List<ChannelAuditEntry>,
    onOpenDrawer: () -> Unit,
    onSaveWaCreds: (token: String, phoneId: String, wabaId: String, verifyToken: String, webhookUrl: String, authNumbers: String, requireConfirm: Boolean) -> Unit,
    onTestWa: () -> Unit,
    onLoadTemplates: () -> Unit,
    onSendWaText: (to: String, msg: String) -> Unit,
    onSendWaTemplate: (to: String, template: WhatsAppTemplateItem, params: List<String>) -> Unit,
    onSimulateCommand: (from: String, cmd: String) -> Unit,
    onCancelTask: (String) -> Unit,
    onSaveTestTelegram: (token: String, chatId: String) -> Unit,
    onSendTelegram: (String) -> Unit,
    onSaveTestDiscord: (webhookUrl: String) -> Unit,
    onSendWaImage: (to: String, imageUrl: String, caption: String) -> Unit = { _, _, _ -> },
    onSendWaDocument: (to: String, docUrl: String, filename: String, caption: String) -> Unit = { _, _, _, _ -> },
    onSendWaInteractive: (to: String, body: String, buttons: List<String>) -> Unit = { _, _, _ -> },
    onOpenDirectWa: (to: String, msg: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var tab by remember { mutableIntStateOf(0) } // 0=WhatsApp, 1=Fila & Log, 2=Telegram/Discord

    var token by remember { mutableStateOf(RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_ACCESS_TOKEN)) }
    var showToken by remember { mutableStateOf(false) }
    var phoneId by remember { mutableStateOf(RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_PHONE_NUMBER_ID)) }
    var wabaId by remember { mutableStateOf(RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_WABA_ID)) }
    var verifyToken by remember { mutableStateOf(RaphaelSecretVault.getSecret(context, RaphaelSecretVault.WA_VERIFY_TOKEN)) }
    var webhookUrl by remember(config.waWebhookUrl) { mutableStateOf(config.waWebhookUrl) }
    var authNumbers by remember(config.waAuthorizedNumbers) { mutableStateOf(config.waAuthorizedNumbers) }
    var requireConfirm by remember(config.waRequireConfirmImportant) { mutableStateOf(config.waRequireConfirmImportant) }

    var toPhone by remember { mutableStateOf("") }
    var freeMsg by remember { mutableStateOf("") }
    var selectedTemplate by remember { mutableStateOf<WhatsAppTemplateItem?>(null) }
    var templateParamText by remember { mutableStateOf("") }
    var showConfirmSend by remember { mutableStateOf(false) }

    var mediaUrl by remember { mutableStateOf("") }
    var mediaCaption by remember { mutableStateOf("") }
    var docName by remember { mutableStateOf("documento.pdf") }
    var interactiveBtnsText by remember { mutableStateOf("Sim, Não, Mais tarde") }

    var simSender by remember { mutableStateOf("") }
    var simCmd by remember { mutableStateOf("resumo do dia") }

    var tgToken by remember { mutableStateOf(RaphaelSecretVault.getSecret(context, RaphaelSecretVault.TELEGRAM_BOT_TOKEN)) }
    var tgChatId by remember { mutableStateOf(RaphaelSecretVault.getSecret(context, RaphaelSecretVault.TELEGRAM_CHAT_ID)) }
    var tgMsg by remember { mutableStateOf("Olá do RAPHAEL AI 4!") }
    var discordUrl by remember { mutableStateOf(RaphaelSecretVault.getSecret(context, RaphaelSecretVault.DISCORD_WEBHOOK_URL)) }

    val fmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssalVoid)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onOpenDrawer) { Icon(Icons.Default.Menu, contentDescription = "Menu", tint = TextPrimary) }
            Column {
                Text("WHATSAPP & CANAIS", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                Text("Meta Business Cloud API oficial • Telegram • Discord", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }

        TabRow(selectedTabIndex = tab, containerColor = DeepSpaceSurface, contentColor = HoloEmerald) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("WhatsApp API") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Fila (${tasks.size})") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("TG / Discord") })
        }

        Spacer(Modifier.height(12.dp))

        when (tab) {
            0 -> {
                // Status Card
                val connColor = if (config.waConnected) HoloEmerald else HoloAmber
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = connColor.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth().border(1.dp, connColor, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            if (config.waConnected) "● Conectado: ${config.waVerifiedName} (${config.waDisplayPhone})"
                            else "● Desconectado — configure suas credenciais Meta Cloud API",
                            color = connColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Modo profissional oficial: texto, templates, imagens, documentos e botões interativos. Por segurança e regras da Meta/Android, comandos remotos aceitam apenas números autorizados.",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { runCatching { uriHandler.openUri("https://developers.facebook.com/apps/") } },
                                modifier = Modifier.weight(1f).testTag("btn_meta_dev_link")
                            ) { Text("Painel Meta") }
                            OutlinedButton(
                                onClick = { runCatching { uriHandler.openUri("https://business.whatsapp.com/products/business-platform") } },
                                modifier = Modifier.weight(1f).testTag("btn_wa_cloud_info")
                            ) { Text("API Oficial") }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Secure Credentials Card
                Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Credenciais Seguras (Cofre AES-256)", color = HoloCyan, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = token,
                            onValueChange = { token = it },
                            label = { Text("Token de Acesso Permanente") },
                            visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showToken = !showToken }) {
                                    Icon(if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Mostrar/Ocultar token")
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("wa_token_input")
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = phoneId, onValueChange = { phoneId = it }, label = { Text("Phone Number ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = wabaId, onValueChange = { wabaId = it }, label = { Text("WhatsApp Business Account ID (WABA)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = verifyToken, onValueChange = { verifyToken = it }, label = { Text("Verify Token do Webhook") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = webhookUrl, onValueChange = { webhookUrl = it }, label = { Text("Endereço do Webhook (para colar na Meta)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onSaveWaCreds(token, phoneId, wabaId, verifyToken, webhookUrl, authNumbers, requireConfirm) },
                                colors = ButtonDefaults.buttonColors(containerColor = HoloEmerald, contentColor = Color.Black),
                                modifier = Modifier.weight(1f)
                            ) { Text("Salvar", fontWeight = FontWeight.Bold) }
                            OutlinedButton(onClick = {
                                onSaveWaCreds(token, phoneId, wabaId, verifyToken, webhookUrl, authNumbers, requireConfirm)
                                onTestWa()
                            }, modifier = Modifier.weight(1f)) { Text("Testar conexão") }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Safety rules card
                Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = HoloEmerald)
                            Spacer(Modifier.width(6.dp))
                            Text("Regras de Segurança", color = HoloEmerald, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = authNumbers,
                            onValueChange = { authNumbers = it },
                            label = { Text("Números autorizados (ex: 5511999999999, ...)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (toPhone.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = {
                                    val clean = toPhone.replace(Regex("[^0-9]"), "")
                                    if (clean.isNotBlank() && !authNumbers.contains(clean)) {
                                        authNumbers = if (authNumbers.isBlank()) clean else "$authNumbers, $clean"
                                        onSaveWaCreds(token, phoneId, wabaId, verifyToken, webhookUrl, authNumbers, requireConfirm)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("+ Autorizar número '$toPhone' com 1 toque") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                            Text("Confirmar antes de enviar mensagem importante", color = TextPrimary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Switch(checked = requireConfirm, onCheckedChange = { requireConfirm = it })
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Send free text (24h window) & Templates
                Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Enviar Mensagem (Janela 24h) ou Template", color = HoloCyan, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = toPhone, onValueChange = { toPhone = it }, label = { Text("Destino (DDI+DDD+Número)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = freeMsg, onValueChange = { freeMsg = it }, label = { Text("Texto livre (janela de 24h)") }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    if (requireConfirm) showConfirmSend = true else onSendWaText(toPhone, freeMsg)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = HoloCyan, contentColor = Color.Black),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Send, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Enviar texto", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = onLoadTemplates, modifier = Modifier.weight(1f)) {
                                Text("Listar templates")
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { onOpenDirectWa(toPhone, freeMsg) },
                            modifier = Modifier.fillMaxWidth().testTag("btn_open_direct_wa")
                        ) {
                            Text("Abrir direto no app WhatsApp (funciona sem API)")
                        }
                        if (templates.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            templates.forEach { tpl ->
                                Surface(
                                    onClick = { selectedTemplate = tpl },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selectedTemplate?.name == tpl.name) HoloEmerald.copy(alpha = 0.2f) else ElevatedHoloSurface,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("${tpl.name} (${tpl.language}) • ${tpl.status}", color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                        if (tpl.bodyPreview.isNotBlank()) Text(tpl.bodyPreview.take(90), color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            val sel = selectedTemplate
                            if (sel != null) {
                                OutlinedTextField(
                                    value = templateParamText,
                                    onValueChange = { templateParamText = it },
                                    label = { Text("Parâmetros separados por vírgula (${sel.paramCount})") },
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                )
                                Button(
                                    onClick = {
                                        val params = if (templateParamText.isBlank()) emptyList() else templateParamText.split(",").map { it.trim() }
                                        onSendWaTemplate(toPhone, sel, params)
                                    },
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                ) { Text("Enviar Template '${sel.name}'") }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Advanced Official Cloud API: Media & Interactive Quick-Reply Buttons
                Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Recursos Avançados (Imagem, Documento & Botões)", color = HoloEmerald, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = mediaUrl, onValueChange = { mediaUrl = it }, label = { Text("Link HTTPS da imagem ou PDF") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = docName, onValueChange = { docName = it }, label = { Text("Nome do arquivo (para documento)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = mediaCaption, onValueChange = { mediaCaption = it }, label = { Text("Legenda (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onSendWaImage(toPhone, mediaUrl, mediaCaption) },
                                colors = ButtonDefaults.buttonColors(containerColor = HoloCyan, contentColor = Color.Black),
                                modifier = Modifier.weight(1f)
                            ) { Text("Enviar Imagem") }
                            OutlinedButton(
                                onClick = { onSendWaDocument(toPhone, mediaUrl, docName, mediaCaption) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Enviar PDF") }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = interactiveBtnsText,
                            onValueChange = { interactiveBtnsText = it },
                            label = { Text("Botões rápidos separados por vírgula (até 3)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = {
                                val labels = interactiveBtnsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                                onSendWaInteractive(toPhone, freeMsg.ifBlank { "Escolha uma opção:" }, labels)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = HoloEmerald, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Enviar Mensagem com Botões Interativos", fontWeight = FontWeight.Bold) }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Autonomous Command Tester (respects allowlist)
                Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Testar Comando Recebido (Autonomia)", color = HoloAmber, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = simSender, onValueChange = { simSender = it }, label = { Text("Número remetente (testa lista autorizada)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = simCmd, onValueChange = { simCmd = it }, label = { Text("Comando (ex: pesquisa turbo, resumo, carro)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { onSimulateCommand(simSender, simCmd) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Enfileirar comando")
                        }
                    }
                }
            }

            1 -> {
                Text("Fila de Tarefas", color = HoloCyan, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                if (tasks.isEmpty()) {
                    Text("Nenhuma tarefa na fila ainda.", color = TextSecondary)
                } else {
                    tasks.forEach { t ->
                        val sc = when (t.status) {
                            "FEITO" -> HoloEmerald
                            "FALHOU", "CANCELADO" -> HoloCrimson
                            else -> HoloAmber
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = DeepSpaceSurface,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).border(1.dp, sc.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("[${t.status}] ${t.title}", color = sc, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                    Text("${t.channel} • ${t.scheduleLabel}", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                                    if (t.result.isNotBlank()) Text(t.result, color = TextPrimary, style = MaterialTheme.typography.labelSmall)
                                }
                                if (t.status == "PENDENTE" || t.status == "EXECUTANDO") {
                                    IconButton(onClick = { onCancelTask(t.id) }) {
                                        Icon(Icons.Default.Cancel, contentDescription = "Cancelar", tint = HoloCrimson)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Registro de Envios & Auditoria", color = HoloEmerald, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                if (auditLog.isEmpty()) {
                    Text("Nenhuma atividade registrada.", color = TextSecondary)
                } else {
                    auditLog.take(25).forEach { a ->
                        Surface(shape = RoundedCornerShape(12.dp), color = ElevatedHoloSurface, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("${a.channel} • ${a.direction} • ${fmt.format(Date(a.timestampMs))}", color = HoloCyan, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text("Alvo: ${a.target} — ${a.summary}", color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            2 -> {
                // Telegram
                Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "Telegram Bot • ${if (config.telegramConnected) "Conectado" else "Desconectado"}",
                            color = if (config.telegramConnected) HoloEmerald else HoloCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = tgToken, onValueChange = { tgToken = it }, label = { Text("Bot Token (@BotFather)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = tgChatId, onValueChange = { tgChatId = it }, label = { Text("Chat ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = tgMsg, onValueChange = { tgMsg = it }, label = { Text("Mensagem de teste") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onSaveTestTelegram(tgToken, tgChatId) }, modifier = Modifier.weight(1f)) { Text("Salvar e Testar") }
                            OutlinedButton(onClick = { onSendTelegram(tgMsg) }, modifier = Modifier.weight(1f)) { Text("Enviar teste") }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                // Discord
                Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "Discord Webhook • ${if (config.discordConnected) "Conectado" else "Desconectado"}",
                            color = if (config.discordConnected) HoloEmerald else HoloCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = discordUrl, onValueChange = { discordUrl = it }, label = { Text("Webhook HTTPS oficial do Discord") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { onSaveTestDiscord(discordUrl) }, modifier = Modifier.fillMaxWidth()) { Text("Salvar e Testar Discord") }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showConfirmSend) {
        AlertDialog(
            onDismissRequest = { showConfirmSend = false },
            title = { Text("Confirmar envio no WhatsApp?") },
            text = { Text("Destino: $toPhone\nMensagem: $freeMsg") },
            confirmButton = {
                Button(onClick = {
                    showConfirmSend = false
                    onSendWaText(toPhone, freeMsg)
                }) { Text("Confirmar e Enviar") }
            },
            dismissButton = { TextButton(onClick = { showConfirmSend = false }) { Text("Cancelar") } }
        )
    }
}
