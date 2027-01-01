package com.example.data

import android.graphics.Bitmap
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ProjectStatus(val labelPt: String) {
    DRAFT("Rascunho"),
    SCRIPTED("Roteiro"),
    AUDIO_ADDED("Áudio"),
    EXPORTED("Exportado");

    companion object {
        fun fromRaw(raw: String?): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class StudioTab(val labelPt: String) {
    STUDIO("Estúdio"),
    EDITOR("Editor"),
    STYLES("Estilos"),
    LIBRARY("Salvos")
}

@Keep
@IgnoreExtraProperties
data class StyleProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val sourceLabel: String = "",
    val language: String = "Português (BR)",
    val hookFormula: String = "",
    val pacingStyle: String = "",
    val narrativeStructure: String = "",
    val toneOfVoice: String = "",
    val ctaPattern: String = "",
    val viralRules: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CutSegment(
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    val narration: String = "",
    val visualCue: String = "",
    val beatLabel: String = "CENA",
    val enabled: Boolean = true
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

enum class NarrationFormat(val labelPt: String, val subtitlePt: String) {
    AUTO("Auto", "IA decide"),
    CURTA("Curta", "Shorts / Rápida"),
    LONGA("Longa", "Completa / Profunda");

    companion object {
        fun fromRaw(raw: String?): NarrationFormat =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

@Keep
@IgnoreExtraProperties
data class VideoProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val altTitles: List<String> = emptyList(),
    val language: String = "Português (BR)",
    val styleProfileName: String = "",
    val sourceVideoUri: String = "",
    val sourceDurationMs: Long = 0L,
    val narrationAudioUri: String = "",
    val exportedVideoUri: String = "",
    val hookText: String = "",
    val fullNarration: String = "",
    val descriptionSeo: String = "",
    val thumbnailConcept: String = "",
    val tags: List<String> = emptyList(),
    val segments: List<CutSegment> = emptyList(),
    val status: String = ProjectStatus.DRAFT.name,
    val keepOriginalAudio: Boolean = false,
    val narrationFormat: String = NarrationFormat.AUTO.name,
    val formatReason: String = "",
    val estimatedNarrationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedStatus: ProjectStatus get() = ProjectStatus.fromRaw(status)
    val resolvedFormat: NarrationFormat get() = NarrationFormat.fromRaw(narrationFormat)
    val enabledSegments: List<CutSegment> get() = segments.filter { it.enabled && it.endMs > it.startMs }
    val editedDurationMs: Long get() = enabledSegments.sumOf { it.durationMs }
}

data class ExtractedFrame(
    val timestampMs: Long,
    val bitmap: Bitmap
)

data class VideoMetadata(
    val uriString: String,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val hasAudioTrack: Boolean,
    val frames: List<ExtractedFrame>
) {
    val isShortFormVideo: Boolean get() = durationMs <= 62_000L
    val recommendedFormat: NarrationFormat
        get() = if (durationMs <= 65_000L) NarrationFormat.CURTA else NarrationFormat.LONGA
}

data class AudioMetadata(
    val uriString: String,
    val displayName: String,
    val durationMs: Long
)

data class GeneratedViralScript(
    val title: String,
    val altTitles: List<String>,
    val hookText: String,
    val fullNarration: String,
    val descriptionSeo: String,
    val thumbnailConcept: String,
    val tags: List<String>,
    val segments: List<CutSegment>,
    val recommendedFormat: NarrationFormat = NarrationFormat.CURTA,
    val formatReason: String = "",
    val estimatedNarrationSeconds: Long = 0L
)

fun estimateSpeakingSeconds(text: String, format: NarrationFormat = NarrationFormat.AUTO): Long {
    val words = text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    if (words == 0) return 0L
    // ~2.55 words/sec for punchy short narration, ~2.25 words/sec for dramatic long narration
    val wordsPerSec = when (format) {
        NarrationFormat.CURTA -> 2.55
        NarrationFormat.LONGA -> 2.25
        NarrationFormat.AUTO -> 2.4
    }
    return kotlin.math.ceil(words / wordsPerSec).toLong().coerceAtLeast(1L)
}

sealed interface LoadUiState<out T> {
    data object Loading : LoadUiState<Nothing>
    data class Success<T>(val data: T) : LoadUiState<T>
    data class Error(val message: String) : LoadUiState<Nothing>
}

sealed interface ExportState {
    data object Idle : ExportState
    data class Exporting(val progressPercent: Int) : ExportState
    data class Completed(val outputUri: String, val gallerySaved: Boolean, val fileSizeBytes: Long) : ExportState
    data class Error(val message: String) : ExportState
}

val PresetLanguages = listOf(
    "Português (BR)",
    "English (US)",
    "Español",
    "Français",
    "Deutsch",
    "Italiano",
    "日本語",
    "한국어",
    "العربية",
    "हिन्दी"
)

val PresetVibes = listOf(
    "Viral Explosivo",
    "Mistério & Tensão",
    "Curiosidade Rápida",
    "Documentário Épico",
    "Storytelling Emocionante",
    "Humor & Ironia",
    "Autoridade & Negócios"
)
