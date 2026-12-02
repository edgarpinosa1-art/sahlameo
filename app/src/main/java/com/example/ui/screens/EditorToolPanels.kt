package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.data.model.TextOverlayItem
import com.example.data.model.UpscalePreset
import com.example.data.model.VideoClipItem
import com.example.data.model.VoiceFxPreset
import com.example.engine.WaveformAnalysis
import com.example.ui.components.StudioFormatUtils
import com.example.ui.theme.AiCyan
import com.example.ui.theme.AmberPlayhead
import com.example.ui.theme.CoralCut
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.PrismIndigo
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AiUpscaleToolPanel(
    enhance: EnhanceSettings,
    isCompareActive: Boolean,
    onSelectPreset: (UpscalePreset) -> Unit,
    onSelectEngine: (AiEngineMode) -> Unit,
    onAutoEnhance: () -> Unit,
    onUpdateEnhance: ((EnhanceSettings) -> EnhanceSettings) -> Unit,
    onToggleCompare: () -> Unit,
    onSaveAiSnapshot: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Local AI HD Super-Resolution",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${enhance.engineMode.title} · ${enhance.engineMode.licenseTag}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AiCyan,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(
                    onClick = onAutoEnhance,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = AmberPlayhead.copy(alpha = 0.2f),
                        contentColor = AmberPlayhead,
                    ),
                    modifier = Modifier.testTag("auto_smart_enhance_btn"),
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Auto")
                }
                FilledTonalButton(
                    onClick = onToggleCompare,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isCompareActive) AiCyan else StudioSurfaceHighest,
                        contentColor = if (isCompareActive) StudioObsidian else AiCyan,
                    ),
                    modifier = Modifier.testTag("toggle_ai_compare_btn"),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isCompareActive) "Live" else "A/B")
                }
            }
        }

        // Open-source AI Engine selector (QuickSR, SPAN, Anime4K, ESRGAN Dual-Pass)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AiEngineMode.entries.forEach { mode ->
                val selected = enhance.engineMode == mode
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectEngine(mode) }
                        .testTag("ai_engine_${mode.name.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) PrismIndigo.copy(alpha = 0.24f) else StudioSurfaceHighest,
                    border = BorderStroke(1.dp, if (selected) PrismIndigo else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(
                            text = mode.shortBadge,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = mode.licenseTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) AiCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            UpscalePreset.entries.forEach { preset ->
                val selected = enhance.upscalePreset == preset
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectPreset(preset) }
                        .testTag("upscale_preset_${preset.name.lowercase()}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) AiCyan.copy(alpha = 0.18f) else StudioSurfaceHighest,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) AiCyan else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Text(
                            text = preset.shortTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) AiCyan else AmberPlayhead,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = preset.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        if (enhance.upscalePreset != UpscalePreset.NONE) {
            EnhanceSliderRow(
                label = "Edge Sharpness",
                value = enhance.sharpness,
                accentColor = AiCyan,
                onValueChange = { v -> onUpdateEnhance { it.copy(sharpness = v) } },
            )
            EnhanceSliderRow(
                label = "Bilateral Denoise",
                value = enhance.denoise,
                accentColor = PrismIndigo,
                onValueChange = { v -> onUpdateEnhance { it.copy(denoise = v) } },
            )
            EnhanceSliderRow(
                label = "Micro-Clarity",
                value = enhance.clarity,
                accentColor = AmberPlayhead,
                onValueChange = { v -> onUpdateEnhance { it.copy(clarity = v) } },
            )
        }

        OutlinedButton(
            onClick = onSaveAiSnapshot,
            border = BorderStroke(1.dp, AiCyan.copy(alpha = 0.5f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AiCyan),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text("Save Current Frame as AI HD Photo")
        }
    }
}

@Composable
fun CutoutToolPanel(
    cutoutMode: CutoutMode,
    isCompareActive: Boolean,
    onSelectCutoutMode: (CutoutMode) -> Unit,
    onToggleCompare: () -> Unit,
    onSaveSnapshot: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.PersonSearch, contentDescription = null, tint = AiCyan)
                Column {
                    Text("ML Kit Neural Cutout (Full Video)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Applies in preview & bakes directly into MP4 video export",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            FilledTonalButton(onClick = onToggleCompare) {
                Text(if (isCompareActive) "Live Video" else "Preview")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CutoutMode.entries.forEach { mode ->
                val selected = cutoutMode == mode
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectCutoutMode(mode) }
                        .testTag("cutout_mode_${mode.name.lowercase()}"),
                    color = if (selected) AiCyan.copy(alpha = 0.18f) else StudioSurfaceHighest,
                    border = BorderStroke(1.dp, if (selected) AiCyan else MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) AiCyan else Color.White,
                        )
                        Text(
                            text = mode.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Button(
            onClick = onSaveSnapshot,
            colors = ButtonDefaults.buttonColors(containerColor = AiCyan, contentColor = StudioObsidian),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text("Save Cutout Frame to Pictures", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun EditClipToolPanel(
    clip: VideoClipItem?,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    canDelete: Boolean,
    onSplitAtPlayhead: () -> Unit,
    onFreezeFrame: () -> Unit,
    onTrimChange: (Long, Long) -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onRotate90: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onDuplicate: () -> Unit,
    onMoveClip: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    if (clip == null) return
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ActionChipButton(
                icon = Icons.Rounded.ContentCut,
                label = "Split",
                tint = AmberPlayhead,
                active = false,
                tag = "split_clip_btn",
                onClick = onSplitAtPlayhead,
            )
            ActionChipButton(
                icon = Icons.Rounded.PauseCircleOutline,
                label = "Freeze 2.5s",
                tint = AiCyan,
                active = false,
                tag = "freeze_frame_btn",
                onClick = onFreezeFrame,
            )
            ActionChipButton(
                icon = Icons.Rounded.Flip,
                label = "Mirror H",
                tint = if (clip.flipHorizontal) AiCyan else Color.White,
                active = clip.flipHorizontal,
                tag = "flip_h_btn",
                onClick = onFlipH,
            )
            ActionChipButton(
                icon = Icons.Rounded.SwapVert,
                label = "Flip V",
                tint = if (clip.flipVertical) AiCyan else Color.White,
                active = clip.flipVertical,
                tag = "flip_v_btn",
                onClick = onFlipV,
            )
            ActionChipButton(
                icon = Icons.Rounded.Rotate90DegreesCw,
                label = "Rotate (${clip.rotationDegrees}°)",
                tint = Color.White,
                active = clip.rotationDegrees != 0,
                tag = "rotate_clip_btn",
                onClick = onRotate90,
            )
            ActionChipButton(
                icon = Icons.Rounded.ContentCopy,
                label = "Duplicate",
                tint = AiCyan,
                active = false,
                tag = "duplicate_clip_btn",
                onClick = onDuplicate,
            )
            if (canMoveLeft) {
                ActionChipButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    label = "Move Left",
                    tint = Color.White,
                    active = false,
                    tag = "move_left_btn",
                    onClick = { onMoveClip(-1) },
                )
            }
            if (canMoveRight) {
                ActionChipButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    label = "Move Right",
                    tint = Color.White,
                    active = false,
                    tag = "move_right_btn",
                    onClick = { onMoveClip(1) },
                )
            }
            if (canDelete) {
                ActionChipButton(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "Delete",
                    tint = CoralCut,
                    active = false,
                    tag = "delete_clip_btn",
                    onClick = onDelete,
                )
            }
        }

        val maxDur = clip.durationMs.toFloat().coerceAtLeast(500f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StudioSurfaceHighest)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Trim Start: ${StudioFormatUtils.formatTimecode(clip.trimStartMs)}",
                    style = MonoTimecodeStyle,
                    color = AmberPlayhead,
                )
                Text(
                    text = "End: ${StudioFormatUtils.formatTimecode(clip.trimEndMs)}",
                    style = MonoTimecodeStyle,
                    color = AiCyan,
                )
            }
            Slider(
                value = clip.trimStartMs.toFloat(),
                onValueChange = { newStart ->
                    val clamped = newStart.toLong().coerceAtMost(clip.trimEndMs - 350L)
                    onTrimChange(clamped, clip.trimEndMs)
                },
                valueRange = 0f..maxDur,
                colors = SliderDefaults.colors(thumbColor = AmberPlayhead, activeTrackColor = AmberPlayhead),
                modifier = Modifier.height(34.dp),
            )
            Slider(
                value = clip.trimEndMs.toFloat(),
                onValueChange = { newEnd ->
                    val clamped = newEnd.toLong().coerceAtLeast(clip.trimStartMs + 350L)
                    onTrimChange(clip.trimStartMs, clamped)
                },
                valueRange = 0f..maxDur,
                colors = SliderDefaults.colors(thumbColor = AiCyan, activeTrackColor = AiCyan),
                modifier = Modifier.height(34.dp),
            )

            EnhanceSliderRow(
                label = "Crop / Zoom Scale",
                value = (clip.zoomScale - 1.0f),
                displayPercent = String.format(Locale.US, "%.2fx", clip.zoomScale),
                accentColor = PrismIndigo,
                onValueChange = { v -> onZoomChange(1.0f + v) },
            )
        }
    }
}

