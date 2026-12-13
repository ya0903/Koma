package com.koma.client.ui.series

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowUp
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.koma.client.data.server.MediaServerRegistry
import com.koma.client.domain.model.Book
import com.koma.client.domain.model.MediaType
import com.koma.client.domain.model.ReadProgress
import com.koma.client.domain.model.Series
import com.koma.client.domain.repo.DownloadRepository
import com.koma.client.domain.repo.ServerRepository
import com.koma.client.ui.components.CoverImage
import com.koma.client.ui.components.displayTitle
import com.koma.client.ui.components.isRead
import com.koma.client.ui.components.progressFraction
import com.koma.client.ui.components.rememberCoverColors
import com.koma.client.ui.theme.OverlineStyle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SeriesDetailUiState(
    val loading: Boolean = true,
    val series: Series? = null,
    val books: List<Book> = emptyList(),
    val error: String? = null,
    val sortAscending: Boolean = true,
    val isSelectMode: Boolean = false,
    val selectedBookIds: Set<String> = emptySet(),
)

@HiltViewModel
class SeriesDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val serverRepo: ServerRepository,
    private val registry: MediaServerRegistry,
    private val downloadRepository: DownloadRepository,
) : ViewModel() {

    private val seriesId: String = savedStateHandle["seriesId"] ?: ""
    private val _state = MutableStateFlow(SeriesDetailUiState())
    val state: StateFlow<SeriesDetailUiState> = _state.asStateFlow()

    init { load() }

    /** Re-fetch books (progress) — called when returning from the reader. */
    fun refresh() = load()

    private var loadJob: kotlinx.coroutines.Job? = null

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val server = serverRepo.getActive() ?: return@launch
                val mediaServer = registry.get(server)
                val series = mediaServer.seriesDetail(seriesId)
                _state.update { it.copy(series = series) }

                mediaServer.books(seriesId).collect { books ->
                    _state.update { it.copy(loading = false, books = books) }
                }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun toggleSort() {
        _state.update { it.copy(sortAscending = !it.sortAscending) }
    }

    fun toggleSelectMode() {
        _state.update { it.copy(isSelectMode = !it.isSelectMode, selectedBookIds = emptySet()) }
    }

    /** Long-press: enter selection mode with [bookId] already selected. */
    fun startSelection(bookId: String) {
        _state.update { it.copy(isSelectMode = true, selectedBookIds = setOf(bookId)) }
    }

    fun selectAll() {
        _state.update { s ->
            val all = s.books.map { it.id }.toSet()
            s.copy(selectedBookIds = if (s.selectedBookIds.size == all.size) emptySet() else all)
        }
    }

    fun downloadAll() {
        _state.update { it.copy(selectedBookIds = it.books.map { b -> b.id }.toSet()) }
        downloadSelected()
    }

    fun toggleBookSelection(bookId: String) {
        _state.update { s ->
            val newSet = if (bookId in s.selectedBookIds) {
                s.selectedBookIds - bookId
            } else {
                s.selectedBookIds + bookId
            }
            s.copy(selectedBookIds = newSet)
        }
    }

    fun markSelectedRead() {
        viewModelScope.launch {
            try {
                val server = serverRepo.getActive() ?: return@launch
                val mediaServer = registry.get(server)
                val selectedIds = _state.value.selectedBookIds
                val books = _state.value.books.filter { it.id in selectedIds }
                books.forEach { book ->
                    mediaServer.updateProgress(
                        bookId = book.id,
                        progress = ReadProgress(
                            bookId = book.id,
                            page = (book.pageCount - 1).coerceAtLeast(0),
                            completed = true,
                        ),
                    )
                }
                // Optimistically update local state
                _state.update { s ->
                    val updatedBooks = s.books.map { book ->
                        if (book.id in selectedIds) {
                            book.copy(
                                readProgress = ReadProgress(
                                    bookId = book.id,
                                    page = (book.pageCount - 1).coerceAtLeast(0),
                                    completed = true,
                                ),
                            )
                        } else book
                    }
                    s.copy(books = updatedBooks, isSelectMode = false, selectedBookIds = emptySet())
                }
            } catch (_: Exception) {
                // Ignore errors silently for now
            }
        }
    }

    /**
     * Mark [bookId] and every earlier book (by number) as read — "read up to here".
     * The quick way to catch up the first N chapters without hand-selecting each.
     */
    fun markUpToHere(bookId: String) {
        viewModelScope.launch {
            try {
                val server = serverRepo.getActive() ?: return@launch
                val mediaServer = registry.get(server)
                val ordered = _state.value.books.sortedBy { it.number ?: Int.MAX_VALUE }
                val idx = ordered.indexOfFirst { it.id == bookId }
                if (idx < 0) return@launch
                val targetIds = ordered.take(idx + 1).map { it.id }.toSet()
                ordered.take(idx + 1).forEach { book ->
                    mediaServer.updateProgress(
                        bookId = book.id,
                        progress = ReadProgress(
                            bookId = book.id,
                            page = (book.pageCount - 1).coerceAtLeast(0),
                            completed = true,
                        ),
                    )
                }
                _state.update { s ->
                    val updatedBooks = s.books.map { book ->
                        if (book.id in targetIds) {
                            book.copy(
                                readProgress = ReadProgress(
                                    bookId = book.id,
                                    page = (book.pageCount - 1).coerceAtLeast(0),
                                    completed = true,
                                ),
                            )
                        } else book
                    }
                    s.copy(books = updatedBooks, isSelectMode = false, selectedBookIds = emptySet())
                }
            } catch (_: Exception) {
                // Ignore errors silently for now
            }
        }
    }

    fun downloadSelected() {
        viewModelScope.launch {
            try {
                val server = serverRepo.getActive() ?: return@launch
                val mediaServer = registry.get(server)
                val selectedIds = _state.value.selectedBookIds
                val books = _state.value.books.filter { it.id in selectedIds }
                val currentSeries = _state.value.series
                books.forEach { book ->
                    val url = mediaServer.fileUrl(book.id)
                    downloadRepository.enqueue(
                        bookId = book.id,
                        serverId = server.id,
                        title = book.title,
                        fileUrl = url,
                        mediaType = book.mediaType.name,
                        seriesId = book.seriesId,
                        seriesTitle = currentSeries?.title ?: book.seriesTitle,
                        thumbUrl = book.thumbUrl ?: currentSeries?.thumbUrl ?: "",
                    )
                }
                _state.update { it.copy(isSelectMode = false, selectedBookIds = emptySet()) }
            } catch (_: Exception) {
                // Ignore errors silently for now
            }
        }
    }
}

