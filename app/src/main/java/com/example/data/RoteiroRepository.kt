package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class RoteiroRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Usuário precisa entrar com o Google para acessar os dados.")
    }

    private fun styleCollection(uid: String) =
        db.collection("users").document(uid).collection("styleProfiles")

    private fun projectCollection(uid: String) =
        db.collection("users").document(uid).collection("videoProjects")

    fun observeStyleProfiles(uid: String): Flow<List<StyleProfile>> = flow {
        require(uid.isNotBlank()) { "UID inválido" }
        val path = "users/$uid/styleProfiles"
        emitAll(
            styleCollection(uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StyleProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeVideoProjects(uid: String): Flow<List<VideoProject>> = flow {
        require(uid.isNotBlank()) { "UID inválido" }
        val path = "users/$uid/videoProjects"
        emitAll(
            projectCollection(uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VideoProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveStyleProfile(profile: StyleProfile): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/styleProfiles"
        return try {
            val uid = requireUserId()
            val docRef = styleCollection(uid).document()
            docPath = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "name" to profile.name.trim().ifBlank { "Estilo Viral" }.take(80),
                "sourceLabel" to profile.sourceLabel.take(120),
                "language" to profile.language.trim().ifBlank { "Português (BR)" }.take(40),
                "hookFormula" to profile.hookFormula.take(600),
                "pacingStyle" to profile.pacingStyle.take(600),
                "narrativeStructure" to profile.narrativeStructure.take(1200),
                "toneOfVoice" to profile.toneOfVoice.take(600),
                "ctaPattern" to profile.ctaPattern.take(500),
                "viralRules" to profile.viralRules.take(12).map { it.take(180) },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStyleProfile(profileId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/styleProfiles/$profileId"
        return try {
            val uid = requireUserId()
            require(profileId.isNotBlank()) { "ID de estilo inválido" }
            val docRef = styleCollection(uid).document(profileId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveVideoProject(project: VideoProject): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/videoProjects"
        return try {
            val uid = requireUserId()
            val docRef = if (project.id.isNotBlank()) {
                projectCollection(uid).document(project.id)
            } else {
                projectCollection(uid).document()
            }
            docPath = docRef.path

            val safeSegments = project.segments.take(40).map { seg ->
                mapOf(
                    "startMs" to seg.startMs.coerceAtLeast(0L),
                    "endMs" to seg.endMs.coerceAtLeast(seg.startMs),
                    "narration" to seg.narration.take(600),
                    "visualCue" to seg.visualCue.take(240),
                    "beatLabel" to seg.beatLabel.take(32),
                    "enabled" to seg.enabled
                )
            }

            if (project.id.isNotBlank()) {
                val updates = mapOf<String, Any?>(
                    "title" to project.title.trim().ifBlank { "Vídeo Viral" }.take(120),
                    "altTitles" to project.altTitles.take(6).map { it.take(120) },
                    "language" to project.language.trim().ifBlank { "Português (BR)" }.take(40),
                    "styleProfileName" to project.styleProfileName.take(80),
                    "sourceVideoUri" to project.sourceVideoUri.take(600),
                    "sourceDurationMs" to project.sourceDurationMs.coerceIn(0L, 36000000L),
                    "narrationAudioUri" to project.narrationAudioUri.take(600),
                    "exportedVideoUri" to project.exportedVideoUri.take(600),
                    "hookText" to project.hookText.take(1000),
                    "fullNarration" to project.fullNarration.take(15000),
                    "descriptionSeo" to project.descriptionSeo.take(3000),
                    "thumbnailConcept" to project.thumbnailConcept.take(800),
                    "tags" to project.tags.take(20).map { it.take(40) },
                    "segments" to safeSegments,
                    "status" to project.resolvedStatus.name,
                    "keepOriginalAudio" to project.keepOriginalAudio,
                    "narrationFormat" to project.resolvedFormat.name,
                    "formatReason" to project.formatReason.take(500),
                    "estimatedNarrationSeconds" to project.estimatedNarrationSeconds.coerceIn(0L, 36000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updates).await()
            } else {
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "title" to project.title.trim().ifBlank { "Vídeo Viral" }.take(120),
                    "altTitles" to project.altTitles.take(6).map { it.take(120) },
                    "language" to project.language.trim().ifBlank { "Português (BR)" }.take(40),
                    "styleProfileName" to project.styleProfileName.take(80),
                    "sourceVideoUri" to project.sourceVideoUri.take(600),
                    "sourceDurationMs" to project.sourceDurationMs.coerceIn(0L, 36000000L),
                    "narrationAudioUri" to project.narrationAudioUri.take(600),
                    "exportedVideoUri" to project.exportedVideoUri.take(600),
                    "hookText" to project.hookText.take(1000),
                    "fullNarration" to project.fullNarration.take(15000),
                    "descriptionSeo" to project.descriptionSeo.take(3000),
                    "thumbnailConcept" to project.thumbnailConcept.take(800),
                    "tags" to project.tags.take(20).map { it.take(40) },
                    "segments" to safeSegments,
                    "status" to project.resolvedStatus.name,
                    "keepOriginalAudio" to project.keepOriginalAudio,
                    "narrationFormat" to project.resolvedFormat.name,
                    "formatReason" to project.formatReason.take(500),
                    "estimatedNarrationSeconds" to project.estimatedNarrationSeconds.coerceIn(0L, 36000L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (project.id.isNotBlank()) OperationType.UPDATE else OperationType.CREATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun deleteVideoProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/videoProjects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "ID de projeto inválido" }
            val docRef = projectCollection(uid).document(projectId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
