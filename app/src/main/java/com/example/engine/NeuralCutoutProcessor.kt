package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.model.CutoutMode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class NeuralCutoutResult(
    val bitmap: Bitmap,
    val subjectDetected: Boolean,
    val processingTimeMs: Long,
)

/**
 * 100% offline neural person/subject segmentation powered by Google ML Kit's bundled
 * Selfie Segmentation model (weights packaged inside the AAR, zero internet required).
 */
object NeuralCutoutProcessor {

    private val segmenter: Segmenter by lazy {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .enableRawSizeMask()
            .build()
        Segmentation.getClient(options)
    }

    suspend fun applyCutout(
        source: Bitmap,
        mode: CutoutMode,
    ): NeuralCutoutResult = withContext(Dispatchers.Default) {
        if (mode == CutoutMode.NONE) {
            return@withContext NeuralCutoutResult(source, subjectDetected = false, processingTimeMs = 0L)
        }
        val startMs = System.currentTimeMillis()
        val safeSrc = if (source.config == Bitmap.Config.ARGB_8888) {
            source
        } else {
            source.copy(Bitmap.Config.ARGB_8888, false)
        }

        val maskData = runCatching { extractMask(safeSrc) }.getOrNull()
        if (maskData == null) {
            return@withContext NeuralCutoutResult(
                bitmap = safeSrc,
                subjectDetected = false,
                processingTimeMs = System.currentTimeMillis() - startMs,
            )
        }

        val (maskFloats, maskW, maskH) = maskData
        val w = safeSrc.width
        val h = safeSrc.height
        val fgPixels = IntArray(w * h)
        safeSrc.getPixels(fgPixels, 0, w, 0, 0, w, h)

        val bgPixels: IntArray? = if (mode == CutoutMode.PORTRAIT_BLUR) {
            createFastBlurredPixels(safeSrc, w, h)
        } else {
            null
        }

        val outPixels = IntArray(w * h)
        var foregroundCount = 0

        for (y in 0 until h) {
            val my = (y.toFloat() / (h - 1).coerceAtLeast(1)) * (maskH - 1).coerceAtLeast(1)
            val y0 = my.toInt().coerceIn(0, maskH - 1)
            val y1 = (y0 + 1).coerceIn(0, maskH - 1)
            val fy = my - y0

            for (x in 0 until w) {
                val mx = (x.toFloat() / (w - 1).coerceAtLeast(1)) * (maskW - 1).coerceAtLeast(1)
                val x0 = mx.toInt().coerceIn(0, maskW - 1)
                val x1 = (x0 + 1).coerceIn(0, maskW - 1)
                val fx = mx - x0

                val c00 = maskFloats[y0 * maskW + x0]
                val c10 = maskFloats[y0 * maskW + x1]
                val c01 = maskFloats[y1 * maskW + x0]
                val c11 = maskFloats[y1 * maskW + x1]
                val conf = ((c00 * (1f - fx) + c10 * fx) * (1f - fy)) +
                    ((c01 * (1f - fx) + c11 * fx) * fy)

                // Soft feathered alpha ramp for clean hair & shoulder edges
                val alpha = ((conf - 0.32f) / 0.42f).coerceIn(0f, 1f)
                if (alpha > 0.5f) foregroundCount++

                val idx = y * w + x
                val fg = fgPixels[idx]
                val bg = when (mode) {
                    CutoutMode.PORTRAIT_BLUR -> bgPixels?.get(idx) ?: fg
                    CutoutMode.STUDIO_DARK -> Color.rgb(11, 14, 23)
                    CutoutMode.GREEN_SCREEN -> Color.rgb(0, 177, 64)
                    CutoutMode.NONE -> fg
                }

                val r = ((fg shr 16 and 0xFF) * alpha + (bg shr 16 and 0xFF) * (1f - alpha)).roundToInt().coerceIn(0, 255)
                val g = ((fg shr 8 and 0xFF) * alpha + (bg shr 8 and 0xFF) * (1f - alpha)).roundToInt().coerceIn(0, 255)
                val b = ((fg and 0xFF) * alpha + (bg and 0xFF) * (1f - alpha)).roundToInt().coerceIn(0, 255)
                outPixels[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        val outBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        outBmp.setPixels(outPixels, 0, w, 0, 0, w, h)
        NeuralCutoutResult(
            bitmap = outBmp,
            subjectDetected = foregroundCount > (w * h * 0.015f),
            processingTimeMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
        )
    }

    private suspend fun extractMask(bitmap: Bitmap): Triple<FloatArray, Int, Int>? =
        suspendCancellableCoroutine { cont ->
            val input = InputImage.fromBitmap(bitmap, 0)
            segmenter.process(input)
                .addOnSuccessListener { mask ->
                    val mw = mask.width
                    val mh = mask.height
                    val buf = mask.buffer
                    buf.rewind()
                    val floats = FloatArray(mw * mh)
                    for (i in floats.indices) {
                        floats[i] = buf.float
                    }
                    if (cont.isActive) cont.resume(Triple(floats, mw, mh))
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
        }

    private fun createFastBlurredPixels(source: Bitmap, targetW: Int, targetH: Int): IntArray {
        val smallW = (targetW / 12).coerceIn(24, 96)
        val smallH = (targetH / 12).coerceIn(24, 96)
        val down = Bitmap.createScaledBitmap(source, smallW, smallH, true)
        val up = Bitmap.createScaledBitmap(down, targetW, targetH, true)
        val pixels = IntArray(targetW * targetH)
        up.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
        down.recycle()
        up.recycle()
        return pixels
    }
}
