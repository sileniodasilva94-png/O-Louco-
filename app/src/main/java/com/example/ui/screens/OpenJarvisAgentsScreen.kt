package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.openjarvis.JarvisAgentType
import com.example.openjarvis.JarvisPreset
import com.example.openjarvis.JarvisWorkMode
import com.example.openjarvis.OpenJarvisConfigState
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun OpenJarvisAgentsScreen(
    config: OpenJarvisConfigState,
    reactSteps: List<String>,
    onOpenDrawer: () -> Unit,
    onSelectAgent: (JarvisAgentType) -> Unit,
    onSelectWorkMode: (JarvisWorkMode) -> Unit,
    onApplyPreset: (JarvisPreset) -> Unit,
    onOpenMechanic: () -> Unit,
    onOpenChat: () -> Unit
) {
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
                Text("AGENTES STANFORD", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                Text("8 agentes OpenJarvis + Mecânico 3D", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("Modos de Trabalho", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            JarvisWorkMode.entries.forEach { mode ->
                FilterChip(
                    selected = config.activeWorkMode == mode,
                    onClick = { onSelectWorkMode(mode) },
                    label = { Text(mode.label) },
                    modifier = Modifier.testTag("work_mode_${mode.id}")
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Presets de 1 Clique (preservam memória e projetos)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        JarvisPreset.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                pair.forEach { preset ->
                    Surface(
                        onClick = {
                            onApplyPreset(preset)
                            if (preset == JarvisPreset.MECHANIC) onOpenMechanic()
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = preset.agent.color.copy(alpha = 0.16f),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, preset.agent.color.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                            .testTag("preset_${preset.id}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(preset.title, color = preset.agent.color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text(preset.subtitle, color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("Escolha o Agente Ativo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
        Spacer(Modifier.height(8.dp))
        JarvisAgentType.entries.forEach { agent ->
            val active = config.activeAgent == agent
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (active) agent.color.copy(alpha = 0.22f) else DeepSpaceSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .border(if (active) 2.dp else 1.dp, if (active) agent.color else HoloPanelBorder, RoundedCornerShape(18.dp))
                    .clickable {
                        onSelectAgent(agent)
                        if (agent == JarvisAgentType.MECHANIC) onOpenMechanic()
                    }
                    .testTag("agent_card_${agent.id}")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = RoundedCornerShape(12.dp), color = agent.color.copy(alpha = 0.25f)) {
                        Text(
                            agent.shortTitle.take(2).uppercase(),
                            color = agent.color,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(agent.title, color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                        Text(agent.description, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        Text(
                            if (agent.usesTools) "Usa ferramentas e memória" else "Sem ferramentas (máxima velocidade)",
                            color = if (active) agent.color else HoloEmerald,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        if (reactSteps.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = DeepSpaceSurface,
                modifier = Modifier.fillMaxWidth().border(1.dp, HoloCyan.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Último Raciocínio ReAct / Orquestrador", color = HoloCyan, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    reactSteps.forEach { step ->
                        Text("• $step", color = TextSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onOpenChat,
            colors = ButtonDefaults.buttonColors(containerColor = HoloCyan, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Usar ${config.activeAgent.shortTitle} no Chat", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(24.dp))
    }
}
