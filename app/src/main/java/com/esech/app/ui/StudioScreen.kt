package com.esech.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CropPortrait
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.esech.app.engine.SubtitleCodec
import com.esech.app.model.CaptionCue
import com.esech.app.model.SafeZoneMode
import com.esech.app.ui.components.ExportBottomSheet
import com.esech.app.ui.components.PerCharacterStylePanel
import com.esech.app.ui.components.PresetsPanel
import com.esech.app.ui.components.TimingSyncPanel
import com.esech.app.ui.components.TranscriptPanel
import com.esech.app.ui.components.VideoStagePreview
import com.esech.app.ui.components.WhisperEnginePanel
import com.esech.app.ui.theme.AmberContainer
import com.esech.app.ui.theme.AmberGold
import com.esech.app.ui.theme.ObsidianCard
import com.esech.app.ui.theme.ObsidianElevated
import com.esech.app.ui.theme.ObsidianOutline
import com.esech.app.ui.theme.ObsidianSurface
import com.esech.app.ui.theme.ObsidianVoid
import com.esech.app.ui.theme.StudioIvory
import com.esech.app.ui.theme.StudioMist
import com.esech.app.ui.theme.StudioMuted
import com.esech.app.viewmodel.StudioTab
import com.esech.app.viewmodel.StudioUiState
import com.esech.app.viewmodel.StudioViewModel

@Composable
fun StudioScreen(
    viewModel: StudioViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    // Zero-permission Android Photo Picker for 9:16 / 16:9 MP4 videos
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.onVideoImported(uri)
    }

    // SAF Document Pickers for .SRT/.VTT, .TTF/.OTF fonts, and GGML .bin Whisper models
    val srtImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importSubtitlesFromUri(uri)
    }

    val fontImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importCustomFontFromUri(uri)
    }

    val whisperModelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importWhisperModelFromUri(uri)
    }

    val srtExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip"),
    ) { uri ->
        if (uri != null) viewModel.exportSrtToUri(uri)
    }

    val launchVideoPicker = {
        videoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
        )
    }

    Scaffold(
        containerColor = ObsidianVoid,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding(),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = ObsidianCard,
                    contentColor = StudioIvory,
                    actionColor = AmberGold,
                )
            }
        },
        topBar = {
            StudioTopBar(
                uiState = uiState,
                onToggleAspect = viewModel::toggleAspectMode,
                onCycleSafeZone = viewModel::cycleSafeZoneMode,
                onImportVideo = launchVideoPicker,
                onOpenExport = viewModel::openExportSheet,
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val isWideScreen = maxWidth >= 720.dp

            if (isWideScreen) {
                // Canonical Tablet / Foldable Split-Pane Studio Layout
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.1f)
                            .fillMaxHeight(),
                    ) {
                        VideoStagePreview(
                            uiState = uiState,
                            renderer = viewModel.captionRenderer,
                            onImportVideoClick = launchVideoPicker,
                            onPlayerPositionUpdate = viewModel::onPlaybackPositionFromPlayer,
                            onPlayerIsPlayingChanged = viewModel::onPlayerIsPlayingChanged,
                            onStageTapTogglePlay = viewModel::togglePlayPause,
                            modifier = Modifier.weight(1f),
                        )
                        StudioTransportBar(
                            uiState = uiState,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onToggleMute = viewModel::toggleMute,
                            onSeekTo = viewModel::seekTo,
                        )
                    }
                    StudioControlDock(
                        uiState = uiState,
                        viewModel = viewModel,
                        isWideScreen = true,
                        onImportSrt = { srtImportLauncher.launch(arrayOf("*/*")) },
                        onImportFont = { fontImportLauncher.launch(arrayOf("*/*")) },
                        onImportWhisperModel = { whisperModelLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier
                            .width(380.dp)
                            .fillMaxHeight(),
                    )
                }
            } else {
                // Mobile-First One-Handed Portrait Studio Layout
                Column(modifier = Modifier.fillMaxSize()) {
                    val stageWeight = if (uiState.isSheetExpanded) 0.34f else 0.50f
                    val dockWeight = if (uiState.isSheetExpanded) 0.66f else 0.50f

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(stageWeight),
                    ) {
                        VideoStagePreview(
                            uiState = uiState,
                            renderer = viewModel.captionRenderer,
                            onImportVideoClick = launchVideoPicker,
                            onPlayerPositionUpdate = viewModel::onPlaybackPositionFromPlayer,
                            onPlayerIsPlayingChanged = viewModel::onPlayerIsPlayingChanged,
                            onStageTapTogglePlay = viewModel::togglePlayPause,
                            modifier = Modifier.weight(1f),
                        )
                        StudioTransportBar(
                            uiState = uiState,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onToggleMute = viewModel::toggleMute,
                            onSeekTo = viewModel::seekTo,
                        )
                    }

                    StudioControlDock(
                        uiState = uiState,
                        viewModel = viewModel,
                        isWideScreen = false,
                        onImportSrt = { srtImportLauncher.launch(arrayOf("*/*")) },
                        onImportFont = { fontImportLauncher.launch(arrayOf("*/*")) },
                        onImportWhisperModel = { whisperModelLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(dockWeight),
                    )
                }
            }
        }
    }

    if (uiState.showExportSheet) {
        ExportBottomSheet(
            uiState = uiState,
            onDismiss = viewModel::closeExportSheet,
            onStartMp4Export = viewModel::startMp4Export,
            onCancelExport = viewModel::cancelMp4Export,
            onExportSrt = {
                srtExportLauncher.launch("esech_captions.srt")
            },
        )
    }
}

