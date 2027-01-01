package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.AudioMetadata
import com.example.data.CutSegment
import com.example.data.ExportState
import com.example.data.VideoProject
import com.example.media.formatTimeMs
import com.example.ui.components.FormatBadge
import com.example.ui.components.TeleprompterDialog
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.PulseMint
import com.example.ui.theme.PulseMintSoft
import com.example.ui.theme.RetentionAmber
import com.example.ui.theme.SignalCrimson

@Composable
fun EditorScreen(
    project: VideoProject?,
    pickedAudio: AudioMetadata?,
    exportState: ExportState,
    onPickAudio: (Uri) -> Unit,
    onToggleKeepOriginalAudio: (Boolean) -> Unit,
    onUpdateSegment: (Int, (CutSegment) -> CutSegment) -> Unit,
    onAddSegment: () -> Unit,
    onRemoveSegment: (Int) -> Unit,
    onAutoFitToNarration: () -> Unit,
    onSaveEdits: () -> Unit,
    onExportVideo: () -> Unit,
    onCancelExport: () -> Unit,
    onShareExported: (String) -> Intent?,
    onGoToStudio: () -> Unit
) {
    val context = LocalContext.current
    var showTeleprompter by remember { mutableStateOf(false) }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onPickAudio(uri)
    }

    if (project == null) {
        EmptyEditorState(onGoToStudio = onGoToStudio)
        return
    }

    val previewUri = remember(exportState, project.exportedVideoUri, project.sourceVideoUri) {
        when {
            exportState is ExportState.Completed -> exportState.outputUri
            project.sourceVideoUri.isNotBlank() -> project.sourceVideoUri
            else -> ""
        }
    }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build()
    }

    LaunchedEffect(previewUri) {
        if (previewUri.isNotBlank()) {
            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(previewUri)))
            exoPlayer.prepare()
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    val editedMs = project.editedDurationMs
    val narrationMs = pickedAudio?.durationMs ?: 0L
    val syncDeltaMs = if (narrationMs > 0L) editedMs - narrationMs else 0L

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    FormatBadge(format = project.resolvedFormat)
                }

                // Live Media3 video preview
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    if (previewUri.isNotBlank()) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exoPlayer
                                    useController = true
                                }
                            },
                            update = { view -> view.player = exoPlayer },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Selecione um vídeo no Estúdio para pré-visualizar",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                }
            }
        }

        // Narration Audio Upload Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (pickedAudio != null) ElectricCyan.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.AudioFile, contentDescription = null, tint = ElectricCyan)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Áudio da Narração", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = pickedAudio?.let {
                                        "${it.displayName} (${formatTimeMs(it.durationMs)})"
                                    } ?: "Faça upload da narração gravada (MP3, M4A, WAV)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                            modifier = Modifier.testTag("upload_narration_audio_button")
                        ) {
                            Text(if (pickedAudio == null) "Enviar" else "Trocar")
                        }
                    }

                    // Duration sync summary
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cortes: ${formatTimeMs(editedMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = PulseMint
                        )
                        if (narrationMs > 0L) {
                            val syncLabel = when {
                                kotlin.math.abs(syncDeltaMs) <= 1500L -> "Sincronizado"
                                syncDeltaMs > 0L -> "Vídeo +${formatTimeMs(syncDeltaMs)}"
                                else -> "Áudio +${formatTimeMs(-syncDeltaMs)}"
                            }
                            Text(
                                text = "Narração: ${formatTimeMs(narrationMs)} • $syncLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (kotlin.math.abs(syncDeltaMs) <= 1500L) PulseMint else RetentionAmber
                            )
                        } else {
                            Text(
                                text = "Fala est.: ~${project.estimatedNarrationSeconds}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (pickedAudio != null) {
                        OutlinedButton(
                            onClick = onAutoFitToNarration,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auto_fit_cuts_button")
                        ) {
                            Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Ajustar Cortes à Duração da Narração")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Manter som original do vídeo", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = "Desative para deixar apenas a sua narração viral limpa",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = project.keepOriginalAudio,
                            onCheckedChange = onToggleKeepOriginalAudio,
                            modifier = Modifier.testTag("keep_original_audio_switch")
                        )
                    }
                }
            }
        }

        // Export action & progress card
        item {
            ExportActionCard(
                exportState = exportState,
                onExport = onExportVideo,
                onCancel = onCancelExport,
                onSaveEdits = onSaveEdits,
                onOpenTeleprompter = { showTeleprompter = true },
                onShare = { uri ->
                    onShareExported(uri)?.let { intent ->
                        context.startActivity(Intent.createChooser(intent, "Compartilhar vídeo editado"))
                    }
                }
            )
        }

        // Cuts Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.ContentCut, contentDescription = null, tint = SignalCrimson, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Cortes da Timeline (${project.enabledSegments.size}/${project.segments.size})",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                OutlinedButton(
                    onClick = onAddSegment,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("add_cut_segment_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Corte")
                }
            }
        }

        itemsIndexed(project.segments) { idx, segment ->
            CutSegmentCard(
                index = idx,
                segment = segment,
                canDelete = project.segments.size > 1,
                onToggleEnabled = { onUpdateSegment(idx) { it.copy(enabled = !it.enabled) } },
                onShiftStart = { delta -> onUpdateSegment(idx) { it.copy(startMs = it.startMs + delta) } },
                onShiftEnd = { delta -> onUpdateSegment(idx) { it.copy(endMs = it.endMs + delta) } },
                onEditNarration = { text -> onUpdateSegment(idx) { it.copy(narration = text.take(600)) } },
                onDelete = { onRemoveSegment(idx) },
                onSeekPreview = {
                    if (previewUri.isNotBlank()) {
                        exoPlayer.seekTo(segment.startMs.coerceAtLeast(0L))
                        exoPlayer.playWhenReady = true
                    }
                }
            )
        }

        item { Spacer(Modifier.height(20.dp)) }
    }

    if (showTeleprompter) {
        TeleprompterDialog(
            title = project.title,
            script = project.fullNarration,
            onDismiss = { showTeleprompter = false }
        )
    }
}

