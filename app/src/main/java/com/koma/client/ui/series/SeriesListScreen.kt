package com.koma.client.ui.series

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import com.koma.client.ui.theme.OverlineStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koma.client.data.server.MediaServerRegistry
import com.koma.client.domain.model.Library
import com.koma.client.domain.model.Series
import com.koma.client.domain.repo.ServerRepository
import com.koma.client.domain.server.SeriesFilter
import com.koma.client.domain.server.SeriesSort
import com.koma.client.ui.components.CoverImage
import com.koma.client.ui.components.SeriesPoster
import com.koma.client.ui.settings.AppearancePreferences
import com.koma.client.ui.settings.AppearanceState
import com.koma.client.ui.settings.LibraryViewMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SeriesListUiState {
    data object Loading : SeriesListUiState
    data class Loaded(val series: List<Series>, val filter: SeriesFilter) : SeriesListUiState
    data class Error(val message: String) : SeriesListUiState
}

@HiltViewModel
class SeriesListViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val serverRepo: ServerRepository,
    private val registry: MediaServerRegistry,
    private val appearancePrefs: AppearancePreferences,
) : ViewModel() {

    private val _libraryId = MutableStateFlow(
        savedStateHandle.get<String>("libraryId")?.takeIf { it != "all" } ?: "",
    )
    /** "" = all libraries. */
    val libraryId: StateFlow<String> = _libraryId.asStateFlow()

    private val _libraries = MutableStateFlow<List<Library>>(emptyList())
    val libraries: StateFlow<List<Library>> = _libraries.asStateFlow()

    private val _state = MutableStateFlow<SeriesListUiState>(SeriesListUiState.Loading)
    val state: StateFlow<SeriesListUiState> = _state.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    val appearance: StateFlow<AppearanceState> =
        appearancePrefs.state.stateIn(viewModelScope, SharingStarted.Eagerly, AppearanceState())

    private val _genres = MutableStateFlow<List<String>>(emptyList())
    val genres: StateFlow<List<String>> = _genres.asStateFlow()

    private val _publishers = MutableStateFlow<List<String>>(emptyList())
    val publishers: StateFlow<List<String>> = _publishers.asStateFlow()

    private var currentFilter = SeriesFilter()
    private var loadJob: Job? = null

    init {
        loadLibraries()
        loadFacets()
        load()
    }

    private fun loadFacets() {
        viewModelScope.launch {
            runCatching {
                val server = serverRepo.getActive() ?: return@launch
                val ms = registry.get(server)
                _genres.value = ms.availableGenres()
                _publishers.value = ms.availablePublishers()
            }
        }
    }

    fun setFilter(filter: SeriesFilter) {
        currentFilter = filter
        load()
    }

    fun selectLibrary(id: String) {
        if (_libraryId.value == id) return
        _libraryId.value = id
        load()
    }

    fun setViewMode(mode: LibraryViewMode) {
        viewModelScope.launch { appearancePrefs.setLibraryViewMode(mode) }
    }

    fun refresh() {
        _refreshing.value = true
        load(showSpinner = false)
    }

    private fun loadLibraries() {
        viewModelScope.launch {
            runCatching {
                val server = serverRepo.getActive() ?: return@launch
                registry.get(server).libraries().first()
            }.onSuccess { _libraries.value = it }
        }
    }

    private fun load(showSpinner: Boolean = true) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (showSpinner) _state.value = SeriesListUiState.Loading
            try {
                val server = serverRepo.getActive() ?: run {
                    _state.value = SeriesListUiState.Error("No active server")
                    return@launch
                }
                val mediaServer = registry.get(server)
                mediaServer.series(_libraryId.value, currentFilter).collect { list ->
                    _state.value = SeriesListUiState.Loaded(list, currentFilter)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = SeriesListUiState.Error(e.message ?: "Unknown error")
            } finally {
                _refreshing.update { false }
            }
        }
    }
}

