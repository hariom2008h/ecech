package com.esech.app.viewmodel

import android.app.Application
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.esech.app.engine.CaptionCanvasRenderer
import com.esech.app.engine.ExportState
import com.esech.app.engine.FontRegistry
import com.esech.app.engine.GraphemeSplitter
import com.esech.app.engine.SubtitleCodec
import com.esech.app.engine.TranscriptionLanguage
import com.esech.app.engine.TranscriptionStatus
import com.esech.app.engine.VideoExportEngine
import com.esech.app.engine.WhisperCppTranscriptionEngine
import com.esech.app.engine.WhisperModelInfo
import com.esech.app.model.AnimationStyle
import com.esech.app.model.CaptionCue
import com.esech.app.model.CaptionFont
import com.esech.app.model.CaptionLayoutConfig
import com.esech.app.model.CaptionPreset
import com.esech.app.model.CaptionPresetId
import com.esech.app.model.CaptionWord
import com.esech.app.model.GraphemeStyle
import com.esech.app.model.SafeZoneMode
import com.esech.app.model.StageAspectMode
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class StudioTab(val label: String) {
    PRESETS("Presets"),
    STYLE("Style"),
    TRANSCRIPT("Script"),
    TIMING("Timing"),
    WHISPER("Whisper"),
}

