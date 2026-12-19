package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.RaphaelAgent
import com.example.system.RaphaelToolbox
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * 30+ real, working tools & utilities (zero mock data, 32-bit optimized).
 */
@Composable
fun ToolsSubView(
    onRunAgentPrompt: (String, RaphaelAgent) -> Unit,
    onJumpToChat: () -> Unit,
    onToggleFlashlight: () -> Unit,
    onVolumeUp: () -> Unit,
    onVolumeDown: () -> Unit,
    onToggleMute: (Boolean) -> Unit,
    onOpenCast: () -> Unit,
    onCheckBluetooth: () -> Unit,
    onOpenSmartHome: () -> Unit,
    onOpenSite: (String) -> Unit,
    onOpenWhatsApp: (String, String) -> Unit,
    onComposeEmail: (String, String, String) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onExportPdf: (String, String) -> Unit,
    onExportMemoriesBackup: () -> Unit,
    onClearCache: () -> Unit,
    onTriggerBriefing: () -> Unit,
    onSpeakText: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current

    var calcExpr by remember { mutableStateOf("") }
    var calcResult by remember { mutableStateOf("") }
    var unitInput by remember { mutableStateOf("10") }
    var unitType by remember { mutableStateOf("KM_MI") }
    var unitResult by remember { mutableStateOf("") }
    var generatedPassword by remember { mutableStateOf("") }
    var stopwatchRunning by remember { mutableStateOf(false) }
    var stopwatchSec by remember { mutableLongStateOf(0L) }
    var pomodoroRunning by remember { mutableStateOf(false) }
    var pomodoroSec by remember { mutableLongStateOf(25L * 60L) }
    var quickUrl by remember { mutableStateOf("") }
    var waNumber by remember { mutableStateOf("") }
    var waMsg by remember { mutableStateOf("") }
    var mailTo by remember { mutableStateOf("") }
    var mailSubj by remember { mutableStateOf("") }
    var mailBody by remember { mutableStateOf("") }
    var pdfTitle by remember { mutableStateOf("") }
    var pdfBody by remember { mutableStateOf("") }
    var localOutput by remember { mutableStateOf("") }

    LaunchedEffect(stopwatchRunning) {
        while (stopwatchRunning) {
            delay(1000L)
            stopwatchSec++
        }
    }
    LaunchedEffect(pomodoroRunning) {
        while (pomodoroRunning && pomodoroSec > 0) {
            delay(1000L)
            pomodoroSec--
        }
        if (pomodoroSec == 0L && pomodoroRunning) {
            pomodoroRunning = false
            onSpeakText("Sessão Pomodoro de 25 minutos concluída! Faça uma pausa.")
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "30+ PODERES & FERRAMENTAS REAIS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Instant Local Power Result Banner
        if (localOutput.isNotBlank()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                    border = BorderStroke(1.dp, HoloEmerald.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = localOutput,
                            style = MaterialTheme.typography.bodyMedium,
                            color = HoloEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onSpeakText(localOutput) }) {
                            Icon(Icons.Default.VolumeUp, contentDescription = "Ouvir", tint = HoloEmerald)
                        }
                        IconButton(onClick = { clipboard.setText(AnnotatedString(localOutput)) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copiar")
                        }
                    }
                }
            }
        }

        // 1. Quick Daily Actions (Briefing, Piada, Motivação, Memórias, Área de Transferência, Limpar Cache, Backup)
        item {
            ToolCard(title = "AÇÕES RÁPIDAS & MANUTENÇÃO 32-BIT") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onTriggerBriefing, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Briefing", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val j = RaphaelToolbox.randomJoke()
                            localOutput = j
                            onSpeakText(j)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Mood, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Piada", maxLines = 1)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val q = RaphaelToolbox.randomMotivation()
                            localOutput = q
                            onSpeakText(q)
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Motivação", maxLines = 1) }
                    OutlinedButton(
                        onClick = {
                            val copied = clipboard.getText()?.text.orEmpty()
                            if (copied.isNotBlank()) {
                                onRunAgentPrompt("Analisa e resume o texto copiado: $copied", RaphaelAgent.ESCRITA)
                                onJumpToChat()
                            } else {
                                localOutput = "Área de transferência vazia."
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ler Copiado", maxLines = 1)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onClearCache, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Limpar Cache", maxLines = 1)
                    }
                    OutlinedButton(onClick = onExportMemoriesBackup, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Backup Memória", maxLines = 1)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onOpenBatterySettings, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.BatterySaver, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ecrã Bloqueado", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(onClick = onOpenNotificationSettings, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Notificações", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // 2. Hardware, TV, Bluetooth & Smart Home
        item {
            ToolCard(title = "HARDWARE, TV, FONES & CASA INTELIGENTE") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onToggleFlashlight, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.FlashlightOn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Lanterna", maxLines = 1)
                    }
                    OutlinedButton(onClick = onOpenCast, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Cast, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("TV / Cast", maxLines = 1)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onCheckBluetooth, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Fones/BT", maxLines = 1)
                    }
                    OutlinedButton(onClick = onOpenSmartHome, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Casa / Gelad.", maxLines = 1)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onVolumeDown, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.VolumeDown, contentDescription = "Diminuir volume")
                    }
                    OutlinedButton(onClick = onVolumeUp, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.VolumeUp, contentDescription = "Aumentar volume")
                    }
                    OutlinedButton(onClick = { onToggleMute(true) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.VolumeOff, contentDescription = "Mudo")
                    }
                }
            }
        }

        // 3. Offline Calculator
        item {
            ToolCard(title = "CALCULADORA OFFLINE") {
                OutlinedTextField(
                    value = calcExpr,
                    onValueChange = { calcExpr = it },
                    label = { Text("Ex.: (120 + 30) * 2 / 5") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val res = RaphaelToolbox.evaluateMath(calcExpr)
                        calcResult = res.fold(
                            onSuccess = { v ->
                                if (v % 1.0 == 0.0) "= ${v.toLong()}"
                                else "= %.4f".format(Locale.ROOT, v).trimEnd('0').trimEnd('.')
                            },
                            onFailure = { "Expressão inválida" }
                        )
                    }) {
                        Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Calcular")
                    }
                    Text(text = calcResult, style = MaterialTheme.typography.titleMedium, color = HoloEmerald)
                }
            }
        }

        // 4. Unit & Currency Converter
        item {
            ToolCard(title = "CONVERSOR DE UNIDADES & MOEDAS (REF.)") {
                OutlinedTextField(
                    value = unitInput,
                    onValueChange = { unitInput = it },
                    label = { Text("Valor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val types = listOf(
                    "KM_MI" to "km→mi", "M_CM" to "m→cm", "KG_LB" to "kg→lb",
                    "C_F" to "°C→°F", "MB_GB" to "MB→GB", "USD_EUR_REF" to "USD→EUR", "EUR_BRL_REF" to "EUR→BRL"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(types) { (key, lbl) ->
                        FilterChip(selected = unitType == key, onClick = { unitType = key }, label = { Text(lbl) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val v = unitInput.replace(",", ".").toDoubleOrNull()
                        unitResult = if (v != null) RaphaelToolbox.convertUnit(v, unitType) else "Número inválido"
                    }) { Text("Converter") }
                    Text(text = unitResult, style = MaterialTheme.typography.bodyMedium, color = HoloEmerald)
                }
            }
        }

        // 5. Secure Password Generator
        item {
            ToolCard(title = "GERADOR DE SENHAS SEGURAS") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { generatedPassword = RaphaelToolbox.generateSecurePassword(16, true) }) {
                        Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Gerar 16 chars")
                    }
                    if (generatedPassword.isNotBlank()) {
                        OutlinedButton(onClick = {
                            clipboard.setText(AnnotatedString(generatedPassword))
                            localOutput = "Senha copiada com segurança."
                        }) { Text("Copiar") }
                    }
                }
                if (generatedPassword.isNotBlank()) {
                    Text(text = generatedPassword, style = MaterialTheme.typography.titleMedium, color = HoloAmber)
                }
            }
        }

        // 6. Stopwatch & Pomodoro
        item {
            ToolCard(title = "CRONÓMETRO & POMODORO (25 MIN)") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = String.format(Locale.ROOT, "%02d:%02d", stopwatchSec / 60, stopwatchSec % 60),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { stopwatchRunning = !stopwatchRunning }) {
                        Text(if (stopwatchRunning) "Pausar" else "Iniciar")
                    }
                    OutlinedButton(onClick = { stopwatchRunning = false; stopwatchSec = 0 }) {
                        Text("Zerar")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Pomodoro: " + String.format(Locale.ROOT, "%02d:%02d", pomodoroSec / 60, pomodoroSec % 60),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { pomodoroRunning = !pomodoroRunning }) {
                        Text(if (pomodoroRunning) "Pausar" else "Foco 25m")
                    }
                    OutlinedButton(onClick = { pomodoroRunning = false; pomodoroSec = 25L * 60L }) {
                        Text("Reset")
                    }
                }
            }
        }

        // 7. Quick PDF Document Generator
        item {
            ToolCard(title = "GERADOR DE DOCUMENTO PDF REAL") {
                OutlinedTextField(value = pdfTitle, onValueChange = { pdfTitle = it }, label = { Text("Título do PDF") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pdfBody, onValueChange = { pdfBody = it }, label = { Text("Texto do documento...") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = { onExportPdf(pdfTitle.ifBlank { "Documento Raphael" }, pdfBody) },
                    enabled = pdfBody.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Gerar & Partilhar PDF")
                }
            }
        }

        // 8. Quick Website, WhatsApp & Email
        item {
            ToolCard(title = "WEB, WHATSAPP & E-MAIL RÁPIDOS") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = quickUrl, onValueChange = { quickUrl = it }, label = { Text("Site ou pesquisa...") }, singleLine = true, modifier = Modifier.weight(1f))
                    Button(onClick = { if (quickUrl.isNotBlank()) onOpenSite(quickUrl) }) {
                        Icon(Icons.Default.Public, contentDescription = "Abrir site")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = waNumber, onValueChange = { waNumber = it }, label = { Text("Nº WhatsApp") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = waMsg, onValueChange = { waMsg = it }, label = { Text("Mensagem") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Button(onClick = { onOpenWhatsApp(waNumber, waMsg) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Abrir Conversa no WhatsApp")
                }
                OutlinedTextField(value = mailTo, onValueChange = { mailTo = it }, label = { Text("E-mail destinatário") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mailSubj, onValueChange = { mailSubj = it }, label = { Text("Assunto") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mailBody, onValueChange = { mailBody = it }, label = { Text("Texto do e-mail") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { onComposeEmail(mailTo, mailSubj, mailBody) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Preparar E-mail")
                }
            }
        }

        // 9. Quick AI Specialized Prompts (Translator, Coder, Summarizer, Tutor, Memory Recall, Writer)
        item {
            ToolCard(title = "ATALHOS DE IA ESPECIALIZADA") {
                val aiShortcuts = listOf(
                    "Traduzir PT→EN" to Pair("Traduz para inglês o que eu enviar a seguir e explica nuances.", RaphaelAgent.TRADUCAO),
                    "Gerar Código" to Pair("Cria um exemplo prático de código limpo e comentado em Kotlin.", RaphaelAgent.PROGRAMACAO),
                    "Resumir Texto" to Pair("Faz um resumo em 5 pontos claros sobre inteligência artificial.", RaphaelAgent.ESCRITA),
                    "Corretor Textos" to Pair("Dá-me 3 dicas para escrever mensagens profissionais diretas.", RaphaelAgent.ESCRITA),
                    "Tutor Rápido" to Pair("Explica de forma simples como funciona a internet no telemóvel.", RaphaelAgent.PESQUISA),
                    "Minhas Memórias" to Pair("O que sabes sobre mim?", RaphaelAgent.PESSOAL)
                )
                aiShortcuts.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { (label, target) ->
                            OutlinedButton(
                                onClick = {
                                    onRunAgentPrompt(target.first, target.second)
                                    onJumpToChat()
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
        border = BorderStroke(1.dp, HoloPanelBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}
