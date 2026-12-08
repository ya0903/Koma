package com.koma.client.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koma.client.data.server.MediaServerRegistry
import com.koma.client.domain.model.Book
import com.koma.client.domain.model.Library
import com.koma.client.domain.model.LibraryStats
import com.koma.client.domain.model.MediaType
import com.koma.client.domain.model.Series
import com.koma.client.domain.repo.ServerRepository
import com.koma.client.domain.server.MediaServer
import com.koma.client.ui.components.BookPoster
import com.koma.client.ui.components.ContinueHeroCard
import com.koma.client.ui.components.SectionHeader
import com.koma.client.ui.components.SeriesPoster
import com.koma.client.ui.components.ShimmerBox
import com.koma.client.ui.settings.AppearancePreferences
import com.koma.client.ui.settings.AppearanceState
import com.koma.client.ui.settings.HomeSection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DashboardUiState(
    val loading: Boolean = true,
    val libraries: List<Library> = emptyList(),
    val selectedLibraryId: String? = null,
    val keepReadingBooks: List<Book> = emptyList(),
    val onDeckBooks: List<Book> = emptyList(),
    val recentlyReleasedBooks: List<Book> = emptyList(),
    val recentlyAddedBooks: List<Book> = emptyList(),
    val recentlyAddedSeries: List<Series> = emptyList(),
    val recentlyUpdatedSeries: List<Series> = emptyList(),
    val recentlyReadBooks: List<Book> = emptyList(),
    val error: String? = null,
    /** Stats keyed by library ID; null key = "All Libraries" aggregate */
    val libraryStats: Map<String?, LibraryStats> = emptyMap(),
    val availableGenres: List<String> = emptyList(),
    val availableTags: List<String> = emptyList(),
    val availablePublishers: List<String> = emptyList(),
    val searchFilters: SearchFilters = SearchFilters(),
    val searchResultSeries: List<Series> = emptyList(),
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val serverRepo: ServerRepository,
    private val registry: MediaServerRegistry,
    appearancePrefs: AppearancePreferences,
) : ViewModel() {

    val appearance: StateFlow<AppearanceState> =
        appearancePrefs.state.stateIn(viewModelScope, SharingStarted.Eagerly, AppearanceState())

    private val _state = MutableStateFlow(DashboardUiState())
    val state: StateFlow<DashboardUiState> = _state.asStateFlow()

    init {
        loadDashboard()
    }

    fun selectLibrary(libraryId: String?) {
        _state.value = _state.value.copy(selectedLibraryId = libraryId)
        loadDashboard(libraryId)
    }

    fun updateFilters(filters: SearchFilters) {
        _state.value = _state.value.copy(searchFilters = filters)
        if (filters.query.isNotBlank() || filters.activeFilterCount > 0) {
            serverSearch(filters)
        }
    }

    private var searchJob: kotlinx.coroutines.Job? = null

    private fun serverSearch(filters: SearchFilters) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            // Debounce 300ms so we don't fire on every keystroke
            kotlinx.coroutines.delay(300)
            try {
                val server = serverRepo.getActive() ?: return@launch
                val mediaServer = registry.get(server)
                val results = if (filters.query.isNotBlank()) {
                    val searchResults = mediaServer.search(filters.query, com.koma.client.domain.server.SearchFilter())
                    // Combine series from search + filter by status/genre if set
                    var series = searchResults.series
                    if (filters.status != null) {
                        series = series.filter { it.status == filters.status }
                    }
                    if (filters.genres.isNotEmpty()) {
                        series = series.filter { s -> s.genres.any { it in filters.genres } }
                    }
                    if (filters.tags.isNotEmpty()) {
                        series = series.filter { s -> s.tags.any { it in filters.tags } }
                    }
                    series
                } else {
                    // No query but has filters — filter the loaded dashboard series
                    val allSeries = _state.value.recentlyAddedSeries + _state.value.recentlyUpdatedSeries
                    val unique = allSeries.distinctBy { it.id }
                    var filtered = unique
                    if (filters.status != null) {
                        filtered = filtered.filter { it.status == filters.status }
                    }
                    if (filters.genres.isNotEmpty()) {
                        filtered = filtered.filter { s -> s.genres.any { it in filters.genres } }
                    }
                    filtered
                }
                _state.value = _state.value.copy(searchResultSeries = results)
            } catch (_: Exception) {
                // Search failure is non-fatal — keep existing results
            }
        }
    }

    fun loadDashboard(libraryId: String? = _state.value.selectedLibraryId) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            try {
                val server = serverRepo.getActive()
                if (server == null) {
                    _state.value = _state.value.copy(loading = false, error = "No active server")
                    return@launch
                }
                val mediaServer = registry.get(server)

                // Fire every row in parallel — sequential awaits made the dashboard take
                // ~7 round-trips to appear on slow links.
                val loaded = coroutineScope {
                    val librariesD = async { mediaServer.libraries().first() }
                    val keepReadingD = async { runCatching { mediaServer.keepReadingBooks(libraryId) }.getOrDefault(emptyList()) }
                    val onDeckD = async { mediaServer.onDeckBooks(libraryId) }
                    val releasedD = async { mediaServer.recentlyReleasedBooks(libraryId) }
                    val addedBooksD = async { mediaServer.recentlyAddedBooks(libraryId) }
                    val addedSeriesD = async { mediaServer.recentlyAddedSeries(libraryId) }
                    val updatedSeriesD = async { mediaServer.recentlyUpdatedSeries(libraryId) }
                    val readD = async { mediaServer.recentlyReadBooks(libraryId) }
                    val onDeck = onDeckD.await()
                    val keepReading = keepReadingD.await().ifEmpty {
                        // Servers without an in-progress query: fall back to started on-deck books.
                        onDeck.filter { it.readProgress != null && !it.readProgress.completed }
                    }
                    _state.value.copy(
                        loading = false,
                        libraries = librariesD.await(),
                        keepReadingBooks = keepReading,
                        onDeckBooks = onDeck.filter { b -> keepReading.none { it.id == b.id } },
                        recentlyReleasedBooks = releasedD.await(),
                        recentlyAddedBooks = addedBooksD.await(),
                        recentlyAddedSeries = addedSeriesD.await(),
                        recentlyUpdatedSeries = updatedSeriesD.await(),
                        recentlyReadBooks = readD.await(),
                    )
                }
                _state.value = loaded
                val libraries = loaded.libraries

                // Load library stats and filter metadata in background
                loadLibraryStatsAndMeta(mediaServer, libraries)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    loading = false,
                    error = e.message ?: "Unknown error",
                )
            }
        }
    }

    private fun loadLibraryStatsAndMeta(mediaServer: MediaServer, libraries: List<Library>) {
        viewModelScope.launch {
            try {
                val statsMap = mutableMapOf<String?, LibraryStats>()

                // All-libraries aggregate
                val allStatsDeferred = async { runCatching { mediaServer.libraryStats(null) }.getOrNull() }
                // Per-library stats
                val perLibDeferred = libraries.map { lib ->
                    lib.id to async { runCatching { mediaServer.libraryStats(lib.id) }.getOrNull() }
                }

                allStatsDeferred.await()?.let { statsMap[null] = it }
                perLibDeferred.forEach { (id, deferred) ->
                    deferred.await()?.let { statsMap[id] = it }
                }

                _state.value = _state.value.copy(libraryStats = statsMap)
            } catch (_: Exception) { /* stats are best-effort */ }
        }
        viewModelScope.launch {
            try {
                val genres = async { runCatching { mediaServer.availableGenres() }.getOrDefault(emptyList()) }
                val tags = async { runCatching { mediaServer.availableTags() }.getOrDefault(emptyList()) }
                val publishers = async { runCatching { mediaServer.availablePublishers() }.getOrDefault(emptyList()) }
                _state.value = _state.value.copy(
                    availableGenres = genres.await(),
                    availableTags = tags.await(),
                    availablePublishers = publishers.await(),
                )
            } catch (_: Exception) { /* filter meta is best-effort */ }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onBookClick: (bookId: String, mediaType: MediaType) -> Unit,
    onSeriesClick: (seriesId: String) -> Unit,
    onSeeAllLibraries: () -> Unit,
    onSeeAll: (libraryId: String) -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    var searchVisible by remember { mutableStateOf(false) }
    var filterSheetVisible by remember { mutableStateOf(false) }
    val filterSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val filters = state.searchFilters
    val searchActive = searchVisible && (filters.query.isNotBlank() || filters.activeFilterCount > 0)
    val effectiveLibraryId = state.selectedLibraryId ?: "all"
    val posterWidth = appearance.coverSize.carouselWidthDp.dp

    if (filterSheetVisible) {
        SearchFilterSheet(
            filters = filters,
            availableGenres = state.availableGenres,
            availableTags = state.availableTags,
            availablePublishers = state.availablePublishers,
            sheetState = filterSheetState,
            onFiltersChanged = { viewModel.updateFilters(it) },
            onDismiss = { filterSheetVisible = false },
        )
    }

    PullToRefreshBox(
        isRefreshing = state.loading && state.libraries.isNotEmpty(),
        onRefresh = { viewModel.loadDashboard() },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            // --- Header -------------------------------------------------------------------
            item(key = "header") {
                HomeHeader(
                    searchVisible = searchVisible,
                    query = filters.query,
                    activeFilters = filters.activeFilterCount,
                    onToggleSearch = {
                        searchVisible = !searchVisible
                        if (!searchVisible) viewModel.updateFilters(filters.copy(query = ""))
                    },
                    onQueryChange = { viewModel.updateFilters(filters.copy(query = it)) },
                    onOpenFilters = { filterSheetVisible = true },
                )
            }

            // --- Library scope chips ------------------------------------------------------
            if (state.libraries.size > 1) {
                item(key = "libraries") {
                    LibraryChips(
                        libraries = state.libraries,
                        stats = state.libraryStats,
                        selectedId = state.selectedLibraryId,
                        onSelect = viewModel::selectLibrary,
                    )
                }
            }

            when {
                state.error != null && !state.loading -> item(key = "error") {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("Couldn't reach the server", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            state.error!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = { viewModel.loadDashboard() }) { Text("Retry") }
                    }
                }

                state.loading && state.libraries.isEmpty() -> item(key = "skeleton") { HomeSkeleton(posterWidth) }

                searchActive -> searchResults(
                    results = state.searchResultSeries,
                    query = filters.query,
                    loading = state.loading,
                    blurUnread = appearance.blurUnreadCovers,
                    onSeriesClick = onSeriesClick,
                )

                else -> {
                    var anything = false
                    appearance.homeSections.filter { it.visible }.forEach { cfg ->
                        when (cfg.section) {
                            HomeSection.KEEP_READING -> if (state.keepReadingBooks.isNotEmpty()) {
                                anything = true
                                item(key = "keep") {
                                    KeepReadingPager(state.keepReadingBooks) { onBookClick(it.id, it.mediaType) }
                                }
                            }
                            HomeSection.ON_DECK -> if (state.onDeckBooks.isNotEmpty()) {
                                anything = true
                                bookRow("ondeck", "On deck", "Up next", state.onDeckBooks, posterWidth, appearance, onBookClick)
                            }
                            HomeSection.RECENTLY_ADDED_SERIES -> if (state.recentlyAddedSeries.isNotEmpty()) {
                                anything = true
                                seriesRow("newseries", "New series", "Just added", state.recentlyAddedSeries, posterWidth, appearance, onSeriesClick) {
                                    onSeeAll(effectiveLibraryId)
                                }
                            }
                            HomeSection.RECENTLY_UPDATED_SERIES -> if (state.recentlyUpdatedSeries.isNotEmpty()) {
                                anything = true
                                seriesRow("updseries", "Updated series", "Fresh chapters", state.recentlyUpdatedSeries, posterWidth, appearance, onSeriesClick) {
                                    onSeeAll(effectiveLibraryId)
                                }
                            }
                            HomeSection.RECENTLY_ADDED_BOOKS -> if (state.recentlyAddedBooks.isNotEmpty()) {
                                anything = true
                                bookRow("newbooks", "New books", null, state.recentlyAddedBooks, posterWidth, appearance, onBookClick)
                            }
                            HomeSection.RECENTLY_RELEASED_BOOKS -> if (state.recentlyReleasedBooks.isNotEmpty()) {
                                anything = true
                                bookRow("released", "Recently released", null, state.recentlyReleasedBooks, posterWidth, appearance, onBookClick)
                            }
                            HomeSection.RECENTLY_READ -> if (state.recentlyReadBooks.isNotEmpty()) {
                                anything = true
                                bookRow("read", "Read again", "History", state.recentlyReadBooks, posterWidth, appearance, onBookClick)
                            }
                        }
                    }
                    if (!anything && !state.loading) {
                        item(key = "empty") {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "Nothing here yet — add some books to your server.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    searchVisible: Boolean,
    query: String,
    activeFilters: Int,
    onToggleSearch: () -> Unit,
    onQueryChange: (String) -> Unit,
    onOpenFilters: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                Text("Koma", style = MaterialTheme.typography.headlineLarge)
                Box(
                    Modifier
                        .padding(start = 3.dp, bottom = 9.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiary),
                )
            }
            if (searchVisible) {
                BadgedBox(badge = { if (activeFilters > 0) Badge { Text("$activeFilters") } }) {
                    IconButton(onClick = onOpenFilters) { Icon(Icons.Rounded.Tune, "Filters") }
                }
            }
            FilledTonalIconButton(onClick = onToggleSearch) {
                Icon(if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search, if (searchVisible) "Close search" else "Search")
            }
        }
        AnimatedVisibility(searchVisible) {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search series, books, authors…") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = if (query.isNotEmpty()) {
                    { IconButton(onClick = { onQueryChange("") }) { Icon(Icons.Rounded.Close, "Clear") } }
                } else null,
                shape = RoundedCornerShape(50),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, end = 8.dp),
            )
        }
    }
}

