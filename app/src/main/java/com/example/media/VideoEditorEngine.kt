package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.data.CutSegment
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

private const val TAG = "VideoEditorEngine"

class VideoEditorEngine(private val context: Context) {

    private var activeTransformer: Transformer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var progressRunnable: Runnable? = null

    fun exportEditedVideo(
        sourceVideoUri: Uri,
        segments: List<CutSegment>,
        narrationAudioUri: Uri?,
        narrationDurationMs: Long,
        keepOriginalAudio: Boolean,
        outputBaseName: String,
        onProgress: (Int) -> Unit,
        onCompleted: (outputUri: Uri, savedToGallery: Boolean, fileSizeBytes: Long) -> Unit,
        onError: (String) -> Unit
    ) {
        cancel()

        val activeSegments = segments.filter { it.enabled && it.endMs > it.startMs + 150L }
        if (activeSegments.isEmpty()) {
            onError("Ative pelo menos um corte válido com duração maior que 0,2s.")
            return
        }

        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = outputBaseName
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifBlank { "roteirolab_video" }
            val outputFile = File(exportDir, "${safeName}_${System.currentTimeMillis()}.mp4")
            if (outputFile.exists()) outputFile.delete()

            val videoItems = activeSegments.map { seg ->
                val clippedItem = MediaItem.Builder()
                    .setUri(sourceVideoUri)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(seg.startMs.coerceAtLeast(0L))
                            .setEndPositionMs(seg.endMs.coerceAtLeast(seg.startMs + 200L))
                            .build()
                    )
                    .build()
                EditedMediaItem.Builder(clippedItem)
                    .setRemoveAudio(!keepOriginalAudio && narrationAudioUri != null)
                    .build()
            }

            val videoSequence = if (keepOriginalAudio || narrationAudioUri == null) {
                EditedMediaItemSequence.withAudioAndVideoFrom(videoItems)
            } else {
                EditedMediaItemSequence.withVideoFrom(videoItems)
            }

            val compositionBuilder = if (narrationAudioUri != null) {
                val totalCutMs = activeSegments.sumOf { (it.endMs - it.startMs).coerceAtLeast(0L) }
                val audioBuilder = MediaItem.Builder().setUri(narrationAudioUri)
                if (narrationDurationMs > 0L && totalCutMs > 0L && narrationDurationMs > totalCutMs) {
                    audioBuilder.setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(0L)
                            .setEndPositionMs(totalCutMs)
                            .build()
                    )
                }
                val narrationItem = EditedMediaItem.Builder(audioBuilder.build()).build()
                val audioSequence = EditedMediaItemSequence.withAudioFrom(listOf(narrationItem))
                Composition.Builder(videoSequence, audioSequence)
            } else {
                Composition.Builder(videoSequence)
            }

            val composition = compositionBuilder.build()

            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, result: ExportResult) {
                    stopProgressPolling()
                    activeTransformer = null
                    val savedToGallery = trySaveToGallery(outputFile, outputFile.name)
                    val uri = savedToGallery ?: Uri.fromFile(outputFile)
                    onCompleted(uri, savedToGallery != null, outputFile.length())
                }

                override fun onError(
                    composition: Composition,
                    result: ExportResult,
                    exception: ExportException
                ) {
                    stopProgressPolling()
                    activeTransformer = null
                    Log.e(TAG, "Media3 Transformer export failed", exception)
                    onError(
                        "Erro ao exportar vídeo (${exception.errorCodeName}): ${exception.localizedMessage ?: "tente ajustar os cortes ou o áudio."}"
                    )
                }
            }

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .addListener(listener)
                .build()

            activeTransformer = transformer
            transformer.start(composition, outputFile.absolutePath)
            startProgressPolling(transformer, onProgress)
        } catch (e: Exception) {
            stopProgressPolling()
            activeTransformer = null
            Log.e(TAG, "Failed to start export", e)
            onError(e.localizedMessage ?: "Não foi possível iniciar a edição do vídeo.")
        }
    }

    private fun startProgressPolling(transformer: Transformer, onProgress: (Int) -> Unit) {
        val holder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                val state = transformer.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(holder.progress.coerceIn(0, 100))
                }
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                    mainHandler.postDelayed(this, 300L)
                }
            }
        }
        progressRunnable = runnable
        mainHandler.post(runnable)
    }

    private fun stopProgressPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    fun cancel() {
        stopProgressPolling()
        try {
            activeTransformer?.cancel()
        } catch (e: Exception) {
            Log.w(TAG, "Error cancelling transformer", e)
        }
        activeTransformer = null
    }

    private fun trySaveToGallery(sourceFile: File, fileName: String): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/RoteiroLab")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val itemUri = resolver.insert(collection, values) ?: return null
                resolver.openOutputStream(itemUri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out)
                    }
                }
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                itemUri
            } else {
                val moviesDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: return null
                val appDir = File(moviesDir, "RoteiroLab").apply { mkdirs() }
                val dest = File(appDir, fileName)
                FileInputStream(sourceFile).use { input ->
                    FileOutputStream(dest).use { out ->
                        input.copyTo(out)
                    }
                }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dest)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not copy MP4 to gallery: ${e.message}")
            null
        }
    }

    fun createShareIntent(videoUri: Uri): Intent {
        val shareUri = if (videoUri.scheme == "file") {
            val file = File(videoUri.path.orEmpty())
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } else {
            videoUri
        }
        return Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
