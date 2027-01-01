package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.AudioMetadata
import com.example.data.ExtractedFrame
import com.example.data.VideoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

private const val TAG = "VideoFrameExtractor"

object VideoFrameExtractor {

    suspend fun inspectAndExtractFrames(
        context: Context,
        uri: Uri,
        targetFrameCount: Int = 8,
        maxDimensionPx: Int = 512
    ): VideoMetadata = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, uri) ?: "video_galeria.mp4"
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION
            )?.toLongOrNull()?.coerceAtLeast(1000L) ?: 10000L

            val rawW = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
            )?.toIntOrNull() ?: 1280
            val rawH = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
            )?.toIntOrNull() ?: 720
            val rotation = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION
            )?.toIntOrNull() ?: 0
            val hasAudio = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO
            )?.equals("yes", ignoreCase = true) ?: false

            val width = if (rotation == 90 || rotation == 270) rawH else rawW
            val height = if (rotation == 90 || rotation == 270) rawW else rawH

            val frameCount = targetFrameCount.coerceIn(4, 12)
            val stepMs = durationMs / frameCount
            val frames = ArrayList<ExtractedFrame>(frameCount)

            for (i in 0 until frameCount) {
                val tsMs = min(durationMs - 100L, max(0L, i * stepMs + stepMs / 3)).coerceAtLeast(0L)
                val frame = retriever.getFrameAtTime(
                    tsMs * 1000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
                if (frame != null) {
                    val compressed = downscaleAndCompress(frame, maxDimensionPx)
                    if (compressed != frame) {
                        frame.recycle()
                    }
                    frames.add(ExtractedFrame(timestampMs = tsMs, bitmap = compressed))
                }
            }

            VideoMetadata(
                uriString = uri.toString(),
                displayName = displayName,
                durationMs = durationMs,
                width = width,
                height = height,
                hasAudioTrack = hasAudio,
                frames = frames
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed extracting frames from $uri", e)
            throw IllegalStateException(
                "Não foi possível ler o vídeo selecionado. Tente outro arquivo MP4/MOV da galeria.",
                e
            )
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun inspectAudio(context: Context, uri: Uri): AudioMetadata = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, uri) ?: "narracao_audio"
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION
            )?.toLongOrNull()?.coerceAtLeast(500L) ?: 0L

            AudioMetadata(
                uriString = uri.toString(),
                displayName = displayName,
                durationMs = durationMs
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed inspecting audio $uri", e)
            throw IllegalStateException(
                "Não foi possível ler o áudio selecionado. Use um arquivo MP3, M4A ou WAV válido.",
                e
            )
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun downscaleAndCompress(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        val scale = if (w >= h && w > maxDim) {
            maxDim.toFloat() / w.toFloat()
        } else if (h > w && h > maxDim) {
            maxDim.toFloat() / h.toFloat()
        } else {
            1f
        }
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                source,
                (w * scale).toInt().coerceAtLeast(1),
                (h * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            source
        }
        return try {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
            val bytes = out.toByteArray()
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: scaled
        } catch (_: Exception) {
            scaled
        }
    }
}

fun formatTimeMs(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val tenths = ((ms % 1000L) / 100L).coerceIn(0L, 9L)
    return if (minutes > 0L) {
        String.format("%d:%02d.%d", minutes, seconds, tenths)
    } else {
        String.format("0:%02d.%d", seconds, tenths)
    }
}
