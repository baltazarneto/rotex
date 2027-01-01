package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.LOCAL_MODE_UID
import com.example.data.LoadUiState
import com.example.data.StudioTab
import com.example.data.onGoogleSignInClicked
import com.example.data.signOut
import com.example.firebase.configureAppCheck
import com.example.ui.RoteiroViewModel
import com.example.ui.components.BannerMessage
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.StylesScreen
import com.example.ui.theme.RoteiroLabTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            RoteiroLabTheme {
                RoteiroLabAppRoot()
            }
        }
    }
}

@Composable
private fun RoteiroLabAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val sessionUid = user?.uid ?: LOCAL_MODE_UID
    val isCloudMode = user != null

    key(sessionUid) {
        StudioShell(
            uid = sessionUid,
            isCloudMode = isCloudMode,
            userEmail = user?.email,
            onAuthChanged = { currentUser = Firebase.auth.currentUser }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioShell(
    uid: String,
    isCloudMode: Boolean,
    userEmail: String?,
    onAuthChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var showCloudDialog by remember { mutableStateOf(false) }

    val viewModel: RoteiroViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                RoteiroViewModel(
                    uid = uid,
                    isCloudMode = isCloudMode,
                    appContext = context.applicationContext
                )
            }
        }
    )

    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val pickedVideo by viewModel.pickedVideo.collectAsStateWithLifecycle()
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val selectedVibe by viewModel.selectedVibe.collectAsStateWithLifecycle()
    val selectedFormat by viewModel.selectedFormat.collectAsStateWithLifecycle()
    val selectedStyle by viewModel.selectedStyleProfile.collectAsStateWithLifecycle()
    val extraInstructions by viewModel.extraInstructions.collectAsStateWithLifecycle()
    val isAnalyzingVideo by viewModel.isAnalyzingVideo.collectAsStateWithLifecycle()
    val isGeneratingScript by viewModel.isGeneratingScript.collectAsStateWithLifecycle()
    val referenceVideo by viewModel.referenceVideo.collectAsStateWithLifecycle()
    val isStudyingStyle by viewModel.isStudyingStyle.collectAsStateWithLifecycle()
    val stylesState by viewModel.styleProfilesState.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val pickedAudio by viewModel.pickedAudio.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    if (activeTab != StudioTab.STUDIO) {
        BackHandler { viewModel.selectTab(StudioTab.STUDIO) }
    }

    if (showCloudDialog) {
        AlertDialog(
            onDismissRequest = { showCloudDialog = false },
            title = { Text("Backup na nuvem (opcional)") },
            text = {
                Text(
                    "Você já pode usar tudo sem conta — seus roteiros e estilos ficam salvos neste aparelho. Conecte uma conta Google apenas se quiser sincronizar na nuvem."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCloudDialog = false
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = { onAuthChanged() },
                            onAuthError = { msg -> viewModel.showFeedback(msg) },
                            scope = scope
                        )
                    },
                    modifier = Modifier.testTag("optional_google_signin_button")
                ) {
                    Text("Conectar Google")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloudDialog = false }) {
                    Text("Continuar sem conta")
                }
            }
        )
    }

    val availableStyles = (stylesState as? LoadUiState.Success)?.data.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "RoteiroLab",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = if (isCloudMode && !userEmail.isNullOrBlank()) {
                                    "${activeTab.labelPt} • Nuvem"
                                } else {
                                    activeTab.labelPt
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    actions = {
                        if (isCloudMode) {
                            IconButton(
                                onClick = {
                                    signOut(credentialManager, scope) {
                                        onAuthChanged()
                                    }
                                },
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Logout,
                                    contentDescription = "Desconectar da nuvem"
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { showCloudDialog = true },
                                modifier = Modifier.testTag("cloud_sync_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudUpload,
                                    contentDescription = "Sincronizar com conta Google (opcional)"
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        StudioTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.labelPt
                                    )
                                },
                                label = { Text(tab.labelPt) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        StudioTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.labelPt
                                    )
                                },
                                label = { Text(tab.labelPt) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 780.dp)
                            .fillMaxSize()
                    ) {
                        if (!errorMessage.isNullOrBlank()) {
                            BannerMessage(
                                message = errorMessage.orEmpty(),
                                isError = true,
                                onDismiss = { viewModel.clearError() },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        } else if (!feedbackMessage.isNullOrBlank()) {
                            BannerMessage(
                                message = feedbackMessage.orEmpty(),
                                isError = false,
                                onDismiss = { viewModel.clearFeedback() },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            when (activeTab) {
                                StudioTab.STUDIO -> StudioScreen(
                                    pickedVideo = pickedVideo,
                                    selectedLanguage = selectedLanguage,
                                    selectedVibe = selectedVibe,
                                    selectedFormat = selectedFormat,
                                    selectedStyle = selectedStyle,
                                    availableStyles = availableStyles,
                                    extraInstructions = extraInstructions,
                                    activeProject = activeProject,
                                    isAnalyzingVideo = isAnalyzingVideo,
                                    isGeneratingScript = isGeneratingScript,
                                    onVideoPicked = viewModel::onUserVideoPicked,
                                    onSelectLanguage = viewModel::selectLanguage,
                                    onSelectVibe = viewModel::selectVibe,
                                    onSelectFormat = viewModel::selectFormat,
                                    onSelectStyle = viewModel::selectStyleProfile,
                                    onUpdateExtraInstructions = viewModel::updateExtraInstructions,
                                    onGenerateScript = viewModel::generateViralScript,
                                    onOpenEditor = viewModel::openProjectInEditor,
                                    onOpenStylesTab = { viewModel.selectTab(StudioTab.STYLES) },
                                    onNotify = viewModel::showFeedback
                                )

                                StudioTab.EDITOR -> EditorScreen(
                                    project = activeProject,
                                    pickedAudio = pickedAudio,
                                    exportState = exportState,
                                    onPickAudio = viewModel::onNarrationAudioPicked,
                                    onToggleKeepOriginalAudio = viewModel::updateKeepOriginalAudio,
                                    onUpdateSegment = viewModel::updateSegment,
                                    onAddSegment = viewModel::addCutSegment,
                                    onRemoveSegment = viewModel::removeCutSegment,
                                    onAutoFitToNarration = viewModel::autoFitCutsToNarration,
                                    onSaveEdits = viewModel::saveActiveProjectEdits,
                                    onExportVideo = viewModel::exportEditedVideo,
                                    onCancelExport = viewModel::cancelExport,
                                    onShareExported = viewModel::createShareVideoIntent,
                                    onGoToStudio = { viewModel.selectTab(StudioTab.STUDIO) }
                                )

                                StudioTab.STYLES -> StylesScreen(
                                    referenceVideo = referenceVideo,
                                    defaultLanguage = selectedLanguage,
                                    isStudying = isStudyingStyle,
                                    stylesState = stylesState,
                                    selectedStyleId = selectedStyle?.id,
                                    onPickReferenceVideo = viewModel::onReferenceVideoPicked,
                                    onAnalyzeReference = viewModel::studyReferenceAndSave,
                                    onUseStyleInStudio = { profile ->
                                        viewModel.selectStyleProfile(profile)
                                        viewModel.selectTab(StudioTab.STUDIO)
                                    },
                                    onDeleteStyle = viewModel::deleteStyleProfile
                                )

                                StudioTab.LIBRARY -> LibraryScreen(
                                    projectsState = projectsState,
                                    onOpenInStudio = viewModel::openProjectInStudio,
                                    onOpenInEditor = viewModel::openProjectInEditor,
                                    onDeleteProject = viewModel::deleteProject
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: StudioTab, selected: Boolean) = when (tab) {
    StudioTab.STUDIO -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
    StudioTab.EDITOR -> if (selected) Icons.Filled.ContentCut else Icons.Outlined.ContentCut
    StudioTab.STYLES -> if (selected) Icons.Filled.Psychology else Icons.Outlined.Psychology
    StudioTab.LIBRARY -> if (selected) Icons.Filled.VideoLibrary else Icons.Outlined.VideoLibrary
}
