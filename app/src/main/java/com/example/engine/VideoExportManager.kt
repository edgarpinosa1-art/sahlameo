package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.data.model.EditorProject
import com.example.data.model.ExportCodec
import com.example.data.model.ExportFps
import com.example.data.model.ExportQuality
import com.example.data.model.ExportRecord
import com.example.data.model.ExportResolution
import com.example.data.model.SpeedCurvePreset
import com.example.data.model.VoiceFxPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

sealed class ExportProgressState {
    data object Idle : ExportProgressState()
    data class Exporting(
        val progressPercent: Int,
        val stageLabel: String,
    ) : ExportProgressState()
    data class Success(val record: ExportRecord) : ExportProgressState()
    data class Error(val message: String) : ExportProgressState()
}

@OptIn(UnstableApi::class)
class VideoExportManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeTransformer: Transformer? = null
    private var progressRunnable: Runnable? = null

    private val _exportState = MutableStateFlow<ExportProgressState>(ExportProgressState.Idle)
    val exportState: StateFlow<ExportProgressState> = _exportState.asStateFlow()

    fun resetState() {
        _exportState.value = ExportProgressState.Idle
    }

    fun cancelExport() {
        mainHandler.post {
            progressRunnable?.let { mainHandler.removeCallbacks(it) }
            progressRunnable = null
            activeTransformer?.cancel()
            activeTransformer = null
            _exportState.value = ExportProgressState.Idle
        }
    }

    fun startExport(
        project: EditorProject,
        resolution: ExportResolution,
        fps: ExportFps,
        quality: ExportQuality,
        codec: ExportCodec,
        onCompletedRecord: (ExportRecord) -> Unit,
    ) {
        if (project.clips.isEmpty()) {
            _exportState.value = ExportProgressState.Error("Add at least one video clip before exporting.")
            return
        }

        mainHandler.post {
            val tempDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "LumenCut_${resolution.badge}_${fps.fps}fps_$timestamp.mp4"
            val tempOutputFile = File(tempDir, fileName)
            if (tempOutputFile.exists()) tempOutputFile.delete()

            _exportState.value = ExportProgressState.Exporting(
                progressPercent = 2,
                stageLabel = "Initializing ${project.enhance.upscalePreset.title} pipeline…",
            )

            var timelineCursorMs = 0L
            val duckIntervalsMs = mutableListOf<Pair<Long, Long>>()
            val editedItems = project.clips.map { clip ->
                val clipStartMs = timelineCursorMs
                val clipEndMs = clipStartMs + clip.effectiveTimelineDurationMs
                timelineCursorMs = clipEndMs
                if (clip.volume > 0.15f) {
                    duckIntervalsMs.add(clipStartMs to clipEndMs)
                }

                val mediaItem = MediaItem.Builder()
                    .setUri(Uri.parse(clip.uriString))
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                            .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 250L))
                            .build()
                    )
                    .build()

                val audioProcessors = mutableListOf<AudioProcessor>()
                val videoEffects = mutableListOf<Effect>()

                // Synchronized speed ramp curve or constant speed for both audio & video
                if (clip.speedCurve != SpeedCurvePreset.CUSTOM) {
                    val curveProvider = VelocityCurveSpeedProvider(
                        curve = clip.speedCurve,
                        trimmedSourceDurationMs = clip.trimmedSourceDurationMs,
                    )
                    val speedPair = Effects.createExperimentalSpeedChangingEffect(curveProvider)
                    audioProcessors.add(speedPair.first)
                    videoEffects.add(speedPair.second)
                } else if (abs(clip.speed - 1.0f) > 0.04f) {
                    val speedValue = clip.speed.coerceIn(0.25f, 4.0f)
                    val speedProvider = object : SpeedProvider {
                        override fun getSpeed(timeUs: Long): Float = speedValue
                        override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
                    }
                    val speedPair = Effects.createExperimentalSpeedChangingEffect(speedProvider)
                    audioProcessors.add(speedPair.first)
                    videoEffects.add(speedPair.second)
                }

                if (abs(clip.voiceFx.pitchMultiplier - 1.0f) > 0.02f) {
                    audioProcessors.add(
                        SonicAudioProcessor().apply {
                            setPitch(clip.voiceFx.pitchMultiplier)
                        }
                    )
                }

                if (clip.volume in 0.03f..0.99f || clip.audioFadeInMs > 0L || clip.audioFadeOutMs > 0L || clip.voiceFx != VoiceFxPreset.NORMAL) {
                    audioProcessors.add(
                        StudioEnvelopeAudioProcessor(
                            baseGain = clip.volume,
                            totalDurationMs = clip.effectiveTimelineDurationMs,
                            fadeInMs = clip.audioFadeInMs,
                            fadeOutMs = clip.audioFadeOutMs,
                            voiceFx = clip.voiceFx,
                        )
                    )
                }

                val clipOverlays = project.overlays.filter { ov ->
                    ov.endMs >= clipStartMs && ov.startMs <= clipEndMs
                }
                val clipStickers = project.stickers.filter { st ->
                    st.endMs >= clipStartMs && st.startMs <= clipEndMs
                }
                videoEffects.addAll(
                    Media3EffectsBuilder.buildExportEffects(
                        context = context,
                        enhance = project.enhance,
                        targetHeightPx = resolution.heightPx,
                        clip = clip,
                        overlays = clipOverlays,
                        stickers = clipStickers,
                        clipTimelineStartMs = clipStartMs,
                        aspectRatio = project.aspectRatio,
                        canvasBackground = project.canvasBackground,
                        visualFx = project.visualFx,
                    )
                )

                EditedMediaItem.Builder(mediaItem)
                    .setRemoveAudio(clip.volume <= 0.02f)
                    .setEffects(Effects(audioProcessors, videoEffects))
                    .build()
            }

            val videoSequence = EditedMediaItemSequence.withAudioAndVideoFrom(editedItems)
            val sequences = mutableListOf(videoSequence)

            if (!project.bgmUriString.isNullOrBlank()) {
                val activeDuckWindows = if (project.bgmAutoDuck) duckIntervalsMs else emptyList()
                val bgmProcessor = StudioEnvelopeAudioProcessor(
                    baseGain = project.bgmVolume,
                    totalDurationMs = project.totalDurationMs,
                    fadeInMs = project.bgmFadeInMs,
                    fadeOutMs = project.bgmFadeOutMs,
                    duckIntervalsMs = activeDuckWindows,
                    duckFactor = 0.35f,
                )
                val bgmEffects = if (bgmProcessor.isActive() || project.bgmVolume < 0.99f || project.bgmFadeInMs > 0L || project.bgmFadeOutMs > 0L || project.bgmAutoDuck) {
                    Effects(listOf(bgmProcessor), emptyList())
                } else {
                    Effects.EMPTY
                }
                val bgmItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.parse(project.bgmUriString)))
                    .setRemoveVideo(true)
                    .setEffects(bgmEffects)
                    .build()
                val bgmSeq = EditedMediaItemSequence.withAudioFrom(listOf(bgmItem))
                    .buildUpon()
                    .setIsLooping(project.bgmLoop)
                    .build()
                sequences.add(bgmSeq)
            }

            if (!project.voiceoverUriString.isNullOrBlank()) {
                val voProcessor = StudioEnvelopeAudioProcessor(
                    baseGain = project.voiceoverVolume,
                    totalDurationMs = project.totalDurationMs,
                    fadeInMs = 120L,
                    fadeOutMs = 180L,
                )
                val voItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.parse(project.voiceoverUriString)))
                    .setRemoveVideo(true)
                    .setEffects(Effects(listOf(voProcessor), emptyList()))
                    .build()
                sequences.add(EditedMediaItemSequence.withAudioFrom(listOf(voItem)))
            }

            val composition = Composition.Builder(sequences).build()

            val fpsScale = (fps.fps / 30f).coerceIn(0.8f, 1.6f)
            val targetBitrate = (resolution.baseBitrateBps * quality.bitrateMultiplier * fpsScale).roundToInt()

            val encoderFactory = DefaultEncoderFactory.Builder(context)
                .setEnableFallback(true)
                .setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder()
                        .setBitrate(targetBitrate)
                        .build()
                )
                .build()

            val videoMime = if (codec == ExportCodec.H265) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(videoMime)
                .setEncoderFactory(encoderFactory)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        stopProgressPolling()
                        activeTransformer = null
                        val published = publishToDeviceGallery(
                            tempFile = tempOutputFile,
                            displayName = fileName,
                        )
                        val fileSize = if (tempOutputFile.exists()) tempOutputFile.length() else exportResult.fileSizeBytes
                        val record = ExportRecord(
                            projectTitle = project.title,
                            outputUriString = published.first.toString(),
                            filePath = published.second,
                            resolutionLabel = "${resolution.label} · ${codec.label}",
                            fps = fps.fps,
                            fileSizeBytes = fileSize.coerceAtLeast(1024L),
                            durationMs = project.totalDurationMs,
                            upscaleTag = project.enhance.upscalePreset.shortTag,
                        )
                        onCompletedRecord(record)
                        _exportState.value = ExportProgressState.Success(record)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        stopProgressPolling()
                        activeTransformer = null
                        _exportState.value = ExportProgressState.Error(
                            exportException.localizedMessage
                                ?: "Encoder failed for ${resolution.label} (${codec.label}). Try H.264 or 1080p.",
                        )
                    }
                })
                .build()

            activeTransformer = transformer
            transformer.start(composition, tempOutputFile.absolutePath)
            startProgressPolling(transformer, resolution, project.enhance.upscalePreset.title)
        }
    }

    private fun startProgressPolling(
        transformer: Transformer,
        resolution: ExportResolution,
        upscaleTitle: String,
    ) {
        val progressHolder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                val active = activeTransformer ?: return
                val state = active.getProgress(progressHolder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val pct = progressHolder.progress.coerceIn(0, 99)
                    val stage = when {
                        pct < 30 -> "Decoding & running $upscaleTitle…"
                        pct < 75 -> "Encoding ${resolution.label} MP4 frames…"
                        else -> "Muxing audio & saving to Movies/LumenCut…"
                    }
                    _exportState.value = ExportProgressState.Exporting(pct, stage)
                }
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                    mainHandler.postDelayed(this, 180L)
                }
            }
        }
        progressRunnable = runnable
        mainHandler.postDelayed(runnable, 180L)
    }

    private fun stopProgressPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    private fun publishToDeviceGallery(tempFile: File, displayName: String): Pair<Uri, String> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/LumenCut")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                runCatching {
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(tempFile).use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }.onSuccess {
                    return uri to "Movies/LumenCut/$displayName"
                }
            }
        }

        val moviesDir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir,
            "LumenCut",
        ).apply { mkdirs() }
        val finalFile = File(moviesDir, displayName)
        tempFile.copyTo(finalFile, overwrite = true)
        MediaScannerConnection.scanFile(context, arrayOf(finalFile.absolutePath), arrayOf("video/mp4"), null)
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            finalFile,
        )
        return contentUri to finalFile.absolutePath
    }
}
