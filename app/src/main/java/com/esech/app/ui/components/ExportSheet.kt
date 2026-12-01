package com.esech.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.esech.app.engine.ExportState
import com.esech.app.ui.theme.AmberGold
import com.esech.app.ui.theme.CinemaCoral
import com.esech.app.ui.theme.CinemaEmerald
import com.esech.app.ui.theme.ObsidianCard
import com.esech.app.ui.theme.ObsidianElevated
import com.esech.app.ui.theme.ObsidianOutline
import com.esech.app.ui.theme.ObsidianSurface
import com.esech.app.ui.theme.ObsidianVoid
import com.esech.app.ui.theme.StudioIvory
import com.esech.app.ui.theme.StudioMist
import com.esech.app.viewmodel.StudioUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportBottomSheet(
    uiState: StudioUiState,
    onDismiss: () -> Unit,
    onStartMp4Export: () -> Unit,
    onCancelExport: () -> Unit,
    onExportSrt: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = StudioIvory,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "Export Studio Render",
                        style = MaterialTheme.typography.titleLarge,
                        color = StudioIvory,
                    )
                    Text(
                        text = "100% on-device H.264 MP4 & UTF-8 SRT",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioMist,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    enabled = uiState.exportState !is ExportState.Exporting,
                    modifier = Modifier.testTag("close_export_sheet_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close export sheet",
                        tint = StudioMist,
                    )
                }
            }

            // Export summary metadata pill
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianElevated,
                border = BorderStroke(1.dp, ObsidianOutline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = uiState.videoDisplayName ?: "No MP4 video loaded",
                            style = MaterialTheme.typography.titleSmall,
                            color = StudioIvory,
                        )
                        Text(
                            text = "${uiState.cues.size} caption cues · ${uiState.aspectMode.label} · Media3 CanvasOverlay",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioMist,
                        )
                    }
                }
            }

            // Progress / Result Status Card
            when (val state = uiState.exportState) {
                is ExportState.Exporting -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianCard,
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = state.stage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StudioIvory,
                                )
                                Text(
                                    text = "${state.progressPercent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AmberGold,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { state.progressPercent / 100f },
                                color = AmberGold,
                                trackColor = ObsidianOutline,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp),
                            )
                            OutlinedButton(
                                onClick = onCancelExport,
                                border = BorderStroke(1.dp, ObsidianOutline),
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .testTag("cancel_export_button"),
                            ) {
                                Text("Cancel Render", color = StudioMist)
                            }
                        }
                    }
                }

                is ExportState.Success -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CinemaEmerald.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CinemaEmerald.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = CinemaEmerald,
                                modifier = Modifier.size(26.dp),
                            )
                            Column {
                                Text(
                                    text = "Export Complete",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StudioIvory,
                                )
                                Text(
                                    text = state.locationHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioMist,
                                )
                            }
                        }
                    }
                }

                is ExportState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CinemaCoral.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CinemaCoral.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = CinemaCoral,
                                modifier = Modifier.size(24.dp),
                            )
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioIvory,
                            )
                        }
                    }
                }

                ExportState.Idle -> Unit
            }

            // Primary Export MP4 CTA
            Button(
                onClick = onStartMp4Export,
                enabled = uiState.videoUri != null && uiState.exportState !is ExportState.Exporting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberGold,
                    contentColor = ObsidianVoid,
                    disabledContainerColor = ObsidianCard,
                    disabledContentColor = StudioMist,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("export_mp4_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MovieCreation,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = if (uiState.videoUri == null) "Import Video to Export MP4" else "Export MP4 to Gallery",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            // Secondary Export SRT CTA
            OutlinedButton(
                onClick = onExportSrt,
                enabled = uiState.cues.isNotEmpty() && uiState.exportState !is ExportState.Exporting,
                border = BorderStroke(1.dp, ObsidianOutline),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("export_srt_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Subtitles,
                    contentDescription = null,
                    tint = AmberGold,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Export .SRT Subtitles",
                    style = MaterialTheme.typography.labelLarge,
                    color = StudioIvory,
                )
            }
        }
    }
}