data class StudioUiState(
    val videoUri: Uri? = null,
    val videoDisplayName: String? = null,
    val durationMs: Long = 12_000L,
    val currentPositionMs: Long = 800L,
    val isPlaying: Boolean = false,
    val isMuted: Boolean = false,
    val aspectMode: StageAspectMode = StageAspectMode.REELS_9_16,
    val safeZoneMode: SafeZoneMode = SafeZoneMode.NONE,
    val cues: List<CaptionCue> = emptyList(),
    val layout: CaptionLayoutConfig = CaptionLayoutConfig(),
    val availableFonts: List<CaptionFont> = CaptionFont.bundledFonts,
    val activeTab: StudioTab = StudioTab.PRESETS,
    val selectedCueId: String? = null,
    val selectedWordId: String? = null,
    val selectedGraphemeIndex: Int? = null,
    val tapSyncWordCursor: Int = 0,
    val isSheetExpanded: Boolean = false,
    val showExportSheet: Boolean = false,
    val exportState: ExportState = ExportState.Idle,
    val whisperLanguage: TranscriptionLanguage = TranscriptionLanguage.AUTO,
    val whisperModels: List<WhisperModelInfo> = emptyList(),
    val selectedWhisperModelPath: String? = null,
    val isWhisperNativeAvailable: Boolean = false,
    val transcriptionStatus: TranscriptionStatus = TranscriptionStatus.Idle,
    val snackbarMessage: String? = null,
    val seekRequestNonce: Long = 0L,
    val requestedSeekMs: Long = 0L,
) {
    val activeCueAtPlayhead: CaptionCue?
        get() = cues.firstOrNull { currentPositionMs in it.startMs..it.endMs }
            ?: cues.firstOrNull { it.id == selectedCueId }
            ?: cues.firstOrNull()

    val selectedCue: CaptionCue?
        get() = cues.firstOrNull { it.id == selectedCueId } ?: activeCueAtPlayhead

    val selectedWord: CaptionWord?
        get() {
            val cue = selectedCue ?: return null
            return cue.words.firstOrNull { it.id == selectedWordId } ?: cue.words.firstOrNull()
        }
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    val fontRegistry = FontRegistry(application)
    val captionRenderer = CaptionCanvasRenderer(fontRegistry)
    private val transcriptionEngine = WhisperCppTranscriptionEngine(application)
    private val exportEngine = VideoExportEngine(application, captionRenderer)

    private val _uiState = MutableStateFlow(createInitialState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var stageTimerJob: Job? = null
    private var exportJob: Job? = null
    private var transcriptionJob: Job? = null

    private fun createInitialState(): StudioUiState {
        val starterCues = buildStarterStudioCues()
        val firstCue = starterCues.first()
        val fonts = fontRegistry.loadAllFonts()
        val models = transcriptionEngine.listInstalledModels()
        return StudioUiState(
            cues = starterCues,
            durationMs = 10_500L,
            currentPositionMs = 1_100L,
            availableFonts = fonts,
            selectedCueId = firstCue.id,
            selectedWordId = firstCue.words.firstOrNull()?.id,
            selectedGraphemeIndex = null,
            whisperModels = models,
            selectedWhisperModelPath = models.firstOrNull()?.filePath,
            isWhisperNativeAvailable = transcriptionEngine.isNativeLibraryLoaded(),
        )
    }

    /**
     * Editable studio stage starter lines demonstrating Devanagari matras, Hinglish, and English
     * so every preset and per-character control works immediately on first open.
     */
    private fun buildStarterStudioCues(): List<CaptionCue> {
        val cue1 = CaptionCue(
            id = UUID.randomUUID().toString(),
            startMs = 0L,
            endMs = 3_400L,
            words = SubtitleCodec.createTimedWords("हर कहानी में जादू है", 0L, 3_400L),
        )
        val cue2 = CaptionCue(
            id = UUID.randomUUID().toString(),
            startMs = 3_500L,
            endMs = 6_900L,
            words = SubtitleCodec.createTimedWords("Craft cinema grade captions offline", 3_500L, 6_900L),
        )
        val cue3 = CaptionCue(
            id = UUID.randomUUID().toString(),
            startMs = 7_000L,
            endMs = 10_400L,
            words = SubtitleCodec.createTimedWords("Style har akshar with precision", 7_000L, 10_400L),
        )
        return listOf(cue1, cue2, cue3)
    }

    fun onVideoImported(uri: Uri) {
        stopStagePreviewClock()
        viewModelScope.launch {
            val context = getApplication<Application>()
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val meta = withContext(Dispatchers.IO) { inspectVideoMetadata(uri) }
            _uiState.update { state ->
                val targetAspect = if (meta.width > meta.height && meta.height > 0) {
                    StageAspectMode.WIDE_16_9
                } else {
                    StageAspectMode.REELS_9_16
                }
                state.copy(
                    videoUri = uri,
                    videoDisplayName = meta.displayName,
                    durationMs = meta.durationMs.coerceAtLeast(1_000L),
                    currentPositionMs = 0L,
                    isPlaying = true,
                    aspectMode = targetAspect,
                    snackbarMessage = "Loaded ${meta.displayName}",
                )
            }
        }
    }

    fun onPlaybackPositionFromPlayer(positionMs: Long, durationMs: Long) {
        _uiState.update { state ->
            val clampedDuration = if (durationMs > 0L) durationMs else state.durationMs
            val cueAtPos = state.cues.firstOrNull { positionMs in it.startMs..it.endMs }
            state.copy(
                currentPositionMs = positionMs.coerceIn(0L, clampedDuration),
                durationMs = clampedDuration,
                selectedCueId = if (state.isPlaying && cueAtPos != null) cueAtPos.id else state.selectedCueId,
            )
        }
    }

    fun onPlayerIsPlayingChanged(playing: Boolean) {
        if (_uiState.value.videoUri != null) {
            _uiState.update { it.copy(isPlaying = playing) }
        }
    }

    fun togglePlayPause() {
        val current = _uiState.value
        val nextPlaying = !current.isPlaying
        _uiState.update { it.copy(isPlaying = nextPlaying) }
        if (current.videoUri == null) {
            if (nextPlaying) startStagePreviewClock() else stopStagePreviewClock()
        }
    }

    fun toggleMute() {
        _uiState.update { it.copy(isMuted = !it.isMuted) }
    }

    fun seekTo(positionMs: Long) {
        val dur = _uiState.value.durationMs.coerceAtLeast(1L)
        val clamped = positionMs.coerceIn(0L, dur)
        val cueAtPos = _uiState.value.cues.firstOrNull { clamped in it.startMs..it.endMs }
        _uiState.update { state ->
            state.copy(
                currentPositionMs = clamped,
                requestedSeekMs = clamped,
                seekRequestNonce = state.seekRequestNonce + 1L,
                selectedCueId = cueAtPos?.id ?: state.selectedCueId,
                selectedWordId = cueAtPos?.words?.firstOrNull { clamped in it.startMs..it.endMs }?.id
                    ?: cueAtPos?.words?.firstOrNull()?.id
                    ?: state.selectedWordId,
                selectedGraphemeIndex = null,
            )
        }
    }

    fun cycleSafeZoneMode() {
        _uiState.update { state ->
            val next = when (state.safeZoneMode) {
                SafeZoneMode.NONE -> SafeZoneMode.INSTAGRAM_REELS
                SafeZoneMode.INSTAGRAM_REELS -> SafeZoneMode.YOUTUBE_SHORTS
                SafeZoneMode.YOUTUBE_SHORTS -> SafeZoneMode.NONE
            }
            state.copy(safeZoneMode = next)
        }
    }

    fun toggleAspectMode() {
        _uiState.update { state ->
            val next = if (state.aspectMode == StageAspectMode.REELS_9_16) {
                StageAspectMode.WIDE_16_9
            } else {
                StageAspectMode.REELS_9_16
            }
            state.copy(aspectMode = next)
        }
    }

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun toggleSheetExpanded() {
        _uiState.update { it.copy(isSheetExpanded = !it.isSheetExpanded) }
    }

    fun applyPreset(presetId: CaptionPresetId) {
        val preset = CaptionPreset.byId(presetId)
        _uiState.update { state ->
            state.copy(
                layout = state.layout.copy(
                    presetId = preset.id,
                    animationStyle = preset.defaultAnimation,
                    verticalPosition = preset.defaultVerticalPosition,
                    baseFontSizeSp = preset.defaultBaseFontSizeSp,
                    maxWordsPerLine = preset.maxWordsPerLine,
                ),
            )
        }
    }

    fun updateAnimationStyle(animation: AnimationStyle) {
        _uiState.update { it.copy(layout = it.layout.copy(animationStyle = animation)) }
    }

    fun updateVerticalPosition(yFraction: Float) {
        _uiState.update {
            it.copy(layout = it.layout.copy(verticalPosition = yFraction.coerceIn(0.15f, 0.88f)))
        }
    }

    fun updateBaseFontSize(sp: Float) {
        _uiState.update {
            it.copy(layout = it.layout.copy(baseFontSizeSp = sp.coerceIn(14f, 52f)))
        }
    }

    fun selectCue(cueId: String, seekToCue: Boolean = true) {
        val cue = _uiState.value.cues.firstOrNull { it.id == cueId } ?: return
        _uiState.update { state ->
            state.copy(
                selectedCueId = cue.id,
                selectedWordId = cue.words.firstOrNull()?.id,
                selectedGraphemeIndex = null,
            )
        }
        if (seekToCue) {
            seekTo((cue.startMs + 60L).coerceAtMost(cue.endMs))
        }
    }

    fun selectWord(wordId: String) {
        _uiState.update { state ->
            state.copy(
                selectedWordId = wordId,
                selectedGraphemeIndex = null,
            )
        }
    }

    fun selectGrapheme(clusterIndex: Int?) {
        _uiState.update { it.copy(selectedGraphemeIndex = clusterIndex) }
    }

    /**
     * Mutates either the currently selected grapheme cluster (if [StudioUiState.selectedGraphemeIndex] != null)
     * or the entire selected word.
     */
    fun updateSelectedStyle(transform: (GraphemeStyle) -> GraphemeStyle) {
        _uiState.update { state ->
            val targetCueId = state.selectedCue?.id ?: return@update state
            val targetWordId = state.selectedWord?.id ?: return@update state
            val graphemeIdx = state.selectedGraphemeIndex

            val updatedCues = state.cues.map { cue ->
                if (cue.id != targetCueId) return@map cue
                cue.copy(
                    words = cue.words.map { word ->
                        if (word.id != targetWordId) return@map word
                        if (graphemeIdx == null) {
                            word.copy(wordStyle = transform(word.wordStyle))
                        } else {
                            val currentCharStyle = word.graphemeStyles[graphemeIdx] ?: GraphemeStyle()
                            val nextCharStyle = transform(currentCharStyle)
                            val updatedMap = if (nextCharStyle.isEmpty()) {
                                word.graphemeStyles - graphemeIdx
                            } else {
                                word.graphemeStyles + (graphemeIdx to nextCharStyle)
                            }
                            word.copy(graphemeStyles = updatedMap)
                        }
                    },
                )
            }
            state.copy(cues = updatedCues)
        }
    }

    fun applyFirstLetterSerifToSelectedCue() {
        _uiState.update { state ->
            val targetCueId = state.selectedCue?.id ?: return@update state
            val updated = state.cues.map { cue ->
                if (cue.id == targetCueId) CaptionCanvasRenderer.applyFirstLetterSerif(cue) else cue
            }
            state.copy(
                cues = updated,
                snackbarMessage = "Applied 1st-Letter Serif to active caption",
            )
        }
    }

    fun applyKineticMixToSelectedCue() {
        _uiState.update { state ->
            val targetCueId = state.selectedCue?.id ?: return@update state
            val updated = state.cues.map { cue ->
                if (cue.id == targetCueId) CaptionCanvasRenderer.applyKineticMix(cue) else cue
            }
            state.copy(
                cues = updated,
                snackbarMessage = "Applied Kinetic Mix per-character styling",
            )
        }
    }

    fun resetSelectedCueStyles() {
        _uiState.update { state ->
            val targetCueId = state.selectedCue?.id ?: return@update state
            val updated = state.cues.map { cue ->
                if (cue.id != targetCueId) cue
                else cue.copy(
                    words = cue.words.map { w ->
                        w.copy(wordStyle = GraphemeStyle(), graphemeStyles = emptyMap())
                    },
                )
            }
            state.copy(
                cues = updated,
                selectedGraphemeIndex = null,
                snackbarMessage = "Reset character styles on active caption",
            )
        }
    }

    fun importSubtitlesFromUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = getApplication<Application>().contentResolver
                        .openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: error("Unable to read subtitle file.")
                    SubtitleCodec.parse(raw)
                }
            }
            result.fold(
                onSuccess = { parsed ->
                    if (parsed.isEmpty()) {
                        showSnackbar("No valid .SRT or .VTT cues found in file.")
                    } else {
                        val maxEnd = parsed.maxOf { it.endMs }
                        val first = parsed.first()
                        _uiState.update { state ->
                            state.copy(
                                cues = parsed,
                                durationMs = maxOf(state.durationMs, maxEnd + 500L),
                                selectedCueId = first.id,
                                selectedWordId = first.words.firstOrNull()?.id,
                                selectedGraphemeIndex = null,
                                snackbarMessage = "Imported ${parsed.size} subtitle cues",
                            )
                        }
                        seekTo(first.startMs)
                    }
                },
                onFailure = { err ->
                    showSnackbar("Subtitle import failed: ${err.message}")
                },
            )
        }
    }

    fun importCustomFontFromUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { fontRegistry.importFontFromUri(uri) }
            result.fold(
                onSuccess = { font ->
                    val updatedFonts = fontRegistry.loadAllFonts()
                    _uiState.update { state ->
                        state.copy(
                            availableFonts = updatedFonts,
                            snackbarMessage = "Imported font: ${font.displayName}",
                        )
                    }
                    updateSelectedStyle { it.copy(fontId = font.id) }
                },
                onFailure = { err ->
                    showSnackbar(err.message ?: "Font import failed.")
                },
            )
        }
    }

    fun addManualCue(text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        val state = _uiState.value
        val start = if (state.cues.isEmpty()) {
            state.currentPositionMs
        } else {
            (state.cues.maxOf { it.endMs } + 120L).coerceAtMost((state.durationMs - 1200L).coerceAtLeast(0L))
        }
        val end = (start + 2_600L).coerceAtMost(maxOf(state.durationMs, start + 2_600L))
        val newCue = CaptionCue(
            id = UUID.randomUUID().toString(),
            startMs = start,
            endMs = end,
            words = SubtitleCodec.createTimedWords(cleaned, start, end),
        )
        _uiState.update { s ->
            s.copy(
                cues = (s.cues + newCue).sortedBy { it.startMs },
                durationMs = maxOf(s.durationMs, end + 300L),
                selectedCueId = newCue.id,
                selectedWordId = newCue.words.firstOrNull()?.id,
                selectedGraphemeIndex = null,
                snackbarMessage = "Added caption line",
            )
        }
        seekTo(start + 40L)
    }

    fun updateCueText(cueId: String, newText: String) {
        val cleaned = newText.trim()
        if (cleaned.isEmpty()) return
        _uiState.update { state ->
            val updated = state.cues.map { cue ->
                if (cue.id != cueId) cue
                else {
                    val timedWords = SubtitleCodec.createTimedWords(cleaned, cue.startMs, cue.endMs)
                    cue.copy(words = timedWords)
                }
            }
            val newSelectedCue = updated.firstOrNull { it.id == cueId }
            state.copy(
                cues = updated,
                selectedWordId = newSelectedCue?.words?.firstOrNull()?.id,
                selectedGraphemeIndex = null,
            )
        }
    }

    fun deleteCue(cueId: String) {
        _uiState.update { state ->
            val remaining = state.cues.filterNot { it.id == cueId }
            val fallback = remaining.firstOrNull()
            state.copy(
                cues = remaining,
                selectedCueId = fallback?.id,
                selectedWordId = fallback?.words?.firstOrNull()?.id,
                selectedGraphemeIndex = null,
            )
        }
    }

    fun nudgeSelectedCueTiming(deltaMs: Long) {
        _uiState.update { state ->
            val cueId = state.selectedCue?.id ?: return@update state
            val updated = state.cues.map { cue ->
                if (cue.id != cueId) return@map cue
                val newStart = (cue.startMs + deltaMs).coerceAtLeast(0L)
                val shift = newStart - cue.startMs
                cue.copy(
                    startMs = newStart,
                    endMs = (cue.endMs + shift).coerceAtLeast(newStart + 300L),
                    words = cue.words.map { w ->
                        w.copy(
                            startMs = (w.startMs + shift).coerceAtLeast(0L),
                            endMs = (w.endMs + shift).coerceAtLeast(w.startMs + shift + 80L),
                        )
                    },
                )
            }.sortedBy { it.startMs }
            state.copy(cues = updated)
        }
    }

    /**
     * Real-time Tap-to-Sync: stamps the next word's exact millisecond timestamp to the live playhead
     * and smoothly closes the previous word right before it.
     */
    fun tapToSyncNextWord() {
        _uiState.update { state ->
            val cue = state.selectedCue ?: return@update state
            if (cue.words.isEmpty()) return@update state

            val idx = state.tapSyncWordCursor.coerceIn(0, cue.words.lastIndex)
            val nowMs = state.currentPositionMs.coerceAtLeast(0L)
            val mutableWords = cue.words.toMutableList()

            val targetWord = mutableWords[idx]
            val estimatedEnd = (nowMs + 550L).coerceAtMost(maxOf(state.durationMs, nowMs + 550L))
            mutableWords[idx] = targetWord.copy(startMs = nowMs, endMs = estimatedEnd)

            // Close previous word seamlessly at nowMs
            if (idx > 0) {
                val prev = mutableWords[idx - 1]
                val adjustedPrevEnd = nowMs.coerceAtLeast(prev.startMs + 80L)
                mutableWords[idx - 1] = prev.copy(endMs = adjustedPrevEnd)
            }

            // Push subsequent words gently after current stamped word so ordering stays monotonic
            for (next in (idx + 1) until mutableWords.size) {
                val prevEnd = mutableWords[next - 1].endMs
                val w = mutableWords[next]
                if (w.startMs < prevEnd) {
                    val dur = (w.endMs - w.startMs).coerceAtLeast(220L)
                    mutableWords[next] = w.copy(startMs = prevEnd, endMs = prevEnd + dur)
                }
            }

            val updatedCue = cue.copy(
                startMs = mutableWords.first().startMs,
                endMs = mutableWords.last().endMs,
                words = mutableWords,
            )
            val nextCursor = if (idx >= mutableWords.lastIndex) 0 else idx + 1
            val updatedCues = state.cues.map { if (it.id == cue.id) updatedCue else it }
                .sortedBy { it.startMs }

            state.copy(
                cues = updatedCues,
                selectedWordId = mutableWords[idx].id,
                tapSyncWordCursor = nextCursor,
            )
        }
    }

    fun resetTapSyncCursor() {
        _uiState.update { it.copy(tapSyncWordCursor = 0) }
    }

    // Whisper.cpp & Offline VAD
    fun selectWhisperLanguage(language: TranscriptionLanguage) {
        _uiState.update { it.copy(whisperLanguage = language) }
    }

    fun selectWhisperModel(path: String) {
        _uiState.update { it.copy(selectedWhisperModelPath = path) }
    }

    fun importWhisperModelFromUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { transcriptionEngine.importModelFile(uri) }
            result.fold(
                onSuccess = { info ->
                    val models = transcriptionEngine.listInstalledModels()
                    _uiState.update { state ->
                        state.copy(
                            whisperModels = models,
                            selectedWhisperModelPath = info.filePath,
                            snackbarMessage = "Imported model ${info.fileName}",
                        )
                    }
                },
                onFailure = { err ->
                    showSnackbar(err.message ?: "Model import failed.")
                },
            )
        }
    }

    fun runWhisperTranscription() {
        val videoUri = _uiState.value.videoUri
        if (videoUri == null) {
            showSnackbar("Import a video first to run offline transcription.")
            return
        }
        transcriptionJob?.cancel()
        transcriptionJob = viewModelScope.launch {
            transcriptionEngine.transcribeVideo(
                videoUri = videoUri,
                language = _uiState.value.whisperLanguage,
                modelPath = _uiState.value.selectedWhisperModelPath,
            ).collect { status ->
                _uiState.update { state ->
                    if (status is TranscriptionStatus.Completed && status.cues.isNotEmpty()) {
                        state.copy(
                            cues = status.cues,
                            selectedCueId = status.cues.first().id,
                            selectedWordId = status.cues.first().words.firstOrNull()?.id,
                            transcriptionStatus = status,
                            snackbarMessage = status.summary,
                        )
                    } else {
                        state.copy(transcriptionStatus = status)
                    }
                }
            }
        }
    }

    fun runOfflineAudioTimingSync() {
        val videoUri = _uiState.value.videoUri
        if (videoUri == null) {
            showSnackbar("Import a video first to analyze its audio track.")
            return
        }
        transcriptionJob?.cancel()
        val existingTexts = _uiState.value.cues.map { it.fullText }
        transcriptionJob = viewModelScope.launch {
            transcriptionEngine.alignOrDetectSpeechSegments(
                videoUri = videoUri,
                existingTexts = existingTexts,
            ).collect { status ->
                _uiState.update { state ->
                    if (status is TranscriptionStatus.Completed && status.cues.isNotEmpty()) {
                        state.copy(
                            cues = status.cues,
                            selectedCueId = status.cues.first().id,
                            selectedWordId = status.cues.first().words.firstOrNull()?.id,
                            transcriptionStatus = status,
                            snackbarMessage = status.summary,
                        )
                    } else {
                        state.copy(transcriptionStatus = status)
                    }
                }
            }
        }
    }

    // Export Controls
    fun openExportSheet() {
        _uiState.update { it.copy(showExportSheet = true, isPlaying = false) }
        stopStagePreviewClock()
    }

    fun closeExportSheet() {
        if (_uiState.value.exportState !is ExportState.Exporting) {
            _uiState.update { it.copy(showExportSheet = false, exportState = ExportState.Idle) }
        }
    }

    fun startMp4Export() {
        val state = _uiState.value
        val uri = state.videoUri
        if (uri == null) {
            _uiState.update {
                it.copy(exportState = ExportState.Error("Import an MP4 video first before exporting."))
            }
            return
        }
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            exportEngine.exportVideoToGallery(
                inputVideoUri = uri,
                cues = state.cues,
                layout = state.layout,
                availableFonts = state.availableFonts,
            ).collect { progressState ->
                _uiState.update { it.copy(exportState = progressState) }
            }
        }
    }

    fun cancelMp4Export() {
        exportJob?.cancel()
        exportJob = null
        _uiState.update { it.copy(exportState = ExportState.Idle) }
    }

    fun exportSrtToUri(targetUri: Uri) {
        viewModelScope.launch {
            val cues = _uiState.value.cues
            val result = withContext(Dispatchers.IO) { exportEngine.writeSrtToUri(targetUri, cues) }
            result.fold(
                onSuccess = { showSnackbar("Exported .SRT subtitle file (${cues.size} cues)") },
                onFailure = { err -> showSnackbar("SRT export failed: ${err.message}") },
            )
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun showSnackbar(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    private fun startStagePreviewClock() {
        stopStagePreviewClock()
        stageTimerJob = viewModelScope.launch {
            while (isActive) {
                delay(33L)
                _uiState.update { state ->
                    if (!state.isPlaying || state.videoUri != null) return@update state
                    val nextPos = state.currentPositionMs + 33L
                    val wrapped = if (nextPos >= state.durationMs) 0L else nextPos
                    val activeCue = state.cues.firstOrNull { wrapped in it.startMs..it.endMs }
                    state.copy(
                        currentPositionMs = wrapped,
                        selectedCueId = activeCue?.id ?: state.selectedCueId,
                    )
                }
            }
        }
    }

    private fun stopStagePreviewClock() {
        stageTimerJob?.cancel()
        stageTimerJob = null
    }

    private data class VideoMetadata(
        val displayName: String,
        val durationMs: Long,
        val width: Int,
        val height: Int,
    )

    private fun inspectVideoMetadata(uri: Uri): VideoMetadata {
        val context = getApplication<Application>()
        val name = context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            ?: "video.mp4"

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 12_000L
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 1080
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 1920
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val (w, h) = if (rotation == 90 || rotation == 270) rawH to rawW else rawW to rawH
            VideoMetadata(name, duration, w, h)
        } catch (_: Throwable) {
            VideoMetadata(name, 12_000L, 1080, 1920)
        } finally {
            runCatching { retriever.release() }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopStagePreviewClock()
        exportJob?.cancel()
        transcriptionJob?.cancel()
    }
}
