package com.esech.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.esech.app.engine.FontRegistry
import com.esech.app.engine.GraphemeSplitter
import com.esech.app.model.CaptionPreset
import com.esech.app.model.CaptionPresetId
import com.esech.app.model.GraphemeStyle
import com.esech.app.ui.theme.AmberContainer
import com.esech.app.ui.theme.AmberGold
import com.esech.app.ui.theme.AmberOnContainer
import com.esech.app.ui.theme.CinemaSwatches
import com.esech.app.ui.theme.ObsidianCard
import com.esech.app.ui.theme.ObsidianElevated
import com.esech.app.ui.theme.ObsidianOutline
import com.esech.app.ui.theme.ObsidianVoid
import com.esech.app.ui.theme.StudioIvory
import com.esech.app.ui.theme.StudioMist
import com.esech.app.ui.theme.StudioMuted
import com.esech.app.viewmodel.StudioUiState
import kotlin.math.roundToInt

@Composable
fun PresetsPanel(
    uiState: StudioUiState,
    onSelectPreset: (CaptionPresetId) -> Unit,
    onApplyFirstLetterSerif: () -> Unit,
    onApplyKineticMix: () -> Unit,
    onResetCharStyles: () -> Unit,
    onVerticalPositionChange: (Float) -> Unit,
    onBaseFontSizeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1-Tap Per-Character Presets Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OneTapCharacterPresetButton(
                title = "1st-Letter Serif",
                subtitle = "Drop-cap italic gold",
                onClick = onApplyFirstLetterSerif,
                modifier = Modifier
                    .weight(1f)
                    .testTag("preset_first_letter_serif_button"),
            )
            OneTapCharacterPresetButton(
                title = "Kinetic Mix",
                subtitle = "Per-char rhythm & tilt",
                onClick = onApplyKineticMix,
                modifier = Modifier
                    .weight(1f)
                    .testTag("preset_kinetic_mix_button"),
            )
            Surface(
                onClick = onResetCharStyles,
                shape = RoundedCornerShape(12.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, ObsidianOutline),
                modifier = Modifier
                    .height(50.dp)
                    .testTag("reset_char_styles_button"),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reset per-character styles",
                        tint = StudioMist,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // 6 Cinema-Graded Presets (2-column compact visual grid)
        Text(
            text = "CINEMA-GRADED PRESETS (60-30-10)",
            style = MaterialTheme.typography.labelSmall,
            color = StudioMuted,
        )

        val rows = remember { CaptionPreset.all.chunked(2) }
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { preset ->
                    val isSelected = uiState.layout.presetId == preset.id
                    PresetCard(
                        preset = preset,
                        isSelected = isSelected,
                        onClick = { onSelectPreset(preset.id) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("preset_card_${preset.id.name.lowercase()}"),
                    )
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }

        // Caption Position & Base Size Sliders
        StudioSliderRow(
            label = "Vertical Position",
            valueLabel = "${(uiState.layout.verticalPosition * 100).roundToInt()}%",
            value = uiState.layout.verticalPosition,
            valueRange = 0.16f..0.86f,
            onValueChange = onVerticalPositionChange,
            testTag = "vertical_position_slider",
        )
        StudioSliderRow(
            label = "Base Font Size",
            valueLabel = "${uiState.layout.baseFontSizeSp.roundToInt()} sp",
            value = uiState.layout.baseFontSizeSp,
            valueRange = 16f..46f,
            onValueChange = onBaseFontSizeChange,
            testTag = "base_font_size_slider",
        )
    }
}

@Composable
private fun OneTapCharacterPresetButton(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = AmberContainer,
        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.55f)),
        modifier = modifier.height(50.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = AmberGold,
                modifier = Modifier.size(16.dp),
            )
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = AmberOnContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioMist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PresetCard(
    preset: CaptionPreset,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(13.dp),
        color = if (isSelected) ObsidianCard else ObsidianElevated,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) AmberGold else ObsidianOutline,
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    preset.previewSwatches.forEach { argb ->
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(0.5.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                        )
                    }
                }
                if (isSelected) {
                    Text(
                        text = "ACTIVE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = AmberGold,
                    )
                }
            }
            Text(
                text = preset.name,
                style = MaterialTheme.typography.titleSmall,
                color = StudioIvory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = preset.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = StudioMist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun PerCharacterStylePanel(
    uiState: StudioUiState,
    fontRegistry: FontRegistry,
    onSelectWord: (String) -> Unit,
    onSelectGrapheme: (Int?) -> Unit,
    onUpdateStyle: ((GraphemeStyle) -> GraphemeStyle) -> Unit,
    onImportFontClick: () -> Unit,
    onResetCueStyles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeCue = uiState.selectedCue
    val selectedWord = uiState.selectedWord

    if (activeCue == null || selectedWord == null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Add or import a caption cue in the Script tab to style words & characters.",
                style = MaterialTheme.typography.bodyMedium,
                color = StudioMist,
            )
        }
        return
    }

    val clusters = remember(selectedWord.text) { GraphemeSplitter.split(selectedWord.text) }
    val activeStyle: GraphemeStyle = if (uiState.selectedGraphemeIndex == null) {
        selectedWord.wordStyle
    } else {
        selectedWord.graphemeStyles[uiState.selectedGraphemeIndex] ?: selectedWord.wordStyle
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. Word Selector Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "1. SELECT WORD",
                style = MaterialTheme.typography.labelSmall,
                color = StudioMuted,
            )
            Text(
                text = if (uiState.selectedGraphemeIndex == null) "Editing Whole Word" else "Editing Cluster #${uiState.selectedGraphemeIndex + 1}",
                style = MaterialTheme.typography.labelSmall,
                color = AmberGold,
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(end = 8.dp),
        ) {
            items(activeCue.words, key = { it.id }) { word ->
                val isSelected = word.id == selectedWord.id
                val hasCustom = !word.wordStyle.isEmpty() || word.graphemeStyles.isNotEmpty()
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectWord(word.id) },
                    label = {
                        Text(
                            text = if (hasCustom) "${word.text} •" else word.text,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = ObsidianElevated,
                        selectedContainerColor = AmberContainer,
                        labelColor = StudioIvory,
                        selectedLabelColor = AmberOnContainer,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = ObsidianOutline,
                        selectedBorderColor = AmberGold,
                    ),
                    modifier = Modifier.testTag("style_word_chip_${word.id}"),
                )
            }
        }

        // 2. Grapheme Cluster Strip (Devanagari matra-safe via BreakIterator)
        Text(
            text = "2. TAP CHARACTER / DEVANAGARI CLUSTER",
            style = MaterialTheme.typography.labelSmall,
            color = StudioMuted,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Whole Word chip
            val allSelected = uiState.selectedGraphemeIndex == null
            Surface(
                onClick = { onSelectGrapheme(null) },
                shape = RoundedCornerShape(10.dp),
                color = if (allSelected) AmberGold else ObsidianCard,
                border = BorderStroke(1.dp, if (allSelected) AmberGold else ObsidianOutline),
                modifier = Modifier
                    .height(44.dp)
                    .testTag("grapheme_whole_word_chip"),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "ALL",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (allSelected) ObsidianVoid else StudioIvory,
                    )
                }
            }

            clusters.forEach { cluster ->
                val isClusterSelected = uiState.selectedGraphemeIndex == cluster.index
                val isStyled = selectedWord.graphemeStyles.containsKey(cluster.index)
                Surface(
                    onClick = { onSelectGrapheme(cluster.index) },
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        isClusterSelected -> AmberGold
                        isStyled -> AmberContainer
                        else -> ObsidianElevated
                    },
                    border = BorderStroke(
                        width = if (isClusterSelected) 1.5.dp else 1.dp,
                        color = if (isClusterSelected || isStyled) AmberGold else ObsidianOutline,
                    ),
                    modifier = Modifier
                        .size(minWidth = 44.dp, minHeight = 44.dp)
                        .testTag("grapheme_tile_${cluster.index}"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cluster.text,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isClusterSelected) ObsidianVoid else StudioIvory,
                        )
                    }
                }
            }
        }

        // 3. Font Family Picker + Custom .TTF/.OTF Import
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "FONT FAMILY",
                style = MaterialTheme.typography.labelSmall,
                color = StudioMuted,
            )
            Surface(
                onClick = onImportFontClick,
                shape = RoundedCornerShape(8.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.55f)),
                modifier = Modifier.testTag("import_font_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Import .TTF/.OTF",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberGold,
                    )
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(uiState.availableFonts, key = { it.id }) { font ->
                val selected = activeStyle.fontId == font.id
                val family = remember(font.id, uiState.availableFonts) {
                    fontRegistry.getComposeFontFamily(font.id, uiState.availableFonts)
                }
                Surface(
                    onClick = { onUpdateStyle { it.copy(fontId = font.id) } },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) AmberContainer else ObsidianElevated,
                    border = BorderStroke(1.dp, if (selected) AmberGold else ObsidianOutline),
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("font_chip_${font.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Aa",
                            fontFamily = family,
                            fontSize = 15.sp,
                            color = AmberGold,
                        )
                        Text(
                            text = font.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (selected) AmberOnContainer else StudioIvory,
                        )
                    }
                }
            }
        }

        // 4. Quick Formatting Toggles (Bold / Italic / Clear)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val isBold = activeStyle.isBold == true
            val isItalic = activeStyle.isItalic == true
            StyleToggleButton(
                label = "Bold",
                icon = Icons.Rounded.FormatBold,
                active = isBold,
                onClick = { onUpdateStyle { it.copy(isBold = !(it.isBold ?: false)) } },
                modifier = Modifier
                    .weight(1f)
                    .testTag("toggle_bold_button"),
            )
            StyleToggleButton(
                label = "Italic",
                icon = Icons.Rounded.FormatItalic,
                active = isItalic,
                onClick = { onUpdateStyle { it.copy(isItalic = !(it.isItalic ?: false)) } },
                modifier = Modifier
                    .weight(1f)
                    .testTag("toggle_italic_button"),
            )
            StyleToggleButton(
                label = "Reset",
                icon = Icons.Rounded.Refresh,
                active = false,
                onClick = onResetCueStyles,
                modifier = Modifier
                    .weight(0.85f)
                    .testTag("style_reset_button"),
            )
        }

        // 5. Precision Per-Character Sliders (Size Scale, Tilt Angle, Glow Radius)
        val sizeScale = activeStyle.sizeScale ?: 1.0f
        StudioSliderRow(
            label = "Size Scale",
            valueLabel = String.format("%.2fx", sizeScale),
            value = sizeScale,
            valueRange = 0.65f..2.0f,
            onValueChange = { v -> onUpdateStyle { it.copy(sizeScale = v) } },
            testTag = "char_size_scale_slider",
        )

        val tilt = activeStyle.tiltDegrees ?: 0f
        StudioSliderRow(
            label = "Tilt Angle",
            valueLabel = "${tilt.roundToInt()}°",
            value = tilt,
            valueRange = -22f..22f,
            onValueChange = { v -> onUpdateStyle { it.copy(tiltDegrees = v) } },
            testTag = "char_tilt_slider",
        )

        val glowRadius = activeStyle.glowRadius ?: 0f
        StudioSliderRow(
            label = "Glow Shadow",
            valueLabel = "${glowRadius.roundToInt()} px",
            value = glowRadius,
            valueRange = 0f..22f,
            onValueChange = { v ->
                onUpdateStyle {
                    it.copy(
                        glowRadius = v,
                        glowColorArgb = it.glowColorArgb ?: if (v > 0.5f) 0xCCF59E0B.toInt() else null,
                    )
                }
            },
            testTag = "char_glow_slider",
        )

        // 6. Cinema Swatch Rows (Text Color, Highlight Pill, Glow Color)
        ColorSwatchRow(
            title = "TEXT COLOR",
            swatches = CinemaSwatches.textColors,
            selectedArgb = activeStyle.colorArgb,
            onSelect = { argb -> onUpdateStyle { it.copy(colorArgb = argb) } },
        )
        ColorSwatchRow(
            title = "HIGHLIGHT PILL",
            swatches = CinemaSwatches.pillColors,
            selectedArgb = activeStyle.highlightPillColorArgb,
            onSelect = { argb ->
                onUpdateStyle { it.copy(highlightPillColorArgb = if (argb == 0) null else argb) }
            },
        )
        ColorSwatchRow(
            title = "GLOW COLOR",
            swatches = CinemaSwatches.glowColors,
            selectedArgb = activeStyle.glowColorArgb,
            onSelect = { argb ->
                onUpdateStyle {
                    it.copy(
                        glowColorArgb = if (argb == 0) null else argb,
                        glowRadius = if (argb == 0) 0f else (it.glowRadius ?: 8f).coerceAtLeast(6f),
                    )
                }
            },
        )
    }
}

