package com.esech.app.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PorterDuff
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.esech.app.model.CaptionCue
import com.esech.app.model.CaptionFont
import com.esech.app.model.CaptionLayoutConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

sealed interface ExportState {
    data object Idle : ExportState
    data class Exporting(val progressPercent: Int, val stage: String) : ExportState
    data class Success(val displayName: String, val locationHint: String, val outputUri: Uri?) : ExportState
    data class Error(val message: String) : ExportState
}

/**
 * On-device Media3 Transformer exporter burning styled per-character captions frame-by-frame
 * onto the video via BitmapOverlay + OverlayEffect and saving playback-safe MP4 to Gallery.
 */
class VideoExportEngine(
    private val context: Context,
    private val renderer: CaptionCanvasRenderer,
) {
    @OptIn(UnstableApi::class)
    fun exportVideoToGallery(
        inputVideoUri: Uri,
        cues: List<CaptionCue>,
        layout: CaptionLayoutConfig,
        availableFonts: List<CaptionFont>,
    ): Flow<ExportState> = callbackFlow {
        val mainHandler = Handler(Looper.getMainLooper())
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outputFileName = "esech_$timestamp.mp4"
        val tempFile = File(context.cacheDir, outputFileName).apply {
            if (exists()) delete()
        }

        // Double-buffered BitmapOverlay ensures Media3 detects a fresh Bitmap reference per frame
        // for smooth dynamic animations (karaoke glide, pop bounce, typewriter) without per-frame allocation.
        val captionOverlay = object : BitmapOverlay() {
            private var frameWidth = 1080
            private var frameHeight = 1920
            private var bufferA: Bitmap? = null
            private var bufferB: Bitmap? = null
            private var useBufferA = true

            override fun configure(videoSize: Size) {
                super.configure(videoSize)
                frameWidth = videoSize.width.coerceAtLeast(2)
                frameHeight = videoSize.height.coerceAtLeast(2)
                recycleBuffers()
                bufferA = Bitmap.createBitmap(frameWidth, frameHeight, Bitmap.Config.ARGB_8888)
                bufferB = Bitmap.createBitmap(frameWidth, frameHeight, Bitmap.Config.ARGB_8888)
            }

            override fun getBitmap(presentationTimeUs: Long): Bitmap {
                val target = if (useBufferA) {
                    bufferA ?: Bitmap.createBitmap(frameWidth, frameHeight, Bitmap.Config.ARGB_8888).also { bufferA = it }
                } else {
                    bufferB ?: Bitmap.createBitmap(frameWidth, frameHeight, Bitmap.Config.ARGB_8888).also { bufferB = it }
                }
                useBufferA = !useBufferA

                val canvas = Canvas(target)
                canvas.drawColor(0, PorterDuff.Mode.CLEAR)
                val timeMs = presentationTimeUs / 1_000L
                renderer.drawFrame(
                    canvas = canvas,
                    frameWidth = frameWidth.toFloat(),
                    frameHeight = frameHeight.toFloat(),
                    currentTimeMs = timeMs,
                    cues = cues,
                    layout = layout,
                    availableFonts = availableFonts,
                    showSelectionHighlight = false,
                )
                return target
            }

            override fun release() {
                super.release()
                recycleBuffers()
            }

            private fun recycleBuffers() {
                bufferA?.takeIf { !it.isRecycled }?.recycle()
                bufferB?.takeIf { !it.isRecycled }?.recycle()
                bufferA = null
                bufferB = null
            }
        }

        val overlayEffect: Effect = OverlayEffect(listOf(captionOverlay))
        val editedMediaItem = EditedMediaItem.Builder(MediaItem.fromUri(inputVideoUri))
            .setEffects(Effects(/* audioProcessors = */ emptyList(), /* videoEffects = */ listOf(overlayEffect)))
            .build()

        var transformer: Transformer? = null
        var progressRunnable: Runnable? = null

        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                progressRunnable?.let { mainHandler.removeCallbacks(it) }
                trySend(ExportState.Exporting(98, "Saving MP4 to Gallery…"))
                val galleryResult = runCatching { saveTempMp4ToGallery(tempFile, outputFileName) }
                tempFile.delete()
                galleryResult.fold(
                    onSuccess = { savedUri ->
                        trySend(
                            ExportState.Success(
                                displayName = outputFileName,
                                locationHint = "Saved to Movies/esech/$outputFileName",
                                outputUri = savedUri,
                            ),
                        )
                    },
                    onFailure = { err ->
                        trySend(ExportState.Error("Rendered video, but Gallery save failed: ${err.message}"))
                    },
                )
                close()
            }

            override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException,
            ) {
                progressRunnable?.let { mainHandler.removeCallbacks(it) }
                tempFile.delete()
                trySend(
                    ExportState.Error(
                        exportException.localizedMessage ?: "Export failed during video encoding.",
                    ),
                )
                close()
            }
        }

        trySend(ExportState.Exporting(1, "Initializing Media3 Transformer…"))

        mainHandler.post {
            try {
                val builtTransformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(listener)
                    .build()
                transformer = builtTransformer
                builtTransformer.start(editedMediaItem, tempFile.absolutePath)

                val holder = ProgressHolder()
                val poller = object : Runnable {
                    override fun run() {
                        val state = builtTransformer.getProgress(holder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            val pct = holder.progress.coerceIn(1, 96)
                            trySend(ExportState.Exporting(pct, "Rendering caption frames ($pct%)…"))
                        }
                        mainHandler.postDelayed(this, 180L)
                    }
                }
                progressRunnable = poller
                mainHandler.postDelayed(poller, 180L)
            } catch (t: Throwable) {
                tempFile.delete()
                trySend(ExportState.Error("Failed to start export: ${t.message}"))
                close()
            }
        }

        awaitClose {
            mainHandler.post {
                progressRunnable?.let { mainHandler.removeCallbacks(it) }
                runCatching { transformer?.cancel() }
                tempFile.delete()
            }
        }
    }

    private fun saveTempMp4ToGallery(sourceFile: File, displayName: String): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/esech")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Unable to create MediaStore Gallery entry.")

        resolver.openOutputStream(uri)?.use { out ->
            sourceFile.inputStream().use { input ->
                input.copyTo(out)
            }
        } ?: error("Unable to write to Gallery output stream.")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val publishValues = ContentValues().apply {
                put(MediaStore.Video.Media.IS_PENDING, 0)
            }
            resolver.update(uri, publishValues, null, null)
        }
        return uri
    }

    fun writeSrtToUri(targetUri: Uri, cues: List<CaptionCue>): Result<Unit> = runCatching {
        val srtContent = SubtitleCodec.exportSrt(cues)
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
            out.write(srtContent.toByteArray(Charsets.UTF_8))
        } ?: error("Could not open destination file for SRT export.")
    }
}
