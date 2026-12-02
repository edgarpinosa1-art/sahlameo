package com.example.data.model

import kotlinx.serialization.Serializable
import java.util.UUID
import kotlin.math.roundToLong

@Serializable
enum class UpscalePreset(
    val title: String,
    val shortTag: String,
    val description: String,
    val targetHeight: Int,
    val defaultSharpness: Float,
    val defaultDenoise: Float,
    val defaultClarity: Float,
) {
    NONE(
        title = "Original",
        shortTag = "OFF",
        description = "Pass-through native source frames without AI sharpening",
        targetHeight = 0,
        defaultSharpness = 0f,
        defaultDenoise = 0f,
        defaultClarity = 0f,
    ),
    FAST_HD_1080(
        title = "AI HD 1080p",
        shortTag = "1080p AI",
        description = "On-device Lanczos + Sobel edge reconstruction to Full HD 1080p",
        targetHeight = 1080,
        defaultSharpness = 0.58f,
        defaultDenoise = 0.35f,
        defaultClarity = 0.42f,
    ),
    EDGE_QHD_1440(
        title = "Edge-SR 2K",
        shortTag = "2K AI",
        description = "Directional gradient super-resolution + bilateral deblocking to 1440p",
        targetHeight = 1440,
        defaultSharpness = 0.74f,
        defaultDenoise = 0.48f,
        defaultClarity = 0.58f,
    ),
    ULTRA_4K_2160(
        title = "Ultra 4K AI",
        shortTag = "4K AI",
        description = "Full local micro-detail reconstruction + adaptive HDR clarity to 2160p",
        targetHeight = 2160,
        defaultSharpness = 0.88f,
        defaultDenoise = 0.58f,
        defaultClarity = 0.72f,
    ),
}

@Serializable
enum class ColorGradePreset(
    val label: String,
    val saturation: Float,
    val contrast: Float,
    val brightness: Float,
    val warmth: Float,
    val swatchColorHex: Long,
) {
    NATURAL("Natural", 1.0f, 1.0f, 0.0f, 0.0f, 0xFF7B859A),
    VIVID_HDR("Vivid HDR", 1.26f, 1.15f, 0.04f, 0.02f, 0xFF2CE6C8),
    CINEMA_TEAL("Cinema Teal", 0.94f, 1.18f, -0.02f, -0.14f, 0xFF1D788F),
    WARM_FILM("Warm Film", 1.08f, 1.08f, 0.02f, 0.16f, 0xFFFFB020),
    GOLDEN_HOUR("Golden Hour", 1.18f, 1.10f, 0.05f, 0.24f, 0xFFFF8A47),
    CYBER_NEON("Cyber Neon", 1.32f, 1.24f, -0.02f, -0.18f, 0xFF8C6EFF),
    VINTAGE_FADE("Vintage Fade", 0.80f, 0.90f, 0.05f, 0.10f, 0xFFB8997A),
    NOIR_MONO("Noir B&W", 0.0f, 1.30f, -0.02f, 0.0f, 0xFF3E4352),
}

@Serializable
enum class AspectRatioMode(
    val label: String,
    val ratio: Float?,
) {
    ORIGINAL("Original", null),
    PORTRAIT_9_16("9:16 Reels", 9f / 16f),
    LANDSCAPE_16_9("16:9 Wide", 16f / 9f),
    SQUARE_1_1("1:1 Square", 1f),
    SOCIAL_4_5("4:5 Feed", 4f / 5f),
}

@Serializable
enum class ExportResolution(
    val label: String,
    val heightPx: Int,
    val badge: String,
    val baseBitrateBps: Int,
) {
    SD_480P("480p", 480, "480p", 2_500_000),
    HD_720P("720p HD", 720, "720p", 5_000_000),
    FHD_1080P("1080p Full HD", 1080, "1080p", 9_500_000),
    QHD_1440P("2K QHD", 1440, "2K", 16_000_000),
    UHD_4K_2160("4K UHD", 2160, "4K", 28_000_000),
}

@Serializable
enum class ExportFps(val fps: Int, val label: String) {
    FPS_24(24, "24"),
    FPS_30(30, "30"),
    FPS_50(50, "50"),
    FPS_60(60, "60"),
}

@Serializable
enum class ExportQuality(val label: String, val bitrateMultiplier: Float) {
    LOW("Low", 0.6f),
    RECOMMENDED("Recommended", 1.0f),
    HIGH("High", 1.45f),
    MASTER("Master", 2.0f),
}

@Serializable
enum class ExportCodec(val label: String, val subtitle: String) {
    H264("H.264", "Universal MP4"),
    H265("H.265 HEVC", "Pro Efficiency"),
}

@Serializable
enum class ClipTransition(
    val label: String,
    val durationMs: Long,
    val shaderCode: Int,
) {
    NONE("None", 0L, 0),
    DISSOLVE("Fade Black", 650L, 1),
    FLASH_WHITE("White Flash", 550L, 2),
    ZOOM_BURST("Zoom Pop", 600L, 3),
    WIPE_SLIDE("Cinema Slide", 650L, 4),
}

