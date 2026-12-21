package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.system.LocalMediaMatch
import com.example.ui.theme.ElevatedHoloSurface
import com.example.ui.theme.HoloEmerald
import com.example.ui.theme.HoloPanelBorder

@Composable
fun LocalMediaFinderCard(
    hasSavedFolder: Boolean,
    matches: List<LocalMediaMatch>,
    onlyVideos: Boolean,
    onlyAudio: Boolean,
    isBusy: Boolean,
    onPickFolder: () -> Unit,
    onSearch: (String, Boolean, Boolean) -> Unit,
    onPlayVideo: (String, String) -> Unit,
    onPlayAudio: (String, String) -> Unit,
    onOpenImage: (String, String) -> Unit
) {
    var query by remember { mutableStateOf(if (onlyVideos) "anime" else "") }
    val title = when {
        onlyVideos -> "PROCURAR VÍDEOS / ANIMES NO APARELHO"
        onlyAudio -> "PROCURAR MÚSICAS / ÁUDIOS NO APARELHO"
        else -> "PROCURAR FICHEIROS LOCAIS"
    }
    val filtered = remember(matches, onlyVideos, onlyAudio) {
        matches.filter {
            when {
                onlyVideos -> it.isVideo
                onlyAudio -> it.isAudio
                else -> true
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ElevatedHoloSurface),
        border = BorderStroke(1.dp, HoloEmerald.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = HoloEmerald
            )
            if (!hasSavedFolder) {
                Text(
                    text = "Escolha uma pasta uma única vez (ex: Downloads, Movies ou Anime) para o Raphael localizar e tocar ficheiros aqui dentro sem abrir outra app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onPickFolder,
                    modifier = Modifier.fillMaxWidth().testTag("pick_media_folder_btn")
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Escolher Pasta do Aparelho")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(if (onlyVideos) "Ex: anime, naruto, filme..." else "Nome da música ou artista...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("local_media_query_input")
                    )
                    Button(
                        onClick = { onSearch(query, onlyVideos, onlyAudio) },
                        enabled = !isBusy,
                        modifier = Modifier.testTag("local_media_search_btn")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Procurar")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { onSearch(if (onlyVideos) "anime" else "", onlyVideos, onlyAudio) }) {
                        Text(if (onlyVideos) "Procurar Anime" else "Listar Tudo")
                    }
                    OutlinedButton(onClick = onPickFolder) {
                        Text("Mudar Pasta")
                    }
                }

                if (filtered.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        filtered.take(8).forEach { match ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (match.isVideo) Icons.Default.VideoFile else Icons.Default.AudioFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = match.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = match.folderName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = {
                                        when {
                                            match.isVideo -> onPlayVideo(match.uriString, match.name)
                                            match.isAudio -> onPlayAudio(match.uriString, match.name)
                                            else -> onOpenImage(match.uriString, match.name)
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Reproduzir", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Abrir")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