@Composable
fun MotionAndTransitionPanel(
    clip: VideoClipItem?,
    onSelectTransition: (ClipTransition) -> Unit,
    onSelectKeyframeMotion: (KeyframeMotionPreset) -> Unit,
) {
    if (clip == null) return
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.MovieFilter, contentDescription = null, tint = AiCyan, modifier = Modifier.size(18.dp))
            Text("Clip Intro Transition", style = MaterialTheme.typography.titleSmall)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ClipTransition.entries.forEach { trans ->
                val selected = clip.transition == trans
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectTransition(trans) }
                        .testTag("transition_${trans.name.lowercase()}"),
                    color = if (selected) AiCyan.copy(alpha = 0.2f) else StudioSurfaceHighest,
                    border = BorderStroke(1.dp, if (selected) AiCyan else MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = if (trans.durationMs > 0L) "${trans.label} (${trans.durationMs}ms)" else trans.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) AiCyan else Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.Animation, contentDescription = null, tint = AmberPlayhead, modifier = Modifier.size(18.dp))
            Text("Keyframe Camera Motion (Ken Burns)", style = MaterialTheme.typography.titleSmall)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            KeyframeMotionPreset.entries.forEach { motion ->
                val selected = clip.keyframeMotion == motion
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectKeyframeMotion(motion) }
                        .testTag("keyframe_${motion.name.lowercase()}"),
                    color = if (selected) AmberPlayhead.copy(alpha = 0.18f) else StudioSurfaceHighest,
                    border = BorderStroke(1.dp, if (selected) AmberPlayhead else MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            text = motion.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) AmberPlayhead else Color.White,
                        )
                        Text(
                            text = motion.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SpeedToolPanel(
    clip: VideoClipItem?,
    onSpeedChange: (Float) -> Unit,
    onSpeedCurveChange: (SpeedCurvePreset) -> Unit,
) {
    if (clip == null) return
    val presets = listOf(0.5f, 0.75f, 1.0f, 1.5f, 2.0f, 3.0f, 4.0f)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Speed, contentDescription = null, tint = PrismIndigo, modifier = Modifier.size(18.dp))
                Text("Velocity & Speed Ramps", style = MaterialTheme.typography.titleMedium)
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = PrismIndigo.copy(alpha = 0.18f),
            ) {
                val badge = if (clip.speedCurve != SpeedCurvePreset.CUSTOM) {
                    "${clip.speedCurve.label} · ${StudioFormatUtils.formatDurationShort(clip.effectiveTimelineDurationMs)}"
                } else {
                    String.format(Locale.US, "%.2fx · %s", clip.speed, StudioFormatUtils.formatDurationShort(clip.effectiveTimelineDurationMs))
                }
                Text(
                    text = badge,
                    style = MonoTimecodeStyle,
                    color = PrismIndigo,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        // CapCut-style Velocity Curves
        Text("Velocity Curves", style = MaterialTheme.typography.labelLarge, color = AiCyan)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SpeedCurvePreset.entries.forEach { curve ->
                val active = clip.speedCurve == curve
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSpeedCurveChange(curve) }
                        .testTag("speed_curve_${curve.name.lowercase()}"),
                    color = if (active) AiCyan.copy(alpha = 0.2f) else StudioSurfaceHighest,
                    border = BorderStroke(1.dp, if (active) AiCyan else MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)) {
                        Text(
                            text = curve.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) AiCyan else Color.White,
                        )
                        Text(
                            text = curve.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            presets.forEach { spd ->
                val active = clip.speedCurve == SpeedCurvePreset.CUSTOM && abs(clip.speed - spd) < 0.05f
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSpeedChange(spd) },
                    color = if (active) PrismIndigo else StudioSurfaceHighest,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = "${spd}x",
                        style = MonoTimecodeStyle,
                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
        Slider(
            value = clip.speed.coerceIn(0.25f, 4.0f),
            onValueChange = onSpeedChange,
            valueRange = 0.25f..4.0f,
            colors = SliderDefaults.colors(thumbColor = PrismIndigo, activeTrackColor = PrismIndigo),
            modifier = Modifier.height(32.dp),
        )
    }
}

