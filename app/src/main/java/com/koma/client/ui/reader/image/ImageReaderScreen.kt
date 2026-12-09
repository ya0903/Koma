package com.koma.client.ui.reader.image

import android.app.Activity
import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.size.Size
import com.koma.client.data.reader.LocalPageExtractor
import com.koma.client.data.server.MediaServerRegistry
import com.koma.client.domain.model.Book
import com.koma.client.domain.model.Bookmark
import com.koma.client.domain.model.DownloadState
import com.koma.client.domain.model.MediaType
import com.koma.client.domain.repo.BookmarkRepository
import com.koma.client.domain.repo.DownloadRepository
import com.koma.client.domain.repo.ReadProgressRepository
import com.koma.client.domain.repo.ServerRepository
import com.koma.client.domain.server.MediaServer
import com.koma.client.ui.components.CoverImage
import com.koma.client.ui.components.displayTitle
import com.koma.client.ui.reader.common.FitMode
import com.koma.client.ui.reader.common.ImageReaderConfig
import com.koma.client.ui.reader.common.PageLayout
import com.koma.client.ui.reader.common.ReaderBackground
import com.koma.client.ui.reader.common.ReaderPreferences
import com.koma.client.ui.reader.common.ReadingDirection
import com.koma.client.ui.reader.common.TapZoneLayout
import com.koma.client.ui.theme.ReaderTheme
import com.koma.client.ui.theme.OverlineStyle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ImageReaderUiState(
    val loading: Boolean = true,
    val bookTitle: String = "",
    val seriesTitle: String = "",
    val pageUrls: List<String> = emptyList(),
    val currentPage: Int = 0,
    val overlayVisible: Boolean = false,
    val fitMode: FitMode = FitMode.SCREEN,
    val readingDirection: ReadingDirection = ReadingDirection.LTR,
    val pageLayout: PageLayout = PageLayout.SINGLE,
    val keepScreenOn: Boolean = true,
    val showSettings: Boolean = false,
    val showBookmarks: Boolean = false,
    val bookmarks: List<Bookmark> = emptyList(),
    val brightness: Float = -1f, // -1 = system default
    val isOffline: Boolean = false,
    val error: String? = null,
    val config: ImageReaderConfig = ImageReaderConfig(),
    /** From series metadata (e.g. Komga "RIGHT_TO_LEFT"); used unless the user picks a mode in-reader. */
    val seriesDirection: ReadingDirection? = null,
    val directionOverride: ReadingDirection? = null,
    val prevBook: Book? = null,
    val nextBook: Book? = null,
) {
    val effectiveDirection: ReadingDirection
        get() = directionOverride ?: seriesDirection ?: config.readingDirection
}

/**
 * Non-Hilt constructor for unit testing — takes pre-resolved data.
 * The @HiltViewModel version below delegates to this after resolving the book.
 */
class ImageReaderViewModel(
    private val bookId: String,
    pageUrls: List<String>,
    bookTitle: String,
    private val progressRepo: ReadProgressRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ImageReaderUiState(
            loading = false,
            bookTitle = bookTitle,
            pageUrls = pageUrls,
        )
    )
    val uiState: StateFlow<ImageReaderUiState> = _uiState.asStateFlow()

    private var saveJob: Job? = null

    fun goToPage(page: Int) {
        val clamped = page.coerceIn(0, (_uiState.value.pageUrls.size - 1).coerceAtLeast(0))
        _uiState.update { it.copy(currentPage = clamped) }
        debounceSaveProgress(clamped)
    }

    fun toggleOverlay() {
        _uiState.update { it.copy(overlayVisible = !it.overlayVisible) }
    }

    fun setFitMode(mode: FitMode) {
        _uiState.update { it.copy(fitMode = mode) }
    }

    fun setReadingDirection(dir: ReadingDirection) {
        _uiState.update { it.copy(readingDirection = dir) }
    }

    fun setPageLayout(layout: PageLayout) {
        _uiState.update { it.copy(pageLayout = layout) }
    }

    fun setKeepScreenOn(on: Boolean) {
        _uiState.update { it.copy(keepScreenOn = on) }
    }

    fun showSettings() {
        _uiState.update { it.copy(showSettings = true) }
    }

    fun hideSettings() {
        _uiState.update { it.copy(showSettings = false) }
    }

    private fun debounceSaveProgress(page: Int) {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(500)
            val total = _uiState.value.pageUrls.size
            val completed = page >= total - 1
            progressRepo.save(bookId, page, completed)
        }
    }
}