@Composable
private fun StyleToggleButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) AmberGold else ObsidianElevated,
        border = BorderStroke(1.dp, if (active) AmberGold else ObsidianOutline),
        modifier = modifier.height(44.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) ObsidianVoid else StudioIvory,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) ObsidianVoid else StudioIvory,
            )
        }
    }
}

@Composable
private fun ColorSwatchRow(
    title: String,
    swatches: List<Pair<String, Int>>,
    selectedArgb: Int?,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = StudioMuted,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            swatches.forEach { (name, argb) ->
                val isSelected = selectedArgb == argb || (argb == 0 && selectedArgb == null)
                val isTransparent = argb == 0
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isTransparent) ObsidianCard else Color(argb))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) AmberGold else ObsidianOutline,
                            shape = CircleShape,
                        )
                        .clickable { onSelect(argb) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isTransparent) {
                        Text(
                            text = "∅",
                            fontSize = 13.sp,
                            color = StudioMist,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StudioSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = StudioMist,
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = AmberGold,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = AmberGold,
                activeTrackColor = AmberGold,
                inactiveTrackColor = ObsidianOutline,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .testTag(testTag),
        )
    }
}

private fun Modifier.size(minWidth: androidx.compose.ui.unit.Dp, minHeight: androidx.compose.ui.unit.Dp): Modifier =
    this.then(Modifier.height(minHeight))