@Composable
fun AudioToolPanel(
    project: EditorProject,
    clip: VideoClipItem?,
    waveformAnalysis: WaveformAnalysis,
    playheadMs: Long,
    isRecordingVoiceover: Boolean,
    recordingLevel: Float,
    onClipVolumeChange: (Float) -> Unit,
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
) {
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onAttachBgm(uri)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (clip != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (clip.volume <= 0.02f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = AiCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Original Clip Audio (${(clip.volume * 100).roundToInt()}%)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                FilledTonalButton(
                    onClick = { onClipVolumeChange(if (clip.volume <= 0.02f) 1.0f else 0.0f) },
                ) {
                    Text(if (clip.volume <= 0.02f) "Unmute" else "Mute")
                }
            }
            Slider(
                value = clip.volume,
                onValueChange = onClipVolumeChange,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(thumbColor = AiCyan, activeTrackColor = AiCyan),
                modifier = Modifier.height(30.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    EnhanceSliderRow(
                        label = "Clip Fade In",
                        value = (clip.audioFadeInMs / 2500f).coerceIn(0f, 1f),
                        displayPercent = String.format(Locale.US, "%.1fs", clip.audioFadeInMs / 1000f),
                        accentColor = AiCyan,
                        onValueChange = { v -> onClipAudioFadesChange((v * 2500f).toLong(), clip.audioFadeOutMs) },
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    EnhanceSliderRow(
                        label = "Clip Fade Out",
                        value = (clip.audioFadeOutMs / 2500f).coerceIn(0f, 1f),
                        displayPercent = String.format(Locale.US, "%.1fs", clip.audioFadeOutMs / 1000f),
                        accentColor = AmberPlayhead,
                        onValueChange = { v -> onClipAudioFadesChange(clip.audioFadeInMs, (v * 2500f).toLong()) },
                    )
                }
            }
        }

        // Background Music section
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = StudioSurfaceHighest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = AmberPlayhead)
                        Column {
                            Text("Background Music (Offline)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = project.bgmTitle ?: "No music track selected",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Button(
                        onClick = { audioPicker.launch(arrayOf("audio/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberPlayhead, contentColor = StudioObsidian),
                        modifier = Modifier.testTag("pick_bgm_btn"),
                    ) {
                        Text(if (project.bgmUriString == null) "Add Sound" else "Change")
                    }
                }

                if (project.bgmUriString != null) {
                    EnhanceSliderRow(
                        label = "Music Volume",
                        value = project.bgmVolume,
                        accentColor = AmberPlayhead,
                        onValueChange = onBgmVolumeChange,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(modifier = Modifier.weight(1f)) {
                            EnhanceSliderRow(
                                label = "BGM Fade In",
                                value = (project.bgmFadeInMs / 3000f).coerceIn(0f, 1f),
                                displayPercent = String.format(Locale.US, "%.1fs", project.bgmFadeInMs / 1000f),
                                accentColor = AiCyan,
                                onValueChange = { v ->
                                    onBgmFadesAndDuckChange((v * 3000f).toLong(), project.bgmFadeOutMs, project.bgmAutoDuck)
                                },
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            EnhanceSliderRow(
                                label = "BGM Fade Out",
                                value = (project.bgmFadeOutMs / 3000f).coerceIn(0f, 1f),
                                displayPercent = String.format(Locale.US, "%.1fs", project.bgmFadeOutMs / 1000f),
                                accentColor = PrismIndigo,
                                onValueChange = { v ->
                                    onBgmFadesAndDuckChange(project.bgmFadeInMs, (v * 3000f).toLong(), project.bgmAutoDuck)
                                },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = AiCyan, modifier = Modifier.size(16.dp))
                            Text("Auto-Duck Under Voice", style = MaterialTheme.typography.bodySmall)
                            Switch(
                                checked = project.bgmAutoDuck,
                                onCheckedChange = { checked ->
                                    onBgmFadesAndDuckChange(project.bgmFadeInMs, project.bgmFadeOutMs, checked)
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = StudioObsidian, checkedTrackColor = AiCyan),
                                modifier = Modifier.testTag("bgm_auto_duck_switch"),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Repeat, contentDescription = null, tint = AiCyan, modifier = Modifier.size(16.dp))
                            Text("Loop Music", style = MaterialTheme.typography.bodySmall)
                            Switch(
                                checked = project.bgmLoop,
                                onCheckedChange = { onToggleBgmLoop() },
                                colors = SwitchDefaults.colors(checkedThumbColor = StudioObsidian, checkedTrackColor = AiCyan),
                            )
                        }
                        OutlinedButton(
                            onClick = onRemoveBgm,
                            border = BorderStroke(1.dp, CoralCut),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralCut),
                        ) {
                            Text("Remove")
                        }
                    }
                }
            }
        }

        VoiceFxAndVoiceoverSection(
            project = project,
            clip = clip,
            waveformAnalysis = waveformAnalysis,
            playheadMs = playheadMs,
            isRecordingVoiceover = isRecordingVoiceover,
            recordingLevel = recordingLevel,
            onSelectVoiceFx = onSelectVoiceFx,
            onStartVoiceover = onStartVoiceover,
            onStopVoiceover = onStopVoiceover,
            onMicPermissionDenied = onMicPermissionDenied,
            onVoiceoverVolumeChange = onVoiceoverVolumeChange,
            onRemoveVoiceover = onRemoveVoiceover,
            onAddBeatMarker = onAddBeatMarker,
            onAutoDetectBeats = onAutoDetectBeats,
            onClearBeatMarkers = onClearBeatMarkers,
        )
    }
}