/** Maps Komga/Kavita series metadata (LEFT_TO_RIGHT, RIGHT_TO_LEFT, VERTICAL, WEBTOON) to a reader mode. */
fun readingDirectionFromMetadata(raw: String?): ReadingDirection? = when (raw?.uppercase()) {
    "LEFT_TO_RIGHT", "LTR" -> ReadingDirection.LTR
    "RIGHT_TO_LEFT", "RTL" -> ReadingDirection.RTL
    "VERTICAL" -> ReadingDirection.VERTICAL
    "WEBTOON" -> ReadingDirection.WEBTOON
    else -> null
}

/**
 * Hilt-injected ViewModel that resolves the book from SavedStateHandle,
 * fetches page URLs from the MediaServer, and delegates to the core ViewModel logic.
 */
@HiltViewModel
class HiltImageReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val serverRepo: ServerRepository,
    private val registry: MediaServerRegistry,
    private val progressRepo: ReadProgressRepository,
    private val readerPrefs: ReaderPreferences,
    private val bookmarkRepo: BookmarkRepository,
    private val downloadRepo: DownloadRepository,
    private val localPageExtractor: LocalPageExtractor,
) : ViewModel() {

    private val bookId: String = savedStateHandle["bookId"] ?: ""

    private val _uiState = MutableStateFlow(ImageReaderUiState())
    val uiState: StateFlow<ImageReaderUiState> = _uiState.asStateFlow()

    private var saveJob: Job? = null
    private var mediaServer: MediaServer? = null

    init {
        loadBook()
        observePreferences()
        observeBookmarks()
    }

    private fun loadBook() {
        viewModelScope.launch {
            try {
                val server = serverRepo.getActive() ?: return@launch
                val ms = registry.get(server)
                mediaServer = ms
                val book = ms.book(bookId)

                // Check if book is downloaded locally
                val download = downloadRepo.getByBookId(bookId)
                val isOffline = download != null &&
                    download.state == DownloadState.COMPLETE &&
                    download.filePath != null &&
                    download.mediaType == "IMAGE"

                val urls = if (isOffline) {
                    localPageExtractor.extractPages(download!!.filePath!!)
                } else {
                    (0 until book.pageCount).map { page -> ms.pageUrl(bookId, page) }
                }

                // Resume from whichever is further along: local progress or the server's.
                val local = progressRepo.get(bookId)
                val remote = book.readProgress
                val startPage = when {
                    remote?.completed == true && local == null -> 0
                    local != null && remote != null -> maxOf(local.page, remote.page)
                    else -> local?.page ?: remote?.page ?: 0
                }.coerceIn(0, (urls.size - 1).coerceAtLeast(0))

                _uiState.update {
                    it.copy(
                        loading = false,
                        bookTitle = book.displayTitle(),
                        seriesTitle = book.seriesTitle,
                        pageUrls = urls,
                        currentPage = startPage,
                        isOffline = isOffline,
                    )
                }
                loadSeriesContext(ms, book)
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    /** Series reading direction + previous/next books for chapter hand-off. */
    private fun loadSeriesContext(ms: MediaServer, book: Book) {
        if (book.seriesId.isBlank()) return
        viewModelScope.launch {
            runCatching { ms.seriesDetail(book.seriesId) }.getOrNull()?.let { series ->
                _uiState.update {
                    it.copy(
                        seriesDirection = readingDirectionFromMetadata(series.readingDirection),
                        seriesTitle = it.seriesTitle.ifBlank { series.title },
                    )
                }
            }
            runCatching { ms.books(book.seriesId).first() }.getOrNull()?.let { books ->
                val ordered = books.sortedWith(compareBy<Book> { it.number ?: Int.MAX_VALUE }.thenBy { it.title })
                val idx = ordered.indexOfFirst { it.id == book.id }
                if (idx >= 0) {
                    _uiState.update {
                        it.copy(
                            prevBook = ordered.getOrNull(idx - 1),
                            nextBook = ordered.getOrNull(idx + 1),
                        )
                    }
                }
            }
        }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            readerPrefs.imageConfig.collect { cfg ->
                _uiState.update {
                    it.copy(
                        config = cfg,
                        fitMode = cfg.fitMode,
                        readingDirection = cfg.readingDirection,
                        pageLayout = cfg.pageLayout,
                        keepScreenOn = cfg.keepScreenOn,
                    )
                }
            }
        }
    }

    private fun observeBookmarks() {
        viewModelScope.launch {
            bookmarkRepo.getByBookId(bookId).collect { bookmarks ->
                _uiState.update { it.copy(bookmarks = bookmarks) }
            }
        }
    }

    fun goToPage(page: Int) {
        val clamped = page.coerceIn(0, (_uiState.value.pageUrls.size - 1).coerceAtLeast(0))
        if (clamped == _uiState.value.currentPage) return
        _uiState.update { it.copy(currentPage = clamped) }
        debounceSaveProgress(clamped)
    }

    /** Called when the reader reaches the end-of-book page. */
    fun markFinished() {
        val last = (_uiState.value.pageUrls.size - 1).coerceAtLeast(0)
        _uiState.update { it.copy(currentPage = last) }
        debounceSaveProgress(last, forceComplete = true)
    }

    fun toggleOverlay() = _uiState.update { it.copy(overlayVisible = !it.overlayVisible) }
    fun hideOverlay() = _uiState.update { it.copy(overlayVisible = false) }
    fun showSettings() = _uiState.update { it.copy(showSettings = true) }
    fun hideSettings() = _uiState.update { it.copy(showSettings = false) }
    fun showBookmarks() = _uiState.update { it.copy(showBookmarks = true) }
    fun hideBookmarks() = _uiState.update { it.copy(showBookmarks = false) }

    /** Adds a bookmark on the current page, or removes it if one is already there. */
    fun toggleBookmark() {
        val page = _uiState.value.currentPage
        val existing = _uiState.value.bookmarks.firstOrNull { it.page == page }
        viewModelScope.launch {
            if (existing != null) bookmarkRepo.delete(existing.id)
            else bookmarkRepo.add(bookId = bookId, page = page, locator = null, note = null)
        }
    }

    fun addBookmark(note: String? = null) {
        viewModelScope.launch {
            bookmarkRepo.add(bookId = bookId, page = _uiState.value.currentPage, locator = null, note = note)
        }
    }

    fun deleteBookmark(id: String) {
        viewModelScope.launch { bookmarkRepo.delete(id) }
    }

    fun setBrightness(brightness: Float) = _uiState.update { it.copy(brightness = brightness) }

    fun setFitMode(mode: FitMode) = viewModelScope.launch { readerPrefs.setFitMode(mode) }

    /** Changing the mode in-reader overrides the series default for this session and saves it as the global default. */
    fun setReadingDirection(dir: ReadingDirection) {
        _uiState.update { it.copy(directionOverride = dir) }
        viewModelScope.launch { readerPrefs.setReadingDirection(dir) }
    }

    fun setPageLayout(layout: PageLayout) = viewModelScope.launch { readerPrefs.setPageLayout(layout) }
    fun setKeepScreenOn(on: Boolean) = viewModelScope.launch { readerPrefs.setKeepScreenOn(on) }
    fun setTapZones(v: TapZoneLayout) = viewModelScope.launch { readerPrefs.setTapZones(v) }
    fun setInvertTaps(v: Boolean) = viewModelScope.launch { readerPrefs.setInvertTaps(v) }
    fun setBackground(v: ReaderBackground) = viewModelScope.launch { readerPrefs.setBackground(v) }
    fun setCropBorders(v: Boolean) = viewModelScope.launch { readerPrefs.setCropBorders(v) }
    fun setDoubleTapZoom(v: Boolean) = viewModelScope.launch { readerPrefs.setDoubleTapZoom(v) }
    fun setAnimatePageTurns(v: Boolean) = viewModelScope.launch { readerPrefs.setAnimatePageTurns(v) }
    fun setShowPageNumber(v: Boolean) = viewModelScope.launch { readerPrefs.setShowPageNumber(v) }
    fun setVolumeKeys(v: Boolean) = viewModelScope.launch { readerPrefs.setVolumeKeys(v) }
    fun setShowTapHint(v: Boolean) = viewModelScope.launch { readerPrefs.setShowTapHint(v) }
    fun setWebtoonPadding(v: Int) = viewModelScope.launch { readerPrefs.setWebtoonPadding(v) }

    private fun debounceSaveProgress(page: Int, forceComplete: Boolean = false) {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(if (forceComplete) 0 else 600)
            val total = _uiState.value.pageUrls.size
            progressRepo.save(bookId, page, forceComplete || page >= total - 1)
            syncProgress()
        }
    }

    /**
     * Push locally-saved progress to the server. Previously progress was only written to the
     * local DB (`dirty = true`) and nothing ever called [ReadProgressRepository.syncDirty].
     */
    private suspend fun syncProgress() {
        val ms = mediaServer ?: return
        if (!ms.capabilities.serverProgressSync) return
        runCatching { progressRepo.syncDirty { ms.updateProgress(it.bookId, it) } }
    }

    override fun onCleared() {
        // Flush any pending save so closing the reader mid-debounce doesn't lose the page.
        val pending = saveJob?.isActive == true
        if (pending) {
            val page = _uiState.value.currentPage
            val total = _uiState.value.pageUrls.size
            val ms = mediaServer
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.NonCancellable).launch {
                progressRepo.save(bookId, page, page >= total - 1)
                if (ms != null && ms.capabilities.serverProgressSync) {
                    runCatching { progressRepo.syncDirty { ms.updateProgress(it.bookId, it) } }
                }
            }
        }
        super.onCleared()
    }
}

