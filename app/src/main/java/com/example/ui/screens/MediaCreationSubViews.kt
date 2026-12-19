package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.ai.RaphaelAgent
import com.example.data.CreationItemEntity
import com.example.system.RaphaelToolbox
import com.example.ui.theme.AbyssalVoid
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloAmber
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder

data class ExternalMediaTool(
    val name: String,
    val badge: String,
    val url: String
)

@Composable
internal fun ExternalMediaToolsRow(
    title: String,
    tools: List<ExternalMediaTool>,
    testTagPrefix: String
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tools) { tool ->
                Surface(
                    onClick = {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(tool.url)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = DeepSpaceSurface,
                    border = BorderStroke(1.dp, HoloPanelBorder),
                    modifier = Modifier.testTag("${testTagPrefix}_${tool.name.lowercase().replace(" ", "_")}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = tool.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = tool.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Abrir ${tool.name}",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CreationHistoryCard(
    item: CreationItemEntity,
    onDelete: (CreationItemEntity) -> Unit,
    onExportPdf: (String, String) -> Unit,
    onSpeakText: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
        border = BorderStroke(1.dp, HoloPanelBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("creation_card_${item.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${item.type} • ${item.statusLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.imageUrl != null) HoloEmerald else HoloAmber,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onDelete(item) }) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Remover criação",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = item.prompt,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (!item.imageUrl.isNullOrBlank()) {
                SubcomposeAsyncImage(
                    model = item.imageUrl,
                    contentDescription = item.prompt,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    loading = {
                        Box(
                            modifier = Modifier.fillMaxSize().background(DeepSpaceSurface),
                            contentAlignment = Alignment.Center
                        ) { CircularProgressIndicator() }
                    },
                    error = {
                        Text(
                            text = "Erro ao transferir imagem do servidor.",
                            color = HoloAmber,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            Text(
                text = item.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (onSpeakText != null) {
                    IconButton(onClick = { onSpeakText(item.content) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Ouvir criação",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(onClick = { clipboard.setText(AnnotatedString(item.content)) }) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copiar criação",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = { RaphaelToolbox.shareText(context, item.prompt, item.content) }) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Partilhar criação",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = { onExportPdf(item.prompt, item.content) }) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = "Exportar PDF",
                        tint = HoloAmber,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun ImageStudioSubView(
    creations: List<CreationItemEntity>,
    isBusy: Boolean,
    onRunAgentPrompt: (String, RaphaelAgent) -> Unit,
    onAnalyzePhoto: (Uri, String) -> Unit,
    onDeleteCreation: (CreationItemEntity) -> Unit,
    onExportPdf: (String, String) -> Unit
) {
    val imageCreations = remember(creations) {
        creations.filter { it.type == "IMAGEM" || it.type == "ANALISE" }
    }
    var prompt by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf("Realista") }
    val styles = remember { listOf("Realista", "Cyberpunk", "Anime", "3D Render", "Logótipo", "Pintura") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAnalyzePhoto(uri, prompt.ifBlank { "Analisa esta imagem em detalhe." })
        }
    }

    val externalImageTools = remember {
        listOf(
            ExternalMediaTool("Ideogram", "Texto perfeito", "https://ideogram.ai"),
            ExternalMediaTool("Leonardo AI", "Créditos/dia", "https://leonardo.ai"),
            ExternalMediaTool("Midjourney", "Web oficial", "https://www.midjourney.com")
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                border = BorderStroke(1.dp, HoloPanelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "ESTÚDIO DE IMAGENS IA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(styles) { style ->
                            FilterChip(
                                selected = selectedStyle == style,
                                onClick = { selectedStyle = style },
                                label = { Text(style) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text("Descreva a imagem a gerar...") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("image_studio_prompt_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val enriched = "$prompt, estilo $selectedStyle, alta qualidade"
                                onRunAgentPrompt(enriched, RaphaelAgent.IMAGENS)
                                prompt = ""
                            },
                            enabled = prompt.isNotBlank() && !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("image_studio_generate_btn")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AbyssalVoid)
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Gerar Imagem")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.testTag("studio_analyze_photo_button")
                        ) {
                            Icon(Icons.Default.ImageSearch, contentDescription = "Analisar foto", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Analisar")
                        }
                    }
                    ExternalMediaToolsRow(
                        title = "GERADORES EXTERNOS EXTRAS",
                        tools = externalImageTools,
                        testTagPrefix = "image_ext"
                    )
                }
            }
        }

        if (imageCreations.isEmpty()) {
            item {
                EmptyHoloPlaceholder(
                    icon = Icons.Default.Image,
                    message = "As imagens geradas (Pollinations Flux/Turbo, Hugging Face, AI Horde) e análises visuais aparecem aqui separadas."
                )
            }
        } else {
            items(imageCreations, key = { it.id }) { item ->
                CreationHistoryCard(
                    item = item,
                    onDelete = onDeleteCreation,
                    onExportPdf = onExportPdf
                )
            }
        }
    }
}

@Composable
internal fun DocumentsStudioSubView(
    creations: List<CreationItemEntity>,
    isBusy: Boolean,
    onRunAgentPrompt: (String, RaphaelAgent) -> Unit,
    onDeleteCreation: (CreationItemEntity) -> Unit,
    onExportPdf: (String, String) -> Unit,
    onSpeakText: (String) -> Unit
) {
    val docCreations = remember(creations) {
        creations.filter { it.type == "DOCUMENTO" }
    }
    var prompt by remember { mutableStateOf("") }
    var docFormat by remember { mutableStateOf("Relatório") }
    val formats = remember { listOf("Relatório", "Documento", "E-mail", "História", "Resumo", "Plano") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
                border = BorderStroke(1.dp, HoloPanelBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(72.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_ai_chat_banner_1797648626737),
                        contentDescription = "Estúdio de documentos e PDF",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().alpha(0.32f)
                    )
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = "DOCUMENTOS, TEXTOS & PDF A4",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(formats) { fmt ->
                            FilterChip(
                                selected = docFormat == fmt,
                                onClick = { docFormat = fmt },
                                label = { Text(fmt) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text("Assunto do $docFormat...") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("doc_studio_prompt_input")
                    )
                    Button(
                        onClick = {
                            onRunAgentPrompt("Redige um $docFormat completo e bem estruturado sobre: $prompt", RaphaelAgent.ESCRITA)
                            prompt = ""
                        },
                        enabled = prompt.isNotBlank() && !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("doc_studio_generate_btn")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AbyssalVoid)
                        } else {
                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Escrever $docFormat")
                        }
                    }
                }
            }
        }

        if (docCreations.isEmpty()) {
            item {
                EmptyHoloPlaceholder(
                    icon = Icons.Default.PictureAsPdf,
                    message = "Todos os seus relatórios, histórias, e-mails e documentos prontos para exportar em PDF A4 ficam guardados aqui."
                )
            }
        } else {
            items(docCreations, key = { it.id }) { item ->
                CreationHistoryCard(
                    item = item,
                    onDelete = onDeleteCreation,
                    onExportPdf = onExportPdf,
                    onSpeakText = onSpeakText
                )
            }
        }
    }
}
