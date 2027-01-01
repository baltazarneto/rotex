package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LoadUiState
import com.example.data.ProjectStatus
import com.example.data.VideoProject
import com.example.media.formatTimeMs
import com.example.ui.components.FormatBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.TeleprompterDialog
import com.example.ui.theme.SignalCrimson

@Composable
fun LibraryScreen(
    projectsState: LoadUiState<List<VideoProject>>,
    onOpenInStudio: (VideoProject) -> Unit,
    onOpenInEditor: (VideoProject) -> Unit,
    onDeleteProject: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<ProjectStatus?>(null) }
    var teleprompterProject by remember { mutableStateOf<VideoProject?>(null) }
    var deleteCandidate by remember { mutableStateOf<VideoProject?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Buscar por título ou idioma...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = statusFilter == null,
                onClick = { statusFilter = null },
                label = { Text("Todos") }
            )
            ProjectStatus.entries.forEach { st ->
                FilterChip(
                    selected = statusFilter == st,
                    onClick = { statusFilter = if (statusFilter == st) null else st },
                    label = { Text(st.labelPt) }
                )
            }
        }

        when (projectsState) {
            is LoadUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is LoadUiState.Error -> {
                Text(
                    text = projectsState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            is LoadUiState.Success -> {
                val filtered = remember(projectsState.data, searchQuery, statusFilter) {
                    projectsState.data.filter { proj ->
                        val matchesStatus = statusFilter == null || proj.resolvedStatus == statusFilter
                        val q = searchQuery.trim().lowercase()
                        val matchesQuery = q.isEmpty() ||
                            proj.title.lowercase().contains(q) ||
                            proj.language.lowercase().contains(q) ||
                            proj.styleProfileName.lowercase().contains(q)
                        matchesStatus && matchesQuery
                    }
                }

                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.VideoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "Nenhum projeto salvo encontrado",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Gere um roteiro no Estúdio para vê-lo sincronizado aqui.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 20.dp)
                    ) {
                        items(filtered, key = { it.id }) { proj ->
                            SavedProjectCard(
                                project = proj,
                                onOpenStudio = { onOpenInStudio(proj) },
                                onOpenEditor = { onOpenInEditor(proj) },
                                onTeleprompter = { teleprompterProject = proj },
                                onDelete = { deleteCandidate = proj }
                            )
                        }
                    }
                }
            }
        }
    }

    teleprompterProject?.let { proj ->
        TeleprompterDialog(
            title = proj.title,
            script = proj.fullNarration,
            onDismiss = { teleprompterProject = null }
        )
    }

    deleteCandidate?.let { proj ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Excluir projeto?") },
            text = { Text("O roteiro \"${proj.title}\" será removido permanentemente.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteProject(proj.id)
                    deleteCandidate = null
                }) {
                    Text("Excluir", color = SignalCrimson)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun SavedProjectCard(
    project: VideoProject,
    onOpenStudio: () -> Unit,
    onOpenEditor: () -> Unit,
    onTeleprompter: () -> Unit,
    onDelete: () -> Unit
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(status = project.resolvedStatus)
                    FormatBadge(format = project.resolvedFormat)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Excluir", tint = MaterialTheme.colorScheme.outline)
                }
            }

            Text(
                text = project.title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "${project.language} • ${formatTimeMs(project.sourceDurationMs)} • ${project.segments.size} cortes",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (project.hookText.isNotBlank()) {
                Text(
                    text = "\"${project.hookText}\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onOpenEditor,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Editar")
                }
                OutlinedButton(
                    onClick = onOpenStudio,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Roteiro")
                }
                IconButton(onClick = onTeleprompter) {
                    Icon(Icons.Filled.Subtitles, contentDescription = "Teleprompter")
                }
            }
        }
    }
}
