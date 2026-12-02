package com.example.viewmodel

import android.app.Application
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.ProjectRepository
import com.example.data.model.AiEngineMode
import com.example.data.model.AspectRatioMode
import com.example.data.model.CanvasBackgroundMode
import com.example.data.model.ClipTransition
import com.example.data.model.ColorGradePreset
import com.example.data.model.CutoutMode
import com.example.data.model.EditorProject
import com.example.data.model.EnhanceSettings
import com.example.data.model.ExportCodec
import com.example.data.model.ExportFps
import com.example.data.model.ExportQuality
import com.example.data.model.ExportRecord
import com.example.data.model.ExportResolution
import com.example.data.model.KeyframeMotionPreset
import com.example.data.model.SpeedCurvePreset
import com.example.data.model.StickerOverlayItem
import com.example.data.model.SuperResTelemetry
import com.example.data.model.TextAnimationStyle
import com.example.data.model.TextOverlayItem
import com.example.data.model.UpscalePreset
import com.example.data.model.VideoClipItem
import com.example.data.model.VisualFxPreset
import com.example.data.model.VoiceFxPreset
import com.example.engine.AudioWaveformExtractor
import com.example.engine.DemoVideoGenerator
import com.example.engine.ExportProgressState
import com.example.engine.LiteRtModelInfo
import com.example.engine.LiteRtSuperResEngine
import com.example.engine.LocalSuperResProcessor
import com.example.engine.OfflineVoiceoverRecorder
import com.example.engine.VideoExportManager
import com.example.engine.VideoThumbnailExtractor
import com.example.engine.WaveformAnalysis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

enum class MainNavTab(val label: String) {
    STUDIO("Studio"),
    UPSCALER("AI Upscaler"),
    EXPORTS("Exports"),
    ENGINE("Open Engine"),
}

enum class EditorToolTab(val label: String) {
    AI_UPSCALE("AI HD"),
    CUTOUT("Cutout"),
    EDIT("Edit"),
    MOTION("Motion"),
    FX("Effects"),
    SPEED("Speed"),
    AUDIO("Audio"),
    FILTERS("Filters"),
    TEXT("Text"),
    STICKERS("Stickers"),
    RATIO("Canvas"),
}

data class StandaloneUpscaleState(
    val sourceUri: Uri? = null,
    val originalBitmap: Bitmap? = null,
    val upscaledBitmap: Bitmap? = null,
    val settings: EnhanceSettings = EnhanceSettings(upscalePreset = UpscalePreset.EDGE_QHD_1440),
    val telemetry: SuperResTelemetry? = null,
    val liteRtInfo: LiteRtModelInfo? = null,
    val isProcessing: Boolean = false,
    val savedBanner: String? = null,
)

data class EditorCompareState(
    val enabled: Boolean = false,
    val isProcessing: Boolean = false,
    val originalBitmap: Bitmap? = null,
    val upscaledBitmap: Bitmap? = null,
    val telemetry: SuperResTelemetry? = null,
)

class LumenCutViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = ProjectRepository(AppDatabase.getInstance(appContext).projectDao())
    private val exportManager = VideoExportManager(appContext)
    private val liteRtEngine = LiteRtSuperResEngine(appContext)
    private val voiceoverRecorder = OfflineVoiceoverRecorder(appContext)

    val projects: StateFlow<List<EditorProject>> = repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exports: StateFlow<List<ExportRecord>> = repository.exports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exportState: StateFlow<ExportProgressState> = exportManager.exportState

    private val _activeProject = MutableStateFlow<EditorProject?>(null)
    val activeProject: StateFlow<EditorProject?> = _activeProject.asStateFlow()

    private val undoStack = ArrayDeque<EditorProject>()
    private val redoStack = ArrayDeque<EditorProject>()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _selectedClipIndex = MutableStateFlow(0)
    val selectedClipIndex: StateFlow<Int> = _selectedClipIndex.asStateFlow()

    private val _activeToolTab = MutableStateFlow(EditorToolTab.AI_UPSCALE)
    val activeToolTab: StateFlow<EditorToolTab> = _activeToolTab.asStateFlow()

    private val _playheadMs = MutableStateFlow(0L)
    val playheadMs: StateFlow<Long> = _playheadMs.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _clipThumbnails = MutableStateFlow<Map<String, List<Bitmap>>>(emptyMap())
    val clipThumbnails: StateFlow<Map<String, List<Bitmap>>> = _clipThumbnails.asStateFlow()

    private val _compareState = MutableStateFlow(EditorCompareState())
    val compareState: StateFlow<EditorCompareState> = _compareState.asStateFlow()

    private val _standaloneUpscale = MutableStateFlow(StandaloneUpscaleState())
    val standaloneUpscale: StateFlow<StandaloneUpscaleState> = _standaloneUpscale.asStateFlow()

    private val _isBusyImporting = MutableStateFlow(false)
    val isBusyImporting: StateFlow<Boolean> = _isBusyImporting.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val isRecordingVoiceover: StateFlow<Boolean> = voiceoverRecorder.isRecording
    val recordingLevel: StateFlow<Float> = voiceoverRecorder.liveLevel

    private val _waveformAnalysis = MutableStateFlow(WaveformAnalysis())
    val waveformAnalysis: StateFlow<WaveformAnalysis> = _waveformAnalysis.asStateFlow()

    private var compareJob: Job? = null
    private var standaloneJob: Job? = null
    private var waveformJob: Job? = null

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun selectToolTab(tab: EditorToolTab) {
        _activeToolTab.value = tab
    }

    fun setPlayheadMs(ms: Long) {
        val total = _activeProject.value?.totalDurationMs ?: 0L
        _playheadMs.value = ms.coerceIn(0L, total.coerceAtLeast(0L))
    }

    fun setIsPlaying(playing: Boolean) {
        _isPlaying.value = playing
    }

    fun selectClipIndex(index: Int) {
        val clips = _activeProject.value?.clips ?: return
        if (index in clips.indices) {
            _selectedClipIndex.value = index
        }
    }

    fun undo() {
        val current = _activeProject.value ?: return
        if (undoStack.isEmpty()) return
        val previous = undoStack.removeLast()
        redoStack.addLast(current)
        applyHistorySnapshot(previous)
    }

    fun redo() {
        val current = _activeProject.value ?: return
        if (redoStack.isEmpty()) return
        val next = redoStack.removeLast()
        undoStack.addLast(current)
        applyHistorySnapshot(next)
    }

    private fun applyHistorySnapshot(snapshot: EditorProject) {
        _activeProject.value = snapshot
        _selectedClipIndex.value = _selectedClipIndex.value.coerceIn(0, (snapshot.clips.size - 1).coerceAtLeast(0))
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
        viewModelScope.launch { repository.saveProject(snapshot) }
    }

    fun createDemoProject(onOpened: (String) -> Unit) {
        if (_isBusyImporting.value) return
        viewModelScope.launch {
            _isBusyImporting.value = true
            try {
                val uri = DemoVideoGenerator.ensureDemoClip(appContext)
                createProjectFromUriInternal(
                    uri = uri,
                    customTitle = "Studio Demo · 480p → AI HD",
                    onOpened = onOpened,
                )
            } catch (t: Throwable) {
                _snackbarMessage.value = "Could not create demo clip: ${t.localizedMessage}"
            } finally {
                _isBusyImporting.value = false
            }
        }
    }

    fun createProjectFromVideo(uri: Uri, onOpened: (String) -> Unit) {
        if (_isBusyImporting.value) return
        viewModelScope.launch {
            _isBusyImporting.value = true
            try {
                persistReadPermission(uri)
                createProjectFromUriInternal(uri, customTitle = null, onOpened = onOpened)
            } catch (t: Throwable) {
                _snackbarMessage.value = "Failed to import video: ${t.localizedMessage}"
            } finally {
                _isBusyImporting.value = false
            }
        }
    }

    private suspend fun createProjectFromUriInternal(
        uri: Uri,
        customTitle: String?,
        onOpened: (String) -> Unit,
    ) {
        val meta = VideoThumbnailExtractor.inspectVideo(appContext, uri)
        val projectId = UUID.randomUUID().toString()
        val thumbPath = VideoThumbnailExtractor.saveCoverThumbnail(appContext, projectId, uri)
        val clip = VideoClipItem(
            uriString = uri.toString(),
            displayName = meta.displayName,
            sourceWidth = meta.width,
            sourceHeight = meta.height,
            durationMs = meta.durationMs,
            trimStartMs = 0L,
            trimEndMs = meta.durationMs,
        )
        val cleanName = customTitle ?: meta.displayName.substringBeforeLast('.').take(28)
            .ifBlank { "Untitled Edit" }
        val project = EditorProject(
            id = projectId,
            title = cleanName,
            thumbnailPath = thumbPath,
            clips = listOf(clip),
            enhance = EnhanceSettings(upscalePreset = UpscalePreset.FAST_HD_1080),
        )
        repository.saveProject(project)
        loadProjectIntoEditor(project)
        onOpened(project.id)
    }

    fun openProject(projectId: String, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            val project = repository.getProject(projectId)
            if (project != null) {
                loadProjectIntoEditor(project)
                onOpened(project.id)
            } else {
                _snackbarMessage.value = "Project not found."
            }
        }
    }

    fun closeActiveEditor() {
        _isPlaying.value = false
        _compareState.value = EditorCompareState()
    }

    private fun loadProjectIntoEditor(project: EditorProject) {
        undoStack.clear()
        redoStack.clear()
        _canUndo.value = false
        _canRedo.value = false
        _activeProject.value = project
        _selectedClipIndex.value = 0
        _playheadMs.value = 0L
        _isPlaying.value = false
        _compareState.value = EditorCompareState()
        project.clips.forEach { loadFilmstripForClip(it) }
        refreshWaveformAnalysis(project)
    }

    private fun refreshWaveformAnalysis(project: EditorProject) {
        val targetUriStr = project.bgmUriString
            ?: project.voiceoverUriString
            ?: project.clips.firstOrNull()?.uriString
            ?: return
        waveformJob?.cancel()
        waveformJob = viewModelScope.launch {
            val result = AudioWaveformExtractor.extractWaveformAndBeats(
                context = appContext,
                uri = Uri.parse(targetUriStr),
                bucketCount = 72,
            )
            _waveformAnalysis.value = result
        }
    }

    private fun loadFilmstripForClip(clip: VideoClipItem) {
        if (_clipThumbnails.value.containsKey(clip.id)) return
        viewModelScope.launch {
            val frames = VideoThumbnailExtractor.extractFilmstrip(
                context = appContext,
                uri = Uri.parse(clip.uriString),
                startMs = clip.trimStartMs,
                endMs = clip.trimEndMs,
                count = 6,
            )
            if (frames.isNotEmpty()) {
                _clipThumbnails.value = _clipThumbnails.value + (clip.id to frames)
            }
        }
    }

    fun appendClipToProject(uri: Uri) {
        val current = _activeProject.value ?: return
        viewModelScope.launch {
            _isBusyImporting.value = true
            try {
                persistReadPermission(uri)
                val meta = VideoThumbnailExtractor.inspectVideo(appContext, uri)
                val newClip = VideoClipItem(
                    uriString = uri.toString(),
                    displayName = meta.displayName,
                    sourceWidth = meta.width,
                    sourceHeight = meta.height,
                    durationMs = meta.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = meta.durationMs,
                )
                val updated = current.copy(clips = current.clips + newClip)
                commitProjectUpdate(updated)
                loadFilmstripForClip(newClip)
                _selectedClipIndex.value = updated.clips.lastIndex
                _snackbarMessage.value = "Added clip: ${meta.displayName}"
            } catch (t: Throwable) {
                _snackbarMessage.value = "Could not add clip: ${t.localizedMessage}"
            } finally {
                _isBusyImporting.value = false
            }
        }
    }

    fun splitSelectedClipAtPlayhead() {
        val project = _activeProject.value ?: return
        val idx = _selectedClipIndex.value
        val clip = project.clips.getOrNull(idx) ?: return

        var offsetBeforeClip = 0L
        for (i in 0 until idx) {
            offsetBeforeClip += project.clips[i].effectiveTimelineDurationMs
        }
        val localPlayheadMs = (_playheadMs.value - offsetBeforeClip)
            .coerceIn(0L, clip.effectiveTimelineDurationMs)
        val sourceSplitMs = clip.trimStartMs + (localPlayheadMs * clip.speed).toLong()

        if (sourceSplitMs - clip.trimStartMs < 350L || clip.trimEndMs - sourceSplitMs < 350L) {
            _snackbarMessage.value = "Move playhead away from clip edges to split."
            return
        }

        val firstPart = clip.copy(id = UUID.randomUUID().toString(), trimEndMs = sourceSplitMs)
        val secondPart = clip.copy(id = UUID.randomUUID().toString(), trimStartMs = sourceSplitMs)
        val newClips = project.clips.toMutableList().apply {
            removeAt(idx)
            add(idx, firstPart)
            add(idx + 1, secondPart)
        }
        commitProjectUpdate(project.copy(clips = newClips))
        loadFilmstripForClip(firstPart)
        loadFilmstripForClip(secondPart)
        _snackbarMessage.value = "Clip split at playhead"
    }

    fun updateSelectedClipTrim(trimStartMs: Long, trimEndMs: Long) {
        val project = _activeProject.value ?: return
        val idx = _selectedClipIndex.value
        val clip = project.clips.getOrNull(idx) ?: return
        val clampedStart = trimStartMs.coerceIn(0L, (clip.durationMs - 400L).coerceAtLeast(0L))
        val clampedEnd = trimEndMs.coerceIn(clampedStart + 350L, clip.durationMs)
        val newClips = project.clips.toMutableList().apply {
            set(idx, clip.copy(trimStartMs = clampedStart, trimEndMs = clampedEnd))
        }
        commitProjectUpdate(project.copy(clips = newClips), recordHistory = false)
    }

    fun updateSelectedClipSpeed(speed: Float) {
        val project = _activeProject.value ?: return
        val idx = _selectedClipIndex.value
        val clip = project.clips.getOrNull(idx) ?: return
        val newClips = project.clips.toMutableList().apply {
            set(
                idx,
                clip.copy(
                    speed = speed.coerceIn(0.25f, 4.0f),
                    speedCurve = SpeedCurvePreset.CUSTOM,
                ),
            )
        }
        commitProjectUpdate(project.copy(clips = newClips))
    }

    fun updateSelectedClipSpeedCurve(curve: SpeedCurvePreset) {
        val project = _activeProject.value ?: return
        val idx = _selectedClipIndex.value
        val clip = project.clips.getOrNull(idx) ?: return
        val newClips = project.clips.toMutableList().apply {
            set(idx, clip.copy(speedCurve = curve))
        }
        commitProjectUpdate(project.copy(clips = newClips))
    }

    fun updateSelectedClipTransition(transition: ClipTransition) {
        val project = _activeProject.value ?: return
        val idx = _selectedClipIndex.value
        val clip = project.clips.getOrNull(idx) ?: return
        val newClips = project.clips.toMutableList().apply {
            set(idx, clip.copy(transition = transition))
        }
        commitProjectUpdate(project.copy(clips = newClips))
    }

    fun updateSelectedClipKeyframe(motion: KeyframeMotionPreset) {
        val project = _activeProject.value ?: return
        val idx = _selectedClipIndex.value
        val clip = project.clips.getOrNull(idx) ?: return
        val newClips = project.clips.toMutableList().apply {
            set(idx, clip.copy(keyframeMotion = motion))
        }
        commitProjectUpdate(project.copy(clips = newClips))
    }

    fun updateSelectedClipAudioFades(fadeInMs: Long, fadeOutMs: Long) {
        val project = _activeProject.value ?: return
        val idx = _selectedClipIndex.value
        val clip = project.clips.getOrNull(idx) ?: return
        val newClips = project.clips.toMutableList().apply {
            set(
                idx,
                clip.copy(
                    audioFadeInMs = fadeInMs.coerceIn(0L, 2500L),
                    audioFadeOutMs = fadeOutMs.coerceIn(0L, 2500L),
                ),
            )
        }
        commitProjectUpdate(project.copy(clips = newClips), recordHistory = false)
    }

    fun updateSelectedClipVolume(volume: Float) {
        val project = _activeProject.value ?: return
        val idx = _selectedClipIndex.value
        val clip = project.clips.getOrNull(idx) ?: return
        val newClips = project.clips.toMutableList().apply {
            set(idx, clip.copy(volume = volume.coerceIn(0f, 1f)))
        }
        commitProjectUpdate(project.copy(clips = newClips), recordHistory = false)
    }

    fun toggleSelectedClipFlipHorizontal() {
        val project = _activeProject.value ?: return
        val idx = _selectedClipIndex.value
        val clip = project.clips.getOrNull(idx) ?: return
        val newClips = project.clips.toMutableList().apply {
            set(idx, clip.copy(flipHorizontal = !clip.flipHorizontal))
        }
        commitProjectUpdate(project.copy(clips = newClips))
    }

    fun toggleSelectedClipFlipVertical() {
        val project = _activeProject.value ?: return
        val idx = _selectedClipIndex.value
        val clip = project.clips.getOrNull(idx) ?: return
        val newClips = project.clips.toMutableList().apply {
            set(idx, clip.copy(flipVertical = !clip.flipVertical))
        }
        commitProjectUpdate(project.copy(clips = newClips))
    }

    fun updateSelectedClipZoom(zoom: Float) {
        val project = _activeProject.value ?: return
        val idx = _selectedClipIndex.value
        val clip = project.clips.getOrNull(idx) ?: return
        val newClips = project.clips.toMutableList().apply {
            set(idx, clip.copy(zoomScale = zoom.coerceIn(1.0f, 2.0f)))
        }
        commitProjectUpdate(project.copy(clips = newClips), recordHistory = false)
    }

    fun rotateSelectedClip90() {
        val project = _activeProject.value ?: return
        val idx = _selectedClipIndex.value
        val clip = project.clips.getOrNull(idx) ?: return
        val nextRot = (clip.rotationDegrees + 90) % 360
        val newClips = project.clips.toMutableList().apply {
            set(idx, clip.copy(rotationDegrees = nextRot))
        }
        commitProjectUpdate(project.copy(clips = newClips))
    }

    fun duplicateSelectedClip() {
        val project = _activeProject.value ?: return
        val idx = _selectedClipIndex.value
        val clip = project.clips.getOrNull(idx) ?: return
        val copyClip = clip.copy(id = UUID.randomUUID().toString())
        val newClips = project.clips.toMutableList().apply { add(idx + 1, copyClip) }
        commitProjectUpdate(project.copy(clips = newClips))
        loadFilmstripForClip(copyClip)
        _selectedClipIndex.value = idx + 1
    }

    fun moveSelectedClip(delta: Int) {
        val project = _activeProject.value ?: return
        val idx = _selectedClipIndex.value
        val target = idx + delta
        if (idx !in project.clips.indices || target !in project.clips.indices) return
        val newClips = project.clips.toMutableList().apply {
            val item = removeAt(idx)
            add(target, item)
        }
        commitProjectUpdate(project.copy(clips = newClips))
        _selectedClipIndex.value = target
    }

    fun deleteSelectedClip() {
        val project = _activeProject.value ?: return
        if (project.clips.size <= 1) {
            _snackbarMessage.value = "Project needs at least 1 clip."
            return
        }
        val idx = _selectedClipIndex.value
        val newClips = project.clips.toMutableList().apply { removeAt(idx) }
        _selectedClipIndex.value = (idx - 1).coerceAtLeast(0)
        commitProjectUpdate(project.copy(clips = newClips))
    }

    fun attachBgmTrack(uri: Uri) {
        val project = _activeProject.value ?: return
        persistReadPermission(uri)
        val title = resolveDisplayName(uri)
        val updated = project.copy(
            bgmUriString = uri.toString(),
            bgmTitle = title,
        )
        commitProjectUpdate(updated)
        refreshWaveformAnalysis(updated)
        _snackbarMessage.value = "Added music: $title"
    }

    fun updateBgmVolume(volume: Float) {
        val project = _activeProject.value ?: return
        commitProjectUpdate(project.copy(bgmVolume = volume.coerceIn(0f, 1f)), recordHistory = false)
    }

    fun toggleBgmLoop() {
        val project = _activeProject.value ?: return
        commitProjectUpdate(project.copy(bgmLoop = !project.bgmLoop))
    }

    fun removeBgmTrack() {
        val project = _activeProject.value ?: return
        val updated = project.copy(bgmUriString = null, bgmTitle = null)
        commitProjectUpdate(updated)
        refreshWaveformAnalysis(updated)
    }

    fun updateBgmFadesAndDucking(fadeInMs: Long, fadeOutMs: Long, autoDuck: Boolean) {
        val project = _activeProject.value ?: return
        commitProjectUpdate(
            project.copy(
                bgmFadeInMs = fadeInMs.coerceIn(0L, 3000L),
                bgmFadeOutMs = fadeOutMs.coerceIn(0L, 3000L),
                bgmAutoDuck = autoDuck,
            ),
            recordHistory = false,
        )
    }

    fun selectSelectedClipVoiceFx(voiceFx: VoiceFxPreset) {
        val project = _activeProject.value ?: return
        val idx = _selectedClipIndex.value
        val clip = project.clips.getOrNull(idx) ?: return
        val newClips = project.clips.toMutableList().apply {
            set(idx, clip.copy(voiceFx = voiceFx))
        }
        commitProjectUpdate(project.copy(clips = newClips))
    }

    fun freezeCurrentFrameIntoTimeline() {
        val project = _activeProject.value ?: return
        val idx = _selectedClipIndex.value.coerceIn(0, (project.clips.size - 1).coerceAtLeast(0))
        val clip = project.clips.getOrNull(idx) ?: return
        if (_isBusyImporting.value) return
        viewModelScope.launch {
            _isBusyImporting.value = true
            try {
                val sourcePosMs = computeSourceTimestampForPlayhead(project, idx)
                val frame = VideoThumbnailExtractor.extractFrameAt(
                    context = appContext,
                    uri = Uri.parse(clip.uriString),
                    positionMs = sourcePosMs,
                    maxDim = 1080,
                )
                if (frame == null) {
                    _snackbarMessage.value = "Could not capture frame for freeze hold."
                    return@launch
                }
                val uri = DemoVideoGenerator.generateFreezeFrameClip(appContext, frame, durationSec = 2.5f)
                val meta = VideoThumbnailExtractor.inspectVideo(appContext, uri)
                val freezeClip = VideoClipItem(
                    uriString = uri.toString(),
                    displayName = "Freeze Hold (2.5s)",
                    sourceWidth = meta.width,
                    sourceHeight = meta.height,
                    durationMs = meta.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = meta.durationMs,
                    volume = 0f,
                )
                val newClips = project.clips.toMutableList().apply {
                    add((idx + 1).coerceAtMost(size), freezeClip)
                }
                commitProjectUpdate(project.copy(clips = newClips))
                loadFilmstripForClip(freezeClip)
                _selectedClipIndex.value = (idx + 1).coerceAtMost(newClips.lastIndex)
                _snackbarMessage.value = "Inserted 2.5s Freeze Frame into timeline"
            } catch (t: Throwable) {
                _snackbarMessage.value = "Freeze frame failed: ${t.localizedMessage}"
            } finally {
                _isBusyImporting.value = false
            }
        }
    }

    fun startVoiceoverRecording() {
        _isPlaying.value = false
        voiceoverRecorder.startRecording(viewModelScope)
            .onSuccess {
                _snackbarMessage.value = "Recording microphone voiceover…"
            }
            .onFailure { err ->
                _snackbarMessage.value = "Mic unavailable: ${err.localizedMessage ?: "Permission denied"}"
            }
    }

    fun stopVoiceoverRecording() {
        val uri = voiceoverRecorder.stopRecording()
        val project = _activeProject.value ?: return
        if (uri == null) {
            _snackbarMessage.value = "Voiceover recording too short."
            return
        }
        val updated = project.copy(
            voiceoverUriString = uri.toString(),
            voiceoverTitle = "Mic Voiceover",
        )
        commitProjectUpdate(updated)
        refreshWaveformAnalysis(updated)
        _snackbarMessage.value = "Saved offline voiceover track"
    }

    fun notifyMicPermissionDenied() {
        _snackbarMessage.value = "Microphone permission is required to record voiceover."
    }

    fun updateVoiceoverVolume(volume: Float) {
        val project = _activeProject.value ?: return
        commitProjectUpdate(project.copy(voiceoverVolume = volume.coerceIn(0f, 1.2f)), recordHistory = false)
    }

    fun removeVoiceover() {
        val project = _activeProject.value ?: return
        val updated = project.copy(voiceoverUriString = null, voiceoverTitle = null)
        commitProjectUpdate(updated)
        refreshWaveformAnalysis(updated)
    }

    fun addBeatMarkerAtPlayhead() {
        val project = _activeProject.value ?: return
        val ms = _playheadMs.value.coerceIn(0L, project.totalDurationMs.coerceAtLeast(500L))
        if (project.beatMarkersMs.any { kotlin.math.abs(it - ms) < 180L }) return
        val next = (project.beatMarkersMs + ms).sorted()
        commitProjectUpdate(project.copy(beatMarkersMs = next))
    }

    fun autoDetectBeatsIntoTimeline() {
        val project = _activeProject.value ?: return
        val detected = _waveformAnalysis.value.detectedBeatsMs
        if (detected.isEmpty()) {
            _snackbarMessage.value = "No clear rhythmic audio track found to auto-beat."
            return
        }
        val bounded = detected.filter { it <= project.totalDurationMs.coerceAtLeast(1000L) }
        commitProjectUpdate(project.copy(beatMarkersMs = bounded))
        _snackbarMessage.value = "Placed ${bounded.size} beat markers from audio waveform"
    }

    fun clearBeatMarkers() {
        val project = _activeProject.value ?: return
        commitProjectUpdate(project.copy(beatMarkersMs = emptyList()))
    }

    fun saveCurrentFrameSnapshotToGallery() {
        val project = _activeProject.value ?: return
        val clip = project.clips.getOrNull(_selectedClipIndex.value) ?: project.clips.firstOrNull() ?: return
        viewModelScope.launch {
            val sourcePosMs = computeSourceTimestampForPlayhead(project, _selectedClipIndex.value)
            val rawFrame = VideoThumbnailExtractor.extractFrameAt(
                context = appContext,
                uri = Uri.parse(clip.uriString),
                positionMs = sourcePosMs,
                maxDim = 1080,
            ) ?: return@launch
            val result = LocalSuperResProcessor.processFrame(
                source = rawFrame,
                settings = project.enhance,
                previewMaxWidth = 1920,
                liteRtEngine = liteRtEngine,
            )
            val savedPath = saveBitmapToPictures(result.upscaledBitmap, "LumenCut_Frame_${System.currentTimeMillis()}.png")
            _snackbarMessage.value = savedPath?.let { "Saved AI HD snapshot to $it" } ?: "Could not save snapshot"
        }
    }

    fun selectUpscalePreset(preset: UpscalePreset) {
        val project = _activeProject.value ?: return
        val updatedEnhance = project.enhance.copy(
            upscalePreset = preset,
            sharpness = preset.defaultSharpness,
            denoise = preset.defaultDenoise,
            clarity = preset.defaultClarity,
        )
        commitProjectUpdate(project.copy(enhance = updatedEnhance))
        if (_compareState.value.enabled) {
            refreshEditorFrameComparison()
        }
    }

    fun selectAiEngine(mode: AiEngineMode) {
        val project = _activeProject.value ?: return
        commitProjectUpdate(project.copy(enhance = project.enhance.copy(engineMode = mode)))
        if (_compareState.value.enabled) {
            refreshEditorFrameComparison()
        }
    }

    fun selectCutoutMode(mode: CutoutMode) {
        val project = _activeProject.value ?: return
        commitProjectUpdate(project.copy(enhance = project.enhance.copy(cutoutMode = mode)))
        if (mode != CutoutMode.NONE) {
            _isPlaying.value = false
            _compareState.value = _compareState.value.copy(enabled = true)
            refreshEditorFrameComparison()
        } else if (_compareState.value.enabled) {
            refreshEditorFrameComparison()
        }
    }

    fun runAutoSmartEnhance() {
        val project = _activeProject.value ?: return
        val clip = project.clips.getOrNull(_selectedClipIndex.value) ?: project.clips.firstOrNull() ?: return
        viewModelScope.launch {
            val sourcePosMs = computeSourceTimestampForPlayhead(project, _selectedClipIndex.value)
            val frame = VideoThumbnailExtractor.extractFrameAt(
                context = appContext,
                uri = Uri.parse(clip.uriString),
                positionMs = sourcePosMs,
                maxDim = 640,
            ) ?: return@launch
            val tuned = LocalSuperResProcessor.analyzeAndAutoEnhance(frame, project.enhance)
            commitProjectUpdate(project.copy(enhance = tuned))
            _snackbarMessage.value = "AI calibrated optimal clarity & tone for this clip"
            if (_compareState.value.enabled) {
                refreshEditorFrameComparison()
            }
        }
    }

    fun updateEnhanceSettings(transform: (EnhanceSettings) -> EnhanceSettings) {
        val project = _activeProject.value ?: return
        commitProjectUpdate(project.copy(enhance = transform(project.enhance)), recordHistory = false)
        if (_compareState.value.enabled) {
            refreshEditorFrameComparisonDebounced()
        }
    }

    fun selectColorGrade(preset: ColorGradePreset) {
        val project = _activeProject.value ?: return
        commitProjectUpdate(
            project.copy(
                enhance = project.enhance.copy(
                    colorGrade = preset,
                    saturation = 1.0f,
                    contrast = 1.0f,
                    brightness = 0.0f,
                    warmth = 0.0f,
                )
            )
        )
        if (_compareState.value.enabled) {
            refreshEditorFrameComparison()
        }
    }

    fun setAspectRatio(mode: AspectRatioMode) {
        val project = _activeProject.value ?: return
        commitProjectUpdate(project.copy(aspectRatio = mode))
    }

    fun selectCanvasBackground(mode: CanvasBackgroundMode) {
        val project = _activeProject.value ?: return
        commitProjectUpdate(project.copy(canvasBackground = mode))
    }

    fun selectVisualFx(fx: VisualFxPreset) {
        val project = _activeProject.value ?: return
        commitProjectUpdate(project.copy(visualFx = fx))
    }

    fun addEmojiSticker(
        emoji: String,
        label: String,
        xFraction: Float = 0.78f,
        yFraction: Float = 0.24f,
        durationMs: Long = 4000L,
        scale: Float = 1.0f,
    ) {
        val project = _activeProject.value ?: return
        val start = _playheadMs.value
        val total = project.totalDurationMs.coerceAtLeast(1000L)
        val end = (start + durationMs).coerceAtMost(total).coerceAtLeast(start + 600L)
        val item = StickerOverlayItem(
            label = label,
            emojiText = emoji,
            startMs = start,
            endMs = end,
            xPositionFraction = xFraction.coerceIn(0.12f, 0.88f),
            yPositionFraction = yFraction.coerceIn(0.14f, 0.86f),
            scale = scale.coerceIn(0.6f, 1.8f),
        )
        commitProjectUpdate(project.copy(stickers = project.stickers + item))
    }

    fun addPhotoSticker(
        uri: Uri,
        xFraction: Float = 0.76f,
        yFraction: Float = 0.26f,
        durationMs: Long = 4000L,
        scale: Float = 1.0f,
    ) {
        val project = _activeProject.value ?: return
        persistReadPermission(uri)
        val start = _playheadMs.value
        val total = project.totalDurationMs.coerceAtLeast(1000L)
        val end = (start + durationMs).coerceAtMost(total).coerceAtLeast(start + 600L)
        val item = StickerOverlayItem(
            label = "Photo PiP",
            imageUriString = uri.toString(),
            startMs = start,
            endMs = end,
            xPositionFraction = xFraction.coerceIn(0.12f, 0.88f),
            yPositionFraction = yFraction.coerceIn(0.14f, 0.86f),
            scale = scale.coerceIn(0.6f, 1.8f),
        )
        commitProjectUpdate(project.copy(stickers = project.stickers + item))
    }

    fun removeSticker(id: String) {
        val project = _activeProject.value ?: return
        commitProjectUpdate(project.copy(stickers = project.stickers.filterNot { it.id == id }))
    }

    fun addTextOverlay(
        text: String,
        colorHex: Long,
        yPositionFraction: Float = 0.82f,
        durationMs: Long = 4000L,
        hasPillBackground: Boolean = true,
        animation: TextAnimationStyle = TextAnimationStyle.POP_BOUNCE,
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val project = _activeProject.value ?: return
        val start = _playheadMs.value
        val total = project.totalDurationMs.coerceAtLeast(1000L)
        val end = (start + durationMs).coerceAtMost(total)
        val overlay = TextOverlayItem(
            text = clean,
            startMs = start,
            endMs = end.coerceAtLeast(start + 500L),
            yPositionFraction = yPositionFraction,
            colorHex = colorHex,
            hasPillBackground = hasPillBackground,
            animation = animation,
        )
        commitProjectUpdate(project.copy(overlays = project.overlays + overlay))
    }

    fun removeTextOverlay(id: String) {
        val project = _activeProject.value ?: return
        commitProjectUpdate(project.copy(overlays = project.overlays.filterNot { it.id == id }))
    }

    fun renameActiveProject(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val project = _activeProject.value ?: return
        commitProjectUpdate(project.copy(title = clean))
    }

    fun deleteProject(id: String) {
        viewModelScope.launch {
            repository.deleteProject(id)
            if (_activeProject.value?.id == id) {
                _activeProject.value = null
            }
        }
    }

    fun toggleAiCompareMode() {
        val next = !_compareState.value.enabled
        if (!next) {
            _compareState.value = EditorCompareState(enabled = false)
        } else {
            _isPlaying.value = false
            _compareState.value = _compareState.value.copy(enabled = true)
            refreshEditorFrameComparison()
        }
    }

    private fun refreshEditorFrameComparisonDebounced() {
        compareJob?.cancel()
        compareJob = viewModelScope.launch {
            delay(180L)
            refreshEditorFrameComparisonInternal()
        }
    }

    fun refreshEditorFrameComparison() {
        compareJob?.cancel()
        compareJob = viewModelScope.launch {
            refreshEditorFrameComparisonInternal()
        }
    }

    private suspend fun refreshEditorFrameComparisonInternal() {
        val project = _activeProject.value ?: return
        val clip = project.clips.getOrNull(_selectedClipIndex.value) ?: project.clips.firstOrNull() ?: return
        _compareState.value = _compareState.value.copy(isProcessing = true)

        val sourcePosMs = computeSourceTimestampForPlayhead(project, _selectedClipIndex.value)
        val frame = VideoThumbnailExtractor.extractFrameAt(
            context = appContext,
            uri = Uri.parse(clip.uriString),
            positionMs = sourcePosMs,
            maxDim = 720,
        )
        if (frame != null) {
            val result = LocalSuperResProcessor.processFrame(
                source = frame,
                settings = project.enhance,
                previewMaxWidth = 1080,
                liteRtEngine = liteRtEngine,
            )
            _compareState.value = EditorCompareState(
                enabled = true,
                isProcessing = false,
                originalBitmap = result.originalBitmap,
                upscaledBitmap = result.upscaledBitmap,
                telemetry = result.telemetry,
            )
        } else {
            _compareState.value = _compareState.value.copy(isProcessing = false)
        }
    }

    private fun computeSourceTimestampForPlayhead(project: EditorProject, clipIndex: Int): Long {
        val clip = project.clips.getOrNull(clipIndex) ?: return 0L
        var offset = 0L
        for (i in 0 until clipIndex) {
            offset += project.clips[i].effectiveTimelineDurationMs
        }
        val localMs = (_playheadMs.value - offset).coerceIn(0L, clip.effectiveTimelineDurationMs)
        return (clip.trimStartMs + (localMs * clip.speed).toLong()).coerceIn(clip.trimStartMs, clip.trimEndMs)
    }

    fun loadStandaloneImage(uri: Uri) {
        viewModelScope.launch {
            _standaloneUpscale.value = _standaloneUpscale.value.copy(isProcessing = true, savedBanner = null)
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }.getOrNull()
            }
            if (bmp == null) {
                _standaloneUpscale.value = _standaloneUpscale.value.copy(isProcessing = false)
                _snackbarMessage.value = "Could not load selected image."
                return@launch
            }
            val bounded = if (bmp.width > 960 || bmp.height > 960) {
                val s = 960f / maxOf(bmp.width, bmp.height)
                Bitmap.createScaledBitmap(bmp, (bmp.width * s).toInt(), (bmp.height * s).toInt(), true)
            } else bmp

            _standaloneUpscale.value = _standaloneUpscale.value.copy(
                sourceUri = uri,
                originalBitmap = bounded,
            )
            runStandaloneProcess()
        }
    }

    fun loadDemoFrameForStandalone() {
        viewModelScope.launch {
            _standaloneUpscale.value = _standaloneUpscale.value.copy(isProcessing = true, savedBanner = null)
            val uri = DemoVideoGenerator.ensureDemoClip(appContext)
            val frame = VideoThumbnailExtractor.extractFrameAt(appContext, uri, 2100L, maxDim = 854)
            if (frame != null) {
                _standaloneUpscale.value = _standaloneUpscale.value.copy(
                    sourceUri = uri,
                    originalBitmap = frame,
                )
                runStandaloneProcess()
            } else {
                _standaloneUpscale.value = _standaloneUpscale.value.copy(isProcessing = false)
            }
        }
    }

    fun updateStandaloneSettings(transform: (EnhanceSettings) -> EnhanceSettings) {
        val next = transform(_standaloneUpscale.value.settings)
        _standaloneUpscale.value = _standaloneUpscale.value.copy(settings = next, savedBanner = null)
        standaloneJob?.cancel()
        standaloneJob = viewModelScope.launch {
            delay(150L)
            runStandaloneProcess()
        }
    }

    fun loadCustomLiteRtModel(uri: Uri) {
        viewModelScope.launch {
            _standaloneUpscale.value = _standaloneUpscale.value.copy(isProcessing = true, savedBanner = null)
            val name = resolveDisplayName(uri)
            val res = liteRtEngine.loadExternalModel(uri, name)
            res.onSuccess { info ->
                _standaloneUpscale.value = _standaloneUpscale.value.copy(
                    liteRtInfo = info,
                    settings = _standaloneUpscale.value.settings.copy(customTfliteName = info.fileName),
                    savedBanner = "Loaded ${info.fileName} (${info.acceleratorLabel}: ${info.inputWidth}→${info.outputWidth}px)",
                )
                runStandaloneProcess()
            }.onFailure { err ->
                _standaloneUpscale.value = _standaloneUpscale.value.copy(
                    isProcessing = false,
                    savedBanner = "Model error: ${err.localizedMessage ?: "Unsupported .tflite SR format"}",
                )
            }
        }
    }

    fun clearCustomLiteRtModel() {
        viewModelScope.launch {
            liteRtEngine.clearModel()
            _standaloneUpscale.value = _standaloneUpscale.value.copy(
                liteRtInfo = null,
                settings = _standaloneUpscale.value.settings.copy(customTfliteName = null),
                savedBanner = null,
            )
            runStandaloneProcess()
        }
    }

    private suspend fun runStandaloneProcess() {
        val src = _standaloneUpscale.value.originalBitmap ?: return
        _standaloneUpscale.value = _standaloneUpscale.value.copy(isProcessing = true)
        val res = LocalSuperResProcessor.processFrame(
            source = src,
            settings = _standaloneUpscale.value.settings,
            previewMaxWidth = 1440,
            liteRtEngine = liteRtEngine,
        )
        _standaloneUpscale.value = _standaloneUpscale.value.copy(
            upscaledBitmap = res.upscaledBitmap,
            telemetry = res.telemetry,
            isProcessing = false,
        )
    }

    fun saveStandaloneUpscaledImage() {
        val bmp = _standaloneUpscale.value.upscaledBitmap ?: return
        viewModelScope.launch {
            val savedPath = saveBitmapToPictures(bmp, "LumenCut_AI_HD_${System.currentTimeMillis()}.png")
            _standaloneUpscale.value = _standaloneUpscale.value.copy(
                savedBanner = savedPath?.let { "Saved HD frame to $it" } ?: "Save failed"
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        liteRtEngine.release()
        voiceoverRecorder.cleanup()
    }

    private suspend fun saveBitmapToPictures(bmp: Bitmap, fileName: String): String? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LumenCut")
            }
            val uri = appContext.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                return@withContext "Pictures/LumenCut/$fileName"
            }
            null
        } else {
            val dir = File(appContext.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "LumenCut").apply { mkdirs() }
            val file = File(dir, fileName)
            FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
            file.absolutePath
        }
    }

    fun startVideoExport(
        resolution: ExportResolution,
        fps: ExportFps,
        quality: ExportQuality,
        codec: ExportCodec,
    ) {
        val project = _activeProject.value ?: return
        exportManager.startExport(
            project = project,
            resolution = resolution,
            fps = fps,
            quality = quality,
            codec = codec,
            onCompletedRecord = { record ->
                viewModelScope.launch {
                    repository.saveExportRecord(record)
                }
            },
        )
    }

    fun cancelVideoExport() = exportManager.cancelExport()

    fun resetExportState() = exportManager.resetState()

    fun deleteExportRecord(id: String) {
        viewModelScope.launch {
            repository.deleteExportRecord(id)
        }
    }

    private fun commitProjectUpdate(updated: EditorProject, recordHistory: Boolean = true) {
        val current = _activeProject.value
        if (recordHistory && current != null && current != updated) {
            if (undoStack.size >= 25) undoStack.removeFirst()
            undoStack.addLast(current)
            redoStack.clear()
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = false
        }
        val stamped = updated.copy(updatedAtMs = System.currentTimeMillis())
        _activeProject.value = stamped
        viewModelScope.launch {
            repository.saveProject(stamped)
        }
    }

    private fun persistReadPermission(uri: Uri) {
        if (uri.scheme == "content") {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        if (uri.scheme == "file") return uri.lastPathSegment ?: "Audio Track"
        return runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return@use c.getString(idx)
                    }
                    null
                }
        }.getOrNull() ?: "Local Music.mp3"
    }
}
