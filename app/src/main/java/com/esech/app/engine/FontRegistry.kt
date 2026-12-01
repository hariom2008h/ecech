package com.esech.app.engine

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import androidx.core.content.res.ResourcesCompat
import com.esech.app.model.CaptionFont
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Manages bundled studio fonts and user-imported .ttf/.otf font files stored privately offline.
 * Provides cached Android Typefaces for Canvas/Media3 rendering and Compose FontFamilies for UI.
 */
class FontRegistry(private val context: Context) {

    private val customFontsDir: File = File(context.filesDir, "esech_fonts").apply { mkdirs() }
    private val typefaceCache = ConcurrentHashMap<String, Typeface>()
    private val composeFamilyCache = ConcurrentHashMap<String, FontFamily>()

    fun loadAllFonts(): List<CaptionFont> {
        val custom = customFontsDir
            .listFiles { file ->
                file.isFile && (
                    file.extension.equals("ttf", ignoreCase = true) ||
                        file.extension.equals("otf", ignoreCase = true)
                    )
            }
            ?.sortedBy { it.name.lowercase() }
            ?.map { file ->
                val cleanName = file.nameWithoutExtension
                    .replace('_', ' ')
                    .replace('-', ' ')
                    .trim()
                    .ifEmpty { "Custom Font" }
                CaptionFont(
                    id = "custom_${file.name}",
                    displayName = cleanName,
                    category = "Imported",
                    resId = null,
                    filePath = file.absolutePath,
                )
            }
            .orEmpty()

        return CaptionFont.bundledFonts + custom
    }

    /**
     * Copies a user-selected .ttf or .otf file from SAF URI into private app storage so it
     * persists across restarts with zero runtime storage permissions.
     */
    fun importFontFromUri(uri: Uri): Result<CaptionFont> = runCatching {
        val displayName = resolveFileName(uri) ?: "custom_font_${System.currentTimeMillis()}.ttf"
        val ext = displayName.substringAfterLast('.', "ttf").lowercase()
        require(ext == "ttf" || ext == "otf") {
            "Please select a valid .ttf or .otf font file."
        }

        val sanitizedBase = displayName
            .substringBeforeLast('.')
            .replace(Regex("""[^A-Za-z0-9_-]"""), "_")
            .take(40)
            .ifEmpty { "custom_font" }

        val targetFile = File(customFontsDir, "${sanitizedBase}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            targetFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: error("Unable to open selected font file.")

        // Validate that Android can decode the typeface before keeping it
        val validated = Typeface.createFromFile(targetFile)
            ?: run {
                targetFile.delete()
                error("Corrupted or unsupported font file.")
            }

        val fontId = "custom_${targetFile.name}"
        typefaceCache[fontId] = validated
        composeFamilyCache[fontId] = FontFamily(validated)

        CaptionFont(
            id = fontId,
            displayName = sanitizedBase.replace('_', ' '),
            category = "Imported",
            resId = null,
            filePath = targetFile.absolutePath,
        )
    }

    fun getTypeface(fontId: String, availableFonts: List<CaptionFont> = loadAllFonts()): Typeface {
        typefaceCache[fontId]?.let { return it }

        val font = availableFonts.firstOrNull { it.id == fontId }
            ?: CaptionFont.bundledFonts.first()

        val loaded = when {
            font.resId != null -> {
                runCatching { ResourcesCompat.getFont(context, font.resId) }.getOrNull()
                    ?: Typeface.SANS_SERIF
            }
            font.filePath != null -> {
                val f = File(font.filePath)
                if (f.exists()) runCatching { Typeface.createFromFile(f) }.getOrNull() ?: Typeface.SANS_SERIF
                else Typeface.SANS_SERIF
            }
            else -> Typeface.SANS_SERIF
        }

        typefaceCache[fontId] = loaded
        return loaded
    }

    fun getComposeFontFamily(fontId: String, availableFonts: List<CaptionFont> = loadAllFonts()): FontFamily {
        composeFamilyCache[fontId]?.let { return it }
        val tf = getTypeface(fontId, availableFonts)
        val family = FontFamily(tf)
        composeFamilyCache[fontId] = family
        return family
    }

    private fun resolveFileName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: uri.lastPathSegment
    }
}