@Composable
fun ImageReaderScreen(
    onBack: () -> Unit,
    onOpenBook: (bookId: String, mediaType: MediaType) -> Unit = { _, _ -> },
    viewModel: HiltImageReaderViewModel = hiltViewModel(),
) {
    ReaderTheme { ImageReaderContent(onBack, onOpenBook, viewModel) }
}

@Composable
private fun ImageReaderContent(
    onBack: () -> Unit,
    onOpenBook: (bookId: String, mediaType: MediaType) -> Unit,
    viewModel: HiltImageReaderViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val cfg = state.config
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current

    // Keep screen on
    LaunchedEffect(cfg.keepScreenOn) { view.keepScreenOn = cfg.keepScreenOn }

    // Brightness control — only affects this window, resets on exit
    LaunchedEffect(state.brightness) {
        activity?.window?.let { window ->
            val attrs = window.attributes
            attrs.screenBrightness = state.brightness
            window.attributes = attrs
        }
    }

    // Immersive: hide system bars while reading, show them with the overlay.
    val insetsController = remember(activity) {
        activity?.window?.let { WindowCompat.getInsetsController(it, view) }
    }
    LaunchedEffect(state.overlayVisible, insetsController) {
        insetsController?.let {
            it.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (state.overlayVisible) it.show(WindowInsetsCompat.Type.systemBars())
            else it.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            view.keepScreenOn = false
            activity?.window?.let { window ->
                val attrs = window.attributes
                attrs.screenBrightness = -1f
                window.attributes = attrs
            }
        }
    }

    val background = cfg.background.argb?.let { Color(it) } ?: MaterialTheme.colorScheme.background
    val onBackground = if (background.luminance() > 0.5f) Color.Black else Color.White

    if (state.loading) {
        Box(Modifier.fillMaxSize().background(background), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = onBackground.copy(alpha = 0.7f))
        }
        return
    }
    state.error?.let { err ->
        Box(Modifier.fillMaxSize().background(background), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                Text("Couldn't open this book", color = onBackground, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(err, color = onBackground.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                TextButton(onClick = onBack) { Text("Go back") }
            }
        }
        return
    }

    val direction = state.effectiveDirection
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val double = direction.isHorizontal &&
        (cfg.pageLayout == PageLayout.DOUBLE || (cfg.pageLayout == PageLayout.AUTO && landscape))
    val pageCount = state.pageUrls.size
    val spreads = remember(pageCount, double) { buildSpreads(pageCount, double) }
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val openNext: () -> Unit = { state.nextBook?.let { onOpenBook(it.id, it.mediaType) } }
    val openPrev: () -> Unit = { state.prevBook?.let { onOpenBook(it.id, it.mediaType) } }

    // Navigation hooks set by whichever viewer is active.
    var navNext by remember { mutableStateOf({}) }
    var navPrev by remember { mutableStateOf({}) }
    var jumpTo by remember { mutableStateOf<(Int) -> Unit>({}) }

    // Preload the next few pages into the disk cache so page turns are instant.
    LaunchedEffect(state.currentPage, state.pageUrls) {
        val loader = context.imageLoader
        for (i in 1..3) {
            val url = state.pageUrls.getOrNull(state.currentPage + i) ?: break
            loader.enqueue(ImageRequest.Builder(context).data(url).size(Size.ORIGINAL).build())
        }
    }

    val onTapAt: (Offset, IntSize) -> Unit = { pos, size ->
        if (state.overlayVisible) {
            viewModel.hideOverlay()
        } else {
            val invert = (direction == ReadingDirection.RTL) xor cfg.invertTaps
            when (tapActionAt(cfg.tapZones, pos.x, pos.y, size.width.toFloat(), size.height.toFloat(), invert)) {
                TapAction.NEXT -> navNext()
                TapAction.PREV -> navPrev()
                TapAction.MENU -> viewModel.toggleOverlay()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val rtl = direction == ReadingDirection.RTL
                when (event.key) {
                    Key.VolumeDown -> if (cfg.volumeKeys) { navNext(); true } else false
                    Key.VolumeUp -> if (cfg.volumeKeys) { navPrev(); true } else false
                    Key.DirectionRight -> { if (rtl) navPrev() else navNext(); true }
                    Key.DirectionLeft -> { if (rtl) navNext() else navPrev(); true }
                    Key.DirectionDown, Key.PageDown, Key.Spacebar -> { navNext(); true }
                    Key.DirectionUp, Key.PageUp -> { navPrev(); true }
                    Key.Menu, Key.Enter -> { viewModel.toggleOverlay(); true }
                    else -> false
                }
            },
    ) {
        if (direction.isContinuousScroll) {
            WebtoonViewer(
                state = state,
                cfg = cfg,
                background = background,
                onPageChanged = viewModel::goToPage,
                onFinished = viewModel::markFinished,
                onTap = onTapAt,
                onNextBook = openNext,
                onBack = onBack,
                registerNav = { next, prev, jump -> navNext = next; navPrev = prev; jumpTo = jump },
            )
        } else {
            PagedViewer(
                state = state,
                cfg = cfg,
                spreads = spreads,
                direction = direction,
                background = background,
                onSpreadShown = { spread -> viewModel.goToPage(spread.last()) },
                onFinished = viewModel::markFinished,
                onTap = onTapAt,
                onNextBook = openNext,
                onBack = onBack,
                scope = scope,
                registerNav = { next, prev, jump -> navNext = next; navPrev = prev; jumpTo = jump },
            )
        }

        // Page number pill (when chrome hidden)
        AnimatedVisibility(
            visible = cfg.showPageNumber && !state.overlayVisible && pageCount > 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.55f),
                contentColor = Color.White,
            ) {
                Text(
                    "${state.currentPage + 1} / $pageCount",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }

        // One-time hint pointing out the tap zones. It shows once, then disables itself so it
        // doesn't flash on every open; re-enable it from Reader settings to see it again.
        // cfg.showTapHint defaults to true, and the stored value loads asynchronously after the
        // first frame — so we wait briefly, read the *loaded* value, decide once (key = Unit, so
        // persisting the pref can't cancel us mid-show), then persist false.
        val currentCfg by rememberUpdatedState(cfg)
        var showHint by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            delay(350)
            val c = currentCfg
            if (c.showTapHint && c.tapZones != TapZoneLayout.DISABLED) {
                showHint = true
                delay(1800)
                showHint = false
                viewModel.setShowTapHint(false)
            }
        }
        AnimatedVisibility(showHint, enter = fadeIn(), exit = fadeOut()) {
            TapZoneHint(
                layout = cfg.tapZones,
                invert = (direction == ReadingDirection.RTL && direction.isHorizontal) xor cfg.invertTaps,
            )
        }

        ReaderOverlay(
            visible = state.overlayVisible,
            seriesTitle = state.seriesTitle,
            title = state.bookTitle,
            currentPage = state.currentPage,
            totalPages = pageCount,
            pageUrls = state.pageUrls,
            isBookmarked = state.bookmarks.any { it.page == state.currentPage },
            isOffline = state.isOffline,
            direction = direction,
            pageLayout = cfg.pageLayout,
            cropBorders = cfg.cropBorders,
            brightness = state.brightness,
            hasPrevBook = state.prevBook != null,
            hasNextBook = state.nextBook != null,
            onBack = onBack,
            onJumpToPage = { jumpTo(it) },
            onToggleBookmark = viewModel::toggleBookmark,
            onBookmarksListClick = viewModel::showBookmarks,
            onSettingsClick = viewModel::showSettings,
            onDirectionChange = viewModel::setReadingDirection,
            onLayoutChange = viewModel::setPageLayout,
            onToggleCrop = { viewModel.setCropBorders(!cfg.cropBorders) },
            onBrightnessChange = viewModel::setBrightness,
            onPrevBook = openPrev,
            onNextBook = openNext,
        )

        if (state.showSettings) {
            ReaderSettingsSheet(
                config = cfg,
                effectiveDirection = direction,
                seriesDirection = state.seriesDirection,
                onDismiss = viewModel::hideSettings,
                onFitModeChange = viewModel::setFitMode,
                onDirectionChange = viewModel::setReadingDirection,
                onLayoutChange = viewModel::setPageLayout,
                onTapZonesChange = viewModel::setTapZones,
                onInvertTapsChange = viewModel::setInvertTaps,
                onBackgroundChange = viewModel::setBackground,
                onCropBordersChange = viewModel::setCropBorders,
                onDoubleTapZoomChange = viewModel::setDoubleTapZoom,
                onAnimatePagesChange = viewModel::setAnimatePageTurns,
                onShowPageNumberChange = viewModel::setShowPageNumber,
                onVolumeKeysChange = viewModel::setVolumeKeys,
                onKeepScreenOnChange = viewModel::setKeepScreenOn,
                onShowTapHintChange = viewModel::setShowTapHint,
                onWebtoonPaddingChange = viewModel::setWebtoonPadding,
            )
        }

        if (state.showBookmarks) {
            BookmarkListSheet(
                bookmarks = state.bookmarks,
                onBookmarkClick = { bookmark ->
                    bookmark.page?.let { jumpTo(it) }
                    viewModel.hideBookmarks()
                },
                onDeleteBookmark = { viewModel.deleteBookmark(it) },
                onDismiss = { viewModel.hideBookmarks() },
            )
        }
    }

    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
}

