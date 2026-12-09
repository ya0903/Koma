package com.koma.client.ui.reader.common

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.readerDataStore: DataStore<Preferences> by preferencesDataStore(name = "reader_prefs")

/** Theme options for EPUB reader */
enum class EpubTheme(val label: String, val bgColor: String, val textColor: String) {
    LIGHT("Light", "#FFFFFF", "#1C1B1F"),
    SEPIA("Sepia", "#F5E6C8", "#3D2B1F"),
    DARK("Dark", "#1C1B1F", "#E6E1E5"),
    KOMA_NAVY("Koma Navy", "#0D1B2A", "#B0C4DE"),
}

/** Font family options for EPUB reader */
enum class EpubFontFamily(val label: String, val cssValue: String) {
    SYSTEM("System Default", "system-ui, sans-serif"),
    SERIF("Serif", "Georgia, 'Times New Roman', serif"),
    SANS_SERIF("Sans Serif", "'Segoe UI', Roboto, 'Helvetica Neue', sans-serif"),
    MONOSPACE("Monospace", "'Courier New', Courier, monospace"),
}

@Singleton
class ReaderPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    // Image reader keys
    private val fitModeKey = stringPreferencesKey("fit_mode")
    private val directionKey = stringPreferencesKey("reading_direction")
    private val layoutKey = stringPreferencesKey("page_layout")
    private val keepScreenOnKey = stringPreferencesKey("keep_screen_on")
    private val tapZonesKey = stringPreferencesKey("tap_zones")
    private val invertTapsKey = stringPreferencesKey("invert_taps")
    private val backgroundKey = stringPreferencesKey("reader_background")
    private val cropBordersKey = stringPreferencesKey("crop_borders")
    private val doubleTapZoomKey = stringPreferencesKey("double_tap_zoom")
    private val animatePagesKey = stringPreferencesKey("animate_page_turns")
    private val showPageNumberKey = stringPreferencesKey("show_page_number")
    private val volumeKeysKey = stringPreferencesKey("volume_keys")
    private val showTapHintKey = stringPreferencesKey("show_tap_hint")
    private val webtoonPaddingKey = stringPreferencesKey("webtoon_padding")

    // EPUB reader keys
    private val epubFontFamilyKey = stringPreferencesKey("epub_font_family")
    private val epubFontSizeKey = stringPreferencesKey("epub_font_size")
    private val epubLineHeightKey = stringPreferencesKey("epub_line_height")
    private val epubMarginKey = stringPreferencesKey("epub_margin")
    private val epubThemeKey = stringPreferencesKey("epub_theme")
    private val epubJustifiedKey = stringPreferencesKey("epub_justified")
    private val epubOverridePublisherFontKey = stringPreferencesKey("epub_override_publisher_font")

    // --- Image reader preferences ---

    val fitMode: Flow<FitMode> = context.readerDataStore.data.map { prefs ->
        prefs[fitModeKey]?.let { runCatching { FitMode.valueOf(it) }.getOrNull() } ?: FitMode.SCREEN
    }

    val readingDirection: Flow<ReadingDirection> = context.readerDataStore.data.map { prefs ->
        prefs[directionKey]?.let { runCatching { ReadingDirection.valueOf(it) }.getOrNull() } ?: ReadingDirection.LTR
    }

    val pageLayout: Flow<PageLayout> = context.readerDataStore.data.map { prefs ->
        prefs[layoutKey]?.let { runCatching { PageLayout.valueOf(it) }.getOrNull() } ?: PageLayout.SINGLE
    }

    val keepScreenOn: Flow<Boolean> = context.readerDataStore.data.map { prefs ->
        prefs[keepScreenOnKey]?.toBooleanStrictOrNull() ?: true
    }

    suspend fun setFitMode(mode: FitMode) {
        context.readerDataStore.edit { it[fitModeKey] = mode.name }
    }

    suspend fun setReadingDirection(dir: ReadingDirection) {
        context.readerDataStore.edit { it[directionKey] = dir.name }
    }

    suspend fun setPageLayout(layout: PageLayout) {
        context.readerDataStore.edit { it[layoutKey] = layout.name }
    }

    suspend fun setKeepScreenOn(on: Boolean) {
        context.readerDataStore.edit { it[keepScreenOnKey] = on.toString() }
    }

    /** One snapshot of every image-reader preference. */
    val imageConfig: Flow<ImageReaderConfig> = context.readerDataStore.data.map { p ->
        val d = ImageReaderConfig()
        ImageReaderConfig(
            fitMode = p[fitModeKey]?.let { runCatching { FitMode.valueOf(it) }.getOrNull() } ?: d.fitMode,
            readingDirection = p[directionKey]?.let { runCatching { ReadingDirection.valueOf(it) }.getOrNull() } ?: d.readingDirection,
            pageLayout = p[layoutKey]?.let { runCatching { PageLayout.valueOf(it) }.getOrNull() } ?: d.pageLayout,
            keepScreenOn = p[keepScreenOnKey]?.toBooleanStrictOrNull() ?: d.keepScreenOn,
            tapZones = p[tapZonesKey]?.let { runCatching { TapZoneLayout.valueOf(it) }.getOrNull() } ?: d.tapZones,
            invertTaps = p[invertTapsKey]?.toBooleanStrictOrNull() ?: d.invertTaps,
            background = p[backgroundKey]?.let { runCatching { ReaderBackground.valueOf(it) }.getOrNull() } ?: d.background,
            cropBorders = p[cropBordersKey]?.toBooleanStrictOrNull() ?: d.cropBorders,
            doubleTapZoom = p[doubleTapZoomKey]?.toBooleanStrictOrNull() ?: d.doubleTapZoom,
            animatePageTurns = p[animatePagesKey]?.toBooleanStrictOrNull() ?: d.animatePageTurns,
            showPageNumber = p[showPageNumberKey]?.toBooleanStrictOrNull() ?: d.showPageNumber,
            volumeKeys = p[volumeKeysKey]?.toBooleanStrictOrNull() ?: d.volumeKeys,
            showTapHint = p[showTapHintKey]?.toBooleanStrictOrNull() ?: d.showTapHint,
            webtoonPadding = p[webtoonPaddingKey]?.toIntOrNull()?.coerceIn(0, 25) ?: d.webtoonPadding,
        )
    }

    suspend fun setTapZones(v: TapZoneLayout) = context.readerDataStore.edit { it[tapZonesKey] = v.name }
    suspend fun setInvertTaps(v: Boolean) = context.readerDataStore.edit { it[invertTapsKey] = v.toString() }
    suspend fun setBackground(v: ReaderBackground) = context.readerDataStore.edit { it[backgroundKey] = v.name }
    suspend fun setCropBorders(v: Boolean) = context.readerDataStore.edit { it[cropBordersKey] = v.toString() }
    suspend fun setDoubleTapZoom(v: Boolean) = context.readerDataStore.edit { it[doubleTapZoomKey] = v.toString() }
    suspend fun setAnimatePageTurns(v: Boolean) = context.readerDataStore.edit { it[animatePagesKey] = v.toString() }
    suspend fun setShowPageNumber(v: Boolean) = context.readerDataStore.edit { it[showPageNumberKey] = v.toString() }
    suspend fun setVolumeKeys(v: Boolean) = context.readerDataStore.edit { it[volumeKeysKey] = v.toString() }
    suspend fun setShowTapHint(v: Boolean) = context.readerDataStore.edit { it[showTapHintKey] = v.toString() }
    suspend fun setWebtoonPadding(v: Int) = context.readerDataStore.edit { it[webtoonPaddingKey] = v.coerceIn(0, 25).toString() }

    // --- EPUB reader preferences ---

    val epubFontFamily: Flow<EpubFontFamily> = context.readerDataStore.data.map { prefs ->
        prefs[epubFontFamilyKey]?.let { runCatching { EpubFontFamily.valueOf(it) }.getOrNull() }
            ?: EpubFontFamily.SYSTEM
    }

    val epubFontSize: Flow<Int> = context.readerDataStore.data.map { prefs ->
        prefs[epubFontSizeKey]?.toIntOrNull() ?: 18
    }

    val epubLineHeight: Flow<Float> = context.readerDataStore.data.map { prefs ->
        prefs[epubLineHeightKey]?.toFloatOrNull() ?: 1.6f
    }

    val epubMargin: Flow<Int> = context.readerDataStore.data.map { prefs ->
        prefs[epubMarginKey]?.toIntOrNull() ?: 16
    }

    val epubTheme: Flow<EpubTheme> = context.readerDataStore.data.map { prefs ->
        prefs[epubThemeKey]?.let { runCatching { EpubTheme.valueOf(it) }.getOrNull() }
            ?: EpubTheme.LIGHT
    }

    val epubJustified: Flow<Boolean> = context.readerDataStore.data.map { prefs ->
        prefs[epubJustifiedKey]?.toBooleanStrictOrNull() ?: true
    }

    val epubOverridePublisherFont: Flow<Boolean> = context.readerDataStore.data.map { prefs ->
        prefs[epubOverridePublisherFontKey]?.toBooleanStrictOrNull() ?: false
    }

    suspend fun setEpubFontFamily(family: EpubFontFamily) {
        context.readerDataStore.edit { it[epubFontFamilyKey] = family.name }
    }

    suspend fun setEpubFontSize(size: Int) {
        context.readerDataStore.edit { it[epubFontSizeKey] = size.toString() }
    }

    suspend fun setEpubLineHeight(height: Float) {
        context.readerDataStore.edit { it[epubLineHeightKey] = height.toString() }
    }

    suspend fun setEpubMargin(margin: Int) {
        context.readerDataStore.edit { it[epubMarginKey] = margin.toString() }
    }

    suspend fun setEpubTheme(theme: EpubTheme) {
        context.readerDataStore.edit { it[epubThemeKey] = theme.name }
    }

    suspend fun setEpubJustified(justified: Boolean) {
        context.readerDataStore.edit { it[epubJustifiedKey] = justified.toString() }
    }

    suspend fun setEpubOverridePublisherFont(override: Boolean) {
        context.readerDataStore.edit { it[epubOverridePublisherFontKey] = override.toString() }
    }
}