@Composable
fun FiltersAndAdjustPanel(
    enhance: EnhanceSettings,
    onSelectColorGrade: (ColorGradePreset) -> Unit,
    onUpdateEnhance: ((EnhanceSettings) -> EnhanceSettings) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Pro Color Filters (GPU LUTs)", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ColorGradePreset.entries.forEach { preset ->
                val selected = enhance.colorGrade == preset
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectColorGrade(preset) },
                    color = if (selected) AmberPlayhead.copy(alpha = 0.20f) else StudioSurfaceHighest,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) AmberPlayhead else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(preset.swatchColorHex)),
                        )
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) AmberPlayhead else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        EnhanceSliderRow(
            label = "Brightness",
            value = (enhance.brightness + 0.30f) / 0.60f,
            displayPercent = "${(enhance.brightness * 100).roundToInt()}",
            accentColor = Color.White,
            onValueChange = { v -> onUpdateEnhance { it.copy(brightness = (v * 0.60f) - 0.30f) } },
        )
        EnhanceSliderRow(
            label = "Contrast",
            value = (enhance.contrast - 0.7f) / 0.8f,
            displayPercent = "${(enhance.contrast * 100).roundToInt()}%",
            accentColor = AmberPlayhead,
            onValueChange = { v -> onUpdateEnhance { it.copy(contrast = 0.7f + v * 0.8f) } },
        )
        EnhanceSliderRow(
            label = "Saturation",
            value = (enhance.saturation - 0.5f) / 1.0f,
            displayPercent = "${(enhance.saturation * 100).roundToInt()}%",
            accentColor = AiCyan,
            onValueChange = { v -> onUpdateEnhance { it.copy(saturation = 0.5f + v * 1.0f) } },
        )
        EnhanceSliderRow(
            label = "Temperature / Warmth",
            value = (enhance.warmth + 0.4f) / 0.8f,
            displayPercent = "${(enhance.warmth * 100).roundToInt()}",
            accentColor = AmberPlayhead,
            onValueChange = { v -> onUpdateEnhance { it.copy(warmth = (v * 0.8f) - 0.4f) } },
        )
        EnhanceSliderRow(
            label = "Cinematic Vignette",
            value = enhance.vignette,
            accentColor = PrismIndigo,
            onValueChange = { v -> onUpdateEnhance { it.copy(vignette = v) } },
        )
    }
}

