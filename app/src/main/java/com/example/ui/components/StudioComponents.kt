package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.model.AspectRatioMode
import com.example.data.model.CanvasBackgroundMode
import com.example.data.model.EnhanceSettings
import com.example.data.model.SpeedCurvePreset
import com.example.data.model.StickerOverlayItem
import com.example.data.model.SuperResTelemetry
import com.example.data.model.TextAnimationStyle
import com.example.data.model.TextOverlayItem
import com.example.data.model.UpscalePreset
import com.example.data.model.VideoClipItem
import com.example.data.model.VisualFxPreset
import com.example.engine.Media3EffectsBuilder
import com.example.ui.theme.AiCyan
import com.example.ui.theme.AmberPlayhead
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.PrismIndigo
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSlateDark
import com.example.ui.theme.StudioSurfaceHighest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object StudioFormatUtils {
    fun formatTimecode(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val totalSec = clamped / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        val tenths = (clamped % 1000L) / 100L
        return String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
    }

    fun formatDurationShort(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
    }

    fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024f)
            else -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
        }
    }
}

@Composable
fun OfflineBadgePill(
    text: String = "100% OFFLINE · LOCAL ML",
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = AiCyan.copy(alpha = 0.14f),
        border = androidx.compose.foundation.BorderStroke(1.dp, AiCyan.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WifiOff,
                contentDescription = null,
                tint = AiCyan,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = AiCyan,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun BeforeAfterSplitViewer(
    originalBitmap: Bitmap,
    upscaledBitmap: Bitmap,
    telemetry: SuperResTelemetry?,
    modifier: Modifier = Modifier,
) {
    var splitFraction by remember { mutableFloatStateOf(0.5f) }
    val origImg = remember(originalBitmap) { originalBitmap.asImageBitmap() }
    val upImg = remember(upscaledBitmap) { upscaledBitmap.asImageBitmap() }

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(StudioObsidian)
            .border(1.dp, AiCyan.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    splitFraction = (change.position.x / w).coerceIn(0.06f, 0.94f)
                }
            }
            .semantics {
                contentDescription = "Before and after AI HD upscale split comparison slider"
            }
            .testTag("ai_split_compare_canvas"),
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val dividerX = (widthPx * splitFraction).roundToInt()

        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasW = size.width
            val canvasH = size.height
            val imgAspect = upImg.width.toFloat() / upImg.height.toFloat().coerceAtLeast(1f)
            val canvasAspect = canvasW / canvasH.coerceAtLeast(1f)
            val (drawW, drawH) = if (imgAspect > canvasAspect) {
                canvasW to (canvasW / imgAspect)
            } else {
                (canvasH * imgAspect) to canvasH
            }
            val left = ((canvasW - drawW) / 2f).roundToInt()
            val top = ((canvasH - drawH) / 2f).roundToInt()
            val dstOffset = IntOffset(left, top)
            val dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt())
            val splitX = canvasW * splitFraction

            clipRect(left = 0f, top = 0f, right = splitX, bottom = canvasH) {
                drawImage(
                    image = origImg,
                    dstOffset = dstOffset,
                    dstSize = dstSize,
                )
            }

            clipRect(left = splitX, top = 0f, right = canvasW, bottom = canvasH) {
                drawImage(
                    image = upImg,
                    dstOffset = dstOffset,
                    dstSize = dstSize,
                )
            }

            drawLine(
                color = AiCyan,
                start = Offset(splitX, 0f),
                end = Offset(splitX, canvasH),
                strokeWidth = 3.dp.toPx(),
            )
        }

        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            shape = RoundedCornerShape(8.dp),
            color = StudioObsidian.copy(alpha = 0.78f),
        ) {
            Text(
                text = "ORIGINAL ${telemetry?.let { "${it.sourceHeight}p" } ?: ""}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            shape = RoundedCornerShape(8.dp),
            color = AiCyan.copy(alpha = 0.90f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = StudioObsidian,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = "AI HD ${telemetry?.let { "${it.upscaledHeight}p" } ?: ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioObsidian,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(dividerX - 20.dp.roundToPx(), 0) }
                .align(Alignment.CenterStart)
                .size(40.dp)
                .clip(CircleShape)
                .background(AiCyan)
                .border(2.dp, StudioObsidian, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.CompareArrows,
                contentDescription = "Drag compare handle",
                tint = StudioObsidian,
                modifier = Modifier.size(20.dp),
            )
        }

        if (telemetry != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(10.dp),
                shape = RoundedCornerShape(999.dp),
                color = StudioObsidian.copy(alpha = 0.82f),
            ) {
                Text(
                    text = "+${telemetry.sharpnessGainPercent}% edge clarity · ${telemetry.processingTimeMs}ms local",
                    style = MonoTimecodeStyle.copy(fontSize = 11.sp),
                    color = AiCyan,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerPreview(
    clips: List<VideoClipItem>,
    selectedClipIndex: Int,
    overlays: List<TextOverlayItem>,
    enhance: EnhanceSettings,
    aspectRatio: AspectRatioMode,
    playheadMs: Long,
    isPlaying: Boolean,
    visualFx: VisualFxPreset = VisualFxPreset.NONE,
    canvasBackground: CanvasBackgroundMode = CanvasBackgroundMode.BLURRED_VIDEO,
    stickers: List<StickerOverlayItem> = emptyList(),
    bgmUriString: String? = null,
    bgmVolume: Float = 0.65f,
    bgmLoop: Boolean = true,
    bgmFadeInMs: Long = 500L,
    bgmFadeOutMs: Long = 800L,
    bgmAutoDuck: Boolean = false,
    voiceoverUriString: String? = null,
    voiceoverVolume: Float = 1.0f,
    onPlayheadUpdated: (Long) -> Unit,
    onPlaybackStateChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
        }
    }
    val bgmPlayer = remember(context) {
        ExoPlayer.Builder(context).build()
    }
    val voiceoverPlayer = remember(context) {
        ExoPlayer.Builder(context).build()
    }
    var activeMediaItemIndex by remember { mutableIntStateOf(0) }

    val activeClip = clips.getOrNull(activeMediaItemIndex)
        ?: clips.getOrNull(selectedClipIndex)
        ?: clips.firstOrNull()

    val sourceClipKeys = remember(clips) {
        clips.map { Triple(it.uriString, it.trimStartMs, it.trimEndMs) }
    }

    LaunchedEffect(sourceClipKeys) {
        val mediaItems = clips.map { clip ->
            MediaItem.Builder()
                .setUri(Uri.parse(clip.uriString))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                        .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 250L))
                        .build()
                )
                .build()
        }
        exoPlayer.setMediaItems(mediaItems, false)
        exoPlayer.prepare()
    }

    LaunchedEffect(bgmUriString, bgmLoop) {
        if (!bgmUriString.isNullOrBlank()) {
            bgmPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(bgmUriString)))
            bgmPlayer.repeatMode = if (bgmLoop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            bgmPlayer.prepare()
        } else {
            bgmPlayer.stop()
            bgmPlayer.clearMediaItems()
        }
    }

    LaunchedEffect(voiceoverUriString) {
        if (!voiceoverUriString.isNullOrBlank()) {
            voiceoverPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(voiceoverUriString)))
            voiceoverPlayer.repeatMode = Player.REPEAT_MODE_OFF
            voiceoverPlayer.prepare()
        } else {
            voiceoverPlayer.stop()
            voiceoverPlayer.clearMediaItems()
        }
    }

    LaunchedEffect(bgmVolume) {
        bgmPlayer.volume = bgmVolume.coerceIn(0f, 1f)
    }

    LaunchedEffect(voiceoverVolume) {
        voiceoverPlayer.volume = voiceoverVolume.coerceIn(0f, 1f)
    }

    LaunchedEffect(
        enhance,
        visualFx,
        aspectRatio,
        canvasBackground,
        activeClip?.rotationDegrees,
        activeClip?.flipHorizontal,
        activeClip?.flipVertical,
        activeClip?.zoomScale,
        activeClip?.transition,
        activeClip?.keyframeMotion,
    ) {
        val effects = Media3EffectsBuilder.buildPreviewEffects(
            enhance = enhance,
            clip = activeClip,
            aspectRatio = aspectRatio,
            canvasBackground = canvasBackground,
            visualFx = visualFx,
        )
        exoPlayer.setVideoEffects(effects)
    }

    LaunchedEffect(isPlaying, bgmUriString, voiceoverUriString) {
        if (isPlaying) {
            if (!exoPlayer.isPlaying) exoPlayer.play()
            if (!bgmUriString.isNullOrBlank() && !bgmPlayer.isPlaying) bgmPlayer.play()
            if (!voiceoverUriString.isNullOrBlank() && !voiceoverPlayer.isPlaying) voiceoverPlayer.play()
        } else {
            if (exoPlayer.isPlaying) exoPlayer.pause()
            if (bgmPlayer.isPlaying) bgmPlayer.pause()
            if (voiceoverPlayer.isPlaying) voiceoverPlayer.pause()
        }
    }

    LaunchedEffect(activeClip?.speed, activeClip?.speedCurve, activeClip?.volume, activeClip?.voiceFx) {
        if (activeClip != null) {
            val spd = if (activeClip.speedCurve != SpeedCurvePreset.CUSTOM) {
                activeClip.speedCurve.speedAtProgress(0f)
            } else {
                activeClip.speed
            }
            exoPlayer.playbackParameters = PlaybackParameters(
                spd.coerceIn(0.25f, 4f),
                activeClip.voiceFx.pitchMultiplier.coerceIn(0.5f, 2.0f),
            )
            exoPlayer.volume = activeClip.volume.coerceIn(0f, 1f)
        }
    }

    LaunchedEffect(playheadMs, isPlaying) {
        if (!isPlaying && clips.isNotEmpty()) {
            var remaining = playheadMs
            var targetIdx = 0
            for (i in clips.indices) {
                val dur = clips[i].effectiveTimelineDurationMs
                if (remaining <= dur || i == clips.lastIndex) {
                    targetIdx = i
                    break
                }
                remaining -= dur
            }
            val clip = clips[targetIdx]
            val localFrac = (remaining.toFloat() / clip.effectiveTimelineDurationMs.toFloat()).coerceIn(0f, 1f)
            val localPos = (localFrac * clip.trimmedSourceDurationMs).toLong().coerceIn(0L, clip.trimmedSourceDurationMs)
            val playerPos = exoPlayer.currentPosition
            if (exoPlayer.currentMediaItemIndex != targetIdx || abs(playerPos - localPos) > 120L) {
                exoPlayer.seekTo(targetIdx, localPos)
                activeMediaItemIndex = targetIdx
            }
            if (!bgmUriString.isNullOrBlank() && bgmPlayer.duration > 0L) {
                val bgmTarget = if (bgmLoop) playheadMs % bgmPlayer.duration else playheadMs.coerceAtMost(bgmPlayer.duration)
                if (abs(bgmPlayer.currentPosition - bgmTarget) > 200L) {
                    bgmPlayer.seekTo(bgmTarget)
                }
            }
            if (!voiceoverUriString.isNullOrBlank() && voiceoverPlayer.duration > 0L) {
                val voTarget = playheadMs.coerceAtMost(voiceoverPlayer.duration)
                if (abs(voiceoverPlayer.currentPosition - voTarget) > 200L) {
                    voiceoverPlayer.seekTo(voTarget)
                }
            }
        }
    }

    LaunchedEffect(isPlaying, clips, bgmVolume, bgmFadeInMs, bgmFadeOutMs, bgmAutoDuck, voiceoverVolume) {
        val totalMs = clips.sumOf { it.effectiveTimelineDurationMs }.coerceAtLeast(1L)
        while (isPlaying) {
            val idx = exoPlayer.currentMediaItemIndex.coerceIn(0, (clips.size - 1).coerceAtLeast(0))
            activeMediaItemIndex = idx
            var timelinePos = 0L
            for (i in 0 until idx) {
                timelinePos += clips[i].effectiveTimelineDurationMs
            }
            val currentClip = clips.getOrNull(idx)
            if (currentClip != null) {
                val frac = (exoPlayer.currentPosition.toFloat() / currentClip.trimmedSourceDurationMs.toFloat()).coerceIn(0f, 1f)
                val targetSpeed = if (currentClip.speedCurve != SpeedCurvePreset.CUSTOM) {
                    currentClip.speedCurve.speedAtProgress(frac).coerceIn(0.25f, 4f)
                } else {
                    currentClip.speed.coerceIn(0.25f, 4f)
                }
                val targetPitch = currentClip.voiceFx.pitchMultiplier.coerceIn(0.5f, 2.0f)
                if (abs(exoPlayer.playbackParameters.speed - targetSpeed) > 0.05f ||
                    abs(exoPlayer.playbackParameters.pitch - targetPitch) > 0.03f
                ) {
                    exoPlayer.playbackParameters = PlaybackParameters(targetSpeed, targetPitch)
                }
                timelinePos += (frac * currentClip.effectiveTimelineDurationMs).toLong()

                val clipElapsedMs = (frac * currentClip.effectiveTimelineDurationMs).toLong()
                val clipRemMs = (currentClip.effectiveTimelineDurationMs - clipElapsedMs).coerceAtLeast(0L)
                var clipGain = currentClip.volume.coerceIn(0f, 1f)
                if (currentClip.audioFadeInMs > 0L && clipElapsedMs < currentClip.audioFadeInMs) {
                    clipGain *= (clipElapsedMs.toFloat() / currentClip.audioFadeInMs.toFloat()).coerceIn(0f, 1f)
                }
                if (currentClip.audioFadeOutMs > 0L && clipRemMs < currentClip.audioFadeOutMs) {
                    clipGain *= (clipRemMs.toFloat() / currentClip.audioFadeOutMs.toFloat()).coerceIn(0f, 1f)
                }
                exoPlayer.volume = clipGain

                var bgmGain = bgmVolume.coerceIn(0f, 1f)
                if (bgmFadeInMs > 0L && timelinePos < bgmFadeInMs) {
                    bgmGain *= (timelinePos.toFloat() / bgmFadeInMs.toFloat()).coerceIn(0f, 1f)
                }
                val remTotal = (totalMs - timelinePos).coerceAtLeast(0L)
                if (bgmFadeOutMs > 0L && remTotal < bgmFadeOutMs) {
                    bgmGain *= (remTotal.toFloat() / bgmFadeOutMs.toFloat()).coerceIn(0f, 1f)
                }
                if (bgmAutoDuck && (currentClip.volume > 0.15f || !voiceoverUriString.isNullOrBlank())) {
                    bgmGain *= 0.35f
                }
                bgmPlayer.volume = bgmGain
            }
            onPlayheadUpdated(timelinePos)
            delay(80L)
        }
    }

    DisposableEffect(exoPlayer, bgmPlayer, voiceoverPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                onPlaybackStateChanged(playing)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                activeMediaItemIndex = exoPlayer.currentMediaItemIndex.coerceAtLeast(0)
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            bgmPlayer.release()
            voiceoverPlayer.release()
        }
    }

    val previewRatio = aspectRatio.ratio ?: run {
        val first = clips.firstOrNull()
        if (first != null && first.sourceHeight > 0) {
            (first.sourceWidth.toFloat() / first.sourceHeight.toFloat()).coerceIn(0.5f, 2.2f)
        } else {
            16f / 9f
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(StudioObsidian),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(previewRatio, matchHeightConstraintsFirst = true)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black)
                .clipToBounds(),
        ) {
            val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        player = exoPlayer
                    }
                },
                update = { view ->
                    if (view.player != exoPlayer) view.player = exoPlayer
                },
                modifier = Modifier.fillMaxSize(),
            )

            // Live Stickers & Picture-in-Picture Photo Overlays
            val visibleStickers = stickers.filter { playheadMs in it.startMs..it.endMs }
            visibleStickers.forEach { sticker ->
                val badgePx = with(LocalDensity.current) { (58.dp * sticker.scale).toPx() }
                val xPx = (boxW * sticker.xPositionFraction - badgePx / 2f).roundToInt()
                val yPx = (boxH * sticker.yPositionFraction - badgePx / 2f).roundToInt()
                val loadedBitmap by produceState<Bitmap?>(initialValue = null, sticker.imageUriString) {
                    value = if (!sticker.imageUriString.isNullOrBlank()) {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                context.contentResolver.openInputStream(Uri.parse(sticker.imageUriString))?.use {
                                    BitmapFactory.decodeStream(it)
                                }
                            }.getOrNull()
                        }
                    } else null
                }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(xPx, yPx) }
                        .size((58.dp * sticker.scale).coerceIn(28.dp, 120.dp))
                        .graphicsLayer { alpha = sticker.alpha.coerceIn(0f, 1f) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (loadedBitmap != null) {
                        Image(
                            bitmap = loadedBitmap!!.asImageBitmap(),
                            contentDescription = sticker.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.5.dp, AiCyan.copy(alpha = 0.7f), RoundedCornerShape(10.dp)),
                        )
                    } else {
                        Text(
                            text = sticker.emojiText ?: sticker.label,
                            fontSize = (36f * sticker.scale).coerceIn(18f, 64f).sp,
                        )
                    }
                }
            }

            // Live Animated Text Overlays rendered at exact Top/Center/Bottom position
            val visibleOverlays = overlays.filter { playheadMs in it.startMs..it.endMs }
            visibleOverlays.forEach { overlay ->
                val alignment = when {
                    overlay.yPositionFraction < 0.35f -> Alignment.TopCenter
                    overlay.yPositionFraction < 0.65f -> Alignment.Center
                    else -> Alignment.BottomCenter
                }
                val animP = ((playheadMs - overlay.startMs).toFloat() / 360f).coerceIn(0f, 1f)
                val easeOut = 1f - (1f - animP) * (1f - animP) * (1f - animP)
                val ovAlpha = when (overlay.animation) {
                    TextAnimationStyle.NONE -> 1f
                    TextAnimationStyle.FADE_IN,
                    TextAnimationStyle.POP_BOUNCE,
                    TextAnimationStyle.SLIDE_UP -> easeOut
                }
                val ovScale = when (overlay.animation) {
                    TextAnimationStyle.POP_BOUNCE -> {
                        if (animP < 0.7f) 0.72f + (animP / 0.7f) * 0.36f else 1.08f - ((animP - 0.7f) / 0.3f) * 0.08f
                    }
                    else -> 1f
                }
                val ovSlidePx = if (overlay.animation == TextAnimationStyle.SLIDE_UP) (1f - easeOut) * 32f else 0f

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = alignment,
                ) {
                    Surface(
                        color = if (overlay.hasPillBackground) StudioObsidian.copy(alpha = 0.72f) else Color.Transparent,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.graphicsLayer {
                            alpha = ovAlpha.coerceIn(0f, 1f)
                            scaleX = ovScale
                            scaleY = ovScale
                            translationY = ovSlidePx
                        },
                    ) {
                        Text(
                            text = overlay.text,
                            color = Color(overlay.colorHex),
                            fontSize = overlay.fontSizeSp.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            if (enhance.upscalePreset != UpscalePreset.NONE || visualFx != VisualFxPreset.NONE) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = StudioSlateDark.copy(alpha = 0.85f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AiCyan.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = AiCyan,
                            modifier = Modifier.size(12.dp),
                        )
                        val label = buildString {
                            if (enhance.upscalePreset != UpscalePreset.NONE) append(enhance.upscalePreset.shortTag)
                            if (visualFx != VisualFxPreset.NONE) {
                                if (isNotEmpty()) append(" · ")
                                append(visualFx.label)
                            }
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = AiCyan,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AudioWaveformStrip(
    amplitudes: List<Float>,
    beatMarkersMs: List<Long>,
    totalDurationMs: Long,
    playheadMs: Long,
    modifier: Modifier = Modifier,
) {
    val safeTotal = totalDurationMs.coerceAtLeast(500L)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(StudioSurfaceHighest)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        val w = size.width
        val h = size.height
        val bars = amplitudes.ifEmpty { List(48) { 0.14f } }
        val stepW = w / bars.size.coerceAtLeast(1)
        val barW = (stepW * 0.62f).coerceAtLeast(2f)

        bars.forEachIndexed { i, amp ->
            val norm = amp.coerceIn(0.08f, 1f)
            val barH = h * norm
            val x = i * stepW + (stepW - barW) / 2f
            val y = (h - barH) / 2f
            val frac = i.toFloat() / bars.size.toFloat()
            val pastPlayhead = (frac * safeTotal) <= playheadMs
            drawRoundRect(
                color = if (pastPlayhead) AiCyan else AiCyan.copy(alpha = 0.36f),
                topLeft = Offset(x, y),
                size = ComposeSize(barW, barH),
                cornerRadius = CornerRadius(2f, 2f),
            )
        }

        // Draw amber diamond beat markers
        beatMarkersMs.forEach { beatMs ->
            val bx = ((beatMs.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)) * w
            val diamond = Path().apply {
                moveTo(bx, 0f)
                lineTo(bx + 5f, 6f)
                lineTo(bx, 12f)
                lineTo(bx - 5f, 6f)
                close()
            }
            drawPath(diamond, color = AmberPlayhead)
            drawLine(
                color = AmberPlayhead.copy(alpha = 0.45f),
                start = Offset(bx, 12f),
                end = Offset(bx, h),
                strokeWidth = 1.5f,
            )
        }

        // Current playhead needle
        val px = ((playheadMs.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)) * w
        drawLine(
            color = Color.White,
            start = Offset(px, 0f),
            end = Offset(px, h),
            strokeWidth = 2f,
        )
    }
}
