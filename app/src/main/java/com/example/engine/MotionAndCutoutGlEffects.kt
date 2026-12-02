package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.example.data.model.AspectRatioMode
import com.example.data.model.CanvasBackgroundMode
import com.example.data.model.ClipTransition
import com.example.data.model.CutoutMode
import com.example.data.model.KeyframeMotionPreset
import com.example.data.model.VideoClipItem
import com.example.data.model.VisualFxPreset
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Hardware GLSL ES 2.0 effect executing CapCut-style Keyframe Motion (Zoom In/Out, Pan L/R)
 * and Clip Intro Transitions (Fade Black, White Flash, Zoom Pop, Cinema Slide) in both
 * ExoPlayer live preview and Media3 Transformer MP4 export.
 */
@OptIn(UnstableApi::class)
class ClipMotionAndTransitionGlEffect(
    private val clip: VideoClipItem,
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return ClipMotionTransitionShaderProgram(useHdr = useHdr, clip = clip)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return clip.transition == ClipTransition.NONE &&
            clip.keyframeMotion == KeyframeMotionPreset.NONE
    }
}

@OptIn(UnstableApi::class)
private class ClipMotionTransitionShaderProgram(
    useHdr: Boolean,
    private val clip: VideoClipItem,
) : BaseGlShaderProgram(useHdr, 1) {

    private val glProgram: GlProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER).apply {
        setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
        )
    }
    private var texWidth = 1280
    private var texHeight = 720
    private val clipDurationUs = (clip.trimmedSourceDurationMs * 1000L).coerceAtLeast(250_000L)
    private val transDurationUs = (clip.transition.durationMs * 1000L).coerceAtLeast(1L)

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        texWidth = inputWidth.coerceAtLeast(1)
        texHeight = inputHeight.coerceAtLeast(1)
        return Size(texWidth, texHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        glProgram.use()
        glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)

        val clipNorm = (presentationTimeUs.toFloat() / clipDurationUs.toFloat()).coerceIn(0f, 1f)
        val smoothNorm = clipNorm * clipNorm * (3f - 2f * clipNorm)

        var scale = 1.0f
        var offsetX = 0.0f
        when (clip.keyframeMotion) {
            KeyframeMotionPreset.NONE -> Unit
            KeyframeMotionPreset.ZOOM_IN -> scale = 1.0f + 0.24f * smoothNorm
            KeyframeMotionPreset.ZOOM_OUT -> scale = 1.24f - 0.24f * smoothNorm
            KeyframeMotionPreset.PAN_LEFT -> {
                scale = 1.18f
                offsetX = -0.075f + 0.15f * smoothNorm
            }
            KeyframeMotionPreset.PAN_RIGHT -> {
                scale = 1.18f
                offsetX = 0.075f - 0.15f * smoothNorm
            }
        }

        val transProgress = if (clip.transition != ClipTransition.NONE && presentationTimeUs < transDurationUs) {
            (presentationTimeUs.toFloat() / transDurationUs.toFloat()).coerceIn(0f, 1f)
        } else {
            1.0f
        }
        if (clip.transition == ClipTransition.ZOOM_BURST && transProgress < 1f) {
            val inv = 1f - transProgress
            scale *= (1f + 0.35f * inv * inv)
        }

        glProgram.setFloatUniform("uScale", scale)
        glProgram.setFloatUniform("uOffsetX", offsetX)
        glProgram.setIntUniform("uTransitionType", clip.transition.shaderCode)
        glProgram.setFloatUniform("uTransitionProgress", transProgress)

        glProgram.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GlUtil.checkGlError()
    }

    override fun release() {
        super.release()
        glProgram.delete()
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform float uScale;
            uniform float uOffsetX;
            uniform int uTransitionType;
            uniform float uTransitionProgress;
            varying vec2 vTexSamplingCoord;

            void main() {
                vec2 uv = (vTexSamplingCoord - 0.5) / uScale + 0.5 + vec2(uOffsetX, 0.0);

                // Cinema Slide intro wipe (uTransitionType == 4)
                if (uTransitionType == 4 && uTransitionProgress < 1.0) {
                    float ease = 1.0 - pow(1.0 - uTransitionProgress, 3.0);
                    float slideShift = 1.0 - ease;
                    if (vTexSamplingCoord.x < slideShift) {
                        gl_FragColor = vec4(0.05, 0.06, 0.09, 1.0);
                        return;
                    }
                    uv.x = clamp(uv.x - slideShift * 0.25, 0.0, 1.0);
                }

                uv = clamp(uv, 0.001, 0.999);
                vec3 col = texture2D(uTexSampler, uv).rgb;

                if (uTransitionType == 1 && uTransitionProgress < 1.0) {
                    // Fade from Black
                    col *= smoothstep(0.0, 1.0, uTransitionProgress);
                } else if (uTransitionType == 2 && uTransitionProgress < 1.0) {
                    // Signature White Flash
                    float flash = pow(1.0 - uTransitionProgress, 2.0) * 0.95;
                    col = mix(col, vec3(1.0), flash);
                }

                gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
            }
        """
    }
}

/**
 * Full-video offline ML Kit Neural Selfie Segmentation GLSL effect.
 * Downscales each video frame into a small 160x90 GPU FBO, runs ML Kit STREAM_MODE
 * neural segmentation offline, uploads the soft mask texture to GL with bilinear filtering,
 * and composites Portrait Bokeh / Studio Matte / Chroma Green directly in MP4 export.
 */
@OptIn(UnstableApi::class)
class NeuralCutoutGlEffect(
    private val mode: CutoutMode,
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return NeuralCutoutShaderProgram(useHdr = useHdr, mode = mode)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = mode == CutoutMode.NONE
}

@OptIn(UnstableApi::class)
private class NeuralCutoutShaderProgram(
    useHdr: Boolean,
    private val mode: CutoutMode,
) : BaseGlShaderProgram(useHdr, 1) {

    private val downW = 160
    private val downH = 90
    private val readBuffer: ByteBuffer = ByteBuffer.allocateDirect(downW * downH * 4).order(ByteOrder.nativeOrder())
    private val rgbaInts = IntArray(downW * downH)
    private val sampleBitmap = Bitmap.createBitmap(downW, downH, Bitmap.Config.ARGB_8888)
    private var maskBytes = ByteBuffer.allocateDirect(downW * downH).order(ByteOrder.nativeOrder())
    private var maskW = downW
    private var maskH = downH

    private val mlExecutor = Executors.newSingleThreadExecutor()
    private val segmenter: Segmenter = Segmentation.getClient(
        SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.STREAM_MODE)
            .enableRawSizeMask()
            .build()
    )

    private val downProgram = GlProgram(VERTEX_SHADER, DOWNSCALE_FRAGMENT_SHADER).apply {
        setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
        )
    }
    private val compositeProgram = GlProgram(VERTEX_SHADER, COMPOSITE_FRAGMENT_SHADER).apply {
        setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
        )
    }

    private var downTexId = 0
    private var downFboId = 0
    private var maskTexId = 0
    private var texWidth = 1280
    private var texHeight = 720
    private val savedFbo = IntArray(1)
    private val savedViewport = IntArray(4)

    init {
        val texIds = IntArray(2)
        GLES20.glGenTextures(2, texIds, 0)
        downTexId = texIds[0]
        maskTexId = texIds[1]

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, downTexId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, downW, downH, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null,
        )

        val fbos = IntArray(1)
        GLES20.glGenFramebuffers(1, fbos, 0)
        downFboId = fbos[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, downFboId)
        GLES20.glFramebufferTexture2D(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
            GLES20.GL_TEXTURE_2D, downTexId, 0,
        )
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, maskTexId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        texWidth = inputWidth.coerceAtLeast(1)
        texHeight = inputHeight.coerceAtLeast(1)
        return Size(texWidth, texHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        updateMaskFromTexture(inputTexId)

        compositeProgram.use()
        compositeProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
        compositeProgram.setSamplerTexIdUniform("uMaskSampler", maskTexId, 1)
        compositeProgram.setFloatsUniform("uTexelSize", floatArrayOf(1f / texWidth, 1f / texHeight))
        val modeCode = when (mode) {
            CutoutMode.NONE -> 0
            CutoutMode.PORTRAIT_BLUR -> 1
            CutoutMode.STUDIO_DARK -> 2
            CutoutMode.GREEN_SCREEN -> 3
        }
        compositeProgram.setIntUniform("uCutoutMode", modeCode)
        compositeProgram.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GlUtil.checkGlError()
    }

    private fun updateMaskFromTexture(inputTexId: Int) {
        GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, savedFbo, 0)
        GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, savedViewport, 0)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, downFboId)
        GLES20.glViewport(0, 0, downW, downH)
        downProgram.use()
        downProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
        downProgram.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        readBuffer.rewind()
        GLES20.glReadPixels(0, 0, downW, downH, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, readBuffer)
        readBuffer.rewind()

        // Restore Media3 output FBO & viewport
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, savedFbo[0])
        GLES20.glViewport(savedViewport[0], savedViewport[1], savedViewport[2], savedViewport[3])

        // Convert RGBA bytes (vertical flip from GL bottom-left to Bitmap top-left)
        for (y in 0 until downH) {
            val srcRowOffset = (downH - 1 - y) * downW * 4
            val dstRowOffset = y * downW
            for (x in 0 until downW) {
                val p = srcRowOffset + x * 4
                val r = readBuffer.get(p).toInt() and 0xFF
                val g = readBuffer.get(p + 1).toInt() and 0xFF
                val b = readBuffer.get(p + 2).toInt() and 0xFF
                rgbaInts[dstRowOffset + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        sampleBitmap.setPixels(rgbaInts, 0, downW, 0, 0, downW, downH)

        val latch = CountDownLatch(1)
        segmenter.process(InputImage.fromBitmap(sampleBitmap, 0))
            .addOnSuccessListener(mlExecutor) { mask ->
                val mw = mask.width
                val mh = mask.height
                val buf = mask.buffer
                buf.rewind()
                if (maskBytes.capacity() < mw * mh) {
                    maskBytes = ByteBuffer.allocateDirect(mw * mh).order(ByteOrder.nativeOrder())
                }
                maskW = mw
                maskH = mh
                // Flip mask vertically back into GL texture orientation
                for (y in 0 until mh) {
                    val dstY = mh - 1 - y
                    for (x in 0 until mw) {
                        val conf = buf.float
                        val alphaByte = (((conf - 0.32f) / 0.42f).coerceIn(0f, 1f) * 255f).toInt().toByte()
                        maskBytes.put(dstY * mw + x, alphaByte)
                    }
                }
                latch.countDown()
            }
            .addOnFailureListener(mlExecutor) {
                latch.countDown()
            }

        latch.await(150L, TimeUnit.MILLISECONDS)

        maskBytes.rewind()
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, maskTexId)
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_LUMINANCE, maskW, maskH, 0,
            GLES20.GL_LUMINANCE, GLES20.GL_UNSIGNED_BYTE, maskBytes,
        )
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    override fun release() {
        super.release()
        downProgram.delete()
        compositeProgram.delete()
        GLES20.glDeleteFramebuffers(1, intArrayOf(downFboId), 0)
        GLES20.glDeleteTextures(2, intArrayOf(downTexId, maskTexId), 0)
        runCatching { segmenter.close() }
        mlExecutor.shutdown()
        if (!sampleBitmap.isRecycled) sampleBitmap.recycle()
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val DOWNSCALE_FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_FragColor = texture2D(uTexSampler, vTexSamplingCoord);
            }
        """

        private const val COMPOSITE_FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform sampler2D uMaskSampler;
            uniform vec2 uTexelSize;
            uniform int uCutoutMode;
            varying vec2 vTexSamplingCoord;

            void main() {
                vec3 fg = texture2D(uTexSampler, vTexSamplingCoord).rgb;
                float alpha = texture2D(uMaskSampler, vTexSamplingCoord).r;

                vec3 bg = fg;
                if (uCutoutMode == 1) {
                    // 9-tap GPU Portrait Bokeh Blur
                    vec2 step = uTexelSize * 8.5;
                    vec3 acc = fg;
                    acc += texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(-step.x, -step.y), 0.0, 1.0)).rgb;
                    acc += texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2( 0.0,   -step.y), 0.0, 1.0)).rgb;
                    acc += texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2( step.x, -step.y), 0.0, 1.0)).rgb;
                    acc += texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(-step.x,  0.0),    0.0, 1.0)).rgb;
                    acc += texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2( step.x,  0.0),    0.0, 1.0)).rgb;
                    acc += texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(-step.x,  step.y), 0.0, 1.0)).rgb;
                    acc += texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2( 0.0,    step.y), 0.0, 1.0)).rgb;
                    acc += texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2( step.x,  step.y), 0.0, 1.0)).rgb;
                    bg = acc / 9.0;
                } else if (uCutoutMode == 2) {
                    bg = vec3(0.043, 0.055, 0.090);
                } else if (uCutoutMode == 3) {
                    bg = vec3(0.0, 0.694, 0.251);
                }

                gl_FragColor = vec4(mix(bg, fg, alpha), 1.0);
            }
        """
    }
}

/**
 * Hardware GLSL ES 2.0 Visual FX shader (Glitch RGB, VHS Retro, Dreamy Glow, 35mm Film Grain)
 * used identically in ExoPlayer live preview and Media3 Transformer MP4 export.
 */
@OptIn(UnstableApi::class)
class VisualFxGlEffect(
    private val preset: VisualFxPreset,
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return VisualFxShaderProgram(useHdr = useHdr, preset = preset)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = preset == VisualFxPreset.NONE
}

@OptIn(UnstableApi::class)
private class VisualFxShaderProgram(
    useHdr: Boolean,
    private val preset: VisualFxPreset,
) : BaseGlShaderProgram(useHdr, 1) {

    private val glProgram: GlProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER).apply {
        setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
        )
    }
    private var texWidth = 1280
    private var texHeight = 720

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        texWidth = inputWidth.coerceAtLeast(1)
        texHeight = inputHeight.coerceAtLeast(1)
        return Size(texWidth, texHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        glProgram.use()
        glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
        glProgram.setFloatsUniform("uTexelSize", floatArrayOf(1f / texWidth, 1f / texHeight))
        glProgram.setIntUniform("uFxType", preset.shaderCode)
        val timeSec = ((presentationTimeUs % 60_000_000L).toFloat() / 1_000_000f)
        glProgram.setFloatUniform("uTime", timeSec)
        glProgram.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GlUtil.checkGlError()
    }

    override fun release() {
        super.release()
        glProgram.delete()
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform vec2 uTexelSize;
            uniform int uFxType;
            uniform float uTime;
            varying vec2 vTexSamplingCoord;

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
            }

            void main() {
                vec2 uv = vTexSamplingCoord;
                vec3 col = texture2D(uTexSampler, uv).rgb;

                if (uFxType == 1) {
                    // Glitch RGB chromatic split + periodic horizontal band jitter
                    float band = step(0.84, fract(sin(floor(uv.y * 26.0) + floor(uTime * 14.0)) * 91.3));
                    float shift = (0.008 + band * 0.024) * sin(uTime * 19.0);
                    float r = texture2D(uTexSampler, clamp(uv + vec2(shift, 0.0), 0.001, 0.999)).r;
                    float g = col.g;
                    float b = texture2D(uTexSampler, clamp(uv - vec2(shift, 0.002), 0.001, 0.999)).b;
                    col = vec3(r, g, b);
                } else if (uFxType == 2) {
                    // VHS Retro: chroma bleed + analog CRT scanlines + tape wobble
                    float wobble = sin(uv.y * 42.0 + uTime * 9.0) * 0.0025;
                    vec2 vhsUv = clamp(uv + vec2(wobble, 0.0), 0.001, 0.999);
                    float r = texture2D(uTexSampler, clamp(vhsUv + vec2(uTexelSize.x * 3.0, 0.0), 0.0, 1.0)).r;
                    float g = texture2D(uTexSampler, vhsUv).g;
                    float b = texture2D(uTexSampler, clamp(vhsUv - vec2(uTexelSize.x * 3.0, 0.0), 0.0, 1.0)).b;
                    float scanline = 0.92 + 0.08 * sin(vhsUv.y * 360.0);
                    col = vec3(r, g, b) * scanline;
                    col = mix(col, col * vec3(1.04, 0.98, 0.92) + vec3(0.02), 0.45);
                } else if (uFxType == 3) {
                    // Dreamy Glow: soft wide highlight bloom halo
                    vec2 s = uTexelSize * 6.5;
                    vec3 b1 = texture2D(uTexSampler, clamp(uv + vec2(-s.x, -s.y), 0.0, 1.0)).rgb;
                    vec3 b2 = texture2D(uTexSampler, clamp(uv + vec2( s.x, -s.y), 0.0, 1.0)).rgb;
                    vec3 b3 = texture2D(uTexSampler, clamp(uv + vec2(-s.x,  s.y), 0.0, 1.0)).rgb;
                    vec3 b4 = texture2D(uTexSampler, clamp(uv + vec2( s.x,  s.y), 0.0, 1.0)).rgb;
                    vec3 blur = (col + b1 + b2 + b3 + b4) * 0.2;
                    vec3 bright = max(blur - vec3(0.45), vec3(0.0));
                    col = clamp(mix(col, blur, 0.24) + bright * 0.55, 0.0, 1.0);
                } else if (uFxType == 4) {
                    // 35mm Film Grain: animated organic luminance grain + slight matte lift
                    float n = (hash(uv * 512.0 + vec2(uTime * 37.0, uTime * 19.0)) - 0.5) * 0.11;
                    col = clamp(col * 0.96 + vec3(0.02 + n), 0.0, 1.0);
                }

                gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
            }
        """
    }
}

