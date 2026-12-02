package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AiEngineMode
import com.example.data.model.AspectRatioMode
import com.example.data.model.CanvasBackgroundMode
import com.example.data.model.ClipTransition
import com.example.data.model.ColorGradePreset
import com.example.data.model.CutoutMode
import com.example.data.model.EditorProject
import com.example.data.model.EnhanceSettings
import com.example.data.model.KeyframeMotionPreset
import com.example.data.model.SpeedCurvePreset
import com.example.data.model.TextAnimationStyle
import com.example.data.model.UpscalePreset
import com.example.data.model.VideoClipItem
import com.example.data.model.VisualFxPreset
import com.example.data.model.VoiceFxPreset
import com.example.engine.WaveformAnalysis
import com.example.ui.components.AudioWaveformStrip
import com.example.ui.components.BeforeAfterSplitViewer
import com.example.ui.components.StudioFormatUtils
import com.example.ui.components.VideoPlayerPreview
import com.example.ui.theme.AiCyan
import com.example.ui.theme.AmberPlayhead
import com.example.ui.theme.CoralCut
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.PrismIndigo
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSlateDark
import com.example.ui.theme.StudioSurfaceHighest
import com.example.viewmodel.EditorCompareState
import com.example.viewmodel.EditorToolTab

@Composable
fun VideoEditorScreen(
    project: EditorProject,
    selectedClipIndex: Int,
    activeToolTab: EditorToolTab,
    playheadMs: Long,
    isPlaying: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    clipThumbnails: Map<String, List<Bitmap>>,
    compareState: EditorCompareState,
    waveformAnalysis: WaveformAnalysis,
    isRecordingVoiceover: Boolean,
    recordingLevel: Float,
    onBack: () -> Unit,
    onRenameProject: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSelectToolTab: (EditorToolTab) -> Unit,
    onSelectClip: (Int) -> Unit,
    onPlayheadChange: (Long) -> Unit,
    onPlayPauseToggle: () -> Unit,
    onPlaybackStateChanged: (Boolean) -> Unit,
    onAppendClip: (Uri) -> Unit,
    onSplitClip: () -> Unit,
    onFreezeFrame: () -> Unit,
    onTrimClip: (Long, Long) -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onRotate90: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onDuplicateClip: () -> Unit,
    onMoveClip: (Int) -> Unit,
    onDeleteClip: () -> Unit,
    onSelectTransition: (ClipTransition) -> Unit,
    onSelectKeyframeMotion: (KeyframeMotionPreset) -> Unit,
    onSelectVisualFx: (VisualFxPreset) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onSpeedCurveChange: (SpeedCurvePreset) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onClipAudioFadesChange: (Long, Long) -> Unit,
    onSelectVoiceFx: (VoiceFxPreset) -> Unit,
    onAttachBgm: (Uri) -> Unit,
    onBgmVolumeChange: (Float) -> Unit,
    onBgmFadesAndDuckChange: (Long, Long, Boolean) -> Unit,
    onToggleBgmLoop: () -> Unit,
    onRemoveBgm: () -> Unit,
    onStartVoiceover: () -> Unit,
    onStopVoiceover: () -> Unit,
    onMicPermissionDenied: () -> Unit,
    onVoiceoverVolumeChange: (Float) -> Unit,
    onRemoveVoiceover: () -> Unit,
    onAddBeatMarker: () -> Unit,
    onAutoDetectBeats: () -> Unit,
    onClearBeatMarkers: () -> Unit,
    onSelectUpscalePreset: (UpscalePreset) -> Unit,
    onSelectAiEngine: (AiEngineMode) -> Unit,
    onSelectCutoutMode: (CutoutMode) -> Unit,
    onAutoEnhance: () -> Unit,
    onUpdateEnhance: ((EnhanceSettings) -> EnhanceSettings) -> Unit,
    onSelectColorGrade: (ColorGradePreset) -> Unit,
    onAddTextOverlay: (String, Long, Float, Long, Boolean, TextAnimationStyle) -> Unit,
    onRemoveTextOverlay: (String) -> Unit,
    onAddEmojiSticker: (String, String, Float, Float, Long, Float) -> Unit,
    onAddPhotoSticker: (Uri, Float, Float, Long, Float) -> Unit,
    onRemoveSticker: (String) -> Unit,
    onSelectRatio: (AspectRatioMode) -> Unit,
    onSelectCanvasBg: (CanvasBackgroundMode) -> Unit,
    onToggleAiCompare: () -> Unit,
    onSaveAiSnapshot: () -> Unit,
    onOpenExportSheet: () -> Unit,
) {
    BackHandler { onBack() }

    val addClipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onAppendClip(uri)
    }

    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember(project.title) { mutableStateOf(project.title) }

    val selectedClip = project.clips.getOrNull(selectedClipIndex) ?: project.clips.firstOrNull()

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = StudioSlateDark,
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    label = { Text("Project Title") },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameProject(renameDraft)
                        showRenameDialog = false
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            },
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .statusBarsPadding()
            .navigationBarsPadding(),
        color = StudioObsidian,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isSideBySide = maxWidth >= 720.dp

            Column(modifier = Modifier.fillMaxSize()) {
                EditorTopBar(
                    title = project.title,
                    upscaleShortTag = project.enhance.upscalePreset.shortTag,
                    canUndo = canUndo,
                    canRedo = canRedo,
                    onBack = onBack,
                    onTitleClick = {
                        renameDraft = project.title
                        showRenameDialog = true
                    },
                    onUndo = onUndo,
                    onRedo = onRedo,
                    onExportClick = onOpenExportSheet,
                )

                if (isSideBySide) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1.3f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            EditorViewportBox(
                                project = project,
                                selectedClipIndex = selectedClipIndex,
                                playheadMs = playheadMs,
                                isPlaying = isPlaying,
                                compareState = compareState,
                                onPlayheadUpdated = onPlayheadChange,
                                onPlaybackStateChanged = onPlaybackStateChanged,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            )
                            TransportControlBar(
                                playheadMs = playheadMs,
                                totalDurationMs = project.totalDurationMs,
                                isPlaying = isPlaying,
                                isCompareActive = compareState.enabled,
                                onSeekBy = { delta -> onPlayheadChange(playheadMs + delta) },
                                onPlayPause = onPlayPauseToggle,
                                onToggleCompare = onToggleAiCompare,
                                onAddClip = {
                                    addClipLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            shape = RoundedCornerShape(16.dp),
                            color = StudioSlateDark,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                EditorToolDock(
                                    activeTab = activeToolTab,
                                    onSelectTab = onSelectToolTab,
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .verticalScroll(rememberScrollState())
                                        .padding(14.dp),
                                ) {
                                    EditorToolInspectorContent(
                                        project = project,
                                        selectedClipIndex = selectedClipIndex,
                                        selectedClip = selectedClip,
                                        activeTab = activeToolTab,
                                        playheadMs = playheadMs,
                                        isCompareActive = compareState.enabled,
                                        waveformAnalysis = waveformAnalysis,
                                        isRecordingVoiceover = isRecordingVoiceover,
                                        recordingLevel = recordingLevel,
                                        onSelectUpscalePreset = onSelectUpscalePreset,
                                        onSelectAiEngine = onSelectAiEngine,
                                        onSelectCutoutMode = onSelectCutoutMode,
                                        onAutoEnhance = onAutoEnhance,
                                        onUpdateEnhance = onUpdateEnhance,
                                        onToggleCompare = onToggleAiCompare,
                                        onSaveAiSnapshot = onSaveAiSnapshot,
                                        onSplitClip = onSplitClip,
                                        onFreezeFrame = onFreezeFrame,
                                        onTrimClip = onTrimClip,
                                        onFlipH = onFlipH,
                                        onFlipV = onFlipV,
                                        onRotate90 = onRotate90,
                                        onZoomChange = onZoomChange,
                                        onDuplicateClip = onDuplicateClip,
                                        onMoveClip = onMoveClip,
                                        onDeleteClip = onDeleteClip,
                                        onSelectTransition = onSelectTransition,
                                        onSelectKeyframeMotion = onSelectKeyframeMotion,
                                        onSelectVisualFx = onSelectVisualFx,
                                        onSpeedChange = onSpeedChange,
                                        onSpeedCurveChange = onSpeedCurveChange,
                                        onVolumeChange = onVolumeChange,
                                        onClipAudioFadesChange = onClipAudioFadesChange,
                                        onSelectVoiceFx = onSelectVoiceFx,
                                        onAttachBgm = onAttachBgm,
                                        onBgmVolumeChange = onBgmVolumeChange,
                                        onBgmFadesAndDuckChange = onBgmFadesAndDuckChange,
                                        onToggleBgmLoop = onToggleBgmLoop,
                                        onRemoveBgm = onRemoveBgm,
                                        onStartVoiceover = onStartVoiceover,
                                        onStopVoiceover = onStopVoiceover,
                                        onMicPermissionDenied = onMicPermissionDenied,
                                        onVoiceoverVolumeChange = onVoiceoverVolumeChange,
                                        onRemoveVoiceover = onRemoveVoiceover,
                                        onAddBeatMarker = onAddBeatMarker,
                                        onAutoDetectBeats = onAutoDetectBeats,
                                        onClearBeatMarkers = onClearBeatMarkers,
                                        onSelectColorGrade = onSelectColorGrade,
                                        onAddTextOverlay = onAddTextOverlay,
                                        onRemoveTextOverlay = onRemoveTextOverlay,
                                        onAddEmojiSticker = onAddEmojiSticker,
                                        onAddPhotoSticker = onAddPhotoSticker,
                                        onRemoveSticker = onRemoveSticker,
                                        onSelectRatio = onSelectRatio,
                                        onSelectCanvasBg = onSelectCanvasBg,
                                    )
                                }
                            }
                        }
                    }

                    TimelineStripSection(
                        project = project,
                        selectedClipIndex = selectedClipIndex,
                        playheadMs = playheadMs,
                        clipThumbnails = clipThumbnails,
                        waveformAnalysis = waveformAnalysis,
                        onSelectClip = onSelectClip,
                        onScrubTo = onPlayheadChange,
                        onAddClip = {
                            addClipLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                } else {
                    EditorViewportBox(
                        project = project,
                        selectedClipIndex = selectedClipIndex,
                        playheadMs = playheadMs,
                        isPlaying = isPlaying,
                        compareState = compareState,
                        onPlayheadUpdated = onPlayheadChange,
                        onPlaybackStateChanged = onPlaybackStateChanged,
                        modifier = Modifier
                            .weight(1.02f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                    )

                    TransportControlBar(
                        playheadMs = playheadMs,
                        totalDurationMs = project.totalDurationMs,
                        isPlaying = isPlaying,
                        isCompareActive = compareState.enabled,
                        onSeekBy = { delta -> onPlayheadChange(playheadMs + delta) },
                        onPlayPause = onPlayPauseToggle,
                        onToggleCompare = onToggleAiCompare,
                        onAddClip = {
                            addClipLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )

                    TimelineStripSection(
                        project = project,
                        selectedClipIndex = selectedClipIndex,
                        playheadMs = playheadMs,
                        clipThumbnails = clipThumbnails,
                        waveformAnalysis = waveformAnalysis,
                        onSelectClip = onSelectClip,
                        onScrubTo = onPlayheadChange,
                        onAddClip = {
                            addClipLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    )

                    Surface(
                        modifier = Modifier
                            .weight(0.98f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = StudioSlateDark,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                        ) {
                            EditorToolInspectorContent(
                                project = project,
                                selectedClipIndex = selectedClipIndex,
                                selectedClip = selectedClip,
                                activeTab = activeToolTab,
                                playheadMs = playheadMs,
                                isCompareActive = compareState.enabled,
                                waveformAnalysis = waveformAnalysis,
                                isRecordingVoiceover = isRecordingVoiceover,
                                recordingLevel = recordingLevel,
                                onSelectUpscalePreset = onSelectUpscalePreset,
                                onSelectAiEngine = onSelectAiEngine,
                                onSelectCutoutMode = onSelectCutoutMode,
                                onAutoEnhance = onAutoEnhance,
                                onUpdateEnhance = onUpdateEnhance,
                                onToggleCompare = onToggleAiCompare,
                                onSaveAiSnapshot = onSaveAiSnapshot,
                                onSplitClip = onSplitClip,
                                onFreezeFrame = onFreezeFrame,
                                onTrimClip = onTrimClip,
                                onFlipH = onFlipH,
                                onFlipV = onFlipV,
                                onRotate90 = onRotate90,
                                onZoomChange = onZoomChange,
                                onDuplicateClip = onDuplicateClip,
                                onMoveClip = onMoveClip,
                                onDeleteClip = onDeleteClip,
                                onSelectTransition = onSelectTransition,
                                onSelectKeyframeMotion = onSelectKeyframeMotion,
                                onSelectVisualFx = onSelectVisualFx,
                                onSpeedChange = onSpeedChange,
                                onSpeedCurveChange = onSpeedCurveChange,
                                onVolumeChange = onVolumeChange,
                                onClipAudioFadesChange = onClipAudioFadesChange,
                                onSelectVoiceFx = onSelectVoiceFx,
                                onAttachBgm = onAttachBgm,
                                onBgmVolumeChange = onBgmVolumeChange,
                                onBgmFadesAndDuckChange = onBgmFadesAndDuckChange,
                                onToggleBgmLoop = onToggleBgmLoop,
                                onRemoveBgm = onRemoveBgm,
                                onStartVoiceover = onStartVoiceover,
                                onStopVoiceover = onStopVoiceover,
                                onMicPermissionDenied = onMicPermissionDenied,
                                onVoiceoverVolumeChange = onVoiceoverVolumeChange,
                                onRemoveVoiceover = onRemoveVoiceover,
                                onAddBeatMarker = onAddBeatMarker,
                                onAutoDetectBeats = onAutoDetectBeats,
                                onClearBeatMarkers = onClearBeatMarkers,
                                onSelectColorGrade = onSelectColorGrade,
                                onAddTextOverlay = onAddTextOverlay,
                                onRemoveTextOverlay = onRemoveTextOverlay,
                                onAddEmojiSticker = onAddEmojiSticker,
                                onAddPhotoSticker = onAddPhotoSticker,
                                onRemoveSticker = onRemoveSticker,
                                onSelectRatio = onSelectRatio,
                                onSelectCanvasBg = onSelectCanvasBg,
                            )
                        }
                    }

                    EditorToolDock(
                        activeTab = activeToolTab,
                        onSelectTab = onSelectToolTab,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorTopBar(
    title: String,
    upscaleShortTag: String,
    canUndo: Boolean,
    canRedo: Boolean,
    onBack: () -> Unit,
    onTitleClick: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onExportClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(44.dp).testTag("editor_back_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Studio",
                    tint = Color.White,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onTitleClick),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Rename project",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Text(
                    text = "AI: $upscaleShortTag · Tap title to rename",
                    style = MaterialTheme.typography.labelSmall,
                    color = AiCyan,
                    maxLines = 1,
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier.size(40.dp).testTag("undo_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Undo",
                    tint = if (canUndo) Color.White else Color.White.copy(alpha = 0.28f),
                )
            }
            IconButton(
                onClick = onRedo,
                enabled = canRedo,
                modifier = Modifier.size(40.dp).testTag("redo_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Redo,
                    contentDescription = "Redo",
                    tint = if (canRedo) Color.White else Color.White.copy(alpha = 0.28f),
                )
            }
            Spacer(Modifier.width(4.dp))
            Button(
                onClick = onExportClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AiCyan,
                    contentColor = StudioObsidian,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(42.dp)
                    .testTag("open_export_sheet_btn"),
            ) {
                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("Export", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun EditorViewportBox(
    project: EditorProject,
    selectedClipIndex: Int,
    playheadMs: Long,
    isPlaying: Boolean,
    compareState: EditorCompareState,
    onPlayheadUpdated: (Long) -> Unit,
    onPlaybackStateChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (compareState.enabled && compareState.originalBitmap != null && compareState.upscaledBitmap != null) {
            BeforeAfterSplitViewer(
                originalBitmap = compareState.originalBitmap,
                upscaledBitmap = compareState.upscaledBitmap,
                telemetry = compareState.telemetry,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            VideoPlayerPreview(
                clips = project.clips,
                selectedClipIndex = selectedClipIndex,
                overlays = project.overlays,
                enhance = project.enhance,
                aspectRatio = project.aspectRatio,
                playheadMs = playheadMs,
                isPlaying = isPlaying,
                visualFx = project.visualFx,
                canvasBackground = project.canvasBackground,
                stickers = project.stickers,
                bgmUriString = project.bgmUriString,
                bgmVolume = project.bgmVolume,
                bgmLoop = project.bgmLoop,
                bgmFadeInMs = project.bgmFadeInMs,
                bgmFadeOutMs = project.bgmFadeOutMs,
                bgmAutoDuck = project.bgmAutoDuck,
                voiceoverUriString = project.voiceoverUriString,
                voiceoverVolume = project.voiceoverVolume,
                onPlayheadUpdated = onPlayheadUpdated,
                onPlaybackStateChanged = onPlaybackStateChanged,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (compareState.isProcessing) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StudioObsidian.copy(alpha = 0.85f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = AiCyan, strokeWidth = 2.dp)
                    Text("Running Local AI SR…", style = MaterialTheme.typography.labelLarge, color = AiCyan)
                }
            }
        }
    }
}

@Composable
private fun TransportControlBar(
    playheadMs: Long,
    totalDurationMs: Long,
    isPlaying: Boolean,
    isCompareActive: Boolean,
    onSeekBy: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onToggleCompare: () -> Unit,
    onAddClip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "${StudioFormatUtils.formatTimecode(playheadMs)} / ${StudioFormatUtils.formatTimecode(totalDurationMs)}",
            style = MonoTimecodeStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(onClick = { onSeekBy(-1000L) }, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Rounded.FastRewind, contentDescription = "Rewind 1 second", tint = Color.White)
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(AmberPlayhead)
                    .clickable(onClick = onPlayPause)
                    .testTag("play_pause_btn"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play or pause",
                    tint = StudioObsidian,
                )
            }
            IconButton(onClick = { onSeekBy(1000L) }, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Rounded.FastForward, contentDescription = "Forward 1 second", tint = Color.White)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleCompare)
                    .testTag("transport_compare_btn"),
                color = if (isCompareActive) AiCyan else StudioSurfaceHighest,
                shape = RoundedCornerShape(10.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Rounded.Compare,
                        contentDescription = "Compare AI Upscale",
                        tint = if (isCompareActive) StudioObsidian else AiCyan,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "A/B",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCompareActive) StudioObsidian else AiCyan,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onAddClip)
                    .testTag("add_clip_btn"),
                color = StudioSurfaceHighest,
                shape = RoundedCornerShape(10.dp),
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = "Append video clip",
                    tint = Color.White,
                    modifier = Modifier.padding(7.dp).size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun TimelineStripSection(
    project: EditorProject,
    selectedClipIndex: Int,
    playheadMs: Long,
    clipThumbnails: Map<String, List<Bitmap>>,
    waveformAnalysis: WaveformAnalysis,
    onSelectClip: (Int) -> Unit,
    onScrubTo: (Long) -> Unit,
    onAddClip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = StudioSlateDark,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            val total = project.totalDurationMs.toFloat().coerceAtLeast(500f)
            Slider(
                value = playheadMs.toFloat().coerceIn(0f, total),
                onValueChange = { onScrubTo(it.toLong()) },
                valueRange = 0f..total,
                colors = SliderDefaults.colors(
                    thumbColor = AmberPlayhead,
                    activeTrackColor = AmberPlayhead,
                    inactiveTrackColor = StudioSurfaceHighest,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .testTag("timeline_scrub_slider"),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                project.clips.forEachIndexed { idx, clip ->
                    val selected = idx == selectedClipIndex
                    val thumbs = clipThumbnails[clip.id].orEmpty()
                    val widthDp = ((clip.effectiveTimelineDurationMs / 1000f) * 38f)
                        .coerceIn(92f, 220f).dp

                    Box(
                        modifier = Modifier
                            .width(widthDp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioSurfaceHighest)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) AmberPlayhead else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(8.dp),
                            )
                            .clickable { onSelectClip(idx) }
                            .testTag("timeline_clip_$idx"),
                    ) {
                        if (thumbs.isNotEmpty()) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                thumbs.forEach { bmp ->
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                    )
                                }
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(3.dp),
                            color = StudioObsidian.copy(alpha = 0.80f),
                            shape = RoundedCornerShape(4.dp),
                        ) {
                            val spdLabel = if (clip.speedCurve != SpeedCurvePreset.CUSTOM) clip.speedCurve.label else "${clip.speed}x"
                            val extra = buildString {
                                if (clip.transition != ClipTransition.NONE) append(" · FX")
                                if (clip.keyframeMotion != KeyframeMotionPreset.NONE) append(" · Pan")
                            }
                            Text(
                                text = "${StudioFormatUtils.formatDurationShort(clip.effectiveTimelineDurationMs)} · $spdLabel$extra",
                                style = MonoTimecodeStyle.copy(fontSize = 9.sp),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }
                }

                // Quick CapCut-style '+' button at the end of the timeline
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioSurfaceHighest)
                        .border(1.dp, AiCyan.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .clickable(onClick = onAddClip),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add clip to timeline", tint = AiCyan)
                }
            }

            if (waveformAnalysis.amplitudes.isNotEmpty() || project.beatMarkersMs.isNotEmpty()) {
                AudioWaveformStrip(
                    amplitudes = waveformAnalysis.amplitudes,
                    beatMarkersMs = project.beatMarkersMs,
                    totalDurationMs = project.totalDurationMs,
                    playheadMs = playheadMs,
                )
            }

            // Secondary Multi-Track Indicators (Text + Stickers + BGM + Voiceover)
            if (project.overlays.isNotEmpty() || project.stickers.isNotEmpty() || project.bgmTitle != null || project.voiceoverTitle != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    project.overlays.forEach { ov ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = PrismIndigo.copy(alpha = 0.22f),
                        ) {
                            Text(
                                text = "T: ${ov.text}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrismIndigo,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                    project.stickers.forEach { st ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = AiCyan.copy(alpha = 0.20f),
                        ) {
                            Text(
                                text = "${st.emojiText ?: "📷"} ${st.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AiCyan,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                    if (project.bgmTitle != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = AmberPlayhead.copy(alpha = 0.20f),
                        ) {
                            Text(
                                text = "♪ ${project.bgmTitle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberPlayhead,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                    if (project.voiceoverTitle != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = CoralCut.copy(alpha = 0.22f),
                        ) {
                            Text(
                                text = "🎙 ${project.voiceoverTitle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoralCut,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorToolInspectorContent(
    project: EditorProject,
    selectedClipIndex: Int,
    selectedClip: VideoClipItem?,
    activeTab: EditorToolTab,
    playheadMs: Long,
    isCompareActive: Boolean,
    waveformAnalysis: WaveformAnalysis,
    isRecordingVoiceover: Boolean,
    recordingLevel: Float,
    onSelectUpscalePreset: (UpscalePreset) -> Unit,
    onSelectAiEngine: (AiEngineMode) -> Unit,
    onSelectCutoutMode: (CutoutMode) -> Unit,
    onAutoEnhance: () -> Unit,
    onUpdateEnhance: ((EnhanceSettings) -> EnhanceSettings) -> Unit,
    onToggleCompare: () -> Unit,
    onSaveAiSnapshot: () -> Unit,
    onSplitClip: () -> Unit,
    onFreezeFrame: () -> Unit,
    onTrimClip: (Long, Long) -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onRotate90: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onDuplicateClip: () -> Unit,
    onMoveClip: (Int) -> Unit,
    onDeleteClip: () -> Unit,
    onSelectTransition: (ClipTransition) -> Unit,
    onSelectKeyframeMotion: (KeyframeMotionPreset) -> Unit,
    onSelectVisualFx: (VisualFxPreset) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onSpeedCurveChange: (SpeedCurvePreset) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onClipAudioFadesChange: (Long, Long) -> Unit,
    onSelectVoiceFx: (VoiceFxPreset) -> Unit,
    onAttachBgm: (Uri) -> Unit,
    onBgmVolumeChange: (Float) -> Unit,
    onBgmFadesAndDuckChange: (Long, Long, Boolean) -> Unit,
    onToggleBgmLoop: () -> Unit,
    onRemoveBgm: () -> Unit,
    onStartVoiceover: () -> Unit,
    onStopVoiceover: () -> Unit,
    onMicPermissionDenied: () -> Unit,
    onVoiceoverVolumeChange: (Float) -> Unit,
    onRemoveVoiceover: () -> Unit,
    onAddBeatMarker: () -> Unit,
    onAutoDetectBeats: () -> Unit,
    onClearBeatMarkers: () -> Unit,
    onSelectColorGrade: (ColorGradePreset) -> Unit,
    onAddTextOverlay: (String, Long, Float, Long, Boolean, TextAnimationStyle) -> Unit,
    onRemoveTextOverlay: (String) -> Unit,
    onAddEmojiSticker: (String, String, Float, Float, Long, Float) -> Unit,
    onAddPhotoSticker: (Uri, Float, Float, Long, Float) -> Unit,
    onRemoveSticker: (String) -> Unit,
    onSelectRatio: (AspectRatioMode) -> Unit,
    onSelectCanvasBg: (CanvasBackgroundMode) -> Unit,
) {
    when (activeTab) {
        EditorToolTab.AI_UPSCALE -> AiUpscaleToolPanel(
            enhance = project.enhance,
            isCompareActive = isCompareActive,
            onSelectPreset = onSelectUpscalePreset,
            onSelectEngine = onSelectAiEngine,
            onAutoEnhance = onAutoEnhance,
            onUpdateEnhance = onUpdateEnhance,
            onToggleCompare = onToggleCompare,
            onSaveAiSnapshot = onSaveAiSnapshot,
        )
        EditorToolTab.CUTOUT -> CutoutToolPanel(
            cutoutMode = project.enhance.cutoutMode,
            isCompareActive = isCompareActive,
            onSelectCutoutMode = onSelectCutoutMode,
            onToggleCompare = onToggleCompare,
            onSaveSnapshot = onSaveAiSnapshot,
        )
        EditorToolTab.EDIT -> EditClipToolPanel(
            clip = selectedClip,
            canMoveLeft = selectedClipIndex > 0,
            canMoveRight = selectedClipIndex < project.clips.lastIndex,
            canDelete = project.clips.size > 1,
            onSplitAtPlayhead = onSplitClip,
            onFreezeFrame = onFreezeFrame,
            onTrimChange = onTrimClip,
            onFlipH = onFlipH,
            onFlipV = onFlipV,
            onRotate90 = onRotate90,
            onZoomChange = onZoomChange,
            onDuplicate = onDuplicateClip,
            onMoveClip = onMoveClip,
            onDelete = onDeleteClip,
        )
        EditorToolTab.MOTION -> MotionAndTransitionPanel(
            clip = selectedClip,
            onSelectTransition = onSelectTransition,
            onSelectKeyframeMotion = onSelectKeyframeMotion,
        )
        EditorToolTab.FX -> VisualFxToolPanel(
            currentFx = project.visualFx,
            onSelectFx = onSelectVisualFx,
        )
        EditorToolTab.SPEED -> SpeedToolPanel(
            clip = selectedClip,
            onSpeedChange = onSpeedChange,
            onSpeedCurveChange = onSpeedCurveChange,
        )
        EditorToolTab.AUDIO -> AudioToolPanel(
            project = project,
            clip = selectedClip,
            waveformAnalysis = waveformAnalysis,
            playheadMs = playheadMs,
            isRecordingVoiceover = isRecordingVoiceover,
            recordingLevel = recordingLevel,
            onClipVolumeChange = onVolumeChange,
            onClipAudioFadesChange = onClipAudioFadesChange,
            onSelectVoiceFx = onSelectVoiceFx,
            onAttachBgm = onAttachBgm,
            onBgmVolumeChange = onBgmVolumeChange,
            onBgmFadesAndDuckChange = onBgmFadesAndDuckChange,
            onToggleBgmLoop = onToggleBgmLoop,
            onRemoveBgm = onRemoveBgm,
            onStartVoiceover = onStartVoiceover,
            onStopVoiceover = onStopVoiceover,
            onMicPermissionDenied = onMicPermissionDenied,
            onVoiceoverVolumeChange = onVoiceoverVolumeChange,
            onRemoveVoiceover = onRemoveVoiceover,
            onAddBeatMarker = onAddBeatMarker,
            onAutoDetectBeats = onAutoDetectBeats,
            onClearBeatMarkers = onClearBeatMarkers,
        )
        EditorToolTab.FILTERS -> FiltersAndAdjustPanel(
            enhance = project.enhance,
            onSelectColorGrade = onSelectColorGrade,
            onUpdateEnhance = onUpdateEnhance,
        )
        EditorToolTab.TEXT -> TextOverlayToolPanel(
            overlays = project.overlays,
            onAddOverlay = onAddTextOverlay,
            onRemoveOverlay = onRemoveTextOverlay,
        )
        EditorToolTab.STICKERS -> StickerPiPToolPanel(
            stickers = project.stickers,
            onAddEmojiSticker = onAddEmojiSticker,
            onAddPhotoSticker = onAddPhotoSticker,
            onRemoveSticker = onRemoveSticker,
        )
        EditorToolTab.RATIO -> CanvasRatioToolPanel(
            currentRatio = project.aspectRatio,
            currentBgMode = project.canvasBackground,
            onSelectRatio = onSelectRatio,
            onSelectBgMode = onSelectCanvasBg,
        )
    }
}

@Composable
private fun EditorToolDock(
    activeTab: EditorToolTab,
    onSelectTab: (EditorToolTab) -> Unit,
) {
    Surface(
        color = StudioSlateDark,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            EditorToolTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val icon: ImageVector = when (tab) {
                    EditorToolTab.AI_UPSCALE -> Icons.Rounded.AutoAwesome
                    EditorToolTab.CUTOUT -> Icons.Rounded.PersonSearch
                    EditorToolTab.EDIT -> Icons.Rounded.ContentCut
                    EditorToolTab.MOTION -> Icons.Rounded.MovieFilter
                    EditorToolTab.FX -> Icons.Rounded.AutoFixHigh
                    EditorToolTab.SPEED -> Icons.Rounded.Speed
                    EditorToolTab.AUDIO -> Icons.Rounded.MusicNote
                    EditorToolTab.FILTERS -> Icons.Rounded.Palette
                    EditorToolTab.TEXT -> Icons.Rounded.Title
                    EditorToolTab.STICKERS -> Icons.Rounded.Face
                    EditorToolTab.RATIO -> Icons.Rounded.AspectRatio
                }
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectTab(tab) }
                        .testTag("tool_tab_${tab.name.lowercase()}"),
                    color = if (selected) AiCyan.copy(alpha = 0.16f) else Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = if (selected) AiCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) AiCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
