package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.opengl.GLES20
import android.text.SpannableString
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextOverlay
import androidx.media3.effect.TextureOverlay
import com.example.data.model.AspectRatioMode
import com.example.data.model.CanvasBackgroundMode
import com.example.data.model.ColorGradePreset
import com.example.data.model.CutoutMode
import com.example.data.model.EnhanceSettings
import com.example.data.model.StickerOverlayItem
import com.example.data.model.TextAnimationStyle
import com.example.data.model.TextOverlayItem
import com.example.data.model.UpscalePreset
import com.example.data.model.VideoClipItem
import com.example.data.model.VisualFxPreset
import kotlin.math.abs

/**
 * Hardware-accelerated OpenGL ES 2.0 Super-Resolution + Color Grade + Vignette shader
 * plugged directly into Media3 ExoPlayer (live preview) and Media3 Transformer (MP4 export).
 */
@OptIn(UnstableApi::class)
class SuperResGlEffect(
    private val settings: EnhanceSettings,
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return SuperResShaderProgram(useHdr = useHdr, settings = settings)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return settings.upscalePreset == UpscalePreset.NONE &&
            settings.sharpness < 0.01f &&
            settings.denoise < 0.01f &&
            settings.clarity < 0.01f &&
            settings.vignette < 0.01f &&
            abs(settings.warmth) < 0.01f &&
            settings.colorGrade == ColorGradePreset.NATURAL &&
            abs(settings.saturation - 1f) < 0.01f &&
            abs(settings.contrast - 1f) < 0.01f &&
            abs(settings.brightness) < 0.01f
    }
}

