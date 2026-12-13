package com.koma.client.ui.reader.common

/** Tap-zone presets (Mihon/KMReader-style). See [com.koma.client.ui.reader.image.tapActionAt]. */
enum class TapZoneLayout(val label: String) {
    L_SHAPE("L-shape"),
    KINDLE("Kindle"),
    EDGE("Edges"),
    LEFT_RIGHT("Left / right"),
    DISABLED("Off"),
}

enum class ReaderBackground(val label: String, val argb: Long?) {
    BLACK("Black", 0xFF000000),
    GRAY("Gray", 0xFF202124),
    WHITE("White", 0xFFFFFFFF),
    /** Follow app theme. */
    AUTO("Auto", null),
}

/** Everything the image reader needs from preferences, read as one snapshot. */
data class ImageReaderConfig(
    val fitMode: FitMode = FitMode.SCREEN,
    val readingDirection: ReadingDirection = ReadingDirection.LTR,
    val pageLayout: PageLayout = PageLayout.SINGLE,
    val keepScreenOn: Boolean = true,
    val tapZones: TapZoneLayout = TapZoneLayout.L_SHAPE,
    val invertTaps: Boolean = false,
    val background: ReaderBackground = ReaderBackground.BLACK,
    val cropBorders: Boolean = false,
    val doubleTapZoom: Boolean = true,
    val animatePageTurns: Boolean = true,
    val showPageNumber: Boolean = true,
    val volumeKeys: Boolean = true,
    val showTapHint: Boolean = true,
    /** Webtoon horizontal padding, percent of width per side (0–25). */
    val webtoonPadding: Int = 0,
)
