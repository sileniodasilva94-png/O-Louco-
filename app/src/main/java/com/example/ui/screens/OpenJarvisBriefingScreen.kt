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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AgendaEventEntity
import com.example.data.TaskEntity
import com.example.core.CapturedNotification
import com.example.openjarvis.MechanicalProject
import com.example.openjarvis.OpenJarvisConfigState
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder
import com.example.ui.theme.HoloViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun OpenJarvisBriefingScreen(
    config: OpenJarvisConfigState,
    weatherSummary: String,
    agendaEvents: List<AgendaEventEntity>,
    tasks: List<TaskEntity>,
    notifications: List<CapturedNotification>,
    projects: List<MechanicalProject>,
    onOpenDrawer: () -> Unit,
    onRefreshBriefing: () -> Unit,
    onListenBriefing: (String) -> Unit,
    onScheduleBriefing: (hour: Int, minute: Int, enabled: Boolean) -> Unit
) {
    var hourSlider by remember(config.briefingHour) { mutableFloatStateOf(config.briefingHour.toFloat()) }
    val pendingTasks = tasks.filter { !it.completed }.take(5)
    val upcomingEvents = agendaEvents.filter { !it.completed }.take(5)
    val recentMsgs = notifications.take(5)

    val spokenDigest = remember(weatherSummary, pendingTasks, upcomingEvents, recentMsgs, projects) {
        buildString {
            append("Bom dia! Aqui é o Raphael com o seu briefing. ")
            append("Clima: $weatherSummary. ")
            append("Você tem ${upcomingEvents.size} compromissos próximos e ${pendingTasks.size} tarefas abertas. ")
            if (recentMsgs.isNotEmpty()) {
                append("Há ${recentMsgs.size} notificações recentes aguardando atenção. ")
            }
            if (projects.isNotEmpty()) {
                append("Seu projeto mecânico ativo é ${projects.first().name}.")
            }
        }
    }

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
                Text("BRIEFING DA MANHÃ", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                Text("Resumo diário com voz ElevenLabs", style = MaterialTheme.typography.bodySmall, color = HoloAmber)
            }
            IconButton(onClick = onRefreshBriefing) { Icon(Icons.Default.Refresh, contentDescription = "Atualizar", tint = HoloCyan) }
        }

        Spacer(Modifier.height(10.dp))

        // Main Action Row
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { onListenBriefing(spokenDigest) },
                colors = ButtonDefaults.buttonColors(containerColor = HoloAmber, contentColor = Color.Black),
                modifier = Modifier.weight(1f).height(50.dp)
            ) {
                Icon(Icons.Default.VolumeUp, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ouvir (ElevenLabs)", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = onRefreshBriefing, modifier = Modifier.height(50.dp)) {
                Text("Atualizar")
            }
        }

        Spacer(Modifier.height(12.dp))

        BriefCard("Clima Agora", weatherSummary, HoloCyan, Icons.Default.WbSunny)
        BriefCard(
            "Emails & Mensagens Esperando Resposta",
            if (recentMsgs.isEmpty()) "Nenhuma notificação pendente capturada ainda."
            else recentMsgs.joinToString("\n") { "• ${it.appName}: ${it.title} — ${it.text.take(65)}" },
            HoloViolet,
            null
        )
        BriefCard(
            "Compromissos de Hoje",
            if (upcomingEvents.isEmpty()) "Agenda livre por enquanto."
            else upcomingEvents.joinToString("\n") { "• ${it.title}${if (it.location.isNotBlank()) " (${it.location})" else ""}" },
            HoloEmerald,
            null
        )
        BriefCard(
            "Tarefas & Projetos Mecânicos",
            buildString {
                if (pendingTasks.isEmpty()) append("• Sem tarefas abertas.\n")
                else pendingTasks.forEach { append("• [Tarefa] ${it.title}\n") }
                projects.take(3).forEach { append("• [3D] ${it.name} — ${it.engineType}\n") }
            }.trim(),
            HoloAmber,
            null
        )

        Spacer(Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = DeepSpaceSurface,
            modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Schedule, contentDescription = null, tint = HoloCyan)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        String.format(Locale.ROOT, "Agendar diariamente: %02d:00", hourSlider.toInt()),
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = config.briefingScheduled,
                        onCheckedChange = { onScheduleBriefing(hourSlider.toInt(), 0, it) }
                    )
                }
                Slider(
                    value = hourSlider,
                    onValueChange = { hourSlider = it },
                    onValueChangeFinished = {
                        if (config.briefingScheduled) onScheduleBriefing(hourSlider.toInt(), 0, true)
                    },
                    valueRange = 4f..12f,
                    steps = 7
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BriefCard(title: String, body: String, color: Color, icon: androidx.compose.ui.graphics.vector.ImageVector?) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = DeepSpaceSurface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(title, color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(6.dp))
            Text(body, color = TextPrimary, style = MaterialTheme.typography.bodySmall)
        }
    }
}
