package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AiEngineMode
import com.example.data.model.CutoutMode
import com.example.data.model.EnhanceSettings
import com.example.data.model.UpscalePreset
import com.example.ui.components.BeforeAfterSplitViewer
import com.example.ui.components.OfflineBadgePill
import com.example.ui.theme.AiCyan
import com.example.ui.theme.AmberPlayhead
import com.example.ui.theme.CoralCut
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.PrismIndigo
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSlateDark
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import com.example.viewmodel.StandaloneUpscaleState

@Composable
fun AiUpscalerScreen(
    state: StandaloneUpscaleState,
    onPickImage: (Uri) -> Unit,
    onLoadDemoFrame: () -> Unit,
    onUpdateSettings: ((EnhanceSettings) -> EnhanceSettings) -> Unit,
    onSaveUpscaledImage: () -> Unit,
    onLoadLiteRtModel: (Uri) -> Unit,
    onClearLiteRtModel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var pickerHint by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onPickImage(uri)
    }

    val tflitePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val fileName = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { c ->
                        if (c.moveToFirst()) {
                            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) c.getString(idx) else null
                        } else null
                    }
            }.getOrNull() ?: uri.lastPathSegment.orEmpty()

            if (fileName.endsWith(".tflite", ignoreCase = true) || fileName.isBlank()) {
                pickerHint = null
                onLoadLiteRtModel(uri)
            } else {
                pickerHint = "Please select an open-source .tflite super-resolution weights file."
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        val isWide = maxWidth >= 720.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                UpscalePreviewStage(
                    state = state,
                    onPickImage = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onLoadDemoFrame = onLoadDemoFrame,
                    modifier = Modifier
                        .weight(1.2f)
                        .fillMaxHeight(),
                )
                UpscaleControlsPane(
                    state = state,
                    pickerHint = pickerHint,
                    onPickImage = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onLoadDemoFrame = onLoadDemoFrame,
                    onUpdateSettings = onUpdateSettings,
                    onSaveUpscaledImage = onSaveUpscaledImage,
                    onPickLiteRtModel = { tflitePicker.launch(arrayOf("*/*")) },
                    onClearLiteRtModel = onClearLiteRtModel,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                UpscalePreviewStage(
                    state = state,
                    onPickImage = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onLoadDemoFrame = onLoadDemoFrame,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp),
                )
                UpscaleControlsPane(
                    state = state,
                    pickerHint = pickerHint,
                    onPickImage = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onLoadDemoFrame = onLoadDemoFrame,
                    onUpdateSettings = onUpdateSettings,
                    onSaveUpscaledImage = onSaveUpscaledImage,
                    onPickLiteRtModel = { tflitePicker.launch(arrayOf("*/*")) },
                    onClearLiteRtModel = onClearLiteRtModel,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun UpscalePreviewStage(
    state: StandaloneUpscaleState,
    onPickImage: () -> Unit,
    onLoadDemoFrame: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = StudioSlateDark,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (state.originalBitmap != null && state.upscaledBitmap != null) {
                BeforeAfterSplitViewer(
                    originalBitmap = state.originalBitmap,
                    upscaledBitmap = state.upscaledBitmap,
                    telemetry = state.telemetry,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = AiCyan,
                        modifier = Modifier.size(44.dp),
                    )
                    Text("Local AI Frame & Photo Upscaler", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Run offline QuickSR, SPAN, Anime4K, ESRGAN Dual-Pass, ML Kit Cutout, or custom .tflite LiteRT GPU weights.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onPickImage,
                            colors = ButtonDefaults.buttonColors(containerColor = AiCyan, contentColor = StudioObsidian),
                            modifier = Modifier.testTag("upscaler_pick_image_btn"),
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pick Photo")
                        }
                        OutlinedButton(
                            onClick = onLoadDemoFrame,
                            modifier = Modifier.testTag("upscaler_demo_frame_btn"),
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("480p Frame")
                        }
                    }
                }
            }

            if (state.isProcessing) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StudioObsidian.copy(alpha = 0.85f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = AiCyan, strokeWidth = 2.dp)
                        Text("Processing Local ML Kernel…", color = AiCyan, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun UpscaleControlsPane(
    state: StandaloneUpscaleState,
    pickerHint: String?,
    onPickImage: () -> Unit,
    onLoadDemoFrame: () -> Unit,
    onUpdateSettings: ((EnhanceSettings) -> EnhanceSettings) -> Unit,
    onSaveUpscaledImage: () -> Unit,
    onPickLiteRtModel: () -> Unit,
    onClearLiteRtModel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = StudioSurfaceElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OfflineBadgePill("LOCAL ML · ZERO CLOUD")
                if (state.telemetry != null) {
                    Text(
                        text = "${state.telemetry.sourceWidth}×${state.telemetry.sourceHeight} → ${state.telemetry.upscaledWidth}×${state.telemetry.upscaledHeight}",
                        style = MonoTimecodeStyle,
                        color = AmberPlayhead,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onPickImage, modifier = Modifier.weight(1f)) {
                    Text("Change Photo")
                }
                OutlinedButton(onClick = onLoadDemoFrame, modifier = Modifier.weight(1f)) {
                    Text("Load 480p Frame")
                }
            }

            Text("Open-Source AI Engine", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AiEngineMode.entries.forEach { engine ->
                    val selected = state.settings.engineMode == engine
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onUpdateSettings { it.copy(engineMode = engine) } }
                            .testTag("standalone_engine_${engine.name.lowercase()}"),
                        color = if (selected) AiCyan.copy(alpha = 0.2f) else StudioSurfaceHighest,
                        border = BorderStroke(1.dp, if (selected) AiCyan else MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)) {
                            Text(
                                text = engine.shortBadge,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) AiCyan else Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = engine.licenseTag,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Text(
                text = state.settings.engineMode.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text("Target Resolution Scale", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                UpscalePreset.entries.filter { it != UpscalePreset.NONE }.forEach { preset ->
                    val selected = state.settings.upscalePreset == preset
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onUpdateSettings {
                                    it.copy(
                                        upscalePreset = preset,
                                        sharpness = preset.defaultSharpness,
                                        denoise = preset.defaultDenoise,
                                        clarity = preset.defaultClarity,
                                    )
                                }
                            },
                        color = if (selected) AiCyan.copy(alpha = 0.16f) else StudioSurfaceHighest,
                        border = BorderStroke(1.dp, if (selected) AiCyan else MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                            Text(preset.shortTag, style = MonoTimecodeStyle, color = AiCyan)
                            Text(preset.title, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // ML Kit Neural Selfie Segmentation / Cutout
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.PersonSearch, contentDescription = null, tint = PrismIndigo, modifier = Modifier.size(18.dp))
                Text("ML Kit Neural Cutout", style = MaterialTheme.typography.titleSmall)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CutoutMode.entries.forEach { cutout ->
                    val selected = state.settings.cutoutMode == cutout
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onUpdateSettings { it.copy(cutoutMode = cutout) } }
                            .testTag("standalone_cutout_${cutout.name.lowercase()}"),
                        color = if (selected) PrismIndigo.copy(alpha = 0.22f) else StudioSurfaceHighest,
                        border = BorderStroke(1.dp, if (selected) PrismIndigo else MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = cutout.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) PrismIndigo else Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            // Optional LiteRT Custom .tflite Model Loader
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StudioSurfaceHighest,
                border = BorderStroke(
                    1.dp,
                    if (state.liteRtInfo != null) AmberPlayhead.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
                ),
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
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Memory, contentDescription = null, tint = AmberPlayhead, modifier = Modifier.size(18.dp))
                            Column {
                                Text("Custom LiteRT .tflite SR Model", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = state.liteRtInfo?.let {
                                        "${it.fileName} · ${it.acceleratorLabel} (${it.inputWidth}→${it.outputWidth}px)"
                                    } ?: "Import QuickSRNet / ESRGAN .tflite weights offline",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (state.liteRtInfo != null) AmberPlayhead else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (state.liteRtInfo != null) {
                            IconButton(
                                onClick = onClearLiteRtModel,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Unload LiteRT model", tint = CoralCut)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onPickLiteRtModel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("load_tflite_model_btn"),
                    ) {
                        Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.liteRtInfo == null) "Load .tflite Weights (GPU/CPU)" else "Switch .tflite Weights")
                    }
                }
            }

            if (pickerHint != null) {
                Text(
                    text = pickerHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = CoralCut,
                )
            }

            EnhanceSliderRow(
                label = "Edge-Directed Sharpness",
                value = state.settings.sharpness,
                accentColor = AiCyan,
                onValueChange = { v -> onUpdateSettings { it.copy(sharpness = v) } },
            )
            EnhanceSliderRow(
                label = "Artifact Deblocking / Denoise",
                value = state.settings.denoise,
                accentColor = PrismIndigo,
                onValueChange = { v -> onUpdateSettings { it.copy(denoise = v) } },
            )
            EnhanceSliderRow(
                label = "Adaptive Micro-Clarity",
                value = state.settings.clarity,
                accentColor = AmberPlayhead,
                onValueChange = { v -> onUpdateSettings { it.copy(clarity = v) } },
            )

            if (state.savedBanner != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AiCyan.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = state.savedBanner,
                        style = MaterialTheme.typography.bodySmall,
                        color = AiCyan,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Button(
                onClick = onSaveUpscaledImage,
                enabled = state.upscaledBitmap != null && !state.isProcessing,
                colors = ButtonDefaults.buttonColors(containerColor = AiCyan, contentColor = StudioObsidian),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_upscaled_image_btn"),
            ) {
                Icon(Icons.Rounded.SaveAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Save HD Frame to Gallery", fontWeight = FontWeight.Bold)
            }
        }
    }
}