@Serializable
enum class SpeedCurvePreset(
    val label: String,
    val subtitle: String,
    val controlPoints: List<Float>,
) {
    CUSTOM("Uniform", "Constant clip speed", listOf(1.0f)),
    HERO("Hero", "Fast → Slow-Mo → Fast", listOf(1.85f, 1.35f, 0.45f, 0.45f, 1.40f, 1.90f)),
    BULLET("Bullet", "Snap burst then dramatic slow", listOf(2.50f, 1.75f, 0.55f, 0.42f, 0.65f, 1.45f)),
    MONTAGE("Montage", "Beat-synced tempo wave", listOf(1.60f, 0.65f, 1.85f, 0.65f, 1.50f)),
    JUMP_CUT("Flash In", "Punchy high-speed entry", listOf(2.20f, 1.50f, 1.00f, 1.00f));

    fun speedAtProgress(fraction: Float): Float {
        if (controlPoints.size <= 1) return controlPoints.firstOrNull() ?: 1.0f
        val clamped = fraction.coerceIn(0f, 1f)
        val scaled = clamped * (controlPoints.size - 1)
        val idx = scaled.toInt().coerceIn(0, controlPoints.size - 2)
        val t = scaled - idx
        return controlPoints[idx] + (controlPoints[idx + 1] - controlPoints[idx]) * t
    }

    val averageMultiplier: Float
        get() {
            if (controlPoints.size <= 1) return 1.0f
            val steps = 20
            var timeSum = 0f
            for (i in 0 until steps) {
                val spd = speedAtProgress((i + 0.5f) / steps).coerceIn(0.25f, 4.0f)
                timeSum += 1f / spd
            }
            return (steps / timeSum).coerceIn(0.25f, 4.0f)
        }
}

@Serializable
enum class KeyframeMotionPreset(
    val label: String,
    val subtitle: String,
    val code: Int,
) {
    NONE("Static", "No camera motion", 0),
    ZOOM_IN("Zoom In", "Smooth 1.0x → 1.24x push", 1),
    ZOOM_OUT("Zoom Out", "Smooth 1.24x → 1.0x pull", 2),
    PAN_LEFT("Pan Left", "Cinematic camera pan", 3),
    PAN_RIGHT("Pan Right", "Smooth reverse pan", 4),
}

@Serializable
enum class TextAnimationStyle(val label: String) {
    NONE("Static"),
    FADE_IN("Fade In"),
    POP_BOUNCE("Pop"),
    SLIDE_UP("Slide Up"),
}

@Serializable
enum class VisualFxPreset(
    val label: String,
    val subtitle: String,
    val shaderCode: Int,
) {
    NONE("None", "Clean source", 0),
    GLITCH_RGB("Glitch RGB", "Chromatic split + scan", 1),
    VHS_RETRO("VHS Retro", "Analog tape scanlines", 2),
    DREAMY_GLOW("Dreamy Glow", "Soft bloom halo", 3),
    FILM_GRAIN("35mm Grain", "Fine cinema texture", 4),
}

@Serializable
enum class CanvasBackgroundMode(
    val label: String,
    val code: Int,
) {
    BLURRED_VIDEO("Blurred BG", 1),
    BLACK("Black Matte", 0),
    STUDIO_NAVY("Studio Navy", 2),
    WARM_CREAM("Warm Cream", 3),
}

@Serializable
enum class VoiceFxPreset(
    val label: String,
    val subtitle: String,
    val pitchMultiplier: Float,
) {
    NORMAL("Natural", "Original voice", 1.0f),
    DEEP_BASS("Deep Bass", "Warm low narrator", 0.78f),
    CHIPMUNK("Chipmunk", "Playful high pitch", 1.38f),
    ECHO_REVERB("Hall Echo", "Spatial delay reverb", 1.0f),
    RADIO_LOFI("Vintage Radio", "Warm broadcast filter", 1.0f),
}

@Serializable
data class StickerOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val imageUriString: String? = null,
    val emojiText: String? = null,
    val startMs: Long = 0L,
    val endMs: Long = 4000L,
    val xPositionFraction: Float = 0.80f,
    val yPositionFraction: Float = 0.24f,
    val scale: Float = 1.0f,
    val alpha: Float = 1.0f,
)

@Serializable
data class VideoClipItem(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val displayName: String,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val durationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = durationMs,
    val speed: Float = 1.0f,
    val volume: Float = 1.0f,
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val zoomScale: Float = 1.0f,
    val transition: ClipTransition = ClipTransition.NONE,
    val speedCurve: SpeedCurvePreset = SpeedCurvePreset.CUSTOM,
    val keyframeMotion: KeyframeMotionPreset = KeyframeMotionPreset.NONE,
    val audioFadeInMs: Long = 0L,
    val audioFadeOutMs: Long = 0L,
    val voiceFx: VoiceFxPreset = VoiceFxPreset.NORMAL,
) {
    val trimmedSourceDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(250L)

    val effectiveTimelineDurationMs: Long
        get() {
            val effectiveSpeed = if (speedCurve == SpeedCurvePreset.CUSTOM) {
                speed.coerceIn(0.25f, 4.0f)
            } else {
                speedCurve.averageMultiplier
            }
            return (trimmedSourceDurationMs / effectiveSpeed).roundToLong().coerceAtLeast(200L)
        }
}

