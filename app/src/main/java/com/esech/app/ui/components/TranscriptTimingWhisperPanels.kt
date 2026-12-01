package com.esech.app.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.esech.app.engine.SubtitleCodec
import com.esech.app.engine.TranscriptionLanguage
import com.esech.app.engine.TranscriptionStatus
import com.esech.app.model.AnimationStyle
import com.esech.app.model.CaptionCue
import com.esech.app.ui.theme.AmberContainer
import com.esech.app.ui.theme.AmberGold
import com.esech.app.ui.theme.AmberOnContainer
import com.esech.app.ui.theme.CinemaCoral
import com.esech.app.ui.theme.CinemaEmerald
import com.esech.app.ui.theme.ObsidianCard
import com.esech.app.ui.theme.ObsidianElevated
import com.esech.app.ui.theme.ObsidianOutline
import com.esech.app.ui.theme.ObsidianSurface
import com.esech.app.ui.theme.ObsidianVoid
import com.esech.app.ui.theme.StudioIvory
import com.esech.app.ui.theme.StudioMist
import com.esech.app.ui.theme.StudioMuted
import com.esech.app.viewmodel.StudioUiState

@Composable
fun TranscriptPanel(
    uiState: StudioUiState,
    onImportSrtClick: () -> Unit,
    onAddManualCue: (String) -> Unit,
    onSelectCue: (String) -> Unit,
    onEditCueText: (String, String) -> Unit,
    onDeleteCue: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var quickEntryText by remember { mutableStateOf("") }
    var editingCue by remember { mutableStateOf<CaptionCue?>(null) }
    var editingText by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Quick Manual Entry + SRT/VTT Import Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = quickEntryText,
                onValueChange = { quickEntryText = it },
                placeholder = {
                    Text(
                        text = "Type Hindi, Hinglish or English line…",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioMuted,
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = StudioIvory),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AmberGold,
                    unfocusedBorderColor = ObsidianOutline,
                    focusedContainerColor = ObsidianElevated,
                    unfocusedContainerColor = ObsidianElevated,
                    cursorColor = AmberGold,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("manual_caption_input"),
            )

            Button(
                onClick = {
                    if (quickEntryText.isNotBlank()) {
                        onAddManualCue(quickEntryText)
                        quickEntryText = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberGold,
                    contentColor = ObsidianVoid,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("add_caption_line_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add caption line", modifier = Modifier.size(18.dp))
            }
        }

        OutlinedButton(
            onClick = onImportSrtClick,
            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.55f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag("import_srt_vtt_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.UploadFile,
                contentDescription = null,
                tint = AmberGold,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Import .SRT or .VTT File",
                style = MaterialTheme.typography.labelLarge,
                color = StudioIvory,
            )
        }

        Text(
            text = "CAPTION CUES (${uiState.cues.size})",
            style = MaterialTheme.typography.labelSmall,
            color = StudioMuted,
        )

        if (uiState.cues.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianElevated,
                border = BorderStroke(1.dp, ObsidianOutline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "No captions yet. Type a line above or import an .SRT / .VTT file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioMist,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            uiState.cues.forEachIndexed { idx, cue ->
                val isSelected = uiState.selectedCue?.id == cue.id
                Surface(
                    onClick = { onSelectCue(cue.id) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) ObsidianCard else ObsidianElevated,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) AmberGold else ObsidianOutline,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cue_card_$idx"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "${SubtitleCodec.formatCompactTimecode(cue.startMs)} → ${SubtitleCodec.formatCompactTimecode(cue.endMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) AmberGold else StudioMuted,
                            )
                            Text(
                                text = cue.fullText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudioIvory,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row {
                            IconButton(
                                onClick = {
                                    editingCue = cue
                                    editingText = cue.fullText
                                },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit cue text",
                                    tint = StudioMist,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = { onDeleteCue(cue.id) },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete cue",
                                    tint = CinemaCoral.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Inline Edit Dialog for modifying any cue's text
    editingCue?.let { cue ->
        AlertDialog(
            onDismissRequest = { editingCue = null },
            containerColor = ObsidianSurface,
            titleContentColor = StudioIvory,
            textContentColor = StudioIvory,
            title = { Text("Edit Caption Line", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = editingText,
                    onValueChange = { editingText = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = StudioIvory),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AmberGold,
                        unfocusedBorderColor = ObsidianOutline,
                        cursorColor = AmberGold,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEditCueText(cue.id, editingText)
                        editingCue = null
                    },
                ) {
                    Text("Save", color = AmberGold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingCue = null }) {
                    Text("Cancel", color = StudioMist)
                }
            },
        )
    }
}

@Composable
fun TimingSyncPanel(
    uiState: StudioUiState,
    onTapToSync: () -> Unit,
    onResetTapCursor: () -> Unit,
    onNudgeCue: (Long) -> Unit,
    onSelectAnimation: (AnimationStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeCue = uiState.selectedCue
    val cursor = uiState.tapSyncWordCursor
    val nextWordText = activeCue?.words?.getOrNull(cursor.coerceIn(0, (activeCue.words.size - 1).coerceAtLeast(0)))?.text

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Animation Mode Strip
        Text(
            text = "CAPTION MOTION ENGINE",
            style = MaterialTheme.typography.labelSmall,
            color = StudioMuted,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AnimationStyle.entries.forEach { anim ->
                val selected = uiState.layout.animationStyle == anim
                FilterChip(
                    selected = selected,
                    onClick = { onSelectAnimation(anim) },
                    label = { Text(anim.label, style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = ObsidianElevated,
                        selectedContainerColor = AmberContainer,
                        labelColor = StudioIvory,
                        selectedLabelColor = AmberOnContainer,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = ObsidianOutline,
                        selectedBorderColor = AmberGold,
                    ),
                    modifier = Modifier.testTag("anim_chip_${anim.name.lowercase()}"),
                )
            }
        }

        // Thumb-Friendly Tap-to-Sync Pad
        Surface(
            onClick = onTapToSync,
            enabled = activeCue != null && activeCue.words.isNotEmpty(),
            shape = RoundedCornerShape(16.dp),
            color = AmberGold,
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .testTag("tap_to_sync_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = ObsidianVoid,
                        modifier = Modifier.size(26.dp),
                    )
                    Column {
                        Text(
                            text = if (nextWordText != null) "TAP TO SYNC: \"$nextWordText\"" else "TAP TO SYNC",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ObsidianVoid,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Play video and tap on the beat of each spoken word",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianVoid.copy(alpha = 0.78f),
                        )
                    }
                }
                Text(
                    text = SubtitleCodec.formatCompactTimecode(uiState.currentPositionMs),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = ObsidianVoid,
                )
            }
        }

        // Fine-tune nudge controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { onNudgeCue(-100L) },
                border = BorderStroke(1.dp, ObsidianOutline),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("nudge_back_button"),
            ) {
                Text("-100 ms", style = MaterialTheme.typography.labelMedium, color = StudioIvory)
            }
            OutlinedButton(
                onClick = { onNudgeCue(100L) },
                border = BorderStroke(1.dp, ObsidianOutline),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("nudge_forward_button"),
            ) {
                Text("+100 ms", style = MaterialTheme.typography.labelMedium, color = StudioIvory)
            }
            OutlinedButton(
                onClick = onResetTapCursor,
                border = BorderStroke(1.dp, ObsidianOutline),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(44.dp)
                    .testTag("reset_sync_cursor_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Restart word sync cursor",
                    tint = StudioMist,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Word-by-word timestamp preview strip
        if (activeCue != null) {
            Text(
                text = "WORD TIMESTAMPS (${activeCue.words.size} WORDS)",
                style = MaterialTheme.typography.labelSmall,
                color = StudioMuted,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                activeCue.words.forEachIndexed { idx, w ->
                    val isNext = idx == cursor
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isNext) AmberContainer else ObsidianElevated,
                        border = BorderStroke(1.dp, if (isNext) AmberGold else ObsidianOutline),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = w.text,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isNext) AmberOnContainer else StudioIvory,
                            )
                            Text(
                                text = SubtitleCodec.formatCompactTimecode(w.startMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isNext) AmberGold else StudioMuted,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WhisperEnginePanel(
    uiState: StudioUiState,
    onSelectLanguage: (TranscriptionLanguage) -> Unit,
    onImportModelClick: () -> Unit,
    onSelectModel: (String) -> Unit,
    onRunWhisper: () -> Unit,
    onRunAudioEnergySync: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        // Engine status card
        Surface(
            shape = RoundedCornerShape(13.dp),
            color = ObsidianElevated,
            border = BorderStroke(1.dp, ObsidianOutline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "whisper.cpp Offline JNI Bridge",
                            style = MaterialTheme.typography.titleSmall,
                            color = StudioIvory,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (uiState.isWhisperNativeAvailable) {
                            CinemaEmerald.copy(alpha = 0.2f)
                        } else {
                            AmberContainer
                        },
                    ) {
                        Text(
                            text = if (uiState.isWhisperNativeAvailable) "JNI READY" else "PLUG-IN READY",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (uiState.isWhisperNativeAvailable) CinemaEmerald else AmberGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(
                    text = "100% offline speech-to-text interface for Hindi Devanagari, Hinglish, and English via local GGML .bin models.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioMist,
                )
            }
        }

        // Language Selection Chips
        Text(
            text = "TRANSCRIPTION LANGUAGE",
            style = MaterialTheme.typography.labelSmall,
            color = StudioMuted,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TranscriptionLanguage.entries.forEach { lang ->
                val selected = uiState.whisperLanguage == lang
                FilterChip(
                    selected = selected,
                    onClick = { onSelectLanguage(lang) },
                    label = { Text(lang.displayName, style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = ObsidianElevated,
                        selectedContainerColor = AmberContainer,
                        labelColor = StudioIvory,
                        selectedLabelColor = AmberOnContainer,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = ObsidianOutline,
                        selectedBorderColor = AmberGold,
                    ),
                    modifier = Modifier.testTag("whisper_lang_${lang.name.lowercase()}"),
                )
            }
        }

        // Local GGML Model Picker
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onImportModelClick,
                border = BorderStroke(1.dp, ObsidianOutline),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .testTag("import_whisper_model_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = AmberGold,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (uiState.whisperModels.isEmpty()) "Import GGML .bin" else "${uiState.whisperModels.size} Model(s)",
                    style = MaterialTheme.typography.labelLarge,
                    color = StudioIvory,
                )
            }

            Button(
                onClick = onRunWhisper,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberGold,
                    contentColor = ObsidianVoid,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .testTag("run_whisper_button"),
            ) {
                Text("Run Whisper", style = MaterialTheme.typography.labelLarge)
            }
        }

        if (uiState.whisperModels.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                uiState.whisperModels.forEach { model ->
                    val selected = uiState.selectedWhisperModelPath == model.filePath
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectModel(model.filePath) },
                        label = { Text(model.fileName, style = MaterialTheme.typography.labelMedium) },
                    )
                }
            }
        }

        // Offline Audio-Energy Auto-Segmenter (Works immediately on any imported video without .bin model!)
        OutlinedButton(
            onClick = onRunAudioEnergySync,
            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.55f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .testTag("offline_audio_vad_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = AmberGold,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Auto-Detect Speech Timing from Video Audio",
                style = MaterialTheme.typography.labelLarge,
                color = StudioIvory,
            )
        }

        // Live Transcription / VAD Status Display
        when (val status = uiState.transcriptionStatus) {
            is TranscriptionStatus.Preparing -> {
                LinearProgressIndicator(
                    color = AmberGold,
                    trackColor = ObsidianOutline,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(status.message, style = MaterialTheme.typography.bodySmall, color = StudioMist)
            }
            is TranscriptionStatus.Processing -> {
                LinearProgressIndicator(
                    progress = { status.progress },
                    color = AmberGold,
                    trackColor = ObsidianOutline,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(status.message, style = MaterialTheme.typography.bodySmall, color = StudioMist)
            }
            is TranscriptionStatus.Completed -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = CinemaEmerald, modifier = Modifier.size(16.dp))
                    Text(status.summary, style = MaterialTheme.typography.bodySmall, color = CinemaEmerald)
                }
            }
            is TranscriptionStatus.RequiresNativeBridge -> {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AmberContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = status.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberOnContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
            is TranscriptionStatus.Error -> {
                Text(status.message, style = MaterialTheme.typography.bodySmall, color = CinemaCoral)
            }
            TranscriptionStatus.Idle -> Unit
        }
    }
}
