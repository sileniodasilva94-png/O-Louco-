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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Upload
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MemoryEntity
import com.example.openjarvis.JarvisSkill
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloCrimson
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun OpenJarvisSkillsMemoryScreen(
    initialTab: Int, // 0 = Skills, 1 = Memory
    skills: List<JarvisSkill>,
    memories: List<MemoryEntity>,
    onOpenDrawer: () -> Unit,
    onToggleSkill: (String) -> Unit,
    onAddSkill: (name: String, desc: String) -> Unit,
    onDeleteSkill: (String) -> Unit,
    onImportSkill: (String) -> Unit,
    onAddMemory: (title: String, content: String) -> Unit,
    onDeleteMemory: (MemoryEntity) -> Unit,
    onCompressMemory: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    var tab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var skillName by remember { mutableStateOf("") }
    var skillDesc by remember { mutableStateOf("") }
    var importText by remember { mutableStateOf("") }

    var memQuery by remember { mutableStateOf("") }
    var memTitle by remember { mutableStateOf("") }
    var memContent by remember { mutableStateOf("") }

    val filteredMemories = remember(memQuery, memories) {
        if (memQuery.isBlank()) memories
        else memories.filter { it.title.contains(memQuery, true) || it.content.contains(memQuery, true) }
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
                Text(if (tab == 0) "SKILLS / HABILIDADES" else "MEMÓRIA PERMANENTE", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                Text("Ferramentas prontas e memória salva no celular", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }

        TabRow(selectedTabIndex = tab, containerColor = DeepSpaceSurface, contentColor = HoloCyan) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Skills (${skills.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Memória (${memories.size})") })
        }

        Spacer(Modifier.height(12.dp))

        if (tab == 0) {
            // Add new skill
            Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Adicionar Skill", color = HoloCyan, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = skillName, onValueChange = { skillName = it }, label = { Text("Nome da skill") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = skillDesc, onValueChange = { skillDesc = it }, label = { Text("Descrição / instrução") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { onAddSkill(skillName, skillDesc); skillName = ""; skillDesc = "" },
                        colors = ButtonDefaults.buttonColors(containerColor = HoloCyan, contentColor = Color.Black),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Adicionar Skill", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Import skill by link or text
            Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Importar Skill por Link (HTTPS) ou Texto", color = HoloEmerald, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it },
                        placeholder = { Text("https://... ou Nome: descrição") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { onImportSkill(importText); importText = "" }, modifier = Modifier.fillMaxWidth()) {
                        Text("Importar Skill", color = HoloEmerald)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            skills.forEach { s ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = DeepSpaceSurface,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).border(1.dp, if (s.enabled) HoloCyan.copy(alpha = 0.45f) else HoloPanelBorder, RoundedCornerShape(16.dp))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.name, color = TextPrimary, fontWeight = FontWeight.Bold)
                            Text(s.description, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                            Text(s.category, color = HoloCyan, style = MaterialTheme.typography.labelSmall)
                        }
                        if (!s.builtIn) {
                            IconButton(onClick = { onDeleteSkill(s.id) }) { Icon(Icons.Default.Delete, contentDescription = "Apagar", tint = HoloCrimson) }
                        }
                        Switch(checked = s.enabled, onCheckedChange = { onToggleSkill(s.id) })
                    }
                }
            }
        } else {
            // Permanent Memory tab
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onExportBackup, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Upload, contentDescription = null, tint = HoloCyan)
                    Spacer(Modifier.width(4.dp))
                    Text("Exportar")
                }
                OutlinedButton(onClick = onImportBackup, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Download, contentDescription = null, tint = HoloEmerald)
                    Spacer(Modifier.width(4.dp))
                    Text("Importar")
                }
                OutlinedButton(onClick = onCompressMemory) {
                    Icon(Icons.Default.Compress, contentDescription = "Comprimir", tint = HoloAmber)
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = memQuery,
                onValueChange = { memQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = HoloCyan) },
                placeholder = { Text("Pesquisar na minha memória...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))
            Surface(shape = RoundedCornerShape(18.dp), color = DeepSpaceSurface, modifier = Modifier.fillMaxWidth().border(1.dp, HoloPanelBorder, RoundedCornerShape(18.dp))) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Adicionar Memória", color = HoloCyan, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = memTitle, onValueChange = { memTitle = it }, label = { Text("Título (ex: Meu carro favorito)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = memContent, onValueChange = { memContent = it }, label = { Text("Conteúdo") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { if (memTitle.isNotBlank() && memContent.isNotBlank()) { onAddMemory(memTitle, memContent); memTitle = ""; memContent = "" } },
                        colors = ButtonDefaults.buttonColors(containerColor = HoloCyan, contentColor = Color.Black),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Salvar na Memória", fontWeight = FontWeight.Bold) }
                }
            }

            Spacer(Modifier.height(12.dp))
            if (filteredMemories.isEmpty()) {
                Text("Nenhuma memória encontrada ainda.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            } else {
                filteredMemories.forEach { m ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = DeepSpaceSurface,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).border(1.dp, HoloPanelBorder, RoundedCornerShape(16.dp))
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.title, color = TextPrimary, fontWeight = FontWeight.Bold)
                                Text(m.content, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { onDeleteMemory(m) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Apagar memória", tint = HoloCrimson)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
