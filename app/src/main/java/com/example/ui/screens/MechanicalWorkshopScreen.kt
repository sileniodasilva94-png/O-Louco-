package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BackHand
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.openjarvis.CarPartSpec
import com.example.openjarvis.MechanicalProject
import com.example.openjarvis.OpenJarvisCatalog
import com.example.ui.components.Car3DCanvas
import com.example.ui.components.HandGestureOverlay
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
fun MechanicalWorkshopScreen(
    projects: List<MechanicalProject>,
    activeProject: MechanicalProject,
    handGestureEnabled: Boolean,
    onOpenDrawer: () -> Unit,
    onToggleHandGesture: (Boolean) -> Unit,
    onSelectProject: (String) -> Unit,
    onCreateProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onUpdateProject: ((MechanicalProject) -> MechanicalProject) -> Unit,
    onAskMechanicAboutPart: (CarPartSpec) -> Unit
) {
    val context = LocalContext.current
    var rotY by remember { mutableFloatStateOf(28f) }
    var rotX by remember { mutableFloatStateOf(16f) }
    var zoom by remember { mutableFloatStateOf(1.0f) }
    var selectedPart by remember { mutableStateOf(OpenJarvisCatalog.carParts.first()) }
    var showNewDialog by remember { mutableStateOf(false) }
    var newProjectName by remember { mutableStateOf("") }

    val camPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleHandGesture(true)
    }

    val carColor = remember(activeProject.carColorHex) {
        runCatching { Color(android.graphics.Color.parseColor(activeProject.carColorHex)) }.getOrDefault(HoloCyan)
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
                Text("MECÂNICO 3D", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                Text("${activeProject.name} • ${activeProject.engineType}", style = MaterialTheme.typography.bodySmall, color = HoloCyan)
            }
            IconButton(onClick = { showNewDialog = true }) { Icon(Icons.Default.Add, contentDescription = "Novo projeto", tint = HoloEmerald) }
            IconButton(onClick = { onDeleteProject(activeProject.id) }) { Icon(Icons.Default.Delete, contentDescription = "Excluir projeto", tint = HoloCrimson) }
        }

        // Project selector pills
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp)
        ) {
            projects.forEach { proj ->
                FilterChip(
                    selected = proj.id == activeProject.id,
                    onClick = { onSelectProject(proj.id) },
                    label = { Text(proj.name) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Interactive 3D Car Canvas + optional CameraX Hand Gesture overlay
        Box(modifier = Modifier.fillMaxWidth().height(290.dp)) {
            Car3DCanvas(
                carColor = carColor,
                explodedTarget = activeProject.explodedAmount,
                xRayEnabled = activeProject.xRayEnabled,
                rotYDeg = rotY,
                rotXDeg = rotX,
                zoom = zoom,
                selectedPartId = selectedPart.id,
                onRotateDelta = { dx, dy ->
                    rotY = (rotY + dx) % 360f
                    rotX = (rotX + dy).coerceIn(-45f, 55f)
                },
                onPartTapped = { selectedPart = it },
                modifier = Modifier.fillMaxSize().testTag("car_3d_canvas")
            )
            HandGestureOverlay(
                enabled = handGestureEnabled,
                onCursorMoved = { nx, ny, spread ->
                    rotY = (nx - 0.5f) * 200f
                    rotX = (ny - 0.5f) * 70f
                    zoom = (0.85f + spread * 0.9f).coerceIn(0.75f, 1.65f)
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .width(126.dp)
                    .height(96.dp)
            )
        }

        Spacer(Modifier.height(10.dp))

        // Big colorful MONTAR / DESMONTAR / RAIO-X controls
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { onUpdateProject { it.copy(explodedAmount = 0f) } },
                colors = ButtonDefaults.buttonColors(containerColor = HoloEmerald, contentColor = Color.Black),
                modifier = Modifier.weight(1f).height(50.dp).testTag("btn_montar")
            ) {
                Text("MONTAR", fontWeight = FontWeight.ExtraBold)
            }
            Button(
                onClick = { onUpdateProject { it.copy(explodedAmount = 1f) } },
                colors = ButtonDefaults.buttonColors(containerColor = HoloAmber, contentColor = Color.Black),
                modifier = Modifier.weight(1f).height(50.dp).testTag("btn_desmontar")
            ) {
                Text("DESMONTAR", fontWeight = FontWeight.ExtraBold)
            }
            OutlinedButton(
                onClick = { onUpdateProject { it.copy(xRayEnabled = !it.xRayEnabled) } },
                modifier = Modifier.height(50.dp).testTag("btn_xray")
            ) {
                Icon(Icons.Default.Visibility, contentDescription = "Raio-X", tint = if (activeProject.xRayEnabled) HoloCyan else TextSecondary)
                Spacer(Modifier.width(4.dp))
                Text("Raio-X", color = if (activeProject.xRayEnabled) HoloCyan else TextPrimary)
            }
        }

        Spacer(Modifier.height(10.dp))

        // Big colorful Touchless Hand Gesture toggle
        Button(
            onClick = {
                if (handGestureEnabled) {
                    onToggleHandGesture(false)
                } else {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    if (granted) onToggleHandGesture(true) else camPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (handGestureEnabled) HoloCrimson else Color(0xFF7C3AED),
                contentColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("btn_hand_gesture_toggle")
        ) {
            Icon(Icons.Default.BackHand, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (handGestureEnabled) "DESLIGAR GESTO DE MÃO (Câmera Ativa)" else "LIGAR GESTO DE MÃO SEM TOCAR",
                fontWeight = FontWeight.ExtraBold
            )
        }

        Spacer(Modifier.height(12.dp))

        // Selected Part Inspector Card
        val partColor = Color(selectedPart.colorHex)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = DeepSpaceSurface,
            modifier = Modifier.fillMaxWidth().border(1.5.dp, partColor.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(16.dp).background(partColor, CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text("${selectedPart.name} (${selectedPart.system})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(selectedPart.purpose, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                Text("Especificação: ${selectedPart.specs}", color = partColor, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onAskMechanicAboutPart(selectedPart) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Build, contentDescription = null, tint = partColor, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Perguntar ao Mecânico + ver imagem e link", color = TextPrimary)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("Sistemas do Carro (9)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp)
        ) {
            OpenJarvisCatalog.carParts.forEach { spec ->
                FilterChip(
                    selected = spec.id == selectedPart.id,
                    onClick = { selectedPart = spec },
                    label = { Text(spec.name) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("Cor do Carro", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp)
        ) {
            OpenJarvisCatalog.carColorPresets.forEach { (label, hex) ->
                val c = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(HoloCyan)
                Surface(
                    onClick = { onUpdateProject { it.copy(carColorHex = hex) } },
                    shape = RoundedCornerShape(12.dp),
                    color = c.copy(alpha = 0.25f),
                    modifier = Modifier.border(if (activeProject.carColorHex == hex) 2.dp else 1.dp, c, RoundedCornerShape(12.dp))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Box(Modifier.size(12.dp).background(c, CircleShape))
                        Spacer(Modifier.width(6.dp))
                        Text(label, color = TextPrimary, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Text("Motor", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp)
        ) {
            OpenJarvisCatalog.engineTypes.forEach { eng ->
                FilterChip(
                    selected = activeProject.engineType == eng,
                    onClick = { onUpdateProject { it.copy(engineType = eng) } },
                    label = { Text(eng) }
                )
            }
        }

        Text("Rodas", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp)
        ) {
            OpenJarvisCatalog.wheelStyles.forEach { ws ->
                FilterChip(
                    selected = activeProject.wheelStyle == ws,
                    onClick = { onUpdateProject { it.copy(wheelStyle = ws) } },
                    label = { Text(ws) }
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showNewDialog) {
        AlertDialog(
            onDismissRequest = { showNewDialog = false },
            title = { Text("Novo Projeto Mecânico") },
            text = {
                OutlinedTextField(
                    value = newProjectName,
                    onValueChange = { newProjectName = it },
                    label = { Text("Nome do carro / projeto") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onCreateProject(newProjectName)
                    newProjectName = ""
                    showNewDialog = false
                }) { Text("Criar") }
            },
            dismissButton = { TextButton(onClick = { showNewDialog = false }) { Text("Cancelar") } }
        )
    }
}
