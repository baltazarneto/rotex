package com.example.data

import android.content.Context
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID

const val LOCAL_MODE_UID = "local_device"

class LocalRoteiroStore(context: Context) {

    private val storeFile = File(context.applicationContext.filesDir, "roteirolab_local_store.json")
    private val mutex = Mutex()

    private val _styleProfiles = MutableStateFlow<List<StyleProfile>>(emptyList())
    val styleProfiles: StateFlow<List<StyleProfile>> = _styleProfiles.asStateFlow()

    private val _videoProjects = MutableStateFlow<List<VideoProject>>(emptyList())
    val videoProjects: StateFlow<List<VideoProject>> = _videoProjects.asStateFlow()

    init {
        loadFromDiskSync()
    }

    private fun loadFromDiskSync() {
        try {
            if (!storeFile.isFile) return
            val root = JSONObject(storeFile.readText(Charsets.UTF_8))

            val stylesArray = root.optJSONArray("styleProfiles") ?: JSONArray()
            val styles = buildList {
                for (i in 0 until stylesArray.length()) {
                    stylesArray.optJSONObject(i)?.let { add(parseStyle(it)) }
                }
            }.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }

            val projectsArray = root.optJSONArray("videoProjects") ?: JSONArray()
            val projects = buildList {
                for (i in 0 until projectsArray.length()) {
                    projectsArray.optJSONObject(i)?.let { add(parseProject(it)) }
                }
            }.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }

