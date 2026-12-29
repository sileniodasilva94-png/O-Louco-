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
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MemoryEntity
import com.example.core.CapturedNotification
import com.example.openjarvis.DataSourceConnector
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OpenJarvisDataSourcesScreen(
    dataSources: List<DataSourceConnector>,
    memories: List<MemoryEntity>,
    notifications: List<CapturedNotification>,
    onOpenDrawer: () -> Unit,
    onToggleSource: (String) -> Unit,
    onSyncSource: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val fmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    val matchingMemories = remember(query, memories) {
        if (query.isBlank()) emptyList()
        else memories.filter {
            it.title.contains(query, true) || it.content.contains(query, true)
        }.take(6)
    }
    val matchingNotifs = remember(query, notifications) {
        if (query.isBlank()) emptyList()
        else notifications.filter {
            it.title.contains(query, true) || it.text.contains(query, true) || it.appName.contains(query, true)
        }.take(6)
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
            Column {
                Text("FONTES DE DADOS", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                Text("Conecte e pesquise em notas, emails, agenda e documentos", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = HoloCyan) },
            placeholder = { Text("Buscar nas minhas notas, emails e documentos...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (query.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = DeepSpaceSurface,
                modifier = Modifier.fillMaxWidth().border(1.dp, HoloCyan.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Resultados com fonte", color = HoloCyan, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    if (matchingMemories.isEmpty() && matchingNotifs.isEmpty()) {
                        Text("Nenhum resultado local encontrado para \"$query\".", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                    } else {
                        matchingMemories.forEach { m ->
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).background(ElevatedHoloSurface, RoundedCornerShape(10.dp)).padding(8.dp)) {
                                Text("Fonte: Notas/Memória • ${m.title}", color = HoloEmerald, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text(m.content, color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        matchingNotifs.forEach { n ->
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).background(ElevatedHoloSurface, RoundedCornerShape(10.dp)).padding(8.dp)) {
                                Text("Fonte: ${n.appName} • ${n.title}", color = HoloCyan, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text(n.text, color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        dataSources.forEach { ds ->
            val accent = if (ds.connected) HoloEmerald else TextMuted
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = DeepSpaceSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .border(1.dp, if (ds.connected) HoloEmerald.copy(alpha = 0.55f) else HoloPanelBorder, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Icon(
                            if (ds.connected) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ds.name, color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(ds.description, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val syncText = if (ds.lastSyncMs > 0L) "Última sinc.: ${fmt.format(Date(ds.lastSyncMs))}" else "Ainda não sincronizado"
                    Text(
                        "${if (ds.connected) "Conectado" else "Desconectado"} • $syncText",
                        color = accent,
                        style = MaterialTheme.typography.labelSmall
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onToggleSource(ds.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (ds.connected) Color(0xFF334155) else HoloCyan,
                                contentColor = if (ds.connected) TextPrimary else Color.Black
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (ds.connected) "Desconectar" else "Conectar", fontWeight = FontWeight.Bold)
                        }
                        if (ds.connected) {
                            OutlinedButton(onClick = { onSyncSource(ds.id) }) {
                                Icon(Icons.Default.Sync, contentDescription = "Sincronizar", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sinc.")
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