/**
 * CapCut-style Canvas Background Shader:
 * Reframes video to the chosen social AspectRatioMode (e.g., 9:16, 1:1, 4:5, 16:9)
 * with either a 9-tap GPU Blurred Video backdrop or clean studio matte color behind
 * the aspect-preserved foreground frame.
 */
@OptIn(UnstableApi::class)
class CanvasBackgroundGlEffect(
    private val aspectRatio: AspectRatioMode,
    private val bgMode: CanvasBackgroundMode,
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return CanvasBackgroundShaderProgram(useHdr = useHdr, aspectRatio = aspectRatio, bgMode = bgMode)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        val targetRatio = aspectRatio.ratio ?: return true
        val inRatio = inputWidth.toFloat() / inputHeight.coerceAtLeast(1).toFloat()
        return abs(inRatio - targetRatio) < 0.02f
    }
}

@OptIn(UnstableApi::class)
private class CanvasBackgroundShaderProgram(
    useHdr: Boolean,
    private val aspectRatio: AspectRatioMode,
    private val bgMode: CanvasBackgroundMode,
) : BaseGlShaderProgram(useHdr, 1) {

    private val glProgram: GlProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER).apply {
        setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
        )
    }
    private var inRatio = 16f / 9f
    private var outRatio = 16f / 9f
    private var outW = 1280
    private var outH = 720

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        val w = inputWidth.coerceAtLeast(2)
        val h = inputHeight.coerceAtLeast(2)
        inRatio = w.toFloat() / h.toFloat()
        val targetRatio = aspectRatio.ratio ?: inRatio
        outRatio = targetRatio

        val minSide = minOf(w, h).coerceAtLeast(360)
        val (rawW, rawH) = if (targetRatio >= 1f) {
            (minSide * targetRatio).roundToInt() to minSide
        } else {
            minSide to (minSide / targetRatio).roundToInt()
        }
        outW = ((rawW + 1) / 2) * 2
        outH = ((rawH + 1) / 2) * 2
        return Size(outW, outH)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        glProgram.use()
        glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
        glProgram.setFloatUniform("uInRatio", inRatio)
        glProgram.setFloatUniform("uOutRatio", outRatio)
        glProgram.setIntUniform("uBgMode", bgMode.code)
        glProgram.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GlUtil.checkGlError()
    }

    override fun release() {
        super.release()
        glProgram.delete()
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform float uInRatio;
            uniform float uOutRatio;
            uniform int uBgMode;
            varying vec2 vTexSamplingCoord;

            void main() {
                // Compute aspect-fit UV for centered foreground video
                vec2 fgUv = vTexSamplingCoord;
                if (uOutRatio < uInRatio) {
                    float scaleY = uOutRatio / uInRatio;
                    fgUv.y = (vTexSamplingCoord.y - 0.5) / scaleY + 0.5;
                } else if (uOutRatio > uInRatio) {
                    float scaleX = uInRatio / uOutRatio;
                    fgUv.x = (vTexSamplingCoord.x - 0.5) / scaleX + 0.5;
                }

                if (fgUv.x >= 0.0 && fgUv.x <= 1.0 && fgUv.y >= 0.0 && fgUv.y <= 1.0) {
                    gl_FragColor = vec4(texture2D(uTexSampler, fgUv).rgb, 1.0);
                    return;
                }

                if (uBgMode == 1) {
                    // Blurred video backdrop (crop-fill + 9-tap wide GPU blur + subtle dim)
                    vec2 bgUv = vTexSamplingCoord;
                    if (uOutRatio < uInRatio) {
                        float scaleX = uOutRatio / uInRatio;
                        bgUv.x = (vTexSamplingCoord.x - 0.5) * scaleX + 0.5;
                    } else {
                        float scaleY = uInRatio / uOutRatio;
                        bgUv.y = (vTexSamplingCoord.y - 0.5) * scaleY + 0.5;
                    }
                    vec2 step = vec2(0.022, 0.022);
                    vec3 acc = texture2D(uTexSampler, clamp(bgUv, 0.0, 1.0)).rgb;
                    acc += texture2D(uTexSampler, clamp(bgUv + vec2(-step.x, -step.y), 0.0, 1.0)).rgb;
                    acc += texture2D(uTexSampler, clamp(bgUv + vec2( 0.0,   -step.y), 0.0, 1.0)).rgb;
                    acc += texture2D(uTexSampler, clamp(bgUv + vec2( step.x, -step.y), 0.0, 1.0)).rgb;
                    acc += texture2D(uTexSampler, clamp(bgUv + vec2(-step.x,  0.0),    0.0, 1.0)).rgb;
                    acc += texture2D(uTexSampler, clamp(bgUv + vec2( step.x,  0.0),    0.0, 1.0)).rgb;
                    acc += texture2D(uTexSampler, clamp(bgUv + vec2(-step.x,  step.y), 0.0, 1.0)).rgb;
                    acc += texture2D(uTexSampler, clamp(bgUv + vec2( 0.0,    step.y), 0.0, 1.0)).rgb;
                    acc += texture2D(uTexSampler, clamp(bgUv + vec2( step.x,  step.y), 0.0, 1.0)).rgb;
                    vec3 blurred = (acc / 9.0) * 0.72;
                    gl_FragColor = vec4(blurred, 1.0);
                } else if (uBgMode == 2) {
                    gl_FragColor = vec4(0.055, 0.075, 0.125, 1.0);
                } else if (uBgMode == 3) {
                    gl_FragColor = vec4(0.93, 0.90, 0.84, 1.0);
                } else {
                    gl_FragColor = vec4(0.02, 0.02, 0.03, 1.0);
                }
            }
        """
    }
}