@Composable
fun TextOverlayToolPanel(
    overlays: List<TextOverlayItem>,
    onAddOverlay: (text: String, colorHex: Long, yFraction: Float, durationMs: Long, hasPill: Boolean, animation: TextAnimationStyle) -> Unit,
    onRemoveOverlay: (String) -> Unit,
) {
    var draftText by remember { mutableStateOf("") }
    val palette = listOf(0xFFFFFFFF, 0xFF2CE6C8, 0xFFFFB020, 0xFFFF5C72, 0xFF7E8FFF, 0xFFA7F77A)
    var selectedColor by remember { mutableLongStateOf(palette[0]) }
    var selectedY by remember { mutableFloatStateOf(0.82f) }
    var selectedDurMs by remember { mutableLongStateOf(4000L) }
    var hasPill by remember { mutableStateOf(true) }
    var selectedAnim by remember { mutableStateOf(TextAnimationStyle.POP_BOUNCE) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = draftText,
                onValueChange = { draftText = it },
                placeholder = { Text("Add caption or title…") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("overlay_text_input"),
                leadingIcon = { Icon(Icons.Rounded.Title, contentDescription = null) },
            )
            Button(
                onClick = {
                    if (draftText.isNotBlank()) {
                        onAddOverlay(draftText, selectedColor, selectedY, selectedDurMs, hasPill, selectedAnim)
                        draftText = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AiCyan, contentColor = StudioObsidian),
                modifier = Modifier.testTag("add_overlay_btn"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add")
            }
        }

        // Animation style selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Motion:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextAnimationStyle.entries.forEach { style ->
                val active = selectedAnim == style
                Surface(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { selectedAnim = style },
                    color = if (active) AiCyan.copy(alpha = 0.2f) else StudioSurfaceHighest,
                    border = BorderStroke(1.dp, if (active) AiCyan else MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = style.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) AiCyan else Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Position & duration chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf("Top" to 0.16f, "Center" to 0.50f, "Bottom" to 0.82f).forEach { (label, frac) ->
                val active = abs(selectedY - frac) < 0.05f
                Surface(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { selectedY = frac },
                    color = if (active) AiCyan.copy(alpha = 0.2f) else StudioSurfaceHighest,
                    border = BorderStroke(1.dp, if (active) AiCyan else MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) AiCyan else Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
            listOf("2s" to 2000L, "4s" to 4000L, "8s" to 8000L).forEach { (label, dur) ->
                val active = selectedDurMs == dur
                Surface(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { selectedDurMs = dur },
                    color = if (active) AmberPlayhead.copy(alpha = 0.2f) else StudioSurfaceHighest,
                    border = BorderStroke(1.dp, if (active) AmberPlayhead else MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(label, style = MonoTimecodeStyle, color = if (active) AmberPlayhead else Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
            Surface(
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { hasPill = !hasPill },
                color = if (hasPill) PrismIndigo.copy(alpha = 0.22f) else StudioSurfaceHighest,
                border = BorderStroke(1.dp, if (hasPill) PrismIndigo else MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text("Box BG", style = MaterialTheme.typography.labelMedium, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Color:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            palette.forEach { hex ->
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (selectedColor == hex) 2.5.dp else 1.dp,
                            color = if (selectedColor == hex) AiCyan else StudioSurfaceElevated,
                            shape = CircleShape,
                        )
                        .clickable { selectedColor = hex },
                )
            }
        }

        if (overlays.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                overlays.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StudioSurfaceHighest,
                        border = BorderStroke(1.dp, Color(item.colorHex).copy(alpha = 0.6f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${item.text} (${StudioFormatUtils.formatTimecode(item.startMs)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(item.colorHex),
                            )
                            IconButton(
                                onClick = { onRemoveOverlay(item.id) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove caption",
                                    tint = CoralCut,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CanvasRatioToolPanel(
    currentRatio: AspectRatioMode,
    currentBgMode: CanvasBackgroundMode,
    onSelectRatio: (AspectRatioMode) -> Unit,
    onSelectBgMode: (CanvasBackgroundMode) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.AspectRatio, contentDescription = null, tint = AiCyan, modifier = Modifier.size(18.dp))
            Text("Format & Aspect Ratio", style = MaterialTheme.typography.titleSmall)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AspectRatioMode.entries.forEach { mode ->
                val selected = currentRatio == mode
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectRatio(mode) },
                    color = if (selected) AiCyan.copy(alpha = 0.16f) else StudioSurfaceHighest,
                    border = BorderStroke(1.dp, if (selected) AiCyan else MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) AiCyan else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }

        Text("Canvas Backdrop (Blurred / Matte)", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CanvasBackgroundMode.entries.forEach { bgMode ->
                val selected = currentBgMode == bgMode
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectBgMode(bgMode) }
                        .testTag("canvas_bg_${bgMode.name.lowercase()}"),
                    color = if (selected) AmberPlayhead.copy(alpha = 0.18f) else StudioSurfaceHighest,
                    border = BorderStroke(1.dp, if (selected) AmberPlayhead else MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = bgMode.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) AmberPlayhead else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun EnhanceSliderRow(
    label: String,
    value: Float,
    accentColor: Color,
    displayPercent: String = "${(value * 100).roundToInt()}%",
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(displayPercent, style = MonoTimecodeStyle, color = accentColor)
        }
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = StudioSurfaceHighest,
            ),
            modifier = Modifier.height(34.dp),
        )
    }
}

@Composable
private fun ActionChipButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    active: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        color = if (active) tint.copy(alpha = 0.16f) else StudioSurfaceHighest,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = if (active) 0.7f else 0.28f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = tint, fontSize = 12.sp)
        }
    }
}
