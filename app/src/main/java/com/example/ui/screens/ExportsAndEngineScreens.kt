package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.data.model.ExportRecord
import com.example.ui.components.OfflineBadgePill
import com.example.ui.components.StudioFormatUtils
import com.example.ui.theme.AiCyan
import com.example.ui.theme.AmberPlayhead
import com.example.ui.theme.CoralCut
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.PrismIndigo
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ExportsVaultScreen(
    exports: List<ExportRecord>,
    onDeleteExport: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    if (exports.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = AiCyan,
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text("No Exported Videos Yet", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Your rendered 720p, 1080p, 2K, and 4K MP4 videos saved to Movies/LumenCut will appear here for instant offline playback and sharing.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "Device Exports (${exports.size})",
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            items(exports, key = { it.id }) { record ->
                val dateStr = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(record.createdAtMs))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = StudioSurfaceElevated),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AiCyan.copy(alpha = 0.14f),
                            modifier = Modifier.size(52.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Movie,
                                contentDescription = null,
                                tint = AiCyan,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(record.projectTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${record.resolutionLabel} · ${record.fps}fps · ${StudioFormatUtils.formatFileSize(record.fileSizeBytes)}",
                                style = MonoTimecodeStyle,
                                color = AiCyan,
                            )
                            Text(
                                text = "${record.upscaleTag} · $dateStr · ${record.filePath}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(Uri.parse(record.outputUriString), "video/mp4")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play exported video", tint = AiCyan)
                        }
                        IconButton(
                            onClick = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "video/mp4"
                                    putExtra(Intent.EXTRA_STREAM, Uri.parse(record.outputUriString))
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(share, "Share Video"))
                                }
                            },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share exported video", tint = AmberPlayhead)
                        }
                        IconButton(
                            onClick = { onDeleteExport(record.id) },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove record", tint = CoralCut)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OpenEngineScreen(modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        val density = LocalDensity.current
        val viewportWidth = maxWidth
        val viewportHeight = maxHeight
        val widthClass = when {
            viewportWidth >= 840.dp -> "Expanded (Tablet / Desktop)"
            viewportWidth >= 600.dp -> "Medium (Foldable / Small Tablet)"
            else -> "Compact (Phone)"
        }
        val heightClass = when {
            viewportHeight >= 900.dp -> "Expanded Height"
            viewportHeight >= 480.dp -> "Medium Height"
            else -> "Compact Landscape"
        }

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Open-Source Local Engine", style = MaterialTheme.typography.headlineSmall)
                OfflineBadgePill("NO SUBSCRIPTION · GPL/APACHE")
            }

            EngineSpecCard(
                icon = Icons.Rounded.Memory,
                title = "Open-Source On-Device AI & Shader Pipeline",
                accent = AiCyan,
                bullets = listOf(
                    "4 Real-Time GLSL/DSP Super-Resolution Kernels: QuickSR Edge (BSD), SPAN Tensor Anti-Ringing (Apache 2.0), Anime4K Gradient Push (MIT), & ESRGAN Dual-Pass.",
                    "Visual FX & Blurred Canvas Shaders: Glitch RGB, VHS Retro, Dreamy Glow, 35mm Film Grain, plus 9:16 / 1:1 / 4:5 blurred video backdrops.",
                    "ML Kit Bundled Selfie Segmentation: Real neural foreground mask baked live & into full exported MP4 video (Bokeh, Studio Matte, Chroma Green).",
                    "CapCut-Style Motion, Stickers & Freeze Frame: Clip transitions, Ken Burns pan/zoom, velocity curves, animated captions, Photo PiP & emoji stickers, plus 2.5s Freeze Hold synthesis.",
                    "Pro Offline Audio Studio: Sonic pitch Voice FX (Deep Bass, Chipmunk, Hall Echo, Vintage Radio), PCM fades & BGM auto-ducking, offline Mic Voiceover recorder, and MediaCodec waveform beat markers.",
                    "LiteRT 2.3.0 & Hardware H.264 / H.265 MediaCodec renders directly to Movies/LumenCut at up to 4K 2160p @ 60fps.",
                ),
            )

            EngineSpecCard(
                icon = Icons.Rounded.Devices,
                title = "Adaptive Multi-Resolution Display Support",
                accent = AmberPlayhead,
                bullets = listOf(
                    "Active Viewport: ${viewportWidth.value.toInt()}dp × ${viewportHeight.value.toInt()}dp (${density.density}x density)",
                    "Width Class: $widthClass",
                    "Height Class: $heightClass",
                    "Dynamic Layouts: Auto-switches between single-hand phone dock, split-pane foldable/tablet studio, and NavigationRail.",
                ),
            )

            EngineSpecCard(
                icon = Icons.Rounded.VerifiedUser,
                title = "100% Offline Privacy & Zero Paywalls",
                accent = PrismIndigo,
                bullets = listOf(
                    "Zero INTERNET permission declared — your videos never leave your device.",
                    "Zero-permission Android Photo Picker & MediaStore API.",
                    "Local Room SQLite database keeps all timeline drafts offline across restarts.",
                    "No watermarks, no subscriptions, no cloud queues.",
                ),
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StudioSurfaceHighest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, tint = AiCyan)
                    Text(
                        text = "Built with Jetpack Compose M3, AndroidX Media3 Transformer, OpenGL ES 2.0 Shaders, LiteRT 2.3, ML Kit Selfie Segmentation, and Room.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun EngineSpecCard(
    icon: ImageVector,
    title: String,
    accent: Color,
    bullets: List<String>,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudioSurfaceElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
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
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = accent)
            }
            bullets.forEach { line ->
                Text(
                    text = "• $line",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
