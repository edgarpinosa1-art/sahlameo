package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.screens.AiUpscalerScreen
import com.example.ui.screens.ExportBottomSheet
import com.example.ui.screens.ExportsVaultScreen
import com.example.ui.screens.OpenEngineScreen
import com.example.ui.screens.StudioHomeScreen
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.theme.AiCyan
import com.example.ui.theme.LumenCutTheme
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSlateDark
import com.example.viewmodel.LumenCutViewModel
import com.example.viewmodel.MainNavTab
import kotlinx.serialization.Serializable

@Serializable
object HomeRoute

@Serializable
data class EditorRoute(val projectId: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LumenCutTheme(darkTheme = true) {
                LumenCutApp()
            }
        }
    }
}

@Composable
fun LumenCutApp(viewModel: LumenCutViewModel = viewModel()) {
    val navController = rememberNavController()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val exports by viewModel.exports.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val selectedClipIndex by viewModel.selectedClipIndex.collectAsStateWithLifecycle()
    val activeToolTab by viewModel.activeToolTab.collectAsStateWithLifecycle()
    val playheadMs by viewModel.playheadMs.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val clipThumbnails by viewModel.clipThumbnails.collectAsStateWithLifecycle()
    val compareState by viewModel.compareState.collectAsStateWithLifecycle()
    val standaloneUpscale by viewModel.standaloneUpscale.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val isBusyImporting by viewModel.isBusyImporting.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val waveformAnalysis by viewModel.waveformAnalysis.collectAsStateWithLifecycle()
    val isRecordingVoiceover by viewModel.isRecordingVoiceover.collectAsStateWithLifecycle()
    val recordingLevel by viewModel.recordingLevel.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    NavHost(
        navController = navController,
        startDestination = HomeRoute,
        modifier = Modifier.fillMaxSize(),
    ) {
        composable<HomeRoute> {
            MainAdaptiveShell(
                snackbarHostState = snackbarHostState,
                content = { selectedTab, contentModifier ->
                    when (selectedTab) {
                        MainNavTab.STUDIO -> StudioHomeScreen(
                            projects = projects,
                            isBusyImporting = isBusyImporting,
                            onImportVideo = { uri ->
                                viewModel.createProjectFromVideo(uri) { id ->
                                    navController.navigate(EditorRoute(id))
                                }
                            },
                            onCreateDemoProject = {
                                viewModel.createDemoProject { id ->
                                    navController.navigate(EditorRoute(id))
                                }
                            },
                            onOpenProject = { id ->
                                viewModel.openProject(id) { openedId ->
                                    navController.navigate(EditorRoute(openedId))
                                }
                            },
                            onDeleteProject = viewModel::deleteProject,
                            modifier = contentModifier,
                        )
                        MainNavTab.UPSCALER -> AiUpscalerScreen(
                            state = standaloneUpscale,
                            onPickImage = viewModel::loadStandaloneImage,
                            onLoadDemoFrame = viewModel::loadDemoFrameForStandalone,
                            onUpdateSettings = viewModel::updateStandaloneSettings,
                            onSaveUpscaledImage = viewModel::saveStandaloneUpscaledImage,
                            onLoadLiteRtModel = viewModel::loadCustomLiteRtModel,
                            onClearLiteRtModel = viewModel::clearCustomLiteRtModel,
                            modifier = contentModifier,
                        )
                        MainNavTab.EXPORTS -> ExportsVaultScreen(
                            exports = exports,
                            onDeleteExport = viewModel::deleteExportRecord,
                            modifier = contentModifier,
                        )
                        MainNavTab.ENGINE -> OpenEngineScreen(
                            modifier = contentModifier,
                        )
                    }
                },
            )
        }

        composable<EditorRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<EditorRoute>()
            LaunchedEffect(route.projectId) {
                if (activeProject?.id != route.projectId) {
                    viewModel.openProject(route.projectId) {}
                }
            }

            val project = activeProject
            if (project != null) {
                Box(modifier = Modifier.fillMaxSize()) {
                    VideoEditorScreen(
                        project = project,
                        selectedClipIndex = selectedClipIndex,
                        activeToolTab = activeToolTab,
                        playheadMs = playheadMs,
                        isPlaying = isPlaying,
                        canUndo = canUndo,
                        canRedo = canRedo,
                        clipThumbnails = clipThumbnails,
                        compareState = compareState,
                        waveformAnalysis = waveformAnalysis,
                        isRecordingVoiceover = isRecordingVoiceover,
                        recordingLevel = recordingLevel,
                        onBack = {
                            viewModel.closeActiveEditor()
                            navController.popBackStack()
                        },
                        onRenameProject = viewModel::renameActiveProject,
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onSelectToolTab = viewModel::selectToolTab,
                        onSelectClip = viewModel::selectClipIndex,
                        onPlayheadChange = viewModel::setPlayheadMs,
                        onPlayPauseToggle = { viewModel.setIsPlaying(!isPlaying) },
                        onPlaybackStateChanged = viewModel::setIsPlaying,
                        onAppendClip = viewModel::appendClipToProject,
                        onSplitClip = viewModel::splitSelectedClipAtPlayhead,
                        onFreezeFrame = viewModel::freezeCurrentFrameIntoTimeline,
                        onTrimClip = viewModel::updateSelectedClipTrim,
                        onFlipH = viewModel::toggleSelectedClipFlipHorizontal,
                        onFlipV = viewModel::toggleSelectedClipFlipVertical,
                        onRotate90 = viewModel::rotateSelectedClip90,
                        onZoomChange = viewModel::updateSelectedClipZoom,
                        onDuplicateClip = viewModel::duplicateSelectedClip,
                        onMoveClip = viewModel::moveSelectedClip,
                        onDeleteClip = viewModel::deleteSelectedClip,
                        onSelectTransition = viewModel::updateSelectedClipTransition,
                        onSelectKeyframeMotion = viewModel::updateSelectedClipKeyframe,
                        onSelectVisualFx = viewModel::selectVisualFx,
                        onSpeedChange = viewModel::updateSelectedClipSpeed,
                        onSpeedCurveChange = viewModel::updateSelectedClipSpeedCurve,
                        onVolumeChange = viewModel::updateSelectedClipVolume,
                        onClipAudioFadesChange = viewModel::updateSelectedClipAudioFades,
                        onSelectVoiceFx = viewModel::selectSelectedClipVoiceFx,
                        onAttachBgm = viewModel::attachBgmTrack,
                        onBgmVolumeChange = viewModel::updateBgmVolume,
                        onBgmFadesAndDuckChange = viewModel::updateBgmFadesAndDucking,
                        onToggleBgmLoop = viewModel::toggleBgmLoop,
                        onRemoveBgm = viewModel::removeBgmTrack,
                        onStartVoiceover = viewModel::startVoiceoverRecording,
                        onStopVoiceover = viewModel::stopVoiceoverRecording,
                        onMicPermissionDenied = viewModel::notifyMicPermissionDenied,
                        onVoiceoverVolumeChange = viewModel::updateVoiceoverVolume,
                        onRemoveVoiceover = viewModel::removeVoiceover,
                        onAddBeatMarker = viewModel::addBeatMarkerAtPlayhead,
                        onAutoDetectBeats = viewModel::autoDetectBeatsIntoTimeline,
                        onClearBeatMarkers = viewModel::clearBeatMarkers,
                        onSelectUpscalePreset = viewModel::selectUpscalePreset,
                        onSelectAiEngine = viewModel::selectAiEngine,
                        onSelectCutoutMode = viewModel::selectCutoutMode,
                        onAutoEnhance = viewModel::runAutoSmartEnhance,
                        onUpdateEnhance = viewModel::updateEnhanceSettings,
                        onSelectColorGrade = viewModel::selectColorGrade,
                        onAddTextOverlay = viewModel::addTextOverlay,
                        onRemoveTextOverlay = viewModel::removeTextOverlay,
                        onAddEmojiSticker = viewModel::addEmojiSticker,
                        onAddPhotoSticker = viewModel::addPhotoSticker,
                        onRemoveSticker = viewModel::removeSticker,
                        onSelectRatio = viewModel::setAspectRatio,
                        onSelectCanvasBg = viewModel::selectCanvasBackground,
                        onToggleAiCompare = viewModel::toggleAiCompareMode,
                        onSaveAiSnapshot = viewModel::saveCurrentFrameSnapshotToGallery,
                        onOpenExportSheet = {
                            viewModel.setIsPlaying(false)
                            viewModel.resetExportState()
                            showExportSheet = true
                        },
                    )

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(top = 56.dp),
                    )
                }

                if (showExportSheet) {
                    ExportBottomSheet(
                        project = project,
                        exportState = exportState,
                        onSelectUpscalePreset = viewModel::selectUpscalePreset,
                        onSelectAiEngine = viewModel::selectAiEngine,
                        onStartExport = viewModel::startVideoExport,
                        onCancelExport = viewModel::cancelVideoExport,
                        onDismiss = {
                            viewModel.resetExportState()
                            showExportSheet = false
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainAdaptiveShell(
    snackbarHostState: SnackbarHostState,
    content: @Composable (MainNavTab, Modifier) -> Unit,
) {
    var selectedTab by rememberSaveable { mutableStateOf(MainNavTab.STUDIO) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = StudioObsidian,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = StudioObsidian,
                        titleContentColor = Color.White,
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = AiCyan,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "LumenCut",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = StudioSlateDark,
                    ) {
                        MainNavTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = AiCyan,
                                    selectedTextColor = AiCyan,
                                    indicatorColor = AiCyan.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            if (useRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    NavigationRail(
                        containerColor = StudioSlateDark,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(Modifier.height(12.dp))
                        MainNavTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = AiCyan,
                                    selectedTextColor = AiCyan,
                                    indicatorColor = AiCyan.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}"),
                            )
                        }
                    }
                    content(selectedTab, Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                content(selectedTab, Modifier.fillMaxSize().padding(innerPadding))
            }
        }
    }
}

private fun tabIcon(tab: MainNavTab, selected: Boolean) = when (tab) {
    MainNavTab.STUDIO -> if (selected) Icons.Rounded.MovieCreation else Icons.Outlined.MovieCreation
    MainNavTab.UPSCALER -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
    MainNavTab.EXPORTS -> if (selected) Icons.Rounded.Folder else Icons.Outlined.Folder
    MainNavTab.ENGINE -> if (selected) Icons.Rounded.Memory else Icons.Outlined.Memory
}
