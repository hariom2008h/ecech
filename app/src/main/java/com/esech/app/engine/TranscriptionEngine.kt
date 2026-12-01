package com.esech.app.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import com.esech.app.model.CaptionCue
import com.esech.app.model.CaptionWord
import java.io.File
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

enum class TranscriptionLanguage(
    val displayName: String,
    val whisperCode: String,
    val hint: String,
) {
    AUTO("Auto Detect", "auto", "Detects Hindi, Hinglish & English"),
    HINDI_DEVANAGARI("Hindi (हिन्दी)", "hi", "Outputs Devanagari script"),
    HINGLISH("Hinglish", "hi-Latn", "Hindi speech in Roman script"),
    ENGLISH("English", "en", "Standard English transcription"),
}

data class WhisperModelInfo(
    val fileName: String,
    val filePath: String,
    val sizeBytes: Long,
)

sealed interface TranscriptionStatus {
    data object Idle : TranscriptionStatus
    data class Preparing(val message: String) : TranscriptionStatus
    data class Processing(val progress: Float, val message: String) : TranscriptionStatus
    data class Completed(val cues: List<CaptionCue>, val summary: String) : TranscriptionStatus
    data class RequiresNativeBridge(
        val modelLoaded: Boolean,
        val nativeLibraryPresent: Boolean,
        val detail: String,
    ) : TranscriptionStatus
    data class Error(val message: String) : TranscriptionStatus
}

/**
 * Clean offline transcription contract designed for plug-and-play native whisper.cpp (JNI)
 * integration supporting Hindi Devanagari, Hinglish, and English completely on-device.
 */
interface TranscriptionEngine {
    val engineName: String
    fun isNativeLibraryLoaded(): Boolean
    fun listInstalledModels(): List<WhisperModelInfo>
    fun importModelFile(uri: Uri): Result<WhisperModelInfo>
    fun transcribeVideo(
        videoUri: Uri,
        language: TranscriptionLanguage,
        modelPath: String?,
    ): Flow<TranscriptionStatus>
}

/**
 * Production whisper.cpp JNI bridge implementation.
 *
 * To activate native inference in a local CMake/NDK build:
 * 1. Add whisper.cpp as a CMake submodule under app/src/main/cpp/whisper.cpp
 * 2. Build shared library `libwhisper_jni.so` exporting the 3 JNI symbols in [WhisperJniBridge]
 * 3. Drop any quantized GGML model (e.g. ggml-base.bin / ggml-small-q5_1.bin) via the in-app Model Picker.
 */