@Composable
private fun LibraryChips(
    libraries: List<Library>,
    stats: Map<String?, LibraryStats>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { LibChip("All", stats[null], selectedId == null) { onSelect(null) } }
        items(libraries, key = { it.id }) { lib ->
            LibChip(lib.name, stats[lib.id], selectedId == lib.id) { onSelect(lib.id) }
        }
    }
}

@Composable
private fun LibChip(name: String, stats: LibraryStats?, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(50),
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
        label = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold)
                if (stats != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "%,d".format(stats.seriesCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    )
}

@Composable
private fun KeepReadingPager(books: List<Book>, onOpen: (Book) -> Unit) {
    val pagerState = rememberPagerState(pageCount = { books.size })
    Column(Modifier.padding(top = 8.dp, bottom = 8.dp)) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            pageSpacing = 12.dp,
        ) { page ->
            ContinueHeroCard(book = books[page], onClick = { onOpen(books[page]) }, modifier = Modifier.fillMaxWidth())
        }
        if (books.size > 1) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                repeat(books.size.coerceAtMost(10)) { i ->
                    val selected = pagerState.currentPage == i
                    val w by animateDpAsState(if (selected) 18.dp else 6.dp, label = "dotW")
                    val c by animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        label = "dotC",
                    )
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .width(w)
                            .clip(CircleShape)
                            .background(c),
                    )
                }
            }
        }
    }
}

