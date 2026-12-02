package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class VideoMetadata(
    val displayName: String,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val rotationDegrees: Int,
)

object VideoThumbnailExtractor {

    suspend fun inspectVideo(context: Context, uri: Uri): VideoMetadata = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            if (uri.scheme == "file" && uri.path != null) {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(500L) ?: 5000L
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 1280
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 720
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0

            val (w, h) = if (rot == 90 || rot == 270) rawH to rawW else rawW to rawH
            val name = resolveDisplayName(context, uri)

            VideoMetadata(
                displayName = name,
                width = w,
                height = h,
                durationMs = duration,
                rotationDegrees = rot,
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun extractFrameAt(
        context: Context,
        uri: Uri,
        positionMs: Long,
        maxDim: Int = 720,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            if (uri.scheme == "file" && uri.path != null) {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }
            val raw = retriever.getFrameAtTime(
                positionMs * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            ) ?: retriever.getFrameAtTime(0L) ?: return@withContext null

            val w = raw.width
            val h = raw.height
            if (w <= maxDim && h <= maxDim) return@withContext raw
            val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
            Bitmap.createScaledBitmap(
                raw,
                (w * scale).toInt().coerceAtLeast(64),
                (h * scale).toInt().coerceAtLeast(64),
                true,
            )
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun extractFilmstrip(
        context: Context,
        uri: Uri,
        startMs: Long,
        endMs: Long,
        count: Int = 6,
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        try {
            if (uri.scheme == "file" && uri.path != null) {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }
            val span = (endMs - startMs).coerceAtLeast(300L)
            for (i in 0 until count) {
                val tsMs = startMs + (span * i) / count.coerceAtLeast(1)
                val bmp = retriever.getFrameAtTime(
                    tsMs * 1000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                )
                if (bmp != null) {
                    val thumb = Bitmap.createScaledBitmap(bmp, 160, 96, true)
                    frames.add(thumb)
                }
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { retriever.release() }
        }
        frames
    }

    suspend fun saveCoverThumbnail(
        context: Context,
        projectId: String,
        uri: Uri,
    ): String? = withContext(Dispatchers.IO) {
        val frame = extractFrameAt(context, uri, 500L, maxDim = 480) ?: return@withContext null
        val dir = File(context.filesDir, "thumbs").apply { mkdirs() }
        val file = File(dir, "$projectId.jpg")
        runCatching {
            FileOutputStream(file).use { out ->
                frame.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }
            file.absolutePath
        }.getOrNull()
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        if (uri.scheme == "file") {
            return uri.lastPathSegment ?: "Local Clip.mp4"
        }
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return@use cursor.getString(idx)
                    }
                    null
                }
        }.getOrNull() ?: "Imported Clip.mp4"
    }
}