// -------------------------------------------------------------------------------------------------
// Paged viewer (LTR / RTL / vertical pager) with zoom and spreads
// -------------------------------------------------------------------------------------------------

@Composable
private fun PagedViewer(
    state: ImageReaderUiState,
    cfg: ImageReaderConfig,
    spreads: List<List<Int>>,
    direction: ReadingDirection,
    background: Color,
    onSpreadShown: (List<Int>) -> Unit,
    onFinished: () -> Unit,
    onTap: (Offset, IntSize) -> Unit,
    onNextBook: () -> Unit,
    onBack: () -> Unit,
    scope: CoroutineScope,
    registerNav: (next: () -> Unit, prev: () -> Unit, jump: (Int) -> Unit) -> Unit,
) {
    // +1 trailing "end of book" page.
    val endIndex = spreads.size
    key(spreads.size, spreads.firstOrNull()?.size, spreads.getOrNull(1)?.size) {
        val pagerState = rememberPagerState(
            initialPage = spreadIndexOf(spreads, state.currentPage),
            pageCount = { spreads.size + 1 },
        )
        var zoomedPage by remember { mutableStateOf<Int?>(null) }

        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.currentPage }.collect { p ->
                if (p < spreads.size) onSpreadShown(spreads[p]) else onFinished()
            }
        }

        val go: (Int) -> Unit = { target ->
            scope.launch {
                if (cfg.animatePageTurns) pagerState.animateScrollToPage(target)
                else pagerState.scrollToPage(target)
            }
        }
        SideEffect {
            registerNav(
                {
                    if (pagerState.currentPage < endIndex) go(pagerState.currentPage + 1) else onNextBook()
                },
                {
                    if (pagerState.currentPage > 0) go(pagerState.currentPage - 1)
                },
                { page -> scope.launch { pagerState.scrollToPage(spreadIndexOf(spreads, page)) } },
            )
        }

        val pageContent: @Composable (Int) -> Unit = { index ->
            if (index >= spreads.size) {
                ChapterEndPage(
                    title = state.bookTitle,
                    next = state.nextBook,
                    background = background,
                    onNext = onNextBook,
                    onBack = onBack,
                )
            } else {
                val zoom = rememberZoomState()
                val zoomScope = rememberCoroutineScope()
                LaunchedEffect(zoom) {
                    snapshotFlow { zoom.isZoomed }.collect { z ->
                        if (z) zoomedPage = index else if (zoomedPage == index) zoomedPage = null
                    }
                }
                // Leaving a page resets its zoom.
                LaunchedEffect(pagerState.settledPage) {
                    if (pagerState.settledPage != index && zoom.isZoomed) zoom.snapReset()
                }
                ReaderSpread(
                    urls = spreads[index].map { state.pageUrls[it] },
                    pageNumbers = spreads[index],
                    fitMode = cfg.fitMode,
                    cropBorders = cfg.cropBorders,
                    rtl = direction == ReadingDirection.RTL,
                    background = background,
                    modifier = Modifier.zoomable(zoom, zoomScope, cfg.doubleTapZoom, onTap),
                )
            }
        }

        if (direction.isHorizontal) {
            HorizontalPager(
                state = pagerState,
                reverseLayout = direction.isReversed,
                userScrollEnabled = zoomedPage == null,
                beyondViewportPageCount = 1,
                key = { it },
                modifier = Modifier.fillMaxSize(),
            ) { pageContent(it) }
        } else {
            VerticalPager(
                state = pagerState,
                userScrollEnabled = zoomedPage == null,
                beyondViewportPageCount = 1,
                key = { it },
                modifier = Modifier.fillMaxSize(),
            ) { pageContent(it) }
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Webtoon (continuous vertical strip) with pinch zoom and side padding
// -------------------------------------------------------------------------------------------------

@Composable
private fun WebtoonViewer(
    state: ImageReaderUiState,
    cfg: ImageReaderConfig,
    background: Color,
    onPageChanged: (Int) -> Unit,
    onFinished: () -> Unit,
    onTap: (Offset, IntSize) -> Unit,
    onNextBook: () -> Unit,
    onBack: () -> Unit,
    registerNav: (next: () -> Unit, prev: () -> Unit, jump: (Int) -> Unit) -> Unit,
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = state.currentPage)
    val scope = rememberCoroutineScope()
    val zoom = rememberZoomState()
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val pageCount = state.pageUrls.size

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }.collect { i ->
            if (i < pageCount) onPageChanged(i)
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }.collect { last ->
            if (last == pageCount) onFinished()
        }
    }
    SideEffect {
        registerNav(
            { scope.launch { listState.animateScrollBy(viewport.height * 0.8f) } },
            { scope.launch { listState.animateScrollBy(-viewport.height * 0.8f) } },
            { page -> scope.launch { listState.scrollToItem(page.coerceIn(0, pageCount)) } },
        )
    }

    val padFraction = cfg.webtoonPadding / 100f
    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { viewport = it }
            .webtoonZoomable(zoom, scope, cfg.doubleTapZoom, onTap),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            itemsIndexed(state.pageUrls, key = { i, _ -> i }) { index, url ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = with(LocalDensity.current) { (viewport.width * padFraction).toDp() }),
                ) {
                    PageImage(
                        url = url,
                        pageNumber = index,
                        contentScale = ContentScale.FillWidth,
                        cropBorders = cfg.cropBorders,
                        background = background,
                        fullResolution = false,
                        placeholderHeight = 480.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item(key = "end") {
                Box(Modifier.fillMaxWidth().height(520.dp)) {
                    ChapterEndPage(
                        title = state.bookTitle,
                        next = state.nextBook,
                        background = background,
                        onNext = onNextBook,
                        onBack = onBack,
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Pieces
// -------------------------------------------------------------------------------------------------

/** End-of-book page: finished + next chapter hand-off. */
@Composable
private fun ChapterEndPage(
    title: String,
    next: Book?,
    background: Color,
    onNext: () -> Unit,
    onBack: () -> Unit,
) {
    val fg = if (background.luminance() > 0.5f) Color.Black else Color.White
    Box(Modifier.fillMaxSize().background(background), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(32.dp)
                .widthIn(max = 420.dp),
        ) {
            Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(12.dp))
            Text("FINISHED", style = OverlineStyle, color = fg.copy(alpha = 0.6f))
            Text(title, style = MaterialTheme.typography.titleLarge, color = fg, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            if (next != null) {
                Surface(
                    onClick = onNext,
                    shape = MaterialTheme.shapes.large,
                    color = fg.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CoverImage(
                            url = next.thumbUrl,
                            contentDescription = null,
                            modifier = Modifier
                                .width(56.dp)
                                .aspectRatio(2f / 3f),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("UP NEXT", style = OverlineStyle, color = MaterialTheme.colorScheme.primary)
                            Text(
                                next.displayTitle(),
                                style = MaterialTheme.typography.titleMedium,
                                color = fg,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (next.pageCount > 0) {
                                Text("${next.pageCount} pages", style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.6f))
                            }
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = fg)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Keep turning to continue",
                    style = MaterialTheme.typography.labelMedium,
                    color = fg.copy(alpha = 0.5f),
                )
            } else {
                Text("You're all caught up.", style = MaterialTheme.typography.bodyMedium, color = fg.copy(alpha = 0.7f))
            }
            Spacer(Modifier.height(20.dp))
            TextButton(onClick = onBack) { Text("Back to series") }
        }
    }
}

/** Translucent 3×3 overlay labelling the active tap zones. */
@Composable
private fun TapZoneHint(layout: TapZoneLayout, invert: Boolean) {
    val grid = remember(layout, invert) { tapZoneGrid(layout, invert) }
    Column(Modifier.fillMaxSize()) {
        repeat(3) { r ->
            Row(Modifier.weight(1f).fillMaxWidth()) {
                repeat(3) { c ->
                    val a = grid[r * 3 + c]
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(
                                when (a) {
                                    TapAction.PREV -> Color(0x664A90E2)
                                    TapAction.NEXT -> Color(0x66FFB877)
                                    TapAction.MENU -> Color(0x22FFFFFF)
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            when (a) { TapAction.PREV -> "Previous"; TapAction.NEXT -> "Next"; TapAction.MENU -> "Menu" },
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}
