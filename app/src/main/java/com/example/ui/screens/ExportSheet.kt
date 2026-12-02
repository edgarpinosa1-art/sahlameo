package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AiEngineMode
import com.example.data.model.EditorProject
import com.example.data.model.ExportCodec
import com.example.data.model.ExportFps
import com.example.data.model.ExportQuality
import com.example.data.model.ExportResolution
import com.example.data.model.UpscalePreset
import com.example.engine.ExportProgressState
import com.example.ui.components.StudioFormatUtils
import com.example.ui.theme.AiCyan
import com.example.ui.theme.AmberPlayhead
import com.example.ui.theme.CoralCut
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.PrismIndigo
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSlateDark
import com.example.ui.theme.StudioSurfaceHighest
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportBottomSheet(
    project: EditorProject,
    exportState: ExportProgressState,
    onSelectUpscalePreset: (UpscalePreset) -> Unit,
    onSelectAiEngine: (AiEngineMode) -> Unit,
    onStartExport: (ExportResolution, ExportFps, ExportQuality, ExportCodec) -> Unit,
    onCancelExport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val defaultRes = when (project.enhance.upscalePreset) {
        UpscalePreset.ULTRA_4K_2160 -> ExportResolution.UHD_4K_2160
        UpscalePreset.EDGE_QHD_1440 -> ExportResolution.QHD_1440P
        UpscalePreset.FAST_HD_1080 -> ExportResolution.FHD_1080P
        UpscalePreset.NONE -> ExportResolution.FHD_1080P
    }
    var resolution by remember(project.id) { mutableStateOf(defaultRes) }
    var fps by remember { mutableStateOf(ExportFps.FPS_30) }
    var quality by remember { mutableStateOf(ExportQuality.RECOMMENDED) }
    var codec by remember { mutableStateOf(ExportCodec.H264) }

    val aiEnabled = project.enhance.upscalePreset != UpscalePreset.NONE
    val durationSec = (project.totalDurationMs / 1000.0).coerceAtLeast(1.0)
    val fpsFactor = fps.fps / 30.0
    val codecFactor = if (codec == ExportCodec.H265) 0.72 else 1.0
    val estBytes = ((resolution.baseBitrateBps * quality.bitrateMultiplier * fpsFactor * codecFactor / 8.0) * durationSec)
        .roundToLong()

    ModalBottomSheet(
        onDismissRequest = {
            if (exportState !is ExportProgressState.Exporting) {
                onDismiss()
            }
        },
        sheetState = sheetState,
        containerColor = StudioSlateDark,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Export Studio MP4", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Est. file size: ~${StudioFormatUtils.formatFileSize(estBytes)} · Offline Hardware",
                        style = MonoTimecodeStyle,
                        color = AiCyan,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AiCyan.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, AiCyan.copy(alpha = 0.4f)),
                ) {
                    Text(
                        text = "${resolution.badge} · ${fps.fps}fps",
                        style = MonoTimecodeStyle,
                        color = AiCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            when (exportState) {
                is ExportProgressState.Idle -> {
                    // Integrated CapCut-style AI Video Upscaling card right in Export!
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (aiEnabled) AiCyan.copy(alpha = 0.12f) else StudioSurfaceHighest,
                        border = BorderStroke(1.dp, if (aiEnabled) AiCyan else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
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
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = AiCyan)
                                    Column {
                                        Text("AI Ultra HD Video Upscaling", style = MaterialTheme.typography.titleSmall, color = Color.White)
                                        Text(
                                            text = if (aiEnabled) project.enhance.upscalePreset.description else "Enable local ML sharpening & denoising on export",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = aiEnabled,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            onSelectUpscalePreset(UpscalePreset.FAST_HD_1080)
                                            if (resolution.heightPx < 1080) resolution = ExportResolution.FHD_1080P
                                        } else {
                                            onSelectUpscalePreset(UpscalePreset.NONE)
                                        }
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = StudioObsidian, checkedTrackColor = AiCyan),
                                    modifier = Modifier.testTag("export_ai_upscale_switch"),
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                UpscalePreset.entries.forEach { preset ->
                                    val selected = project.enhance.upscalePreset == preset
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                onSelectUpscalePreset(preset)
                                                when (preset) {
                                                    UpscalePreset.FAST_HD_1080 -> resolution = ExportResolution.FHD_1080P
                                                    UpscalePreset.EDGE_QHD_1440 -> resolution = ExportResolution.QHD_1440P
                                                    UpscalePreset.ULTRA_4K_2160 -> resolution = ExportResolution.UHD_4K_2160
                                                    UpscalePreset.NONE -> Unit
                                                }
                                            },
                                        color = if (selected) AiCyan else StudioObsidian.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Text(
                                            text = preset.shortTag,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) StudioObsidian else Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        )
                                    }
                                }
                            }

                            if (aiEnabled) {
                                Text(
                                    text = "AI Shader Kernel: ${project.enhance.engineMode.title} (${project.enhance.engineMode.licenseTag})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AiCyan,
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    AiEngineMode.entries.forEach { engine ->
                                        val selected = project.enhance.engineMode == engine
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onSelectAiEngine(engine) }
                                                .testTag("export_engine_${engine.name.lowercase()}"),
                                            color = if (selected) AmberPlayhead else StudioObsidian.copy(alpha = 0.65f),
                                            shape = RoundedCornerShape(8.dp),
                                        ) {
                                            Text(
                                                text = engine.shortBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) StudioObsidian else Color.White,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // CapCut-style Resolution Ruler
                    Text("Resolution", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ExportResolution.entries.forEach { res ->
                            val selected = resolution == res
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { resolution = res }
                                    .testTag("export_res_${res.heightPx}"),
                                color = if (selected) AiCyan.copy(alpha = 0.20f) else StudioSurfaceHighest,
                                border = BorderStroke(1.dp, if (selected) AiCyan else MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = res.badge,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) AiCyan else Color.White,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }

                    // CapCut-style Frame Rate
                    Text("Frame Rate (FPS)", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ExportFps.entries.forEach { item ->
                            val selected = fps == item
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { fps = item },
                                color = if (selected) AmberPlayhead.copy(alpha = 0.20f) else StudioSurfaceHighest,
                                border = BorderStroke(1.dp, if (selected) AmberPlayhead else MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(
                                    text = "${item.label} fps",
                                    style = MonoTimecodeStyle,
                                    color = if (selected) AmberPlayhead else Color.White,
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    // Code Rate / Bitrate Quality
                    Text("Code Rate (Bitrate)", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ExportQuality.entries.forEach { item ->
                            val selected = quality == item
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { quality = item },
                                color = if (selected) PrismIndigo.copy(alpha = 0.22f) else StudioSurfaceHighest,
                                border = BorderStroke(1.dp, if (selected) PrismIndigo else MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) PrismIndigo else Color.White,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    // Codec Choice (H.264 vs H.265 HEVC)
                    Text("Format Codec", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ExportCodec.entries.forEach { item ->
                            val selected = codec == item
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { codec = item },
                                color = if (selected) AiCyan.copy(alpha = 0.16f) else StudioSurfaceHighest,
                                border = BorderStroke(1.dp, if (selected) AiCyan else MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(item.label, style = MaterialTheme.typography.labelLarge, color = if (selected) AiCyan else Color.White)
                                    Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { onStartExport(resolution, fps, quality, codec) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AiCyan,
                            contentColor = StudioObsidian,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("start_export_btn"),
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export ${resolution.label} (${fps.fps}fps)", fontWeight = FontWeight.Bold)
                    }
                }

                is ExportProgressState.Exporting -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = StudioSurfaceHighest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(exportState.stageLabel, style = MaterialTheme.typography.titleSmall)
                                Text("${exportState.progressPercent}%", style = MonoTimecodeStyle, color = AiCyan)
                            }
                            LinearProgressIndicator(
                                progress = { exportState.progressPercent / 100f },
                                color = AiCyan,
                                trackColor = StudioObsidian,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onCancelExport,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        border = BorderStroke(1.dp, CoralCut),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralCut),
                    ) {
                        Text("Cancel Export")
                    }
                }

                is ExportProgressState.Success -> {
                    val rec = exportState.record
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AiCyan.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, AiCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AiCyan)
                                Text("Exported to Device Gallery!", style = MaterialTheme.typography.titleMedium, color = AiCyan)
                            }
                            Text(
                                text = "${rec.resolutionLabel} · ${rec.fps}fps · ${StudioFormatUtils.formatFileSize(rec.fileSizeBytes)}",
                                style = MonoTimecodeStyle,
                            )
                            Text(
                                text = "Saved at: ${rec.filePath}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(Uri.parse(rec.outputUriString), "video/mp4")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Play Video")
                        }
                        OutlinedButton(
                            onClick = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "video/mp4"
                                    putExtra(Intent.EXTRA_STREAM, Uri.parse(rec.outputUriString))
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(share, "Share Exported Video"))
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("Done")
                    }
                }

                is ExportProgressState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CoralCut.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CoralCut),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = CoralCut)
                            Text(exportState.message, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        }
                    }
                    Button(
                        onClick = { onStartExport(resolution, fps, quality, codec) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("Retry Export")
                    }
                }
            }
        }
    }
}