private fun LazyListScope.bookRow(
    key: String,
    title: String,
    overline: String?,
    books: List<Book>,
    posterWidth: androidx.compose.ui.unit.Dp,
    appearance: AppearanceState,
    onBookClick: (String, MediaType) -> Unit,
) {
    item(key = key) {
        Column(Modifier.padding(top = 12.dp)) {
            SectionHeader(title = title, overline = overline)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(books, key = { it.id }) { book ->
                    BookPoster(
                        book = book,
                        width = posterWidth,
                        blurUnread = appearance.blurUnreadCovers,
                        onClick = { onBookClick(book.id, book.mediaType) },
                    )
                }
            }
        }
    }
}

private fun LazyListScope.seriesRow(
    key: String,
    title: String,
    overline: String?,
    series: List<Series>,
    posterWidth: androidx.compose.ui.unit.Dp,
    appearance: AppearanceState,
    onSeriesClick: (String) -> Unit,
    onSeeAll: () -> Unit,
) {
    item(key = key) {
        Column(Modifier.padding(top = 12.dp)) {
            SectionHeader(title = title, overline = overline, onSeeAll = onSeeAll)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(series, key = { it.id }) { s ->
                    SeriesPoster(
                        series = s,
                        width = posterWidth,
                        blurUnread = appearance.blurUnreadCovers,
                        onClick = { onSeriesClick(s.id) },
                    )
                }
            }
        }
    }
}

