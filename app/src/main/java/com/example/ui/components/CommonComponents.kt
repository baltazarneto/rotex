package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.NarrationFormat
import com.example.data.PresetLanguages
import com.example.data.ProjectStatus
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanSoft
import com.example.ui.theme.PulseMint
import com.example.ui.theme.PulseMintSoft
import com.example.ui.theme.RetentionAmber
import com.example.ui.theme.RetentionAmberSoft
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonSoft
import com.example.ui.theme.StudioObsidian
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun StatusPill(
    status: ProjectStatus,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        ProjectStatus.DRAFT -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
        ProjectStatus.SCRIPTED -> RetentionAmberSoft to RetentionAmber
        ProjectStatus.AUDIO_ADDED -> ElectricCyanSoft to ElectricCyan
        ProjectStatus.EXPORTED -> PulseMintSoft to PulseMint
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(99.dp)
    ) {
        Text(
            text = status.labelPt.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun FormatBadge(
    format: NarrationFormat,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (format) {
        NarrationFormat.CURTA -> SignalCrimsonSoft to SignalCrimson
        NarrationFormat.LONGA -> ElectricCyanSoft to ElectricCyan
        NarrationFormat.AUTO -> RetentionAmberSoft to RetentionAmber
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(99.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
    ) {
        Text(
            text = when (format) {
                NarrationFormat.CURTA -> "CURTA • SHORTS"
                NarrationFormat.LONGA -> "LONGA • COMPLETA"
                NarrationFormat.AUTO -> "AUTO"
            },
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanguagePickerDialog(
    currentLanguage: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    var customLang by remember { mutableStateOf(if (currentLanguage in PresetLanguages) "" else currentLanguage) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Idioma da Narração",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Fechar")
                    }
                }

                Text(
                    text = "Escolha um idioma ou digite qualquer língua do mundo:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PresetLanguages.forEach { lang ->
                        FilterChip(
                            selected = currentLanguage.equals(lang, ignoreCase = true),
                            onClick = {
                                onSelect(lang)
                                onDismiss()
                            },
                            label = { Text(lang) }
                        )
                    }
                }

                OutlinedTextField(
                    value = customLang,
                    onValueChange = { customLang = it.take(40) },
                    label = { Text("Outro idioma (ex.: Русский, Polski, Türkçe)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_language_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Cancelar")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = customLang.isNotBlank(),
                        onClick = {
                            onSelect(customLang.trim())
                            onDismiss()
                        },
                        modifier = Modifier.testTag("confirm_custom_language_button")
                    ) {
                        Text("Usar Idioma")
                    }
                }
            }
        }
    }
}

@Composable
fun TeleprompterDialog(
    title: String,
    script: String,
    onDismiss: () -> Unit
) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    var isPlaying by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1.2f) }
    var fontSizeSp by remember { mutableFloatStateOf(26f) }

    LaunchedEffect(isPlaying, speed) {
        while (isPlaying) {
            scrollState.animateScrollBy(speed * 18f)
            if (scrollState.value >= scrollState.maxValue) {
                isPlaying = false
                break
            }
            delay(120L)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(StudioObsidian)
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TELEPROMPTER",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1
                    )
                }
                IconButton(onClick = {
                    isPlaying = false
                    scope.launch { scrollState.scrollTo(0) }
                }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Voltar ao início")
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Fechar teleprompter")
                }
            }

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF0A0B0F), RoundedCornerShape(20.dp))
                    .padding(horizontal = 20.dp, vertical = 24.dp)
            ) {
                Text(
                    text = script,
                    fontSize = fontSizeSp.sp,
                    lineHeight = (fontSizeSp * 1.48f).sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                )
            }

            Spacer(Modifier.height(16.dp))

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(52.dp)
                                .clickable { isPlaying = !isPlaying }
                                .testTag("teleprompter_play_toggle")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pausar" else "Iniciar",
                                    tint = Color.White
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Velocidade: ${String.format("%.1f", speed)}x",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Slider(
                                value = speed,
                                onValueChange = { speed = it },
                                valueRange = 0.4f..3.5f
                            )
                        }
                    }

                    Text(
                        text = "Tamanho da fonte: ${fontSizeSp.toInt()}sp",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = fontSizeSp,
                        onValueChange = { fontSizeSp = it },
                        valueRange = 18f..38f
                    )
                }
            }
        }
    }
}

@Composable
fun BannerMessage(
    message: String,
    isError: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (isError) MaterialTheme.colorScheme.errorContainer else PulseMintSoft
    val fg = if (isError) MaterialTheme.colorScheme.onErrorContainer else PulseMint
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        color = bg,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = fg,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Fechar aviso",
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