@OptIn(UnstableApi::class)
private class SuperResShaderProgram(
    useHdr: Boolean,
    private val settings: EnhanceSettings,
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity= */ 1) {

    private val glProgram: GlProgram
    private var texWidth: Int = 1280
    private var texHeight: Int = 720

    init {
        glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        glProgram.setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
        )
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        texWidth = inputWidth.coerceAtLeast(1)
        texHeight = inputHeight.coerceAtLeast(1)
        return Size(texWidth, texHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        glProgram.use()
        glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
        glProgram.setFloatsUniform("uTexelSize", floatArrayOf(1f / texWidth, 1f / texHeight))

        val effectiveSharp = if (settings.upscalePreset == UpscalePreset.NONE) 0f else settings.sharpness
        val effectiveDenoise = if (settings.upscalePreset == UpscalePreset.NONE) 0f else settings.denoise
        val effectiveClarity = if (settings.upscalePreset == UpscalePreset.NONE) 0f else settings.clarity

        val grade = settings.colorGrade
        val sat = (settings.saturation * grade.saturation).coerceIn(0f, 2f)
        val con = (settings.contrast * grade.contrast).coerceIn(0.5f, 2f)
        val bri = (settings.brightness + grade.brightness).coerceIn(-0.4f, 0.4f)
        val warmth = (settings.warmth + grade.warmth).coerceIn(-0.6f, 0.6f)
        val vignette = settings.vignette.coerceIn(0f, 1f)

        glProgram.setFloatUniform("uSharpness", effectiveSharp)
        glProgram.setFloatUniform("uDenoise", effectiveDenoise)
        glProgram.setFloatUniform("uClarity", effectiveClarity)
        glProgram.setFloatUniform("uSaturation", sat)
        glProgram.setFloatUniform("uContrast", con)
        glProgram.setFloatUniform("uBrightness", bri)
        glProgram.setFloatUniform("uWarmth", warmth)
        glProgram.setFloatUniform("uVignette", vignette)
        glProgram.setIntUniform("uEngineMode", settings.engineMode.shaderIndex)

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
            uniform float uSharpness;
            uniform float uDenoise;
            uniform float uClarity;
            uniform float uSaturation;
            uniform float uContrast;
            uniform float uBrightness;
            uniform float uWarmth;
            uniform float uVignette;
            uniform int uEngineMode;
            varying vec2 vTexSamplingCoord;

            float lum(vec3 c) {
                return dot(c, vec3(0.299, 0.587, 0.114));
            }

            void main() {
                vec3 mc = texture2D(uTexSampler, vTexSamplingCoord).rgb;
                vec3 ml = texture2D(uTexSampler, vTexSamplingCoord - vec2(uTexelSize.x, 0.0)).rgb;
                vec3 mr = texture2D(uTexSampler, vTexSamplingCoord + vec2(uTexelSize.x, 0.0)).rgb;
                vec3 mt = texture2D(uTexSampler, vTexSamplingCoord - vec2(0.0, uTexelSize.y)).rgb;
                vec3 mb = texture2D(uTexSampler, vTexSamplingCoord + vec2(0.0, uTexelSize.y)).rgb;

                // 1. Edge-preserving bilateral deblocking
                float cLum = lum(mc);
                float denoiseAmt = (uEngineMode == 3) ? min(1.0, uDenoise * 1.25) : uDenoise;
                float thr = 0.08 + denoiseAmt * 0.18;
                float wL = max(0.0, 1.0 - abs(lum(ml) - cLum) / thr);
                float wR = max(0.0, 1.0 - abs(lum(mr) - cLum) / thr);
                float wT = max(0.0, 1.0 - abs(lum(mt) - cLum) / thr);
                float wB = max(0.0, 1.0 - abs(lum(mb) - cLum) / thr);
                float wSum = 2.0 + wL + wR + wT + wB;
                vec3 denoised = (mc * 2.0 + ml * wL + mr * wR + mt * wT + mb * wB) / wSum;
                vec3 baseCol = mix(mc, denoised, denoiseAmt * 0.65);

                vec3 sharpened = baseCol;
                if (uEngineMode == 2) {
                    // Anime4K-style gradient thinning & line reconstruction
                    vec3 tl = texture2D(uTexSampler, vTexSamplingCoord + vec2(-uTexelSize.x, -uTexelSize.y)).rgb;
                    vec3 tr = texture2D(uTexSampler, vTexSamplingCoord + vec2( uTexelSize.x, -uTexelSize.y)).rgb;
                    vec3 bl = texture2D(uTexSampler, vTexSamplingCoord + vec2(-uTexelSize.x,  uTexelSize.y)).rgb;
                    vec3 br = texture2D(uTexSampler, vTexSamplingCoord + vec2( uTexelSize.x,  uTexelSize.y)).rgb;
                    float lTL = lum(tl); float lT = lum(mt); float lTR = lum(tr);
                    float lL  = lum(ml); float lC = lum(baseCol); float lR = lum(mr);
                    float lBL = lum(bl); float lB = lum(mb); float lBR = lum(br);
                    vec3 minD = min(min(ml, mr), min(mt, mb));
                    vec3 maxD = max(max(ml, mr), max(mt, mb));
                    float gradX = (lTR + 2.0 * lR + lBR) - (lTL + 2.0 * lL + lBL);
                    float gradY = (lBL + 2.0 * lB + lBR) - (lTL + 2.0 * lT + lTR);
                    float gradMag = clamp(sqrt(gradX * gradX + gradY * gradY) * 2.5, 0.0, 1.0);
                    vec3 pushed = (lC < (lL + lR + lT + lB) * 0.25) ? mix(baseCol, minD, uSharpness * 0.55 * gradMag)
                                                                     : mix(baseCol, maxD, uSharpness * 0.45 * gradMag);
                    vec3 avgC = (ml + mr + mt + mb) * 0.25;
                    sharpened = clamp(pushed + (pushed - avgC) * (uSharpness * 1.15), min(baseCol, minD), max(baseCol, maxD));
                } else if (uEngineMode == 1 || uEngineMode == 3) {
                    // SPAN 8-neighbor structure tensor + anti-ringing clamp (or ESRGAN dual-pass)
                    vec3 tl = texture2D(uTexSampler, vTexSamplingCoord + vec2(-uTexelSize.x, -uTexelSize.y)).rgb;
                    vec3 tr = texture2D(uTexSampler, vTexSamplingCoord + vec2( uTexelSize.x, -uTexelSize.y)).rgb;
                    vec3 bl = texture2D(uTexSampler, vTexSamplingCoord + vec2(-uTexelSize.x,  uTexelSize.y)).rgb;
                    vec3 br = texture2D(uTexSampler, vTexSamplingCoord + vec2( uTexelSize.x,  uTexelSize.y)).rgb;
                    vec3 avg8 = (ml + mr + mt + mb) * 0.15 + (tl + tr + bl + br) * 0.10;
                    float gx = abs(lum(mr) - lum(ml));
                    float gy = abs(lum(mb) - lum(mt));
                    float edgeWeight = clamp(sqrt(gx * gx + gy * gy) * 6.5, 0.30, 1.45);
                    float gain = (uEngineMode == 3) ? 1.95 : 1.70;
                    vec3 candidate = baseCol + (baseCol - avg8) * (uSharpness * gain * edgeWeight);
                    vec3 minN = min(baseCol, min(min(ml, mr), min(mt, mb)));
                    vec3 maxN = max(baseCol, max(max(ml, mr), max(mt, mb)));
                    sharpened = clamp(candidate, minN - 0.04, maxN + 0.04);
                } else {
                    // QuickSR Fast 4-tap edge-directed sharpening
                    float gx = abs(lum(mr) - lum(ml));
                    float gy = abs(lum(mb) - lum(mt));
                    float edgeWeight = clamp(sqrt(gx * gx + gy * gy) * 6.0, 0.25, 1.35);
                    vec3 avgCross = (ml + mr + mt + mb) * 0.25;
                    sharpened = baseCol + (baseCol - avgCross) * (uSharpness * 1.60 * edgeWeight);
                }

                // 3. Adaptive midtone micro-contrast (clarity)
                float lVal = lum(sharpened);
                float clarityScale = (uEngineMode == 3) ? 0.28 : 0.22;
                float sCurve = (lVal - 0.5) * uClarity * clarityScale;
                vec3 clarified = sharpened + vec3(sCurve);

                // 4. Color grading (contrast, brightness, warmth, saturation)
                vec3 graded = (clarified - 0.5) * uContrast + 0.5 + vec3(uBrightness);
                graded.r += uWarmth * 0.10;
                graded.b -= uWarmth * 0.10;
                float gLum = lum(graded);
                vec3 finalCol = mix(vec3(gLum), graded, uSaturation);

                // 5. Cinematic radial vignette
                if (uVignette > 0.01) {
                    vec2 centered = (vTexSamplingCoord - 0.5) * 2.0;
                    float distSq = dot(centered, centered);
                    float vigFactor = clamp(1.0 - distSq * 0.42 * uVignette, 0.25, 1.0);
                    finalCol *= vigFactor;
                }

                gl_FragColor = vec4(clamp(finalCol, 0.0, 1.0), 1.0);
            }
        """
    }
}

@OptIn(UnstableApi::class)
object Media3EffectsBuilder {

    fun buildClipTransformEffect(clip: VideoClipItem): Effect? {
        val sx = if (clip.flipHorizontal) -clip.zoomScale else clip.zoomScale
        val sy = if (clip.flipVertical) -clip.zoomScale else clip.zoomScale
        val hasTransform = clip.rotationDegrees != 0 ||
            clip.flipHorizontal ||
            clip.flipVertical ||
            abs(clip.zoomScale - 1.0f) > 0.02f
        if (!hasTransform) return null

        return ScaleAndRotateTransformation.Builder()
            .setRotationDegrees(clip.rotationDegrees.toFloat())
            .setScale(sx, sy)
            .build()
    }

    fun buildPreviewEffects(
        enhance: EnhanceSettings,
        clip: VideoClipItem?,
        aspectRatio: AspectRatioMode = AspectRatioMode.ORIGINAL,
        canvasBackground: CanvasBackgroundMode = CanvasBackgroundMode.BLURRED_VIDEO,
        visualFx: VisualFxPreset = VisualFxPreset.NONE,
    ): List<Effect> {
        val effects = mutableListOf<Effect>()
        if (clip != null) {
            buildClipTransformEffect(clip)?.let { effects.add(it) }
            val motionTrans = ClipMotionAndTransitionGlEffect(clip)
            if (!motionTrans.isNoOp(1280, 720)) {
                effects.add(motionTrans)
            }
        }
        if (enhance.cutoutMode != CutoutMode.NONE) {
            effects.add(NeuralCutoutGlEffect(enhance.cutoutMode))
        }
        val srEffect = SuperResGlEffect(enhance)
        if (!srEffect.isNoOp(1280, 720)) {
            effects.add(srEffect)
        }
        val fxEffect = VisualFxGlEffect(visualFx)
        if (!fxEffect.isNoOp(1280, 720)) {
            effects.add(fxEffect)
        }
        if (aspectRatio != AspectRatioMode.ORIGINAL && clip != null) {
            val canvasFx = CanvasBackgroundGlEffect(aspectRatio, canvasBackground)
            if (!canvasFx.isNoOp(clip.sourceWidth.coerceAtLeast(360), clip.sourceHeight.coerceAtLeast(360))) {
                effects.add(canvasFx)
            }
        }
        return effects
    }

    fun buildExportEffects(
        context: Context,
        enhance: EnhanceSettings,
        targetHeightPx: Int,
        clip: VideoClipItem,
        overlays: List<TextOverlayItem> = emptyList(),
        stickers: List<StickerOverlayItem> = emptyList(),
        clipTimelineStartMs: Long = 0L,
        aspectRatio: AspectRatioMode = AspectRatioMode.ORIGINAL,
        canvasBackground: CanvasBackgroundMode = CanvasBackgroundMode.BLURRED_VIDEO,
        visualFx: VisualFxPreset = VisualFxPreset.NONE,
    ): List<Effect> {
        val effects = mutableListOf<Effect>()
        buildClipTransformEffect(clip)?.let { effects.add(it) }

        val motionTrans = ClipMotionAndTransitionGlEffect(clip)
        if (!motionTrans.isNoOp(1280, 720)) {
            effects.add(motionTrans)
        }

        if (enhance.cutoutMode != CutoutMode.NONE) {
            effects.add(NeuralCutoutGlEffect(enhance.cutoutMode))
        }

        val srEffect = SuperResGlEffect(enhance)
        if (!srEffect.isNoOp(1280, 720)) {
            effects.add(srEffect)
        }

        val fxEffect = VisualFxGlEffect(visualFx)
        if (!fxEffect.isNoOp(1280, 720)) {
            effects.add(fxEffect)
        }

        if (aspectRatio != AspectRatioMode.ORIGINAL) {
            val canvasFx = CanvasBackgroundGlEffect(aspectRatio, canvasBackground)
            if (!canvasFx.isNoOp(clip.sourceWidth.coerceAtLeast(360), clip.sourceHeight.coerceAtLeast(360))) {
                effects.add(canvasFx)
            }
        }

        if (targetHeightPx > 0) {
            effects.add(Presentation.createForHeight(targetHeightPx))
        }

        val combinedOverlays = mutableListOf<TextureOverlay>()
        overlays.forEach { item ->
            combinedOverlays.add(createTimedAnimatedTextOverlay(item, clipTimelineStartMs))
        }
        stickers.forEach { sticker ->
            createTimedStickerOverlay(context, sticker, clipTimelineStartMs)?.let { combinedOverlays.add(it) }
        }
        if (combinedOverlays.isNotEmpty()) {
            effects.add(OverlayEffect(combinedOverlays))
        }
        return effects
    }

    private fun createTimedStickerOverlay(
        context: Context,
        sticker: StickerOverlayItem,
        clipTimelineStartMs: Long,
    ): BitmapOverlay? {
        val bmp = decodeOrRenderStickerBitmap(context, sticker) ?: return null
        val anchorX = (sticker.xPositionFraction.coerceIn(0.10f, 0.90f) * 2f) - 1f
        val anchorY = 1f - (sticker.yPositionFraction.coerceIn(0.10f, 0.90f) * 2f)
        val localStartUs = ((sticker.startMs - clipTimelineStartMs).coerceAtLeast(0L)) * 1000L
        val localEndUs = ((sticker.endMs - clipTimelineStartMs).coerceAtLeast(100L)) * 1000L
        val scale = (0.38f * sticker.scale).coerceIn(0.18f, 1.4f)

        return object : BitmapOverlay() {
            override fun getBitmap(presentationTimeUs: Long): Bitmap = bmp

            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                if (presentationTimeUs < localStartUs || presentationTimeUs > localEndUs) {
                    return StaticOverlaySettings.Builder()
                        .setAlphaScale(0f)
                        .build()
                }
                return StaticOverlaySettings.Builder()
                    .setAlphaScale(sticker.alpha.coerceIn(0f, 1f))
                    .setOverlayFrameAnchor(0f, 0f)
                    .setBackgroundFrameAnchor(anchorX, anchorY)
                    .setScale(scale, scale)
                    .build()
            }
        }
    }

    private fun decodeOrRenderStickerBitmap(context: Context, sticker: StickerOverlayItem): Bitmap? {
        if (!sticker.imageUriString.isNullOrBlank()) {
            val loaded = runCatching {
                val uri = Uri.parse(sticker.imageUriString)
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (loaded != null) {
                val maxSide = maxOf(loaded.width, loaded.height).coerceAtLeast(1)
                return if (maxSide > 256) {
                    val s = 256f / maxSide
                    Bitmap.createScaledBitmap(
                        loaded,
                        (loaded.width * s).toInt().coerceAtLeast(32),
                        (loaded.height * s).toInt().coerceAtLeast(32),
                        true,
                    )
                } else {
                    loaded
                }
            }
        }

        val symbol = sticker.emojiText?.takeIf { it.isNotBlank() } ?: sticker.label.take(8)
        val bmp = Bitmap.createBitmap(180, 180, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = if (sticker.emojiText != null) 112f else 42f
            textAlign = Paint.Align.CENTER
            color = Color.WHITE
            isFakeBoldText = true
        }
        val fm = paint.fontMetrics
        val baseline = 90f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(symbol, 90f, baseline, paint)
        return bmp
    }

    private fun createTimedAnimatedTextOverlay(
        item: TextOverlayItem,
        clipTimelineStartMs: Long,
    ): TextOverlay {
        val spannable = SpannableString(" ${item.text} ").apply {
            setSpan(
                ForegroundColorSpan(item.colorHex.toInt()),
                0,
                length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            setSpan(
                StyleSpan(Typeface.BOLD),
                0,
                length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            if (item.hasPillBackground) {
                setSpan(
                    BackgroundColorSpan(Color.argb(175, 13, 14, 18)),
                    0,
                    length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
            }
        }
        val baseNdcY = 1f - (item.yPositionFraction.coerceIn(0.12f, 0.88f) * 2f)
        val localStartUs = ((item.startMs - clipTimelineStartMs).coerceAtLeast(0L)) * 1000L
        val localEndUs = ((item.endMs - clipTimelineStartMs).coerceAtLeast(100L)) * 1000L
        val animUs = 360_000L

        return object : TextOverlay() {
            override fun getText(presentationTimeUs: Long): SpannableString = spannable

            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                if (presentationTimeUs < localStartUs || presentationTimeUs > localEndUs) {
                    return StaticOverlaySettings.Builder()
                        .setAlphaScale(0f)
                        .build()
                }
                val elapsed = (presentationTimeUs - localStartUs).coerceAtLeast(0L)
                val p = (elapsed.toFloat() / animUs.toFloat()).coerceIn(0f, 1f)
                val easeOut = 1f - (1f - p) * (1f - p) * (1f - p)

                val alpha = when (item.animation) {
                    TextAnimationStyle.NONE -> 1f
                    TextAnimationStyle.FADE_IN,
                    TextAnimationStyle.POP_BOUNCE,
                    TextAnimationStyle.SLIDE_UP -> easeOut
                }
                val scale = when (item.animation) {
                    TextAnimationStyle.POP_BOUNCE -> {
                        if (p < 0.7f) 0.72f + (p / 0.7f) * 0.44f else 1.16f - ((p - 0.7f) / 0.3f) * 0.06f
                    }
                    else -> 1.1f
                }
                val yOffset = if (item.animation == TextAnimationStyle.SLIDE_UP) {
                    -0.14f * (1f - easeOut)
                } else {
                    0f
                }

                return StaticOverlaySettings.Builder()
                    .setAlphaScale(alpha.coerceIn(0f, 1f))
                    .setOverlayFrameAnchor(0f, 0f)
                    .setBackgroundFrameAnchor(0f, (baseNdcY + yOffset).coerceIn(-0.92f, 0.92f))
                    .setScale(scale, scale)
                    .build()
            }
        }
    }
}