@Composable
private fun ExportActionCard(
    exportState: ExportState,
    onExport: () -> Unit,
    onCancel: () -> Unit,
    onSaveEdits: () -> Unit,
    onOpenTeleprompter: () -> Unit,
    onShare: (String) -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenTeleprompter,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ler Roteiro")
                }
                OutlinedButton(
                    onClick = onSaveEdits,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_editor_project_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salvar")
                }
            }

            when (exportState) {
                is ExportState.Idle -> {
                    Button(
                        onClick = onExport,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SignalCrimson),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("export_video_button")
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Exportar Vídeo Editado (MP4)", style = MaterialTheme.typography.labelLarge)
                    }
                }

                is ExportState.Exporting -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Renderizando cortes + áudio... ${exportState.progressPercent}%",
                                style = MaterialTheme.typography.titleMedium,
                                color = RetentionAmber
                            )
                            IconButton(onClick = onCancel) {
                                Icon(Icons.Filled.Close, contentDescription = "Cancelar exportação")
                            }
                        }
                        LinearProgressIndicator(
                            progress = { (exportState.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = SignalCrimson
                        )
                    }
                }

                is ExportState.Completed -> {
                    Surface(
                        color = PulseMintSoft,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = PulseMint)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (exportState.gallerySaved) {
                                        "Exportado para Movies/RoteiroLab"
                                    } else {
                                        "Vídeo editado pronto!"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PulseMint
                                )
                            }
                            Text(
                                text = "Tamanho: ${String.format("%.1f", exportState.fileSizeBytes / 1048576f)} MB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onShare(exportState.outputUri) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PulseMint,
                                        contentColor = Color(0xFF042416)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("share_exported_video_button")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Compartilhar MP4")
                                }
                                OutlinedButton(onClick = onExport) {
                                    Text("Refazer")
                                }
                            }
                        }
                    }
                }

                is ExportState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = exportState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            OutlinedButton(onClick = onExport) {
                                Text("Tentar novamente")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CutSegmentCard(
    index: Int,
    segment: CutSegment,
    canDelete: Boolean,
    onToggleEnabled: () -> Unit,
    onShiftStart: (Long) -> Unit,
    onShiftEnd: (Long) -> Unit,
    onEditNarration: (String) -> Unit,
    onDelete: () -> Unit,
    onSeekPreview: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (segment.enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            1.dp,
            if (segment.enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        color = if (segment.enabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "#${index + 1} ${segment.beatLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (segment.enabled) SignalCrimson else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${formatTimeMs(segment.startMs)} → ${formatTimeMs(segment.endMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                }
                Switch(
                    checked = segment.enabled,
                    onCheckedChange = { onToggleEnabled() }
                )
                if (canDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remover corte", tint = MaterialTheme.colorScheme.outline)
                    }
                }
            }

            // Fine-tune cut boundaries
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TimeStepperChip(
                    label = "Início",
                    valueText = formatTimeMs(segment.startMs),
                    onMinus = { onShiftStart(-500L) },
                    onPlus = { onShiftStart(500L) },
                    modifier = Modifier.weight(1f)
                )
                TimeStepperChip(
                    label = "Fim",
                    valueText = formatTimeMs(segment.endMs),
                    onMinus = { onShiftEnd(-500L) },
                    onPlus = { onShiftEnd(500L) },
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = segment.narration,
                onValueChange = onEditNarration,
                label = { Text("Fala deste corte") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = segment.visualCue.ifBlank { "Corte sincronizado" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onSeekPreview,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Ver cena")
                }
            }
        }
    }
}

@Composable
private fun TimeStepperChip(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onMinus) {
                Icon(Icons.Outlined.Remove, contentDescription = "Diminuir $label", modifier = Modifier.size(16.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                Text(valueText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            }
            IconButton(onClick = onPlus) {
                Icon(Icons.Filled.Add, contentDescription = "Aumentar $label", modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun EmptyEditorState(onGoToStudio: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.ContentCut,
                        contentDescription = null,
                        tint = SignalCrimson,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Text("Editor pronto para cortar", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Gere um roteiro no Estúdio ou abra um projeto salvo para subir sua narração da galeria e exportar o vídeo editado.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onGoToStudio,
                modifier = Modifier.testTag("empty_editor_go_studio_button")
            ) {
                Text("Ir para o Estúdio")
            }
        }
    }
}
