package com.esech.app.ui.components

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.esech.app.engine.CaptionCanvasRenderer
import com.esech.app.model.SafeZoneMode
import com.esech.app.ui.theme.AmberGold
import com.esech.app.ui.theme.CinemaCoral
import com.esech.app.ui.theme.ObsidianElevated
import com.esech.app.ui.theme.ObsidianOutline
import com.esech.app.ui.theme.ObsidianVoid
import com.esech.app.ui.theme.StudioIvory
import com.esech.app.ui.theme.StudioMist
import com.esech.app.viewmodel.StudioTab
import com.esech.app.viewmodel.StudioUiState
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun VideoStagePreview(
    uiState: StudioUiState,
    renderer: CaptionCanvasRenderer,
    onImportVideoClick: () -> Unit,
    onPlayerPositionUpdate: (positionMs: Long, durationMs: Long) -> Unit,
    onPlayerIsPlayingChanged: (Boolean) -> Unit,
    onStageTapTogglePlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                onPlayerIsPlayingChanged(isPlaying)
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Load video URI into ExoPlayer whenever user picks a video
    LaunchedEffect(uiState.videoUri) {
        val uri: Uri? = uiState.videoUri
        if (uri != null) {
            exoPlayer.setMediaItem(MediaItem.fromUri(uri))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = uiState.isPlaying
        } else {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        }
    }

    // Sync play/pause & mute state from ViewModel to ExoPlayer
    LaunchedEffect(uiState.isPlaying, uiState.videoUri) {
        if (uiState.videoUri != null) {
            if (uiState.isPlaying && !exoPlayer.isPlaying) {
                exoPlayer.play()
            } else if (!uiState.isPlaying && exoPlayer.isPlaying) {
                exoPlayer.pause()
            }
        }
    }

    LaunchedEffect(uiState.isMuted) {
        exoPlayer.volume = if (uiState.isMuted) 0f else 1f
    }

    // Honor explicit seek requests from scrubber or cue clicks
    LaunchedEffect(uiState.seekRequestNonce) {
        if (uiState.videoUri != null && uiState.seekRequestNonce > 0L) {
            exoPlayer.seekTo(uiState.requestedSeekMs)
        }
    }

    // 30fps smooth position poll for animated karaoke/typewriter/pop captions
    LaunchedEffect(uiState.videoUri, uiState.isPlaying) {
        if (uiState.videoUri != null) {
            while (true) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.takeIf { it > 0L } ?: uiState.durationMs
                onPlayerPositionUpdate(pos, dur)
                delay(if (uiState.isPlaying) 28L else 120L)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        val stageShape = RoundedCornerShape(18.dp)
        Box(
            modifier = Modifier
                .aspectRatio(uiState.aspectMode.ratio, matchHeightConstraintsFirst = true)
                .clip(stageShape)
                .background(ObsidianVoid)
                .border(1.dp, ObsidianOutline.copy(alpha = 0.85f), stageShape)
                .clickable(onClick = onStageTapTogglePlay)
                .testTag("video_preview_stage"),
        ) {
            if (uiState.videoUri != null) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            setShutterBackgroundColor(android.graphics.Color.BLACK)
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) {
                            view.player = exoPlayer
                        }
                    },
                )
            } else {
                // Atmospheric cinema preview backdrop so presets & per-character styles shine immediately
                StudioEmptyStageBackdrop(
                    onImportVideoClick = onImportVideoClick,
                )
            }

            // Live WYSIWYG Caption Canvas Overlay (exact same renderer used in Media3 Transformer export)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("live_caption_canvas"),
            ) {
                renderer.drawFrame(
                    canvas = drawContext.canvas.nativeCanvas,
                    frameWidth = size.width,
                    frameHeight = size.height,
                    currentTimeMs = uiState.currentPositionMs,
                    cues = uiState.cues,
                    layout = uiState.layout,
                    availableFonts = uiState.availableFonts,
                    selectedCueId = uiState.selectedCue?.id,
                    selectedWordId = uiState.selectedWord?.id,
                    selectedGraphemeIndex = uiState.selectedGraphemeIndex,
                    showSelectionHighlight = uiState.activeTab == StudioTab.STYLE,
                )
            }

            // Reels / Shorts Safe-Zone Guide Overlay
            if (uiState.safeZoneMode != SafeZoneMode.NONE) {
                SafeZoneOverlay(
                    mode = uiState.safeZoneMode,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun StudioEmptyStageBackdrop(
    onImportVideoClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF261C0E),
                        Color(0xFF121620),
                        Color(0xFF080A0E),
                    ),
                ),
            ),
    ) {
        // Subtle cinema registration crosshairs and framing grid
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridColor = Color(0x14F4F1EA)
            drawLine(gridColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1f)
            drawLine(gridColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), 1f)
            drawLine(gridColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), 1f)
            drawLine(gridColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), 1f)
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 28.dp, start = 16.dp, end = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                onClick = onImportVideoClick,
                shape = RoundedCornerShape(999.dp),
                color = ObsidianElevated.copy(alpha = 0.92f),
                border = androidx.compose.foundation.BorderStroke(1.dp, AmberGold.copy(alpha = 0.65f)),
                modifier = Modifier.testTag("stage_import_video_pill"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(AmberGold),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = ObsidianVoid,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Import Video",
                            style = MaterialTheme.typography.labelLarge,
                            color = StudioIvory,
                        )
                        Text(
                            text = "9:16 Reels · Shorts · 16:9 MP4",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioMist,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SafeZoneOverlay(
    mode: SafeZoneMode,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.testTag("safe_zone_overlay")) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val topDangerH = if (mode == SafeZoneMode.INSTAGRAM_REELS) h * 0.13f else h * 0.12f
            val bottomDangerH = if (mode == SafeZoneMode.INSTAGRAM_REELS) h * 0.22f else h * 0.20f
            val rightDangerW = w * 0.16f
            val leftPad = w * 0.05f

            val dangerFill = CinemaCoral.copy(alpha = 0.16f)
            // Top UI zone
            drawRect(color = dangerFill, topLeft = Offset.Zero, size = Size(w, topDangerH))
            // Bottom caption/handle/audio zone
            drawRect(
                color = dangerFill,
                topLeft = Offset(0f, h - bottomDangerH),
                size = Size(w, bottomDangerH),
            )
            // Right action icons column (like, comment, share, remix)
            drawRect(
                color = dangerFill,
                topLeft = Offset(w - rightDangerW, h * 0.44f),
                size = Size(rightDangerW, h - h * 0.44f - bottomDangerH),
            )

            // Safe area dashed amber border
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            drawRect(
                color = AmberGold.copy(alpha = 0.85f),
                topLeft = Offset(leftPad, topDangerH),
                size = Size(w - leftPad - rightDangerW, h - topDangerH - bottomDangerH),
                style = Stroke(width = 2.5f, pathEffect = dashEffect),
            )
        }

        // Badge indicating which safe-zone overlay is active
        Surface(
            color = ObsidianVoid.copy(alpha = 0.78f),
            shape = RoundedCornerShape(8.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        ) {
            Text(
                text = if (mode == SafeZoneMode.INSTAGRAM_REELS) "REELS SAFE ZONE" else "SHORTS SAFE ZONE",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = AmberGold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}
