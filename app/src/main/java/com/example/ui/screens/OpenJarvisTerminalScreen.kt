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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.openjarvis.OpenJarvisConfigState
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder
import com.example.ui.theme.TextPrimary

@Composable
fun OpenJarvisTerminalScreen(
    config: OpenJarvisConfigState,
    memoryCount: Int,
    skillsCount: Int,
    onOpenDrawer: () -> Unit,
    onRunAsk: (String) -> Unit,
    onOpenChat: () -> Unit,
    onOpenBriefing: () -> Unit,
    onRunDoctor: () -> Unit,
    onRunBench: () -> Unit,
    onToggleServe: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val lines = remember {
        mutableStateListOf(
            "RAPHAEL AI 4 • OpenJarvis CLI v1.0 (Stanford Architecture)",
            "Digite 'help' ou toque num botão rápido abaixo.",
            "Comandos: ask, chat, digest, doctor, bench, model, serve, gui, agents, skills, memory, clear"
        )
    }
    var input by remember { mutableStateOf("") }

    fun execute(raw: String) {
        val cmd = raw.trim()
        if (cmd.isEmpty()) return
        lines.add("raphael@openjarvis:~$ $cmd")
        val lower = cmd.lowercase()
        when {
            lower == "clear" -> lines.clear()
            lower == "help" -> lines.add("ask <pergunta> | chat | digest | doctor | bench | model | serve | gui | agents | skills | memory")
            lower == "chat" || lower == "gui" -> {
                lines.add("Abrindo interface gráfica principal (esfera pulsante)...")
                onOpenChat()
            }
            lower == "digest" -> {
                lines.add("Abrindo Morning Digest / Briefing...")
                onOpenBriefing()
            }
            lower == "doctor" -> {
                lines.add("Executando diagnóstico Doctor no aparelho...")
                onRunDoctor()
                lines.add("Verifique o resultado completo em Configurações > Doctor.")
            }
            lower == "bench" -> {
                lines.add("Executando Benchmark de roteador, esfera, 3D e gestos...")
                onRunBench()
                lines.add("Verifique o resultado completo em Configurações > Bench.")
            }
            lower == "model" -> {
                lines.add("Modelo ativo: ${config.activeModelId}")
                lines.add("Engine: ${config.activeEngine.label} • Temp: ${config.temperature} • FastMode: ${config.fastMode}")
                onOpenSettings()
            }
            lower == "serve" -> {
                onToggleServe()
                lines.add(if (config.serveRunning) "Servidor local desligado." else "Tentando iniciar servidor em http://127.0.0.1:${config.servePort}")
            }
            lower == "agents" -> lines.add("Agente ativo: ${config.activeAgent.title} (${config.activeWorkMode.label})")
            lower == "skills" -> lines.add("Skills carregadas: $skillsCount")
            lower == "memory" -> lines.add("Memórias permanentes locais: $memoryCount")
            lower.startsWith("ask ") -> {
                val q = cmd.removePrefix("ask ").removePrefix("ASK ").trim()
                lines.add("Enviando para o chat: \"$q\"")
                onRunAsk(q)
            }
            else -> {
                lines.add("Executando como pergunta: \"$cmd\"")
                onRunAsk(cmd)
            }
        }
    }

    val quickCmds = listOf("doctor", "bench", "digest", "model", "serve", "chat", "gui", "agents", "memory", "help", "clear")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF03070A))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onOpenDrawer) { Icon(Icons.Default.Menu, contentDescription = "Menu", tint = HoloEmerald) }
            Column {
                Text("TERMINAL / CLI", color = HoloEmerald, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text("raphael@openjarvis • local-first", color = HoloCyan, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp)
        ) {
            quickCmds.forEach { qc ->
                FilterChip(
                    selected = false,
                    onClick = { execute(qc) },
                    label = { Text(qc, fontFamily = FontFamily.Monospace, fontSize = 12.sp) }
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF060E12),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(1.dp, HoloPanelBorder, RoundedCornerShape(16.dp))
        ) {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                items(lines) { line ->
                    val isPrompt = line.startsWith("raphael@openjarvis:")
                    Text(
                        text = line,
                        color = if (isPrompt) HoloEmerald else TextPrimary.copy(alpha = 0.9f),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ex: doctor, bench, ask como funciona turbo", fontFamily = FontFamily.Monospace, fontSize = 12.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = HoloEmerald,
                    unfocusedBorderColor = HoloPanelBorder,
                    focusedTextColor = HoloEmerald,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.weight(1f).testTag("terminal_input")
            )
            Spacer(Modifier.width(6.dp))
            IconButton(
                onClick = {
                    execute(input)
                    input = ""
                },
                modifier = Modifier.background(HoloEmerald, RoundedCornerShape(12.dp))
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Executar", tint = Color.Black)
            }
        }
    }
}