private fun formatFileSize(bytes: Long?): String {
    if (bytes == null || bytes <= 0) return ""
    val mb = bytes / 1_048_576.0
    return if (mb >= 1) "%.1f MB".format(mb) else "${bytes / 1024} KB"
}

private fun formatAuthors(authors: List<Pair<String, String>>): String {
    if (authors.isEmpty()) return ""
    // Group by role
    val byRole = authors.groupBy { it.second.lowercase() }
    val writers = byRole["writer"] ?: byRole["story"] ?: emptyList()
    val artists = byRole["penciller"] ?: byRole["artist"] ?: byRole["art"] ?: emptyList()
    return when {
        writers.isNotEmpty() && artists.isNotEmpty() && writers.map { it.first } != artists.map { it.first } ->
            "Story: ${writers.first().first} • Art: ${artists.first().first}"
        authors.size == 1 -> "By: ${authors.first().first}"
        else -> "By: ${authors.distinctBy { it.first }.take(2).joinToString(", ") { it.first }}"
    }
}

private fun formatStatus(status: String?): String = when (status?.uppercase()) {
    "ONGOING" -> "Ongoing"
    "ENDED" -> "Completed"
    "HIATUS" -> "Hiatus"
    "ABANDONED" -> "Abandoned"
    else -> status ?: ""
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SeriesDetailScreen(
    onBookClick: (bookId: String, mediaType: MediaType) -> Unit,
    onBack: () -> Unit,
    viewModel: SeriesDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    // Pick up progress changes after returning from the reader.
    var firstResume by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        if (!firstResume) viewModel.refresh()
        firstResume = false
        onPauseOrDispose { }
    }

    val sortedBooks = remember(state.books, state.sortAscending) {
        if (state.sortAscending) state.books.sortedBy { it.number ?: Int.MAX_VALUE }
        else state.books.sortedByDescending { it.number ?: Int.MIN_VALUE }
    }
    val series = state.series
    val colors = rememberCoverColors(series?.thumbUrl)
    val accent by animateColorAsState(colors?.accent ?: MaterialTheme.colorScheme.primary, label = "accent")
    val onAccent = colors?.onAccent ?: MaterialTheme.colorScheme.onPrimary

    // Top bar fades in once the hero has scrolled away.
    val barAlpha by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 600f).coerceIn(0f, 1f)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        when {
            state.loading && series == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            state.error != null && series == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(state.error!!, color = MaterialTheme.colorScheme.error)
            }

            series != null -> {
                var summaryExpanded by remember { mutableStateOf(false) }
                val firstUnread = state.books
                    .sortedBy { it.number ?: Int.MAX_VALUE }
                    .let { asc -> asc.firstOrNull { it.readProgress != null && !it.isRead() } ?: asc.firstOrNull { !it.isRead() } ?: asc.firstOrNull() }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = if (state.isSelectMode) 96.dp else 32.dp),
                ) {
                    item(key = "hero") {
                        SeriesHero(
                            series = series,
                            muted = colors?.muted,
                        )
                    }

                    // --- Primary actions ---
                    item(key = "actions") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (firstUnread != null) {
                                val started = firstUnread.readProgress != null && !firstUnread.isRead()
                                val label = when {
                                    series.readBookCount == 0 && !started -> "Start reading"
                                    started -> "Continue"
                                    else -> "Read next"
                                }
                                Button(
                                    onClick = { onBookClick(firstUnread.id, firstUnread.mediaType) },
                                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column(horizontalAlignment = Alignment.Start) {
                                        Text(label, style = MaterialTheme.typography.labelLarge)
                                        Text(
                                            firstUnread.displayTitle(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onAccent.copy(alpha = 0.75f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            FilledTonalIconButton(
                                onClick = { viewModel.downloadAll() },
                                modifier = Modifier.size(52.dp),
                            ) { Icon(Icons.Rounded.DownloadForOffline, "Download all") }
                            FilledTonalIconButton(
                                onClick = { viewModel.toggleSelectMode() },
                                modifier = Modifier.size(52.dp),
                            ) { Icon(Icons.Rounded.Checklist, "Select") }
                        }
                    }

                    // --- Stats strip ---
                    item(key = "stats") {
                        StatsStrip(series = series, books = state.books)
                    }

                    // --- Summary ---
                    series.summary?.takeIf { it.isNotBlank() }?.let { summary ->
                        item(key = "summary") {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 8.dp)
                                    .animateContentSize(),
                            ) {
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                    maxLines = if (summaryExpanded) Int.MAX_VALUE else 4,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (summary.length > 180) {
                                    Text(
                                        if (summaryExpanded) "Show less" else "Read more",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = accent,
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .clickable { summaryExpanded = !summaryExpanded },
                                    )
                                }
                            }
                        }
                    }

                    // --- Genres + tags ---
                    val chips = series.genres + series.tags.filterNot { it in series.genres }
                    if (chips.isNotEmpty()) {
                        item(key = "chips") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            ) {
                                chips.take(14).forEach { g ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        Text(
                                            g,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // --- Chapters header ---
                    item(key = "chaptersHeader") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (state.isSelectMode) "${state.selectedBookIds.size} selected" else "${state.books.size} books",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f),
                            )
                            if (state.isSelectMode) {
                                TextButton(onClick = { viewModel.selectAll() }) { Text("All") }
                                IconButton(onClick = { viewModel.toggleSelectMode() }) { Icon(Icons.Rounded.Close, "Cancel selection") }
                            } else {
                                TextButton(onClick = { viewModel.toggleSort() }) {
                                    Icon(
                                        if (state.sortAscending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                        null,
                                        Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (state.sortAscending) "Oldest first" else "Newest first")
                                }
                            }
                        }
                    }

                    items(sortedBooks, key = { it.id }) { book ->
                        ChapterRow(
                            book = book,
                            accent = accent,
                            selectMode = state.isSelectMode,
                            selected = book.id in state.selectedBookIds,
                            isNext = book.id == firstUnread?.id,
                            onClick = {
                                if (state.isSelectMode) viewModel.toggleBookSelection(book.id)
                                else onBookClick(book.id, book.mediaType)
                            },
                            onLongClick = { viewModel.startSelection(book.id) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }

        // --- Floating top bar (fades from transparent over the hero to solid) ---
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = barAlpha))
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.35f * (1f - barAlpha)),
                    contentColor = if (barAlpha > 0.5f) MaterialTheme.colorScheme.onSurface else Color.White,
                ),
            ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Text(
                series?.title ?: "",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = barAlpha),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
            )
        }

        // --- Selection action bar ---
        AnimatedVisibility(
            visible = state.isSelectMode && state.selectedBookIds.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
            ) {
                Column(Modifier.padding(8.dp)) {
                    // "Read up to here" — only unambiguous with a single anchor book selected.
                    if (state.selectedBookIds.size == 1) {
                        val anchorId = state.selectedBookIds.first()
                        FilledTonalButton(
                            onClick = { viewModel.markUpToHere(anchorId) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        ) {
                            Icon(Icons.Rounded.KeyboardDoubleArrowUp, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Mark this & all earlier as read")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.markSelectedRead() },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.DoneAll, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Mark read")
                        }
                        FilledTonalButton(onClick = { viewModel.downloadSelected() }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.DownloadForOffline, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Download")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeriesHero(series: Series, muted: Color?) {
    val bg = MaterialTheme.colorScheme.background
    val wash by animateColorAsState(muted ?: MaterialTheme.colorScheme.surfaceContainerHigh, label = "heroWash")
    Box(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
    ) {
        // Backdrop
        Box(
            Modifier
                .matchParentSize()
                .background(wash),
        )
        AsyncImage(
            model = series.thumbUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.6f,
            modifier = Modifier
                .matchParentSize()
                .blur(36.dp),
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.25f),
                        0.55f to bg.copy(alpha = 0.55f),
                        1f to bg,
                    ),
                ),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 64.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            CoverImage(
                url = series.thumbUrl,
                contentDescription = series.title,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .width(132.dp)
                    .aspectRatio(2f / 3f)
                    .shadow(24.dp, RoundedCornerShape(14.dp)),
            )
            Column(Modifier.weight(1f)) {
                val statusLabel = formatStatus(series.status)
                if (statusLabel.isNotBlank()) {
                    Text(
                        statusLabel.uppercase(),
                        style = OverlineStyle,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    series.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                val authorLine = formatAuthors(series.authors)
                if (authorLine.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        authorLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val meta = listOfNotNull(
                    series.releaseDate?.take(4)?.takeIf { it.isNotBlank() },
                    series.publisher?.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsStrip(series: Series, books: List<Book>) {
    val total = if (books.isNotEmpty()) books.size else series.bookCount
    val read = if (books.isNotEmpty()) books.count { it.isRead() } else series.readBookCount
    val pages = books.sumOf { it.pageCount }
    val fraction = if (total > 0) read.toFloat() / total else 0f
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Stat("$read/$total", "Read", Modifier.weight(1f))
                Stat("${(fraction * 100).toInt()}%", "Complete", Modifier.weight(1f))
                Stat(if (pages > 0) "%,d".format(pages) else "—", "Pages", Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = MaterialTheme.colorScheme.tertiary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                drawStopIndicator = {},
            )
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChapterRow(
    book: Book,
    accent: Color,
    selectMode: Boolean,
    selected: Boolean,
    isNext: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val read = book.isRead()
    val fraction = book.progressFraction()
    val rowBg by animateColorAsState(
        when {
            selected -> accent.copy(alpha = 0.16f)
            isNext -> MaterialTheme.colorScheme.surfaceContainer
            else -> Color.Transparent
        },
        label = "rowBg",
    )
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(rowBg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            CoverImage(
                url = book.thumbUrl,
                contentDescription = null,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .width(48.dp)
                    .aspectRatio(2f / 3f)
                    .alpha(if (read && !selectMode) 0.55f else 1f),
            )
            if (selectMode) {
                Box(
                    Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) accent.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        null,
                        tint = Color.White,
                    )
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!read && book.readProgress == null) {
                    Box(
                        Modifier
                            .padding(end = 6.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiary),
                    )
                }
                Text(
                    book.displayTitle(),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (read) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(2.dp))
            val detail = buildList {
                book.number?.let { if (book.displayTitle() != "Chapter $it") add("#$it") }
                if (book.pageCount > 0) add("${book.pageCount} pages")
                formatFileSize(book.sizeBytes).takeIf { it.isNotBlank() }?.let(::add)
                if (book.mediaType != MediaType.IMAGE) add(book.mediaType.name)
            }.joinToString(" · ")
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (fraction > 0f && !read) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    drawStopIndicator = {},
                )
            }
        }
        when {
            read -> Icon(Icons.Rounded.CheckCircle, "Read", tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
            isNext && !selectMode -> Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = 0.2f)) {
                Text(
                    "NEXT",
                    style = OverlineStyle,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}
