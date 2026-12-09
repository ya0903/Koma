package com.koma.client.ui.reader.image

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.koma.client.ui.reader.common.FitMode
import com.koma.client.ui.reader.common.ImageReaderConfig
import com.koma.client.ui.reader.common.PageLayout
import com.koma.client.ui.reader.common.ReaderBackground
import com.koma.client.ui.reader.common.ReadingDirection
import com.koma.client.ui.reader.common.TapZoneLayout
import com.koma.client.ui.theme.OverlineStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSettingsSheet(
    config: ImageReaderConfig,
    effectiveDirection: ReadingDirection,
    seriesDirection: ReadingDirection?,
    onDismiss: () -> Unit,
    onFitModeChange: (FitMode) -> Unit,
    onDirectionChange: (ReadingDirection) -> Unit,
    onLayoutChange: (PageLayout) -> Unit,
    onTapZonesChange: (TapZoneLayout) -> Unit,
    onInvertTapsChange: (Boolean) -> Unit,
    onBackgroundChange: (ReaderBackground) -> Unit,
    onCropBordersChange: (Boolean) -> Unit,
    onDoubleTapZoomChange: (Boolean) -> Unit,
    onAnimatePagesChange: (Boolean) -> Unit,
    onShowPageNumberChange: (Boolean) -> Unit,
    onVolumeKeysChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onShowTapHintChange: (Boolean) -> Unit,
    onWebtoonPaddingChange: (Int) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Reader", style = MaterialTheme.typography.headlineSmall)

            Group("Reading mode") {
                Segmented(
                    options = ReadingDirection.entries,
                    selected = effectiveDirection,
                    label = {
                        when (it) {
                            ReadingDirection.LTR -> "L → R"
                            ReadingDirection.RTL -> "Manga"
                            ReadingDirection.VERTICAL -> "Vertical"
                            ReadingDirection.WEBTOON -> "Webtoon"
                        }
                    },
                    onSelect = onDirectionChange,
                )
                if (seriesDirection != null) {
                    val name = when (seriesDirection) {
                        ReadingDirection.LTR -> "left to right"
                        ReadingDirection.RTL -> "manga (right to left)"
                        ReadingDirection.VERTICAL -> "vertical"
                        ReadingDirection.WEBTOON -> "webtoon"
                    }
                    Hint("The server says this series reads $name. Picking a mode here overrides it.")
                }
            }

            if (effectiveDirection != ReadingDirection.WEBTOON) {
                Group("Page layout") {
                    Segmented(
                        options = PageLayout.entries,
                        selected = config.pageLayout,
                        label = { it.label },
                        onSelect = onLayoutChange,
                        enabled = effectiveDirection.isHorizontal,
                    )
                    Hint("Auto shows spreads in landscape. Spreads keep the cover on its own, then pair pages like a printed volume.")
                }
                Group("Scale") {
                    Segmented(
                        options = listOf(FitMode.SCREEN, FitMode.WIDTH, FitMode.HEIGHT, FitMode.ORIGINAL),
                        selected = config.fitMode,
                        label = {
                            when (it) {
                                FitMode.SCREEN -> "Fit"
                                FitMode.WIDTH -> "Width"
                                FitMode.HEIGHT -> "Height"
                                FitMode.ORIGINAL -> "1:1"
                            }
                        },
                        onSelect = onFitModeChange,
                    )
                }
            } else {
                Group("Side padding · ${config.webtoonPadding}%") {
                    Slider(
                        value = config.webtoonPadding.toFloat(),
                        onValueChange = { onWebtoonPaddingChange(it.toInt()) },
                        valueRange = 0f..25f,
                        steps = 4,
                    )
                }
            }

            Group("Tap zones") {
                Segmented(
                    options = TapZoneLayout.entries,
                    selected = config.tapZones,
                    label = {
                        when (it) {
                            TapZoneLayout.L_SHAPE -> "L"
                            TapZoneLayout.KINDLE -> "Kindle"
                            TapZoneLayout.EDGE -> "Edge"
                            TapZoneLayout.LEFT_RIGHT -> "L / R"
                            TapZoneLayout.DISABLED -> "Off"
                        }
                    },
                    onSelect = onTapZonesChange,
                )
                ToggleRow("Invert tap zones", "Swap the previous / next sides", config.invertTaps, onInvertTapsChange)
                ToggleRow("Show the tap-zone guide", "Highlights where to tap. Shows once next time you open a book.", config.showTapHint, onShowTapHintChange)
            }

            Group("Background") {
                Segmented(
                    options = ReaderBackground.entries,
                    selected = config.background,
                    label = { it.label },
                    onSelect = onBackgroundChange,
                )
            }

            Group("Behaviour") {
                ToggleRow("Crop borders", "Trim white/black margins from scans", config.cropBorders, onCropBordersChange)
                ToggleRow("Double-tap to zoom", "Off makes single taps react instantly", config.doubleTapZoom, onDoubleTapZoomChange)
                ToggleRow("Animate page turns", null, config.animatePageTurns, onAnimatePagesChange)
                ToggleRow("Page number", "Small counter while reading", config.showPageNumber, onShowPageNumberChange)
                ToggleRow("Volume keys turn pages", null, config.volumeKeys, onVolumeKeysChange)
                ToggleRow("Keep screen on", null, config.keepScreenOn, onKeepScreenOnChange)
            }
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title.uppercase(), style = OverlineStyle, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Segmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    enabled: Boolean = true,
) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, opt ->
            SegmentedButton(
                selected = opt == selected,
                onClick = { onSelect(opt) },
                enabled = enabled,
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                icon = {},
                label = { Text(label(opt), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium) },
            )
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
    Spacer(Modifier.height(2.dp))
}