/**
 * Library browser. Used as the root of the Library tab ([onBack] = null) and as the
 * "See all" destination from Home.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesListScreen(
    onSeriesClick: (seriesId: String) -> Unit,
    onBack: (() -> Unit)? = null,
    onOpenCollections: (() -> Unit)? = null,
    onOpenReadLists: (() -> Unit)? = null,
    viewModel: SeriesListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val libraries by viewModel.libraries.collectAsStateWithLifecycle()
    val libraryId by viewModel.libraryId.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val genres by viewModel.genres.collectAsStateWithLifecycle()
    val publishers by viewModel.publishers.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var isSearchVisible by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var filterSheet by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val currentFilter = (state as? SeriesListUiState.Loaded)?.filter ?: SeriesFilter()
    val viewMode = appearance.libraryViewMode

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    }
                },
                title = {
                    Column {
                        Text(
                            if (onBack == null) "Library" else libraries.firstOrNull { it.id == libraryId }?.name ?: "All series",
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        (state as? SeriesListUiState.Loaded)?.let {
                            Text(
                                "${it.series.size} series",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = {
                        isSearchVisible = !isSearchVisible
                        if (!isSearchVisible) searchQuery = ""
                    }) {
                        Icon(if (isSearchVisible) Icons.Rounded.Close else Icons.Rounded.Search, "Search")
                    }
                    Box {
                        IconButton(onClick = { sortMenu = true }) { Icon(Icons.AutoMirrored.Rounded.Sort, "Sort") }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            SeriesSort.entries.forEach { sort ->
                                DropdownMenuItem(
                                    text = { Text(sort.label) },
                                    trailingIcon = {
                                        if (currentFilter.sortBy == sort) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    onClick = {
                                        sortMenu = false
                                        viewModel.setFilter(currentFilter.copy(sortBy = sort))
                                    },
                                )
                            }
                        }
                    }
                    IconButton(onClick = {
                        val next = LibraryViewMode.entries[(viewMode.ordinal + 1) % LibraryViewMode.entries.size]
                        viewModel.setViewMode(next)
                    }) {
                        Icon(
                            when (viewMode) {
                                LibraryViewMode.GRID -> Icons.Rounded.GridView
                                LibraryViewMode.COMPACT -> Icons.Rounded.Apps
                                LibraryViewMode.LIST -> Icons.AutoMirrored.Rounded.ViewList
                            },
                            contentDescription = "View: ${viewMode.label}",
                        )
                    }
                    val hasFilterSheet = genres.isNotEmpty() || publishers.isNotEmpty()
                    if (onOpenCollections != null || onOpenReadLists != null || hasFilterSheet) {
                        Box {
                            IconButton(onClick = { moreMenu = true }) {
                                Icon(
                                    Icons.Rounded.MoreVert,
                                    "More",
                                    tint = if (currentFilter.hasFacets) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                                )
                            }
                            DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                                if (hasFilterSheet) {
                                    DropdownMenuItem(
                                        text = { Text("Filter") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.FilterList,
                                                null,
                                                tint = if (currentFilter.hasFacets) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                                            )
                                        },
                                        onClick = {
                                            moreMenu = false
                                            filterSheet = true
                                        },
                                    )
                                }
                                if (onOpenCollections != null) {
                                    DropdownMenuItem(
                                        text = { Text("Collections") },
                                        leadingIcon = { Icon(Icons.Rounded.Dashboard, null) },
                                        onClick = {
                                            moreMenu = false
                                            onOpenCollections()
                                        },
                                    )
                                }
                                if (onOpenReadLists != null) {
                                    DropdownMenuItem(
                                        text = { Text("Read lists") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ListAlt, null) },
                                        onClick = {
                                            moreMenu = false
                                            onOpenReadLists()
                                        },
                                    )
                                }
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (filterSheet) {
            SeriesFilterSheet(
                genres = genres,
                publishers = publishers,
                selectedGenre = currentFilter.genre,
                selectedPublisher = currentFilter.publisher,
                onApply = { genre, publisher ->
                    viewModel.setFilter(currentFilter.copy(genre = genre, publisher = publisher))
                    filterSheet = false
                },
                onDismiss = { filterSheet = false },
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            AnimatedVisibility(isSearchVisible) {
                TextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter by title") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    shape = RoundedCornerShape(50),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            // Library scope chips (root only — "See all" is already scoped).
            if (onBack == null && libraries.size > 1) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    item {
                        ScopeChip("All", libraryId.isEmpty()) { viewModel.selectLibrary("") }
                    }
                    items(libraries, key = { it.id }) { lib ->
                        ScopeChip(lib.name, libraryId == lib.id) { viewModel.selectLibrary(lib.id) }
                    }
                }
            }

            // Read-status chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 4.dp),
            ) {
                items(SeriesFilter.ReadStatus.entries) { status ->
                    FilterChip(
                        selected = currentFilter.readStatus == status,
                        onClick = { viewModel.setFilter(currentFilter.copy(readStatus = status)) },
                        label = {
                            Text(
                                when (status) {
                                    SeriesFilter.ReadStatus.ALL -> "Everything"
                                    SeriesFilter.ReadStatus.UNREAD -> "Unread"
                                    SeriesFilter.ReadStatus.IN_PROGRESS -> "Reading"
                                    SeriesFilter.ReadStatus.COMPLETED -> "Finished"
                                },
                            )
                        },
                        shape = RoundedCornerShape(50),
                    )
                }
            }

            when (val s = state) {
                SeriesListUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is SeriesListUiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(s.message, color = MaterialTheme.colorScheme.error)
                }
                is SeriesListUiState.Loaded -> {
                    val filtered = if (searchQuery.isBlank()) s.series
                    else s.series.filter { it.title.contains(searchQuery, ignoreCase = true) }

                    PullToRefreshBox(
                        isRefreshing = refreshing,
                        onRefresh = viewModel::refresh,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (filtered.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    if (searchQuery.isNotBlank()) "Nothing matches \"$searchQuery\"" else "No series here yet",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            val columns = when (viewMode) {
                                LibraryViewMode.GRID -> GridCells.Adaptive(appearance.coverSize.gridMinDp.dp)
                                LibraryViewMode.COMPACT -> GridCells.Adaptive((appearance.coverSize.gridMinDp * 0.72f).dp)
                                LibraryViewMode.LIST -> GridCells.Fixed(1)
                            }
                            LazyVerticalGrid(
                                columns = columns,
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(if (viewMode == LibraryViewMode.LIST) 4.dp else 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(if (viewMode == LibraryViewMode.COMPACT) 8.dp else 12.dp),
                            ) {
                                items(filtered, key = { it.id }) { series ->
                                    when (viewMode) {
                                        LibraryViewMode.GRID -> SeriesPoster(
                                            series = series,
                                            onClick = { onSeriesClick(series.id) },
                                            blurUnread = appearance.blurUnreadCovers,
                                        )
                                        LibraryViewMode.COMPACT -> SeriesPoster(
                                            series = series,
                                            onClick = { onSeriesClick(series.id) },
                                            showTitle = false,
                                            blurUnread = appearance.blurUnreadCovers,
                                        )
                                        LibraryViewMode.LIST -> SeriesListRow(series) { onSeriesClick(series.id) }
                                    }
                                }
                                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(8.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScopeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
        border = null,
    )
}

@Composable
private fun SeriesListRow(series: Series, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverImage(
            url = series.thumbUrl,
            contentDescription = series.title,
            modifier = Modifier
                .width(56.dp)
                .aspectRatio(2f / 3f),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                series.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                buildString {
                    append("${series.bookCount} books")
                    if (series.unreadCount > 0) append(" · ${series.unreadCount} unread")
                    series.status?.let { append(" · ${it.lowercase().replaceFirstChar(Char::uppercase)}") }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (series.bookCount > 0 && series.readBookCount > 0) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { series.readBookCount.toFloat() / series.bookCount },
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = MaterialTheme.colorScheme.tertiary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    drawStopIndicator = {},
                )
            }
        }
        if (series.unreadCount > 0) {
            Box(
                Modifier
                    .padding(end = 8.dp)
                    .size(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.tertiary),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SeriesFilterSheet(
    genres: List<String>,
    publishers: List<String>,
    selectedGenre: String?,
    selectedPublisher: String?,
    onApply: (genre: String?, publisher: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var genre by remember { mutableStateOf(selectedGenre) }
    var publisher by remember { mutableStateOf(selectedPublisher) }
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
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Filter", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                TextButton(onClick = { genre = null; publisher = null }) { Text("Clear") }
            }
            if (publishers.isNotEmpty()) {
                Text("PUBLISHER", style = OverlineStyle, color = MaterialTheme.colorScheme.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    publishers.forEach { p ->
                        FilterChip(
                            selected = publisher == p,
                            onClick = { publisher = if (publisher == p) null else p },
                            label = { Text(p) },
                        )
                    }
                }
            }
            if (genres.isNotEmpty()) {
                Text("GENRE", style = OverlineStyle, color = MaterialTheme.colorScheme.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    genres.forEach { g ->
                        FilterChip(
                            selected = genre == g,
                            onClick = { genre = if (genre == g) null else g },
                            label = { Text(g.replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
            }
            Button(
                onClick = { onApply(genre, publisher) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Show results") }
        }
    }
}