object WhisperJniBridge {
    val isLoaded: Boolean = try {
        System.loadLibrary("whisper_jni")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    external fun nativeInitContext(modelPath: String): Long
    external fun nativeTranscribePcm16k(
        contextPtr: Long,
        monoFloatPcm: FloatArray,
        languageCode: String,
        enableWordTimestamps: Boolean,
    ): String
    external fun nativeFreeContext(contextPtr: Long)
}

class WhisperCppTranscriptionEngine(
    private val context: Context,
) : TranscriptionEngine {

    override val engineName: String = "whisper.cpp (On-Device JNI)"

    private val modelsDir: File = File(context.filesDir, "whisper_models").apply { mkdirs() }

    override fun isNativeLibraryLoaded(): Boolean = WhisperJniBridge.isLoaded

    override fun listInstalledModels(): List<WhisperModelInfo> =
        modelsDir.listFiles { f -> f.isFile && f.extension.equals("bin", ignoreCase = true) }
            ?.sortedBy { it.name.lowercase() }
            ?.map { WhisperModelInfo(it.name, it.absolutePath, it.length()) }
            .orEmpty()

    override fun importModelFile(uri: Uri): Result<WhisperModelInfo> = runCatching {
        val rawName = context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            ?: "ggml-model.bin"

        require(rawName.endsWith(".bin", ignoreCase = true)) {
            "Select a whisper.cpp GGML .bin model file (e.g., ggml-base.bin)."
        }
        val safeName = rawName.replace(Regex("""[^A-Za-z0-9._-]"""), "_")
        val dest = File(modelsDir, safeName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Could not read selected model file.")

        WhisperModelInfo(dest.name, dest.absolutePath, dest.length())
    }

    override fun transcribeVideo(
        videoUri: Uri,
        language: TranscriptionLanguage,
        modelPath: String?,
    ): Flow<TranscriptionStatus> = flow {
        val nativeReady = isNativeLibraryLoaded()
        val modelExists = modelPath != null && File(modelPath).exists()

        if (!nativeReady || !modelExists) {
            val detail = when {
                !nativeReady && !modelExists ->
                    "Connect libwhisper_jni.so in your NDK build and import a GGML .bin model (e.g. ggml-base.bin) for full offline speech recognition. You can also run Offline Voice-Activity Timing below to auto-segment your audio track."
                !nativeReady ->
                    "GGML model ready on device. Compile whisper.cpp as libwhisper_jni.so to run native JNI decoding, or use Offline Voice-Activity Timing below."
                else ->
                    "Native whisper.cpp bridge is loaded! Import a GGML .bin model file from device storage to begin offline transcription."
            }
            emit(
                TranscriptionStatus.RequiresNativeBridge(
                    modelLoaded = modelExists,
                    nativeLibraryPresent = nativeReady,
                    detail = detail,
                ),
            )
            return@flow
        }

        emit(TranscriptionStatus.Preparing("Extracting 16 kHz mono PCM audio from video…"))
        val pcmResult = runCatching { extractMono16kPcm(videoUri) }
        val pcm = pcmResult.getOrElse { err ->
            emit(TranscriptionStatus.Error("Audio extraction failed: ${err.message}"))
            return@flow
        }

        emit(TranscriptionStatus.Processing(0.35f, "Loading GGML model for ${language.displayName}…"))
        val ctxPtr = WhisperJniBridge.nativeInitContext(modelPath!!)
        if (ctxPtr == 0L) {
            emit(TranscriptionStatus.Error("whisper.cpp failed to initialize model at $modelPath"))
            return@flow
        }

        try {
            emit(TranscriptionStatus.Processing(0.65f, "Decoding speech offline via whisper.cpp…"))
            val srtOutput = WhisperJniBridge.nativeTranscribePcm16k(
                contextPtr = ctxPtr,
                monoFloatPcm = pcm,
                languageCode = language.whisperCode,
                enableWordTimestamps = true,
            )
            val parsedCues = SubtitleCodec.parse(srtOutput)
            emit(
                TranscriptionStatus.Completed(
                    cues = parsedCues,
                    summary = "Transcribed ${parsedCues.size} cues (${language.displayName})",
                ),
            )
        } catch (t: Throwable) {
            emit(TranscriptionStatus.Error("Whisper JNI decoding error: ${t.message}"))
        } finally {
            WhisperJniBridge.nativeFreeContext(ctxPtr)
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Real offline audio-energy voice-activity detector (VAD) using Android MediaExtractor + MediaCodec.
     * Detects speech bursts in the imported video's audio track and maps existing cues (or creates
     * editable timed cue slots) directly to the actual spoken segments.
     */
    fun alignOrDetectSpeechSegments(
        videoUri: Uri,
        existingTexts: List<String>,
    ): Flow<TranscriptionStatus> = flow {
        emit(TranscriptionStatus.Preparing("Analyzing video audio track offline…"))
        val segments = runCatching { detectAudioEnergySegments(videoUri) }.getOrElse { err ->
            emit(TranscriptionStatus.Error("Could not analyze audio track: ${err.message}"))
            return@flow
        }

        if (segments.isEmpty()) {
            emit(TranscriptionStatus.Error("No audio track or audible speech bursts found in this video."))
            return@flow
        }

        emit(TranscriptionStatus.Processing(0.85f, "Building ${segments.size} timed caption segments…"))
        val cues = segments.mapIndexed { idx, (startMs, endMs) ->
            val text = existingTexts.getOrNull(idx)?.takeIf { it.isNotBlank() }
                ?: "Line ${idx + 1} (tap to edit)"
            CaptionCue(
                id = UUID.randomUUID().toString(),
                startMs = startMs,
                endMs = endMs,
                words = SubtitleCodec.createTimedWords(text, startMs, endMs),
            )
        }
        emit(
            TranscriptionStatus.Completed(
                cues = cues,
                summary = "Detected ${cues.size} speech segments directly from video audio",
            ),
        )
    }.flowOn(Dispatchers.IO)

    private fun extractMono16kPcm(uri: Uri): FloatArray {
        val extractor = MediaExtractor()
        extractor.setDataSource(context, uri, null)
        var audioTrackIndex = -1
        var audioFormat: MediaFormat? = null

        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) {
                audioTrackIndex = i
                audioFormat = fmt
                break
            }
        }
        require(audioTrackIndex >= 0 && audioFormat != null) { "No audio track found in video." }

        extractor.selectTrack(audioTrackIndex)
        val mime = audioFormat.getString(MediaFormat.KEY_MIME)!!
        val sampleRate = audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channels = audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(audioFormat, null, null, 0)
        codec.start()

        val monoSamples = ArrayList<Float>(sampleRate * 10)
        val bufferInfo = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false

        try {
            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx) ?: continue
                        val read = extractor.readSampleData(inBuf, 0)
                        if (read < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, read, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        while (shortBuf.remaining() >= channels) {
                            var sum = 0f
                            for (c in 0 until channels) {
                                sum += shortBuf.get() / 32768f
                            }
                            monoSamples.add(sum / channels)
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }
        } finally {
            codec.stop()
            codec.release()
            extractor.release()
        }

        // Linear resample to 16 kHz for whisper.cpp
        if (sampleRate == 16_000) return monoSamples.toFloatArray()
        val ratio = sampleRate.toDouble() / 16_000.0
        val outLen = (monoSamples.size / ratio).toInt().coerceAtLeast(1)
        return FloatArray(outLen) { i ->
            val srcPos = (i * ratio).toInt().coerceIn(0, monoSamples.lastIndex.coerceAtLeast(0))
            monoSamples.getOrElse(srcPos) { 0f }
        }
    }

    private fun detectAudioEnergySegments(uri: Uri): List<Pair<Long, Long>> {
        val pcm = extractMono16kPcm(uri)
        if (pcm.isEmpty()) return emptyList()

        val windowSamples = 16_000 / 10 // 100ms windows
        val windowRms = ArrayList<Float>(pcm.size / windowSamples + 1)
        var offset = 0
        while (offset < pcm.size) {
            val end = (offset + windowSamples).coerceAtMost(pcm.size)
            var sumSq = 0.0
            for (i in offset until end) {
                val v = abs(pcm[i])
                sumSq += v * v
            }
            windowRms.add(sqrt(sumSq / (end - offset).coerceAtLeast(1)).toFloat())
            offset = end
        }

        val sorted = windowRms.sorted()
        val noiseFloor = sorted.getOrElse((sorted.size * 0.25).toInt()) { 0.01f }
        val peak = sorted.lastOrNull() ?: 0.1f
        val threshold = (noiseFloor + (peak - noiseFloor) * 0.16f).coerceAtLeast(0.015f)

        val segments = mutableListOf<Pair<Long, Long>>()
        var segStart = -1
        var silenceRun = 0

        for (i in windowRms.indices) {
            val active = windowRms[i] >= threshold
            if (active) {
                if (segStart == -1) segStart = i
                silenceRun = 0
            } else if (segStart != -1) {
                silenceRun++
                if (silenceRun >= 4) { // 400ms pause ends cue
                    val startMs = segStart * 100L
                    val endMs = ((i - silenceRun + 1) * 100L).coerceAtLeast(startMs + 600L)
                    segments.add(startMs to endMs)
                    segStart = -1
                    silenceRun = 0
                }
            }
        }
        if (segStart != -1) {
            val startMs = segStart * 100L
            val endMs = (windowRms.size * 100L).coerceAtLeast(startMs + 600L)
            segments.add(startMs to endMs)
        }
        return segments
    }
}
