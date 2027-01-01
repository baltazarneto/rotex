package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.NarrationFormat
import com.example.data.PresetVibes
import com.example.data.StyleProfile
import com.example.data.VideoMetadata
import com.example.data.VideoProject
import com.example.media.formatTimeMs
import com.example.ui.components.FormatBadge
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.TeleprompterDialog
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.PulseMint
import com.example.ui.theme.RetentionAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.StudioObsidian

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    pickedVideo: VideoMetadata?,
    selectedLanguage: String,
    selectedVibe: String,
    selectedFormat: NarrationFormat,
    selectedStyle: StyleProfile?,
    availableStyles: List<StyleProfile>,
    extraInstructions: String,
    activeProject: VideoProject?,
    isAnalyzingVideo: Boolean,
    isGeneratingScript: Boolean,
    onVideoPicked: (android.net.Uri) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSelectVibe: (String) -> Unit,
    onSelectFormat: (NarrationFormat) -> Unit,
    onSelectStyle: (StyleProfile?) -> Unit,
    onUpdateExtraInstructions: (String) -> Unit,
    onGenerateScript: () -> Unit,
    onOpenEditor: (VideoProject) -> Unit,
    onOpenStylesTab: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showTeleprompter by remember { mutableStateOf(false) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onVideoPicked(uri)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            HeroBannerCard(
                onPickVideo = {
                    videoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                },
                isBusy = isAnalyzingVideo
            )
        }

        if (pickedVideo != null) {
            item {
                PickedVideoAnalysisCard(
                    video = pickedVideo,
                    onChangeVideo = {
                        videoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    }
                )
            }
        }

        item {
            StudioConfigCard(
                selectedLanguage = selectedLanguage,
                selectedVibe = selectedVibe,
                selectedFormat = selectedFormat,
                selectedStyle = selectedStyle,
                availableStyles = availableStyles,
                extraInstructions = extraInstructions,
                onOpenLanguagePicker = { showLanguageDialog = true },
                onSelectVibe = onSelectVibe,
                onSelectFormat = onSelectFormat,
                onSelectStyle = onSelectStyle,
                onUpdateExtraInstructions = onUpdateExtraInstructions,
                onOpenStylesTab = onOpenStylesTab
            )
        }

        item {
            Button(
                onClick = onGenerateScript,
                enabled = pickedVideo != null && !isGeneratingScript && !isAnalyzingVideo,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("generate_viral_script_button")
            ) {
                if (isGeneratingScript) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Analisando cenas e criando narração...", style = MaterialTheme.typography.labelLarge)
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Gerar Narração Viral + Cortes", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        item {
            AnimatedVisibility(visible = activeProject != null && activeProject.fullNarration.isNotBlank()) {
                if (activeProject != null) {
                    GeneratedScriptResultCard(
                        project = activeProject,
                        onCopyScript = {
                            copyToClipboard(context, activeProject.title, activeProject.fullNarration)
                            onNotify("Narração copiada!")
                        },
                        onShareScript = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, activeProject.title)
                                putExtra(Intent.EXTRA_TEXT, buildShareText(activeProject))
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Compartilhar roteiro"))
                        },
                        onOpenTeleprompter = { showTeleprompter = true },
                        onOpenEditor = { onOpenEditor(activeProject) }
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            currentLanguage = selectedLanguage,
            onDismiss = { showLanguageDialog = false },
            onSelect = onSelectLanguage
        )
    }

    if (showTeleprompter && activeProject != null) {
        TeleprompterDialog(
            title = activeProject.title,
            script = activeProject.fullNarration,
            onDismiss = { showTeleprompter = false }
        )
    }
}

