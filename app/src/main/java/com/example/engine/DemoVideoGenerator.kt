package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Procedurally synthesizes a genuine local 480p H.264 MP4 clip offline using MediaCodec + MediaMuxer
 * with monotonic presentation timestamps so users can test AI HD Upscaling & Export on any device.
 * Also synthesizes true Freeze Frame H.264 MP4 hold clips from any captured frame Bitmap.
 */
object DemoVideoGenerator {

    private const val WIDTH = 864
    private const val HEIGHT = 480
    private const val FPS = 30
    private const val DURATION_SECONDS = 5
    private const val TOTAL_FRAMES = FPS * DURATION_SECONDS
    private const val FRAME_DURATION_US = 1_000_000L / FPS

    suspend fun ensureDemoClip(context: Context): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "samples").apply { mkdirs() }
        val outFile = File(dir, "lumencut_demo_480p_v2.mp4")
        if (outFile.exists() && outFile.length() > 16_384L) {
            return@withContext Uri.fromFile(outFile)
        }
        if (outFile.exists()) outFile.delete()
        generateMp4(outFile)
        Uri.fromFile(outFile)
    }

    suspend fun generateFreezeFrameClip(
        context: Context,
        frame: Bitmap,
        durationSec: Float = 2.5f,
    ): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "freezes").apply { mkdirs() }
        val outFile = File(dir, "lumencut_freeze_${System.currentTimeMillis()}.mp4")
        val targetW = ((frame.width.coerceIn(480, 1280) + 15) / 16) * 16
        val aspectH = ((targetW.toFloat() * frame.height / frame.width.coerceAtLeast(1)).roundToInt())
            .coerceIn(320, 1280)
        val targetH = ((aspectH + 15) / 16) * 16
        val totalFrames = (FPS * durationSec.coerceIn(1.0f, 5.0f)).roundToInt()

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, targetW, targetH).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 2_800_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val surface = codec.createInputSurface()
        codec.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false
        var outputFrameIndex = 0L
        val bufferInfo = MediaCodec.BufferInfo()
        val srcRect = Rect(0, 0, frame.width, frame.height)
        val dstRect = Rect(0, 0, targetW, targetH)
        val drawPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)

        try {
            for (i in 0 until totalFrames) {
                val canvas = surface.lockCanvas(null)
                try {
                    canvas.drawBitmap(frame, srcRect, dstRect, drawPaint)
                } finally {
                    surface.unlockCanvasAndPost(canvas)
                }
                while (true) {
                    val status = codec.dequeueOutputBuffer(bufferInfo, 2_500)
                    if (status == MediaCodec.INFO_TRY_AGAIN_LATER) break
                    if (status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (!muxerStarted) {
                            trackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    } else if (status >= 0) {
                        val encoded = codec.getOutputBuffer(status)
                        if (encoded != null && bufferInfo.size > 0 && muxerStarted &&
                            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                        ) {
                            encoded.position(bufferInfo.offset)
                            encoded.limit(bufferInfo.offset + bufferInfo.size)
                            bufferInfo.presentationTimeUs = outputFrameIndex * FRAME_DURATION_US
                            outputFrameIndex++
                            muxer.writeSampleData(trackIndex, encoded, bufferInfo)
                        }
                        codec.releaseOutputBuffer(status, false)
                    }
                }
            }
            codec.signalEndOfInputStream()
            while (true) {
                val status = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                if (status == MediaCodec.INFO_TRY_AGAIN_LATER) break
                if (status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (!muxerStarted) {
                        trackIndex = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                } else if (status >= 0) {
                    val encoded = codec.getOutputBuffer(status)
                    if (encoded != null && bufferInfo.size > 0 && muxerStarted &&
                        (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                    ) {
                        encoded.position(bufferInfo.offset)
                        encoded.limit(bufferInfo.offset + bufferInfo.size)
                        bufferInfo.presentationTimeUs = outputFrameIndex * FRAME_DURATION_US
                        outputFrameIndex++
                        muxer.writeSampleData(trackIndex, encoded, bufferInfo)
                    }
                    codec.releaseOutputBuffer(status, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { surface.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
        Uri.fromFile(outFile)
    }

    private fun generateMp4(outputFile: File) {
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, WIDTH, HEIGHT).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 1_500_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val surface = codec.createInputSurface()
        codec.start()

        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false
        var outputFrameIndex = 0L
        val bufferInfo = MediaCodec.BufferInfo()

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 28f
            isFakeBoldText = true
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2CE6C8")
            textSize = 16f
        }

        try {
            for (frame in 0 until TOTAL_FRAMES) {
                val t = frame.toFloat() / TOTAL_FRAMES.toFloat()
                val canvas = surface.lockCanvas(null)
                try {
                    drawDemoFrame(canvas, t, frame, bgPaint, glowPaint, linePaint, textPaint, subPaint)
                } finally {
                    surface.unlockCanvasAndPost(canvas)
                }

                while (true) {
                    val status = codec.dequeueOutputBuffer(bufferInfo, 2_500)
                    if (status == MediaCodec.INFO_TRY_AGAIN_LATER) break
                    if (status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (!muxerStarted) {
                            trackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    } else if (status >= 0) {
                        val encodedData = codec.getOutputBuffer(status)
                        if (encodedData != null && bufferInfo.size > 0 && muxerStarted &&
                            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                        ) {
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            bufferInfo.presentationTimeUs = outputFrameIndex * FRAME_DURATION_US
                            outputFrameIndex++
                            muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                        }
                        codec.releaseOutputBuffer(status, false)
                    }
                }
            }

            codec.signalEndOfInputStream()
            while (true) {
                val status = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                if (status == MediaCodec.INFO_TRY_AGAIN_LATER) break
                if (status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (!muxerStarted) {
                        trackIndex = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                } else if (status >= 0) {
                    val encodedData = codec.getOutputBuffer(status)
                    if (encodedData != null && bufferInfo.size > 0 && muxerStarted &&
                        (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                    ) {
                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                        bufferInfo.presentationTimeUs = outputFrameIndex * FRAME_DURATION_US
                        outputFrameIndex++
                        muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                    }
                    codec.releaseOutputBuffer(status, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { surface.release() }
            if (muxerStarted) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
        }
    }

    private fun drawDemoFrame(
        canvas: Canvas,
        t: Float,
        frame: Int,
        bgPaint: Paint,
        glowPaint: Paint,
        linePaint: Paint,
        textPaint: Paint,
        subPaint: Paint,
    ) {
        val w = WIDTH.toFloat()
        val h = HEIGHT.toFloat()

        bgPaint.shader = LinearGradient(
            0f,
            0f,
            w,
            h,
            intArrayOf(
                Color.parseColor("#0A0D16"),
                Color.parseColor("#132033"),
                Color.parseColor("#0B1622"),
            ),
            null,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        linePaint.color = Color.argb(45, 44, 230, 200)
        for (i in 0..10) {
            val y = h * 0.62f + i * (h * 0.04f)
            canvas.drawLine(0f, y, w, y, linePaint)
        }
        val shift = (t * 160f) % 80f
        for (i in -2..14) {
            val bx = i * 80f - shift
            canvas.drawLine(w * 0.5f + (bx - w * 0.5f) * 0.35f, h * 0.62f, bx, h, linePaint)
        }

        val buildingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#111726") }
        val winPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFB020") }
        val scroll = t * 120f
        for (b in 0..11) {
            val bx = ((b * 92f - scroll + 1104f) % 1104f) - 100f
            val bh = 90f + ((b * 47) % 130)
            val top = h * 0.62f - bh
            canvas.drawRect(bx, top, bx + 68f, h * 0.62f, buildingPaint)
            for (wy in 0 until 5) {
                for (wx in 0 until 3) {
                    if ((b + wx + wy) % 2 == 0) {
                        canvas.drawRect(
                            bx + 10f + wx * 18f,
                            top + 14f + wy * 20f,
                            bx + 20f + wx * 18f,
                            top + 24f + wy * 20f,
                            winPaint,
                        )
                    }
                }
            }
        }

        val cx = w * 0.5f + cos(t * Math.PI * 2.0).toFloat() * 140f
        val cy = h * 0.36f + sin(t * Math.PI * 4.0).toFloat() * 34f
        glowPaint.color = Color.argb(60, 44, 230, 200)
        canvas.drawCircle(cx, cy, 88f, glowPaint)
        glowPaint.color = Color.argb(120, 255, 176, 32)
        canvas.drawCircle(cx, cy, 46f, glowPaint)

        val prism = Path().apply {
            val angle = t * Math.PI * 2.0
            for (k in 0..2) {
                val a = angle + k * (Math.PI * 2.0 / 3.0)
                val px = cx + cos(a).toFloat() * 54f
                val py = cy + sin(a).toFloat() * 54f
                if (k == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        linePaint.color = Color.parseColor("#2CE6C8")
        linePaint.strokeWidth = 4f
        canvas.drawPath(prism, linePaint)

        val badge = RectF(28f, 24f, 354f, 92f)
        bgPaint.color = Color.argb(165, 13, 14, 18)
        canvas.drawRoundRect(badge, 14f, 14f, bgPaint)
        canvas.drawText("LUMENCUT 480P TEST", 44f, 54f, textPaint)
        canvas.drawText("FRAME ${frame + 1}/$TOTAL_FRAMES · 864×480", 44f, 78f, subPaint)
    }
}
