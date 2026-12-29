package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.openjarvis.ConversationThread
import com.example.openjarvis.JarvisAgentType
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun OpenJarvisDrawerContent(
    currentRoute: String,
    activeAgent: JarvisAgentType,
    activeModelId: String,
    threads: List<ConversationThread>,
    onNewChat: () -> Unit,
    onNavigate: (String) -> Unit,
    onOpenGuide: () -> Unit
) {
    ModalDrawerSheet(
        drawerContainerColor = DeepSpaceSurface,
        drawerContentColor = TextPrimary,
        modifier = Modifier.width(292.dp).fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            // Brand Header
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF0A1B38), Color(0xFF071124))),
                        RoundedCornerShape(18.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Psychology, contentDescription = null, tint = HoloCyan, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("RAPHAEL AI 4", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                            Text("Base Stanford OpenJarvis", style = MaterialTheme.typography.labelSmall, color = HoloCyan)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${activeAgent.shortTitle} • $activeModelId",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // New Chat button
            Surface(
                onClick = onNewChat,
                shape = RoundedCornerShape(14.dp),
                color = HoloCyan.copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth().testTag("drawer_new_chat")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AddComment, contentDescription = null, tint = HoloCyan, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Nova conversa", color = HoloCyan, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("NAVEGAÇÃO", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.padding(start = 12.dp, bottom = 4.dp))

            DrawerEntry("Chat", "raphael", Icons.Default.Chat, currentRoute, onNavigate)
            DrawerEntry("Dashboard", "oj_dashboard", Icons.Default.Analytics, currentRoute, onNavigate)
            DrawerEntry("Agentes (8 + Mecânico)", "oj_agents", Icons.Default.SmartToy, currentRoute, onNavigate)
            DrawerEntry("Mecânico 3D", "oj_mechanic", Icons.Default.DirectionsCar, currentRoute, onNavigate)
            DrawerEntry("Memória", "oj_memory", Icons.Default.Memory, currentRoute, onNavigate)
            DrawerEntry("Skills", "oj_skills", Icons.Default.Extension, currentRoute, onNavigate)
            DrawerEntry("Fontes de Dados", "oj_sources", Icons.Default.FolderShared, currentRoute, onNavigate)
            DrawerEntry("Resumo / Briefing", "oj_briefing", Icons.Default.WbSunny, currentRoute, onNavigate)
            DrawerEntry("Terminal / CLI", "oj_terminal", Icons.Default.Terminal, currentRoute, onNavigate)
            DrawerEntry("WhatsApp & Canais", "oj_channels", Icons.Default.Hub, currentRoute, onNavigate)
            DrawerEntry("Mídia & Pesquisa", "studio", Icons.Default.AutoAwesome, currentRoute, onNavigate)
            DrawerEntry("Agenda / Hoje", "hoje", Icons.Default.WbSunny, currentRoute, onNavigate)
            DrawerEntry("Sistema & Permissões", "sistema", Icons.Default.Settings, currentRoute, onNavigate)
            DrawerEntry("Configurações (5 Partes)", "oj_settings", Icons.Default.Settings, currentRoute, onNavigate)

            Spacer(Modifier.height(6.dp))
            NavigationDrawerItem(
                label = { Text("Começar (Guia rápido)", fontWeight = FontWeight.SemiBold) },
                icon = { Icon(Icons.Default.PlayArrow, contentDescription = null, tint = HoloEmerald) },
                selected = false,
                onClick = onOpenGuide,
                colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent, unselectedTextColor = HoloEmerald),
                modifier = Modifier.height(48.dp)
            )

            if (threads.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = HoloPanelBorder)
                Spacer(Modifier.height(8.dp))
                Text("CONVERSAS RECENTES", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.padding(start = 12.dp, bottom = 4.dp))
                threads.take(6).forEach { thread ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigate("raphael") }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(thread.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(thread.preview, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DrawerEntry(
    label: String,
    route: String,
    icon: ImageVector,
    currentRoute: String,
    onNavigate: (String) -> Unit
) {
    val selected = currentRoute == route
    NavigationDrawerItem(
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp)) },
        selected = selected,
        onClick = { onNavigate(route) },
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = HoloCyan.copy(alpha = 0.16f),
            selectedIconColor = HoloCyan,
            selectedTextColor = TextPrimary,
            unselectedContainerColor = Color.Transparent,
            unselectedIconColor = TextSecondary,
            unselectedTextColor = TextSecondary
        ),
        modifier = Modifier.height(48.dp).testTag("drawer_item_$route")
    )
}
