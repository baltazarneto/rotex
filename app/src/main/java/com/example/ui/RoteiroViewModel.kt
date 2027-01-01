package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ViralAiService
import com.example.data.AudioMetadata
import com.example.data.CutSegment
import com.example.data.ExportState
import com.example.data.LoadUiState
import com.example.data.LocalRoteiroStore
import com.example.data.NarrationFormat
import com.example.data.PresetLanguages
import com.example.data.PresetVibes
import com.example.data.ProjectStatus
import com.example.data.RoteiroRepository
import com.example.data.StudioTab
import com.example.data.StyleProfile
import com.example.data.VideoMetadata
import com.example.data.VideoProject
import com.example.data.estimateSpeakingSeconds
import com.example.media.VideoEditorEngine
import com.example.media.VideoFrameExtractor
import com.google.firebase.ai.type.ServerException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

private const val TAG = "RoteiroViewModel"

class RoteiroViewModel(
    private val uid: String,
    private val isCloudMode: Boolean,
    private val appContext: Context,
    private val aiService: ViralAiService = ViralAiService()
) : ViewModel() {

    private val repository: RoteiroRepository by lazy { RoteiroRepository(appContext) }
    private val localStore: LocalRoteiroStore by lazy { LocalRoteiroStore(appContext) }
    private val editorEngine = VideoEditorEngine(appContext)

    val styleProfilesState: StateFlow<LoadUiState<List<StyleProfile>>> =
        (if (isCloudMode) repository.observeStyleProfiles(uid) else localStore.styleProfiles)
            .map<List<StyleProfile>, LoadUiState<List<StyleProfile>>> { LoadUiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(LoadUiState.Error(fsError?.message ?: error.message ?: "Erro ao carregar estilos."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = LoadUiState.Loading
            )

    val projectsState: StateFlow<LoadUiState<List<VideoProject>>> =
        (if (isCloudMode) repository.observeVideoProjects(uid) else localStore.videoProjects)
            .map<List<VideoProject>, LoadUiState<List<VideoProject>>> { LoadUiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(LoadUiState.Error(fsError?.message ?: error.message ?: "Erro ao carregar projetos."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = LoadUiState.Loading
            )

    private val _activeTab = MutableStateFlow(StudioTab.STUDIO)
    val activeTab: StateFlow<StudioTab> = _activeTab.asStateFlow()

    // Studio state
    private val _pickedVideo = MutableStateFlow<VideoMetadata?>(null)
    val pickedVideo: StateFlow<VideoMetadata?> = _pickedVideo.asStateFlow()

    private val _selectedLanguage = MutableStateFlow(PresetLanguages.first())
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private val _selectedVibe = MutableStateFlow(PresetVibes.first())
    val selectedVibe: StateFlow<String> = _selectedVibe.asStateFlow()

    private val _selectedFormat = MutableStateFlow(NarrationFormat.AUTO)
    val selectedFormat: StateFlow<NarrationFormat> = _selectedFormat.asStateFlow()

    private val _selectedStyleProfile = MutableStateFlow<StyleProfile?>(null)
    val selectedStyleProfile: StateFlow<StyleProfile?> = _selectedStyleProfile.asStateFlow()

    private val _extraInstructions = MutableStateFlow("")
    val extraInstructions: StateFlow<String> = _extraInstructions.asStateFlow()

    private val _isAnalyzingVideo = MutableStateFlow(false)
    val isAnalyzingVideo: StateFlow<Boolean> = _isAnalyzingVideo.asStateFlow()

    private val _isGeneratingScript = MutableStateFlow(false)
    val isGeneratingScript: StateFlow<Boolean> = _isGeneratingScript.asStateFlow()

    // Reference Style Study state
    private val _referenceVideo = MutableStateFlow<VideoMetadata?>(null)
    val referenceVideo: StateFlow<VideoMetadata?> = _referenceVideo.asStateFlow()

    private val _isStudyingStyle = MutableStateFlow(false)
    val isStudyingStyle: StateFlow<Boolean> = _isStudyingStyle.asStateFlow()

    // Active Editor Project state
    private val _activeProject = MutableStateFlow<VideoProject?>(null)
    val activeProject: StateFlow<VideoProject?> = _activeProject.asStateFlow()

    private val _pickedAudio = MutableStateFlow<AudioMetadata?>(null)
    val pickedAudio: StateFlow<AudioMetadata?> = _pickedAudio.asStateFlow()

    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun selectTab(tab: StudioTab) {
        _activeTab.value = tab
    }

    fun selectLanguage(language: String) {
        val cleaned = language.trim()
        if (cleaned.isNotEmpty()) {
            _selectedLanguage.value = cleaned.take(40)
        }
    }

    fun selectVibe(vibe: String) {
        _selectedVibe.value = vibe
    }

    fun selectFormat(format: NarrationFormat) {
        _selectedFormat.value = format
    }

    fun selectStyleProfile(profile: StyleProfile?) {
        _selectedStyleProfile.value = profile
    }

    fun updateExtraInstructions(text: String) {
        _extraInstructions.value = text.take(1000)
    }

    fun showFeedback(message: String) {
        _errorMessage.value = null
        _feedbackMessage.value = message
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun onUserVideoPicked(uri: Uri) {
        viewModelScope.launch {
            _isAnalyzingVideo.value = true
            _errorMessage.value = null
            try {
                tryGrantReadPermission(uri)
                val metadata = VideoFrameExtractor.inspectAndExtractFrames(
                    context = appContext,
                    uri = uri,
                    targetFrameCount = 8,
                    maxDimensionPx = 512
                )
                _pickedVideo.value = metadata
                val suggestion = if (metadata.recommendedFormat == NarrationFormat.CURTA) {
                    "Curta (Shorts)"
                } else {
                    "Longa (Completa)"
                }
                _feedbackMessage.value = "Vídeo analisado (${metadata.frames.size} quadros). Sugestão inicial: narração $suggestion."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error inspecting user video", e)
                _errorMessage.value = e.localizedMessage ?: "Erro ao ler o vídeo da galeria."
            } finally {
                _isAnalyzingVideo.value = false
            }
        }
    }

    fun onReferenceVideoPicked(uri: Uri) {
        viewModelScope.launch {
            _isStudyingStyle.value = true
            _errorMessage.value = null
            try {
                tryGrantReadPermission(uri)
                val metadata = VideoFrameExtractor.inspectAndExtractFrames(
                    context = appContext,
                    uri = uri,
                    targetFrameCount = 8,
                    maxDimensionPx = 512
                )
                _referenceVideo.value = metadata
                _feedbackMessage.value = "Referência carregada (${metadata.frames.size} quadros). Pronto para extrair o DNA Viral."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error inspecting reference video", e)
                _errorMessage.value = e.localizedMessage ?: "Erro ao carregar vídeo de referência."
            } finally {
                _isStudyingStyle.value = false
            }
        }
    }

    fun studyReferenceAndSave(
        channelHint: String,
        optionalTranscript: String,
        targetLanguage: String
    ) {
        val refVideo = _referenceVideo.value ?: run {
            _errorMessage.value = "Selecione um vídeo de referência da galeria primeiro."
            return
        }
        viewModelScope.launch {
            _isStudyingStyle.value = true
            _errorMessage.value = null
            try {
                val learned = aiService.analyzeReferenceVideo(
                    video = refVideo,
                    channelNameOrHint = channelHint.trim(),
                    optionalTranscript = optionalTranscript.trim(),
                    targetLanguage = targetLanguage.ifBlank { _selectedLanguage.value }
                )
                val saveResult = saveStyleProfileData(learned)
                saveResult.fold(
                    onSuccess = { newId ->
                        _selectedStyleProfile.value = learned.copy(id = newId)
                        _referenceVideo.value = null
                        _feedbackMessage.value = "DNA Viral \"${learned.name}\" salvo e selecionado no Estúdio!"
                    },
                    onFailure = { err ->
                        _errorMessage.value = "Erro ao salvar estilo: ${err.localizedMessage ?: "verifique sua conexão."}"
                    }
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Style analysis timed out", e)
                _errorMessage.value = "A análise demorou demais. Tente novamente com um vídeo menor."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Style analysis failed", e)
                _errorMessage.value = formatAiError(e)
            } finally {
                _isStudyingStyle.value = false
            }
        }
    }

    fun deleteStyleProfile(profileId: String) {
        viewModelScope.launch {
            deleteStyleProfileData(profileId).fold(
                onSuccess = {
                    if (_selectedStyleProfile.value?.id == profileId) {
                        _selectedStyleProfile.value = null
                    }
                    _feedbackMessage.value = "Estilo removido."
                },
                onFailure = {
                    _errorMessage.value = it.localizedMessage ?: "Falha ao remover estilo."
                }
            )
        }
    }

    fun generateViralScript() {
        val video = _pickedVideo.value ?: run {
            _errorMessage.value = "Selecione um vídeo da galeria antes de gerar o roteiro."
            return
        }
        viewModelScope.launch {
            _isGeneratingScript.value = true
            _errorMessage.value = null
            try {
                val generated = aiService.generateViralNarrationAndCuts(
                    video = video,
                    language = _selectedLanguage.value,
                    vibe = _selectedVibe.value,
                    formatPreference = _selectedFormat.value,
                    styleProfile = _selectedStyleProfile.value,
                    extraInstructions = _extraInstructions.value
                )

                val project = VideoProject(
                    title = generated.title,
                    altTitles = generated.altTitles,
                    language = _selectedLanguage.value,
                    styleProfileName = _selectedStyleProfile.value?.name.orEmpty(),
                    sourceVideoUri = video.uriString,
                    sourceDurationMs = video.durationMs,
                    hookText = generated.hookText,
                    fullNarration = generated.fullNarration,
                    descriptionSeo = generated.descriptionSeo,
                    thumbnailConcept = generated.thumbnailConcept,
                    tags = generated.tags,
                    segments = generated.segments,
                    status = ProjectStatus.SCRIPTED.name,
                    keepOriginalAudio = false,
                    narrationFormat = generated.recommendedFormat.name,
                    formatReason = generated.formatReason,
                    estimatedNarrationSeconds = generated.estimatedNarrationSeconds
                )

                val saveResult = saveVideoProjectData(project)
                saveResult.fold(
                    onSuccess = { newId ->
                        _activeProject.value = project.copy(id = newId)
                        _pickedAudio.value = null
                        _exportState.value = ExportState.Idle
                        _feedbackMessage.value = "Roteiro ${generated.recommendedFormat.labelPt.uppercase()} gerado com ${generated.segments.size} cortes!"
                    },
                    onFailure = { err ->
                        _activeProject.value = project
                        val targetLabel = if (isCloudMode) "na nuvem" else "no aparelho"
                        _errorMessage.value = "Roteiro criado, mas não foi possível salvar $targetLabel: ${err.localizedMessage}"
                    }
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Script generation timed out", e)
                _errorMessage.value = "A geração demorou demais. Tente novamente."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Script generation failed", e)
                _errorMessage.value = formatAiError(e)
            } finally {
                _isGeneratingScript.value = false
            }
        }
    }

    fun openProjectInEditor(project: VideoProject) {
        _activeProject.value = project
        _exportState.value = ExportState.Idle
        _activeTab.value = StudioTab.EDITOR
        if (project.narrationAudioUri.isNotBlank()) {
            viewModelScope.launch {
                try {
                    _pickedAudio.value = VideoFrameExtractor.inspectAudio(
                        appContext,
                        Uri.parse(project.narrationAudioUri)
                    )
                } catch (_: Exception) {
                    _pickedAudio.value = null
                }
            }
        } else {
            _pickedAudio.value = null
        }
    }

    fun openProjectInStudio(project: VideoProject) {
        _activeProject.value = project
        _activeTab.value = StudioTab.STUDIO
    }

    fun onNarrationAudioPicked(uri: Uri) {
        viewModelScope.launch {
            _errorMessage.value = null
            try {
                tryGrantReadPermission(uri)
                val audio = VideoFrameExtractor.inspectAudio(appContext, uri)
                _pickedAudio.value = audio
                val current = _activeProject.value
                if (current != null) {
                    val updated = current.copy(
                        narrationAudioUri = audio.uriString,
                        status = ProjectStatus.AUDIO_ADDED.name
                    )
                    _activeProject.value = updated
                    saveActiveProjectSilent(updated)
                }
                _feedbackMessage.value = "Narração carregada: ${audio.displayName}"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed picking audio", e)
                _errorMessage.value = e.localizedMessage ?: "Não foi possível carregar o áudio."
            }
        }
    }

    fun updateKeepOriginalAudio(keep: Boolean) {
        val current = _activeProject.value ?: return
        val updated = current.copy(keepOriginalAudio = keep)
        _activeProject.value = updated
        viewModelScope.launch { saveActiveProjectSilent(updated) }
    }

    fun updateSegment(index: Int, transform: (CutSegment) -> CutSegment) {
        val current = _activeProject.value ?: return
        if (index !in current.segments.indices) return
        val maxMs = current.sourceDurationMs.coerceAtLeast(1000L)
        val updatedList = current.segments.toMutableList()
        val raw = transform(updatedList[index])
        val start = raw.startMs.coerceIn(0L, (maxMs - 400L).coerceAtLeast(0L))
        val end = raw.endMs.coerceIn(start + 300L, maxMs)
        updatedList[index] = raw.copy(startMs = start, endMs = end)
        val rebuiltNarration = updatedList.filter { it.enabled }.joinToString("\n\n") { it.narration.trim() }
        val updated = current.copy(
            segments = updatedList,
            fullNarration = if (rebuiltNarration.isNotBlank()) rebuiltNarration else current.fullNarration,
            estimatedNarrationSeconds = estimateSpeakingSeconds(
                rebuiltNarration.ifBlank { current.fullNarration },
                current.resolvedFormat
            )
        )
        _activeProject.value = updated
    }

    fun addCutSegment() {
        val current = _activeProject.value ?: return
        val maxMs = current.sourceDurationMs.coerceAtLeast(3000L)
        val lastEnd = current.segments.maxOfOrNull { it.endMs } ?: 0L
        val start = if (lastEnd + 1500L < maxMs) lastEnd else (maxMs - 2500L).coerceAtLeast(0L)
        val end = (start + 2500L).coerceAtMost(maxMs)
        val newSeg = CutSegment(
            startMs = start,
            endMs = end.coerceAtLeast(start + 400L),
            narration = "Nova fala de impacto para este corte.",
            visualCue = "Corte dinâmico",
            beatLabel = "CENA",
            enabled = true
        )
        _activeProject.value = current.copy(segments = current.segments + newSeg)
    }

    fun removeCutSegment(index: Int) {
        val current = _activeProject.value ?: return
        if (current.segments.size <= 1 || index !in current.segments.indices) return
        val updatedList = current.segments.toMutableList().apply { removeAt(index) }
        _activeProject.value = current.copy(segments = updatedList)
    }

    fun autoFitCutsToNarration() {
        val current = _activeProject.value ?: return
        val audio = _pickedAudio.value ?: run {
            _errorMessage.value = "Faça upload do áudio da narração antes de sincronizar os cortes."
            return
        }
        val active = current.segments.filter { it.enabled }
        if (active.isEmpty()) return
        val targetMs = audio.durationMs.coerceIn(1000L, current.sourceDurationMs.coerceAtLeast(1000L))
        val currentTotal = active.sumOf { it.durationMs }.coerceAtLeast(1L)
        val ratio = targetMs.toDouble() / currentTotal.toDouble()
        var cursorMs = 0L
        val maxMs = current.sourceDurationMs.coerceAtLeast(targetMs)
        val rescaled = current.segments.map { seg ->
            if (!seg.enabled) {
                seg
            } else {
                val segDur = (seg.durationMs * ratio).roundToLong().coerceAtLeast(400L)
                val start = cursorMs.coerceAtMost((maxMs - 400L).coerceAtLeast(0L))
                val end = (start + segDur).coerceAtMost(maxMs)
                cursorMs = end
                seg.copy(startMs = start, endMs = end.coerceAtLeast(start + 300L))
            }
        }
        val updated = current.copy(segments = rescaled)
        _activeProject.value = updated
        viewModelScope.launch { saveActiveProjectSilent(updated) }
        _feedbackMessage.value = "Cortes ajustados automaticamente para acompanhar os ${audio.durationMs / 1000}s da narração!"
    }

    fun saveActiveProjectEdits() {
        val current = _activeProject.value ?: return
        viewModelScope.launch {
            saveVideoProjectData(current).fold(
                onSuccess = { id ->
                    _activeProject.value = current.copy(id = id)
                    _feedbackMessage.value = if (isCloudMode) {
                        "Alterações salvas na nuvem!"
                    } else {
                        "Alterações salvas no aparelho!"
                    }
                },
                onFailure = {
                    _errorMessage.value = it.localizedMessage ?: "Falha ao salvar alterações."
                }
            )
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            deleteVideoProjectData(projectId).fold(
                onSuccess = {
                    if (_activeProject.value?.id == projectId) {
                        _activeProject.value = null
                    }
                    _feedbackMessage.value = "Projeto excluído."
                },
                onFailure = {
                    _errorMessage.value = it.localizedMessage ?: "Falha ao excluir projeto."
                }
            )
        }
    }

    fun exportEditedVideo() {
        val project = _activeProject.value ?: run {
            _errorMessage.value = "Nenhum projeto aberto no editor."
            return
        }
        if (project.sourceVideoUri.isBlank()) {
            _errorMessage.value = "Selecione um vídeo da galeria para exportar."
            return
        }

        _exportState.value = ExportState.Exporting(progressPercent = 0)
        _errorMessage.value = null

        editorEngine.exportEditedVideo(
            sourceVideoUri = Uri.parse(project.sourceVideoUri),
            segments = project.segments,
            narrationAudioUri = _pickedAudio.value?.uriString?.takeIf { it.isNotBlank() }?.let(Uri::parse),
            narrationDurationMs = _pickedAudio.value?.durationMs ?: 0L,
            keepOriginalAudio = project.keepOriginalAudio,
            outputBaseName = project.title,
            onProgress = { pct ->
                _exportState.value = ExportState.Exporting(pct)
            },
            onCompleted = { uri, savedToGallery, sizeBytes ->
                _exportState.value = ExportState.Completed(
                    outputUri = uri.toString(),
                    gallerySaved = savedToGallery,
                    fileSizeBytes = sizeBytes
                )
                val updated = project.copy(
                    exportedVideoUri = uri.toString(),
                    status = ProjectStatus.EXPORTED.name
                )
                _activeProject.value = updated
                viewModelScope.launch { saveActiveProjectSilent(updated) }
                _feedbackMessage.value = if (savedToGallery) {
                    "Vídeo editado salvo em Movies/RoteiroLab!"
                } else {
                    "Vídeo editado pronto para compartilhar!"
                }
            },
            onError = { message ->
                _exportState.value = ExportState.Error(message)
            }
        )
    }

    fun cancelExport() {
        editorEngine.cancel()
        _exportState.value = ExportState.Idle
    }

    fun createShareVideoIntent(uriString: String): Intent? {
        return try {
            editorEngine.createShareIntent(Uri.parse(uriString))
        } catch (e: Exception) {
            _errorMessage.value = "Não foi possível preparar o compartilhamento do vídeo."
            null
        }
    }

    private suspend fun saveStyleProfileData(profile: StyleProfile): Result<String> =
        if (isCloudMode) repository.saveStyleProfile(profile) else localStore.saveStyleProfile(profile)

    private suspend fun deleteStyleProfileData(profileId: String): Result<Unit> =
        if (isCloudMode) repository.deleteStyleProfile(profileId) else localStore.deleteStyleProfile(profileId)

    private suspend fun saveVideoProjectData(project: VideoProject): Result<String> =
        if (isCloudMode) repository.saveVideoProject(project) else localStore.saveVideoProject(project)

    private suspend fun deleteVideoProjectData(projectId: String): Result<Unit> =
        if (isCloudMode) repository.deleteVideoProject(projectId) else localStore.deleteVideoProject(projectId)

    private suspend fun saveActiveProjectSilent(project: VideoProject) {
        if (project.title.isBlank()) return
        saveVideoProjectData(project).onSuccess { id ->
            if (_activeProject.value?.id.isNullOrBlank()) {
                _activeProject.value = _activeProject.value?.copy(id = id)
            }
        }
    }

    private fun tryGrantReadPermission(uri: Uri) {
        try {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
            // Photo Picker URIs may be read-only for the session without persistable flags.
        }
    }

    private fun formatAiError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        return when {
            e is ServerException && raw.contains("403") ->
                "Acesso negado pelo App Check (403). Verifique a configuração do Firebase AI Logic."
            raw.contains("429") || raw.contains("quota", ignoreCase = true) ->
                "Limite temporário da IA atingido. Aguarde alguns instantes e tente novamente."
            else -> raw.ifBlank { "Erro ao gerar conteúdo com a IA. Tente novamente." }
        }
    }

    override fun onCleared() {
        super.onCleared()
        editorEngine.cancel()
    }
}