@Serializable
data class TextOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startMs: Long = 0L,
    val endMs: Long = 4000L,
    val yPositionFraction: Float = 0.82f,
    val colorHex: Long = 0xFFFFFFFF,
    val fontSizeSp: Int = 22,
    val hasPillBackground: Boolean = true,
    val animation: TextAnimationStyle = TextAnimationStyle.POP_BOUNCE,
)

@Serializable
enum class AiEngineMode(
    val title: String,
    val shortBadge: String,
    val licenseTag: String,
    val description: String,
    val shaderIndex: Int,
) {
    QUICKS_SR(
        title = "QuickSR Edge",
        shortBadge = "QuickSR",
        licenseTag = "BSD · 60fps",
        description = "Fast bilateral deblocking + edge sharpening tuned for smooth real-time playback & quick export",
        shaderIndex = 0,
    ),
    SPAN_TENSOR(
        title = "SPAN Tensor",
        shortBadge = "SPAN",
        licenseTag = "Apache 2.0",
        description = "8-neighbor structure-preserving directional sharpening with anti-ringing halo clamp",
        shaderIndex = 1,
    ),
    ANIME4K(
        title = "Anime4K Restore",
        shortBadge = "Anime4K",
        licenseTag = "MIT · GLSL",
        description = "Luminance-gradient thinning & crisp line reconstruction for anime, 2D art, text & gaming clips",
        shaderIndex = 2,
    ),
    REAL_ESRGAN_MASTER(
        title = "ESRGAN Dual-Pass",
        shortBadge = "ESRGAN+",
        licenseTag = "BSD · Ultra",
        description = "2-stage artifact deblocking + local micro-detail reconstruction + HDR clarity curve",
        shaderIndex = 3,
    ),
}

@Serializable
enum class CutoutMode(
    val label: String,
    val subtitle: String,
) {
    NONE("Off", "Original background"),
    PORTRAIT_BLUR("Portrait Bokeh", "ML Kit neural DSLR blur"),
    STUDIO_DARK("Remove BG", "Clean obsidian studio matte"),
    GREEN_SCREEN("Chroma Green", "Green screen background"),
}

@Serializable
data class EnhanceSettings(
    val upscalePreset: UpscalePreset = UpscalePreset.FAST_HD_1080,
    val engineMode: AiEngineMode = AiEngineMode.SPAN_TENSOR,
    val cutoutMode: CutoutMode = CutoutMode.NONE,
    val customTfliteName: String? = null,
    val sharpness: Float = 0.58f,
    val denoise: Float = 0.35f,
    val clarity: Float = 0.42f,
    val saturation: Float = 1.0f,
    val contrast: Float = 1.0f,
    val brightness: Float = 0.0f,
    val warmth: Float = 0.0f,
    val vignette: Float = 0.0f,
    val colorGrade: ColorGradePreset = ColorGradePreset.NATURAL,
)

@Serializable
data class EditorProject(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val thumbnailPath: String? = null,
    val aspectRatio: AspectRatioMode = AspectRatioMode.ORIGINAL,
    val clips: List<VideoClipItem> = emptyList(),
    val overlays: List<TextOverlayItem> = emptyList(),
    val enhance: EnhanceSettings = EnhanceSettings(),
    val bgmUriString: String? = null,
    val bgmTitle: String? = null,
    val bgmVolume: Float = 0.65f,
    val bgmLoop: Boolean = true,
    val bgmFadeInMs: Long = 500L,
    val bgmFadeOutMs: Long = 800L,
    val bgmAutoDuck: Boolean = false,
    val visualFx: VisualFxPreset = VisualFxPreset.NONE,
    val canvasBackground: CanvasBackgroundMode = CanvasBackgroundMode.BLURRED_VIDEO,
    val stickers: List<StickerOverlayItem> = emptyList(),
    val voiceoverUriString: String? = null,
    val voiceoverTitle: String? = null,
    val voiceoverVolume: Float = 1.0f,
    val beatMarkersMs: List<Long> = emptyList(),
) {
    val totalDurationMs: Long
        get() = clips.sumOf { it.effectiveTimelineDurationMs }
}

@Serializable
data class ExportRecord(
    val id: String = UUID.randomUUID().toString(),
    val projectTitle: String,
    val outputUriString: String,
    val filePath: String,
    val resolutionLabel: String,
    val fps: Int,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val upscaleTag: String,
    val createdAtMs: Long = System.currentTimeMillis(),
)

data class SuperResTelemetry(
    val sourceWidth: Int,
    val sourceHeight: Int,
    val upscaledWidth: Int,
    val upscaledHeight: Int,
    val processingTimeMs: Long,
    val sharpnessGainPercent: Int,
    val presetTitle: String,
)