            _styleProfiles.value = styles
            _videoProjects.value = projects
        } catch (_: Exception) {
            _styleProfiles.value = emptyList()
            _videoProjects.value = emptyList()
        }
    }

    private suspend fun persistToDisk(
        styles: List<StyleProfile>,
        projects: List<VideoProject>
    ) = withContext(Dispatchers.IO) {
        val root = JSONObject().apply {
            put("styleProfiles", JSONArray().apply { styles.forEach { put(serializeStyle(it)) } })
            put("videoProjects", JSONArray().apply { projects.forEach { put(serializeProject(it)) } })
        }
        val tmpFile = File(storeFile.parentFile, "${storeFile.name}.tmp")
        tmpFile.writeText(root.toString(), Charsets.UTF_8)
        if (!tmpFile.renameTo(storeFile)) {
            storeFile.writeText(root.toString(), Charsets.UTF_8)
            tmpFile.delete()
        }
    }

    suspend fun saveStyleProfile(profile: StyleProfile): Result<String> {
        return try {
            mutex.withLock {
                val now = Timestamp(Date())
                val id = profile.id.ifBlank { UUID.randomUUID().toString() }
                val existing = _styleProfiles.value.firstOrNull { it.id == id }
                val saved = profile.copy(
                    id = id,
                    userId = LOCAL_MODE_UID,
                    name = profile.name.trim().ifBlank { "Estilo Viral" }.take(80),
                    sourceLabel = profile.sourceLabel.take(120),
                    language = profile.language.trim().ifBlank { "Português (BR)" }.take(40),
                    hookFormula = profile.hookFormula.take(600),
                    pacingStyle = profile.pacingStyle.take(600),
                    narrativeStructure = profile.narrativeStructure.take(1200),
                    toneOfVoice = profile.toneOfVoice.take(600),
                    ctaPattern = profile.ctaPattern.take(500),
                    viralRules = profile.viralRules.take(12).map { it.take(180) },
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now
                )
                val updated = (listOf(saved) + _styleProfiles.value.filterNot { it.id == id })
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                persistToDisk(updated, _videoProjects.value)
                _styleProfiles.value = updated
                Result.success(id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteStyleProfile(profileId: String): Result<Unit> {
        return try {
            mutex.withLock {
                val updated = _styleProfiles.value.filterNot { it.id == profileId }
                persistToDisk(updated, _videoProjects.value)
                _styleProfiles.value = updated
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveVideoProject(project: VideoProject): Result<String> {
        return try {
            mutex.withLock {
                val now = Timestamp(Date())
                val id = project.id.ifBlank { UUID.randomUUID().toString() }
                val existing = _videoProjects.value.firstOrNull { it.id == id }
                val safeSegments = project.segments.take(40).map { seg ->
                    seg.copy(
                        startMs = seg.startMs.coerceAtLeast(0L),
                        endMs = seg.endMs.coerceAtLeast(seg.startMs),
                        narration = seg.narration.take(600),
                        visualCue = seg.visualCue.take(240),
                        beatLabel = seg.beatLabel.take(32)
                    )
                }
                val saved = project.copy(
                    id = id,
                    userId = LOCAL_MODE_UID,
                    title = project.title.trim().ifBlank { "Vídeo Viral" }.take(120),
                    altTitles = project.altTitles.take(6).map { it.take(120) },
                    language = project.language.trim().ifBlank { "Português (BR)" }.take(40),
                    styleProfileName = project.styleProfileName.take(80),
                    sourceVideoUri = project.sourceVideoUri.take(600),
                    sourceDurationMs = project.sourceDurationMs.coerceIn(0L, 36000000L),
                    narrationAudioUri = project.narrationAudioUri.take(600),
                    exportedVideoUri = project.exportedVideoUri.take(600),
                    hookText = project.hookText.take(1000),
                    fullNarration = project.fullNarration.take(15000),
                    descriptionSeo = project.descriptionSeo.take(3000),
                    thumbnailConcept = project.thumbnailConcept.take(800),
                    tags = project.tags.take(20).map { it.take(40) },
                    segments = safeSegments,
                    status = project.resolvedStatus.name,
                    narrationFormat = project.resolvedFormat.name,
                    formatReason = project.formatReason.take(500),
                    estimatedNarrationSeconds = project.estimatedNarrationSeconds.coerceIn(0L, 36000L),
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now
                )
                val updated = (listOf(saved) + _videoProjects.value.filterNot { it.id == id })
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                persistToDisk(_styleProfiles.value, updated)
                _videoProjects.value = updated
                Result.success(id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteVideoProject(projectId: String): Result<Unit> {
        return try {
            mutex.withLock {
                val updated = _videoProjects.value.filterNot { it.id == projectId }
                persistToDisk(_styleProfiles.value, updated)
                _videoProjects.value = updated
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun serializeStyle(s: StyleProfile) = JSONObject().apply {
        put("id", s.id)
        put("userId", s.userId)
        put("name", s.name)
        put("sourceLabel", s.sourceLabel)
        put("language", s.language)
        put("hookFormula", s.hookFormula)
        put("pacingStyle", s.pacingStyle)
        put("narrativeStructure", s.narrativeStructure)
        put("toneOfVoice", s.toneOfVoice)
        put("ctaPattern", s.ctaPattern)
        put("viralRules", JSONArray(s.viralRules))
        put("createdAtMs", s.createdAt?.toDate()?.time ?: 0L)
        put("updatedAtMs", s.updatedAt?.toDate()?.time ?: 0L)
    }

    private fun parseStyle(obj: JSONObject): StyleProfile {
        val rules = obj.optJSONArray("viralRules")?.toStringList().orEmpty()
        return StyleProfile(
            id = obj.optString("id"),
            userId = obj.optString("userId", LOCAL_MODE_UID),
            name = obj.optString("name"),
            sourceLabel = obj.optString("sourceLabel"),
            language = obj.optString("language", "Português (BR)"),
            hookFormula = obj.optString("hookFormula"),
            pacingStyle = obj.optString("pacingStyle"),
            narrativeStructure = obj.optString("narrativeStructure"),
            toneOfVoice = obj.optString("toneOfVoice"),
            ctaPattern = obj.optString("ctaPattern"),
            viralRules = rules,
            createdAt = obj.optLong("createdAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) },
            updatedAt = obj.optLong("updatedAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) }
        )
    }

    private fun serializeProject(p: VideoProject) = JSONObject().apply {
        put("id", p.id)
        put("userId", p.userId)
        put("title", p.title)
        put("altTitles", JSONArray(p.altTitles))
        put("language", p.language)
        put("styleProfileName", p.styleProfileName)
        put("sourceVideoUri", p.sourceVideoUri)
        put("sourceDurationMs", p.sourceDurationMs)
        put("narrationAudioUri", p.narrationAudioUri)
        put("exportedVideoUri", p.exportedVideoUri)
        put("hookText", p.hookText)
        put("fullNarration", p.fullNarration)
        put("descriptionSeo", p.descriptionSeo)
        put("thumbnailConcept", p.thumbnailConcept)
        put("tags", JSONArray(p.tags))
        put("segments", JSONArray().apply {
            p.segments.forEach { seg ->
                put(JSONObject().apply {
                    put("startMs", seg.startMs)
                    put("endMs", seg.endMs)
                    put("narration", seg.narration)
                    put("visualCue", seg.visualCue)
                    put("beatLabel", seg.beatLabel)
                    put("enabled", seg.enabled)
                })
            }
        })
        put("status", p.status)
        put("keepOriginalAudio", p.keepOriginalAudio)
        put("narrationFormat", p.narrationFormat)
        put("formatReason", p.formatReason)
        put("estimatedNarrationSeconds", p.estimatedNarrationSeconds)
        put("createdAtMs", p.createdAt?.toDate()?.time ?: 0L)
        put("updatedAtMs", p.updatedAt?.toDate()?.time ?: 0L)
    }

    private fun parseProject(obj: JSONObject): VideoProject {
        val segArray = obj.optJSONArray("segments") ?: JSONArray()
        val segments = buildList {
            for (i in 0 until segArray.length()) {
                val s = segArray.optJSONObject(i) ?: continue
                add(
                    CutSegment(
                        startMs = s.optLong("startMs", 0L),
                        endMs = s.optLong("endMs", 0L),
                        narration = s.optString("narration"),
                        visualCue = s.optString("visualCue"),
                        beatLabel = s.optString("beatLabel", "CENA"),
                        enabled = s.optBoolean("enabled", true)
                    )
                )
            }
        }
        return VideoProject(
            id = obj.optString("id"),
            userId = obj.optString("userId", LOCAL_MODE_UID),
            title = obj.optString("title"),
            altTitles = obj.optJSONArray("altTitles")?.toStringList().orEmpty(),
            language = obj.optString("language", "Português (BR)"),
            styleProfileName = obj.optString("styleProfileName"),
            sourceVideoUri = obj.optString("sourceVideoUri"),
            sourceDurationMs = obj.optLong("sourceDurationMs", 0L),
            narrationAudioUri = obj.optString("narrationAudioUri"),
            exportedVideoUri = obj.optString("exportedVideoUri"),
            hookText = obj.optString("hookText"),
            fullNarration = obj.optString("fullNarration"),
            descriptionSeo = obj.optString("descriptionSeo"),
            thumbnailConcept = obj.optString("thumbnailConcept"),
            tags = obj.optJSONArray("tags")?.toStringList().orEmpty(),
            segments = segments,
            status = obj.optString("status", ProjectStatus.DRAFT.name),
            keepOriginalAudio = obj.optBoolean("keepOriginalAudio", false),
            narrationFormat = obj.optString("narrationFormat", NarrationFormat.AUTO.name),
            formatReason = obj.optString("formatReason"),
            estimatedNarrationSeconds = obj.optLong("estimatedNarrationSeconds", 0L),
            createdAt = obj.optLong("createdAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) },
            updatedAt = obj.optLong("updatedAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) }
        )
    }

    private fun JSONArray.toStringList(): List<String> = buildList {
        for (i in 0 until length()) {
            val value = optString(i)
            if (value.isNotEmpty()) add(value)
        }
    }
}