@Composable
private fun HeroBannerCard(
    onPickVideo: () -> Unit,
    isBusy: Boolean
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_studio_hero_1798775071912)
    } else null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9.2f)
            .clip(RoundedCornerShape(24.dp))
            .clickable(enabled = !isBusy, onClick = onPickVideo)
            .testTag("studio_pick_video_hero")
    ) {
        AsyncImage(
            model = R.drawable.img_studio_hero_1798775071912,
            contentDescription = "Estúdio de narração e edição",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            StudioObsidian.copy(alpha = 0.25f),
                            StudioObsidian.copy(alpha = 0.85f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = StudioObsidian.copy(alpha = 0.72f),
                shape = RoundedCornerShape(99.dp),
                border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = RetentionAmber,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "ANÁLISE + ROTEIRO + CORTES",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }

            Column {
                Text(
                    text = "Suba seu vídeo da galeria",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "A IA define se rende narração curta ou longa, escreve em qualquer idioma e prepara os cortes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.82f)
                )
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = SignalCrimson,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.VideoLibrary,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isBusy) "Lendo quadros..." else "Escolher Vídeo",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickedVideoAnalysisCard(
    video: VideoMetadata,
    onChangeVideo: () -> Unit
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatTimeMs(video.durationMs)} • ${video.width}x${video.height} • ${video.frames.size} quadros lidos",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onChangeVideo,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Trocar")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FormatBadge(format = video.recommendedFormat)
                Text(
                    text = if (video.recommendedFormat == NarrationFormat.CURTA) {
                        "Ideal para narração rápida (Shorts)"
                    } else {
                        "Permite narração longa e aprofundada"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (video.frames.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(video.frames) { frame ->
                        Box(
                            modifier = Modifier
                                .width(84.dp)
                                .height(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            Image(
                                bitmap = frame.bitmap.asImageBitmap(),
                                contentDescription = "Quadro ${formatTimeMs(frame.timestampMs)}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Text(
                                text = formatTimeMs(frame.timestampMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioConfigCard(
    selectedLanguage: String,
    selectedVibe: String,
    selectedFormat: NarrationFormat,
    selectedStyle: StyleProfile?,
    availableStyles: List<StyleProfile>,
    extraInstructions: String,
    onOpenLanguagePicker: () -> Unit,
    onSelectVibe: (String) -> Unit,
    onSelectFormat: (NarrationFormat) -> Unit,
    onSelectStyle: (StyleProfile?) -> Unit,
    onUpdateExtraInstructions: (String) -> Unit,
    onOpenStylesTab: () -> Unit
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Configuração da Narração", style = MaterialTheme.typography.titleLarge)
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .clickable(onClick = onOpenLanguagePicker)
                        .testTag("studio_language_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = "Idioma",
                            tint = ElectricCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(selectedLanguage, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = RetentionAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Duração da Narração", style = MaterialTheme.typography.titleMedium)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NarrationFormat.entries.forEach { fmt ->
                        val active = selectedFormat == fmt
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectFormat(fmt) }
                                .testTag("format_${fmt.name.lowercase()}_chip")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = fmt.labelPt,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) SignalCrimson else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = fmt.subtitlePt,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Style,
                            contentDescription = null,
                            tint = PulseMint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("DNA Viral Aplicado", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Estudar novo",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable(onClick = onOpenStylesTab)
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedStyle == null,
                        onClick = { onSelectStyle(null) },
                        label = { Text("Padrão Viral") }
                    )
                    availableStyles.forEach { style ->
                        FilterChip(
                            selected = selectedStyle?.id == style.id,
                            onClick = { onSelectStyle(style) },
                            label = { Text(style.name, maxLines = 1) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Vibe / Energia", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PresetVibes.forEach { vibe ->
                        FilterChip(
                            selected = selectedVibe == vibe,
                            onClick = { onSelectVibe(vibe) },
                            label = { Text(vibe) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = extraInstructions,
                onValueChange = onUpdateExtraInstructions,
                label = { Text("Contexto extra (opcional)") },
                placeholder = { Text("Ex.: foque no suspense final, evite palavras técnicas, destaque o erro...") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_extra_instructions_input")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeneratedScriptResultCard(
    project: VideoProject,
    onCopyScript: () -> Unit,
    onShareScript: () -> Unit,
    onOpenTeleprompter: () -> Unit,
    onOpenEditor: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FormatBadge(format = project.resolvedFormat)
                Text(
                    text = "${project.segments.size} cortes • ~${project.estimatedNarrationSeconds}s fala",
                    style = MaterialTheme.typography.labelSmall,
                    color = PulseMint
                )
            }

            if (project.formatReason.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = project.formatReason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(project.title, style = MaterialTheme.typography.headlineMedium)

            // Hook highlight
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "GANCHO (0–3s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = RetentionAmber
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = project.hookText,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }

            // Full narration
            Text("Narração Completa (${project.language})", style = MaterialTheme.typography.titleMedium)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = project.fullNarration,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(14.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onOpenTeleprompter,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_teleprompter_button")
                ) {
                    Icon(Icons.Filled.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Teleprompter")
                }
                IconButton(onClick = onCopyScript) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copiar roteiro")
                }
                IconButton(onClick = onShareScript) {
                    Icon(Icons.Filled.Share, contentDescription = "Compartilhar roteiro")
                }
            }

            if (project.thumbnailConcept.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Ideia de Thumbnail", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = project.thumbnailConcept,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (project.altTitles.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Títulos Alternativos", style = MaterialTheme.typography.titleMedium)
                    project.altTitles.forEach { alt ->
                        Text(
                            text = "• $alt",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (project.tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    project.tags.take(10).forEach { tag ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = onOpenEditor,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PulseMint,
                    contentColor = Color(0xFF042416)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("open_editor_from_result_button")
            ) {
                Icon(Icons.Filled.ContentCut, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Abrir no Editor com Cortes", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun buildShareText(project: VideoProject): String = buildString {
    appendLine(project.title)
    appendLine()
    appendLine("[GANCHO 0-3s]")
    appendLine(project.hookText)
    appendLine()
    appendLine("[NARRAÇÃO - ${project.language} - ${project.resolvedFormat.labelPt}]")
    appendLine(project.fullNarration)
    if (project.descriptionSeo.isNotBlank()) {
        appendLine()
        appendLine("[DESCRIÇÃO SEO]")
        appendLine(project.descriptionSeo)
    }
    if (project.tags.isNotEmpty()) {
        appendLine()
        appendLine(project.tags.joinToString(" ") { "#$it" })
    }
}
