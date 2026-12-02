package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.EditorProject
import com.example.data.model.StickerOverlayItem
import com.example.data.model.VideoClipItem
import com.example.data.model.VisualFxPreset
import com.example.data.model.VoiceFxPreset
import com.example.engine.WaveformAnalysis
import com.example.ui.components.AudioWaveformStrip
import com.example.ui.components.StudioFormatUtils
import com.example.ui.theme.AiCyan
import com.example.ui.theme.AmberPlayhead
import com.example.ui.theme.CoralCut
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.PrismIndigo
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurfaceHighest
import java.util.Locale

@Composable
fun VisualFxToolPanel(
    currentFx: VisualFxPreset,
    onSelectFx: (VisualFxPreset) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = AiCyan, modifier = Modifier.size(18.dp))
            Text("Video Visual FX (GLSL Shaders)", style = MaterialTheme.typography.titleSmall)
        }
        Text(
            text = "Hardware-accelerated shaders render live in preview and bake directly into MP4 exports.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VisualFxPreset.entries.forEach { fx ->
                val selected = currentFx == fx
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectFx(fx) }
                        .testTag("visual_fx_${fx.name.lowercase()}"),
                    color = if (selected) AiCyan.copy(alpha = 0.20f) else StudioSurfaceHighest,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) AiCyan else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
                        Text(
                            text = fx.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) AiCyan else Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = fx.subtitle,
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
fun StickerPiPToolPanel(
    stickers: List<StickerOverlayItem>,
    onAddEmojiSticker: (emoji: String, label: String, xFraction: Float, yFraction: Float, durationMs: Long, scale: Float) -> Unit,
    onAddPhotoSticker: (uri: Uri, xFraction: Float, yFraction: Float, durationMs: Long, scale: Float) -> Unit,
    onRemoveSticker: (String) -> Unit,
) {
    var posX by remember { mutableFloatStateOf(0.78f) }
    var posY by remember { mutableFloatStateOf(0.24f) }
    var stickerScale by remember { mutableFloatStateOf(1.0f) }
    var durationMs by remember { mutableLongStateOf(4000L) }
    var selectedPosLabel by remember { mutableStateOf("Top-R") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onAddPhotoSticker(uri, posX, posY, durationMs, stickerScale)
        }
    }

    val quickEmojis = listOf(
        "🔥" to "Fire",
        "✨" to "Sparkle",
        "💯" to "100",
        "🎬" to "Cinema",
        "⚡" to "Energy",
        "❤️" to "Heart",
        "🏆" to "Trophy",
        "🎵" to "Beat",
    )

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
                Text("Stickers & Photo PiP Overlay", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Adds custom gallery photos or badges at playhead",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                colors = ButtonDefaults.buttonColors(containerColor = AiCyan, contentColor = StudioObsidian),
                modifier = Modifier.testTag("add_photo_pip_btn"),
            ) {
                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Photo PiP", fontWeight = FontWeight.Bold)
            }
        }

        // Position presets & Duration
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                Triple("Top-L", 0.20f, 0.22f),
                Triple("Top-R", 0.80f, 0.22f),
                Triple("Center", 0.50f, 0.50f),
                Triple("Bot-R", 0.80f, 0.78f),
            ).forEach { (label, x, y) ->
                val active = selectedPosLabel == label
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            selectedPosLabel = label
                            posX = x
                            posY = y
                        },
                    color = if (active) AiCyan.copy(alpha = 0.2f) else StudioSurfaceHighest,
                    border = BorderStroke(1.dp, if (active) AiCyan else MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) AiCyan else Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
            listOf("2s" to 2000L, "4s" to 4000L, "8s" to 8000L).forEach { (label, dur) ->
                val active = durationMs == dur
                Surface(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { durationMs = dur },
                    color = if (active) AmberPlayhead.copy(alpha = 0.2f) else StudioSurfaceHighest,
                    border = BorderStroke(1.dp, if (active) AmberPlayhead else MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(label, style = MonoTimecodeStyle, color = if (active) AmberPlayhead else Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
        }

        EnhanceSliderRow(
            label = "Overlay Size",
            value = ((stickerScale - 0.6f) / 1.2f).coerceIn(0f, 1f),
            displayPercent = String.format(Locale.US, "%.1fx", stickerScale),
            accentColor = PrismIndigo,
            onValueChange = { v -> stickerScale = 0.6f + v * 1.2f },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            quickEmojis.forEach { (emoji, label) ->
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onAddEmojiSticker(emoji, label, posX, posY, durationMs, stickerScale) }
                        .testTag("sticker_emoji_$label"),
                    color = StudioSurfaceHighest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = emoji, fontSize = 22.sp)
                    }
                }
            }
        }

        if (stickers.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                stickers.forEach { st ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StudioSurfaceHighest,
                        border = BorderStroke(1.dp, AiCyan.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${st.emojiText ?: "📷"} ${st.label} (${StudioFormatUtils.formatTimecode(st.startMs)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                            )
                            IconButton(
                                onClick = { onRemoveSticker(st.id) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove sticker",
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
fun VoiceFxAndVoiceoverSection(
    project: EditorProject,
    clip: VideoClipItem?,
    waveformAnalysis: WaveformAnalysis,
    playheadMs: Long,
    isRecordingVoiceover: Boolean,
    recordingLevel: Float,
    onSelectVoiceFx: (VoiceFxPreset) -> Unit,
    onStartVoiceover: () -> Unit,
    onStopVoiceover: () -> Unit,
    onMicPermissionDenied: () -> Unit,
    onVoiceoverVolumeChange: (Float) -> Unit,
    onRemoveVoiceover: () -> Unit,
    onAddBeatMarker: () -> Unit,
    onAutoDetectBeats: () -> Unit,
    onClearBeatMarkers: () -> Unit,
) {
    val context = LocalContext.current
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onStartVoiceover()
        } else {
            onMicPermissionDenied()
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (clip != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = PrismIndigo, modifier = Modifier.size(18.dp))
                Text("Offline Voice FX (Clip Audio)", style = MaterialTheme.typography.titleSmall)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VoiceFxPreset.entries.forEach { fx ->
                    val selected = clip.voiceFx == fx
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectVoiceFx(fx) }
                            .testTag("voice_fx_${fx.name.lowercase()}"),
                        color = if (selected) PrismIndigo.copy(alpha = 0.24f) else StudioSurfaceHighest,
                        border = BorderStroke(1.dp, if (selected) PrismIndigo else MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)) {
                            Text(
                                text = fx.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = fx.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Offline Microphone Voiceover Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = StudioSurfaceHighest,
            border = BorderStroke(1.dp, if (isRecordingVoiceover) CoralCut else MaterialTheme.colorScheme.outlineVariant),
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
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (isRecordingVoiceover) CoralCut.copy(alpha = 0.2f) else AiCyan.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = if (isRecordingVoiceover) CoralCut else AiCyan,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column {
                            Text("Mic Voiceover Track", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = when {
                                    isRecordingVoiceover -> "Recording mic audio offline…"
                                    project.voiceoverUriString != null -> project.voiceoverTitle ?: "Mic Voiceover Ready"
                                    else -> "Record narration straight onto timeline"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isRecordingVoiceover) CoralCut else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (isRecordingVoiceover) {
                                onStopVoiceover()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO,
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    onStartVoiceover()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecordingVoiceover) CoralCut else AiCyan,
                            contentColor = StudioObsidian,
                        ),
                        modifier = Modifier.testTag("voiceover_record_btn"),
                    ) {
                        Icon(
                            imageVector = if (isRecordingVoiceover) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isRecordingVoiceover) "Stop" else "Record", fontWeight = FontWeight.Bold)
                    }
                }

                if (isRecordingVoiceover) {
                    LinearProgressIndicator(
                        progress = { recordingLevel.coerceIn(0.05f, 1f) },
                        color = CoralCut,
                        trackColor = StudioObsidian,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    )
                }

                if (project.voiceoverUriString != null && !isRecordingVoiceover) {
                    EnhanceSliderRow(
                        label = "Voiceover Level",
                        value = (project.voiceoverVolume / 1.2f).coerceIn(0f, 1f),
                        displayPercent = "${(project.voiceoverVolume * 100).toInt()}%",
                        accentColor = AiCyan,
                        onValueChange = { v -> onVoiceoverVolumeChange(v * 1.2f) },
                    )
                    OutlinedButton(
                        onClick = onRemoveVoiceover,
                        border = BorderStroke(1.dp, CoralCut),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralCut),
                    ) {
                        Text("Delete Voiceover")
                    }
                }
            }
        }

        // PCM Waveform & Beat Sync Section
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = AmberPlayhead, modifier = Modifier.size(18.dp))
                        Text("Audio Waveform & Beats (${project.beatMarkersMs.size})", style = MaterialTheme.typography.titleSmall)
                    }
                }
                AudioWaveformStrip(
                    amplitudes = waveformAnalysis.amplitudes,
                    beatMarkersMs = project.beatMarkersMs,
                    totalDurationMs = project.totalDurationMs,
                    playheadMs = playheadMs,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = onAutoDetectBeats,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = AiCyan.copy(alpha = 0.2f),
                            contentColor = AiCyan,
                        ),
                        modifier = Modifier.testTag("auto_beat_btn"),
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Auto-Beats")
                    }
                    FilledTonalButton(
                        onClick = onAddBeatMarker,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = AmberPlayhead.copy(alpha = 0.2f),
                            contentColor = AmberPlayhead,
                        ),
                        modifier = Modifier.testTag("add_beat_marker_btn"),
                    ) {
                        Text("+ Mark Beat")
                    }
                    if (project.beatMarkersMs.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onClearBeatMarkers,
                            border = BorderStroke(1.dp, CoralCut),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralCut),
                        ) {
                            Text("Clear")
                        }
                    }
                }
            }
        }
    }
}
