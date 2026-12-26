package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.data.MechanicalProjectEntity
import com.example.gesture.HandGestureType
import com.example.gesture.HandTrackingState
import com.example.ui.components.FloatingHandCursor
import com.example.ui.components.HandGestureCameraOverlay
import com.example.ui.components.HandGestureToggleButton
import com.example.workshop.Car3DMath
import com.example.workshop.CarPaintOptions
import com.example.workshop.CarSystemPart
import com.example.workshop.EngineTypeOption
import com.example.workshop.MechanicalCar3DCanvas
import com.example.workshop.WheelStyleOption

@Composable
fun MechanicalWorkbenchScreen(
    savedProjects: List<MechanicalProjectEntity>,
    handGestureEnabled: Boolean,
    activeReferenceImageUri: String,
    onToggleHandGesture: (Boolean) -> Unit,
    onSaveProject: (
        name: String,
        colorHex: String,
        wheelStyle: String,
        engineType: String,
        isAssembled: Boolean,
        xRayEnabled: Boolean,
        referenceUri: String
    ) -> Unit,
    onDeleteProject: (MechanicalProjectEntity) -> Unit,
    onSpeakText: (String) -> Unit,
    onBack: () -> Unit
) {
    var projectName by remember { mutableStateOf("Projeto Stark V8") }
    var carColorHex by remember { mutableStateOf(CarPaintOptions.first().first) }
    var wheelStyle by remember { mutableStateOf(WheelStyleOption.ESPORTIVA) }
    var engineType by remember { mutableStateOf(EngineTypeOption.V8_BITURBO) }
    var isAssembled by remember { mutableStateOf(true) }
    var xRayEnabled by remember { mutableStateOf(false) }
    var selectedPart by remember { mutableStateOf<CarSystemPart?>(null) }
    var customRefUri by remember(activeReferenceImageUri) { mutableStateOf(activeReferenceImageUri) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showLoadDialog by remember { mutableStateOf(false) }
    var handState by remember { mutableStateOf(HandTrackingState()) }

    val explodedFactor by animateFloatAsState(
        targetValue = if (isAssembled) 0f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "car_explode"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("workshop_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "OFICINA 3D • $projectName",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Arraste para girar • Toque numa peça • Use gestos de mão",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            onSpeakText(
                                if (selectedPart != null) {
                                    "${selectedPart!!.displayName}. ${selectedPart!!.functionSummary}"
                                } else {
                                    "Oficina 3D ativa. Toque em Desmontar para ver as 9 peças flutuando no ar, ou em Montar para juntar tudo."
                                }
                            )
                        },
                        modifier = Modifier.testTag("workshop_read_screen_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Ler ecrã", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // Central 3D Interactive Car Stage
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF061020)),
                    border = BorderStroke(2.dp, Car3DMath.parseCarColor(carColorHex).copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(330.dp)
                        .padding(horizontal = 14.dp)
                        .testTag("workshop_3d_stage")
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        MechanicalCar3DCanvas(
                            carColorHex = carColorHex,
                            wheelStyle = wheelStyle,
                            engineType = engineType,
                            explodedFactor = explodedFactor,
                            xRayEnabled = xRayEnabled,
                            selectedPart = selectedPart,
                            autoSpin = !handGestureEnabled,
                            externalYawDelta = handState.rotateDeltaX,
                            externalPitchDelta = handState.rotateDeltaY,
                            externalZoomDelta = handState.zoomDelta,
                            onSelectPart = { part ->
                                selectedPart = part
                                onSpeakText("${part.displayName}: ${part.functionSummary}")
                            }
                        )

                        // Status badge
                        Surface(
                            color = Color(0xCC061020),
                            border = BorderStroke(1.dp, Car3DMath.parseCarColor(carColorHex)),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = when {
                                    xRayEnabled -> "RAIO-X ATIVO"
                                    isAssembled -> "CARRO MONTADO"
                                    else -> "DESMONTADO • 9 PEÇAS"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF00F5FF),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }

                        // Compact floating camera hand tracker inside top-right corner when ON
                        if (handGestureEnabled) {
                            HandGestureCameraOverlay(
                                enabled = true,
                                onTrackingUpdate = { st ->
                                    handState = st
                                    if (st.clickTriggered) {
                                        val nextIdx = if (selectedPart == null) 0 else (selectedPart!!.ordinal + 1) % CarSystemPart.entries.size
                                        selectedPart = CarSystemPart.entries[nextIdx]
                                    }
                                },
                                onDisable = { onToggleHandGesture(false) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .size(width = 128.dp, height = 104.dp)
                            )
                        }
                    }
                }
            }

            // Big Colorful Primary Action Buttons: MONTAR / DESMONTAR
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { isAssembled = true },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF00C853),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("car_assemble_btn")
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("MONTAR", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { isAssembled = false },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFF6D00),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("car_disassemble_btn")
                    ) {
                        Icon(Icons.Default.LayersClear, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("DESMONTAR", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Secondary Action Buttons: RAIO-X + HAND GESTURE + SAVE/LOAD
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { xRayEnabled = !xRayEnabled },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (xRayEnabled) Color(0xFF00B0FF) else Color(0xFF334155),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("car_xray_btn")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (xRayEnabled) "RAIO-X: ON" else "RAIO-X", fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { showSaveDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF7C3AED),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("car_save_btn")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SALVAR", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { showLoadDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("car_load_btn")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = "Projetos salvos")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("${savedProjects.size}")
                        }
                    }

                    HandGestureToggleButton(
                        enabled = handGestureEnabled,
                        onToggle = onToggleHandGesture,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Selected Part Info Card (with Reference Image!)
            item {
                AnimatedVisibility(visible = selectedPart != null) {
                    val part = selectedPart ?: return@AnimatedVisibility
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(2.dp, Color(part.accentColorHex)),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .testTag("car_part_detail_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = part.displayName.uppercase(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color(part.accentColorHex),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { selectedPart = null }) {
                                    Icon(Icons.Default.Close, contentDescription = "Fechar detalhe")
                                }
                            }

                            // Show custom gallery reference image if attached, else crisp pre-bundled mechanical reference
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(155.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            ) {
                                if (customRefUri.startsWith("https://") || customRefUri.startsWith("content://")) {
                                    SubcomposeAsyncImage(
                                        model = customRefUri,
                                        contentDescription = "Referência do projeto ${part.displayName}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = part.referenceDrawableRes),
                                        contentDescription = "Imagem de referência de ${part.displayName}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }

                            Text(
                                text = "Para que serve:",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = part.functionSummary,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = part.technicalSpecs,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 9 Separate Mechanical Systems Chips
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "9 SISTEMAS DO CARRO (toque para inspecionar)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CarSystemPart.entries) { part ->
                            val isSel = selectedPart == part
                            FilterChip(
                                selected = isSel,
                                onClick = { selectedPart = part },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(Color(part.accentColorHex))
                                    )
                                },
                                label = { Text(part.displayName) },
                                modifier = Modifier.testTag("car_part_chip_${part.id}")
                            )
                        }
                    }
                }
            }

            // Paint Color, Wheels & Engine Customizer
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("COR DO CARRO", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(CarPaintOptions) { (hex, label) ->
                                val c = Car3DMath.parseCarColor(hex)
                                val sel = carColorHex.equals(hex, ignoreCase = true)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { carColorHex = hex }
                                        .padding(4.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = c,
                                        border = BorderStroke(if (sel) 3.dp else 1.dp, if (sel) Color.White else MaterialTheme.colorScheme.outline),
                                        modifier = Modifier.size(44.dp)
                                    ) {}
                                    Text(label.substringBefore(" "), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Text("TIPO DE RODAS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(WheelStyleOption.entries) { opt ->
                                FilterChip(
                                    selected = wheelStyle == opt,
                                    onClick = { wheelStyle = opt },
                                    label = { Text(opt.label) }
                                )
                            }
                        }

                        Text("TIPO DE MOTOR", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(EngineTypeOption.entries) { opt ->
                                FilterChip(
                                    selected = engineType == opt,
                                    onClick = { engineType = opt },
                                    label = { Text("${opt.label} (${opt.powerHp})") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating neon cursor overlay when hand gesture mode is active
        if (handGestureEnabled && handState.gesture != HandGestureType.NONE) {
            FloatingHandCursor(
                cursorX = handState.cursorX,
                cursorY = handState.cursorY,
                gesture = handState.gesture
            )
        }
    }

    if (showSaveDialog) {
        var nameInput by remember { mutableStateOf(projectName) }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Salvar Projeto 3D") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Nome do projeto") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalName = nameInput.trim().ifBlank { "Meu Carro 3D" }
                        projectName = finalName
                        onSaveProject(finalName, carColorHex, wheelStyle.id, engineType.id, isAssembled, xRayEnabled, customRefUri)
                        showSaveDialog = false
                    }
                ) { Text("Salvar") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showSaveDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showLoadDialog) {
        AlertDialog(
            onDismissRequest = { showLoadDialog = false },
            title = { Text("Meus Projetos Salvos (${savedProjects.size})") },
            text = {
                if (savedProjects.isEmpty()) {
                    Text("Ainda não há projetos salvos. Clique em SALVAR para guardar o seu carro.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedProjects.take(8).forEach { proj ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        projectName = proj.name
                                        carColorHex = proj.carColorHex
                                        wheelStyle = WheelStyleOption.entries.firstOrNull { it.id == proj.wheelStyle } ?: WheelStyleOption.ESPORTIVA
                                        engineType = EngineTypeOption.entries.firstOrNull { it.id == proj.engineType } ?: EngineTypeOption.V8_BITURBO
                                        isAssembled = proj.explodedAmount < 0.5f
                                        xRayEnabled = proj.xRayEnabled
                                        customRefUri = proj.referenceImageUri
                                        showLoadDialog = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Car3DMath.parseCarColor(proj.carColorHex))
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(proj.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${proj.engineType} • ${proj.wheelStyle}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteProject(proj) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Apagar projeto")
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showLoadDialog = false }) { Text("Fechar") }
            }
        )
    }
}