@Composable
private fun StudioTopBar(
    uiState: StudioUiState,
    onToggleAspect: () -> Unit,
    onCycleSafeZone: () -> Unit,
    onImportVideo: () -> Unit,
    onOpenExport: () -> Unit,
) {
    Surface(
        color = ObsidianVoid,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Strict "esech" brand mark
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(AmberGold),
                )
                Text(
                    text = "esech",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp,
                    ),
                    color = StudioIvory,
                    modifier = Modifier.testTag("brand_title"),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Aspect ratio switch (9:16 / 16:9)
                Surface(
                    onClick = onToggleAspect,
                    shape = RoundedCornerShape(9.dp),
                    color = ObsidianElevated,
                    border = BorderStroke(1.dp, ObsidianOutline),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("aspect_ratio_toggle"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CropPortrait,
                            contentDescription = "Toggle aspect ratio",
                            tint = StudioMist,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = uiState.aspectMode.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = StudioIvory,
                        )
                    }
                }

                // Reels / Shorts Safe-Zone Toggle
                val safeActive = uiState.safeZoneMode != SafeZoneMode.NONE
                Surface(
                    onClick = onCycleSafeZone,
                    shape = RoundedCornerShape(9.dp),
                    color = if (safeActive) AmberContainer else ObsidianElevated,
                    border = BorderStroke(1.dp, if (safeActive) AmberGold else ObsidianOutline),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("safe_zone_toggle_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridOn,
                            contentDescription = "Toggle Reels and Shorts safe zone",
                            tint = if (safeActive) AmberGold else StudioMist,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (safeActive) uiState.safeZoneMode.label else "Safe",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (safeActive) AmberGold else StudioMist,
                        )
                    }
                }

                // Import Video Quick Icon Button
                IconButton(
                    onClick = onImportVideo,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianElevated)
                        .testTag("topbar_import_video_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = "Import video from device",
                        tint = StudioIvory,
                        modifier = Modifier.size(19.dp),
                    )
                }

                // Amber Export Studio Button
                Button(
                    onClick = onOpenExport,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGold,
                        contentColor = ObsidianVoid,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("topbar_export_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Export",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioTransportBar(
    uiState: StudioUiState,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onSeekTo: (Long) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("play_pause_button"),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(AmberGold),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                        tint = ObsidianVoid,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                val safeDur = uiState.durationMs.coerceAtLeast(1L)
                val progress = (uiState.currentPositionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)

                Slider(
                    value = progress,
                    onValueChange = { fraction -> onSeekTo((fraction * safeDur).toLong()) },
                    colors = SliderDefaults.colors(
                        thumbColor = AmberGold,
                        activeTrackColor = AmberGold,
                        inactiveTrackColor = ObsidianOutline,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .testTag("timeline_scrubber"),
                )

                // Mini cue blocks track under the scrubber for instant visual rhythm
                CueTimelineTrack(
                    cues = uiState.cues,
                    durationMs = safeDur,
                    selectedCueId = uiState.selectedCue?.id,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .padding(horizontal = 6.dp),
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = SubtitleCodec.formatCompactTimecode(uiState.currentPositionMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioIvory,
                )
                Text(
                    text = SubtitleCodec.formatCompactTimecode(uiState.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioMuted,
                )
            }

            IconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("mute_toggle_button"),
            ) {
                Icon(
                    imageVector = if (uiState.isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    contentDescription = if (uiState.isMuted) "Unmute video" else "Mute video",
                    tint = if (uiState.isMuted) StudioMuted else StudioMist,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun CueTimelineTrack(
    cues: List<CaptionCue>,
    durationMs: Long,
    selectedCueId: String?,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val dur = durationMs.coerceAtLeast(1L).toFloat()
        drawRoundRect(
            color = Color(0xFF1A202D),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(h / 2f, h / 2f),
        )
        cues.forEach { cue ->
            val startX = (cue.startMs / dur).coerceIn(0f, 1f) * w
            val endX = (cue.endMs / dur).coerceIn(0f, 1f) * w
            val barW = (endX - startX).coerceAtLeast(3f)
            val isSelected = cue.id == selectedCueId
            drawRoundRect(
                color = if (isSelected) AmberGold else AmberGold.copy(alpha = 0.42f),
                topLeft = Offset(startX, 0f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(h / 2f, h / 2f),
            )
        }
    }
}

@Composable
private fun StudioControlDock(
    uiState: StudioUiState,
    viewModel: StudioViewModel,
    isWideScreen: Boolean,
    onImportSrt: () -> Unit,
    onImportFont: () -> Unit,
    onImportWhisperModel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = ObsidianSurface,
        shape = if (isWideScreen) RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp) else RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        border = BorderStroke(1.dp, ObsidianOutline),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!isWideScreen) Modifier.navigationBarsPadding() else Modifier),
        ) {
            // One-Handed Tab Strip + Expand/Collapse Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    StudioTab.entries.forEach { tab ->
                        val selected = uiState.activeTab == tab
                        DockTabChip(
                            tab = tab,
                            selected = selected,
                            onClick = { viewModel.selectTab(tab) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_tab_${tab.name.lowercase()}"),
                        )
                    }
                }
                if (!isWideScreen) {
                    IconButton(
                        onClick = viewModel::toggleSheetExpanded,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("toggle_dock_height_button"),
                    ) {
                        Icon(
                            imageVector = if (uiState.isSheetExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = "Resize studio controls",
                            tint = StudioMist,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            HorizontalDivider(color = ObsidianOutline.copy(alpha = 0.7f), thickness = 1.dp)

            // Active Studio Panel Content
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                when (uiState.activeTab) {
                    StudioTab.PRESETS -> PresetsPanel(
                        uiState = uiState,
                        onSelectPreset = viewModel::applyPreset,
                        onApplyFirstLetterSerif = viewModel::applyFirstLetterSerifToSelectedCue,
                        onApplyKineticMix = viewModel::applyKineticMixToSelectedCue,
                        onResetCharStyles = viewModel::resetSelectedCueStyles,
                        onVerticalPositionChange = viewModel::updateVerticalPosition,
                        onBaseFontSizeChange = viewModel::updateBaseFontSize,
                    )

                    StudioTab.STYLE -> PerCharacterStylePanel(
                        uiState = uiState,
                        fontRegistry = viewModel.fontRegistry,
                        onSelectWord = viewModel::selectWord,
                        onSelectGrapheme = viewModel::selectGrapheme,
                        onUpdateStyle = viewModel::updateSelectedStyle,
                        onImportFontClick = onImportFont,
                        onResetCueStyles = viewModel::resetSelectedCueStyles,
                    )

                    StudioTab.TRANSCRIPT -> TranscriptPanel(
                        uiState = uiState,
                        onImportSrtClick = onImportSrt,
                        onAddManualCue = viewModel::addManualCue,
                        onSelectCue = { viewModel.selectCue(it, seekToCue = true) },
                        onEditCueText = viewModel::updateCueText,
                        onDeleteCue = viewModel::deleteCue,
                    )

                    StudioTab.TIMING -> TimingSyncPanel(
                        uiState = uiState,
                        onTapToSync = viewModel::tapToSyncNextWord,
                        onResetTapCursor = viewModel::resetTapSyncCursor,
                        onNudgeCue = viewModel::nudgeSelectedCueTiming,
                        onSelectAnimation = viewModel::updateAnimationStyle,
                    )

                    StudioTab.WHISPER -> WhisperEnginePanel(
                        uiState = uiState,
                        onSelectLanguage = viewModel::selectWhisperLanguage,
                        onImportModelClick = onImportWhisperModel,
                        onSelectModel = viewModel::selectWhisperModel,
                        onRunWhisper = viewModel::runWhisperTranscription,
                        onRunAudioEnergySync = viewModel::runOfflineAudioTimingSync,
                    )
                }
            }
        }
    }
}

@Composable
private fun DockTabChip(
    tab: StudioTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val icon: ImageVector = when (tab) {
        StudioTab.PRESETS -> Icons.Rounded.AutoAwesome
        StudioTab.STYLE -> Icons.Rounded.TextFields
        StudioTab.TRANSCRIPT -> Icons.Rounded.Subtitles
        StudioTab.TIMING -> Icons.Rounded.Timer
        StudioTab.WHISPER -> Icons.Rounded.Memory
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = if (selected) AmberContainer else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, AmberGold.copy(alpha = 0.65f)) else null,
        modifier = modifier.height(48.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = tab.label,
                tint = if (selected) AmberGold else StudioMist,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = tab.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) AmberGold else StudioMist,
                maxLines = 1,
            )
        }
    }
}