private fun LazyListScope.searchResults(
    results: List<Series>,
    query: String,
    loading: Boolean,
    blurUnread: Boolean,
    onSeriesClick: (String) -> Unit,
) {
    if (results.isEmpty()) {
        if (!loading) item(key = "noresults") {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (query.isNotBlank()) "No results for \"$query\"" else "No series match these filters",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }
    item(key = "resultsHeader") { SectionHeader(title = "${results.size} results", overline = "Search") }
    items(results.chunked(3)) { chunk ->
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            chunk.forEach { s ->
                SeriesPoster(
                    series = s,
                    blurUnread = blurUnread,
                    onClick = { onSeriesClick(s.id) },
                    modifier = Modifier.weight(1f),
                )
            }
            repeat(3 - chunk.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun HomeSkeleton(posterWidth: androidx.compose.ui.unit.Dp) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        ShimmerBox(
            Modifier
                .fillMaxWidth()
                .height(196.dp),
            MaterialTheme.shapes.large,
        )
        repeat(2) {
            Spacer(Modifier.height(28.dp))
            ShimmerBox(
                Modifier
                    .width(140.dp)
                    .height(22.dp),
                RoundedCornerShape(6.dp),
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(3) {
                    ShimmerBox(
                        Modifier
                            .width(posterWidth)
                            .height(posterWidth * 1.5f),
                    )
                }
            }
        }
    }
}
