package com.koma.client.ui.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import android.net.Uri
import com.koma.client.ui.collections.CollectionDetailScreen
import com.koma.client.ui.collections.CollectionsScreen
import com.koma.client.ui.readlists.ReadListDetailScreen
import com.koma.client.ui.readlists.ReadListsScreen
import com.koma.client.data.server.MediaServerRegistry
import com.koma.client.domain.model.Book
import com.koma.client.domain.model.MediaType
import com.koma.client.domain.repo.ServerRepository
import com.koma.client.ui.components.CoverImage
import com.koma.client.ui.components.displayTitle
import com.koma.client.ui.components.progressFraction
import com.koma.client.ui.components.rememberCoverColors
import com.koma.client.ui.dashboard.DashboardScreen
import com.koma.client.ui.offline.OfflineScreen
import com.koma.client.ui.series.SeriesDetailScreen
import com.koma.client.ui.series.SeriesListScreen
import com.koma.client.ui.server.ServerScreen
import com.koma.client.ui.settings.AppearancePreferences
import com.koma.client.ui.settings.AppearanceState
import com.koma.client.ui.settings.DockStyle
import com.koma.client.ui.settings.SettingsScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class KomaTab(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val showsContinueBar: Boolean,
) {
    HOME("Home", Icons.Outlined.Home, Icons.Rounded.Home, true),
    LIBRARY("Library", Icons.Outlined.CollectionsBookmark, Icons.Rounded.CollectionsBookmark, true),
    OFFLINE("Downloads", Icons.Outlined.DownloadForOffline, Icons.Rounded.DownloadForOffline, true),
    SERVER("Server", Icons.Outlined.Dns, Icons.Rounded.Dns, false),
    SETTINGS("Settings", Icons.Outlined.Settings, Icons.Rounded.Settings, false),
}

/**
 * Shell-level state: appearance (dock style) + the "continue reading" mini bar — the
 * reading equivalent of a music player's compact now-playing bar.
 */
@HiltViewModel
class AppShellViewModel @Inject constructor(
    appearance: AppearancePreferences,
    private val serverRepo: ServerRepository,
    private val registry: MediaServerRegistry,
) : ViewModel() {
    val appearance: StateFlow<AppearanceState> =
        appearance.state.stateIn(viewModelScope, SharingStarted.Eagerly, AppearanceState())

    private val _continueBook = MutableStateFlow<Book?>(null)
    val continueBook: StateFlow<Book?> = _continueBook.asStateFlow()

    private val _dismissedId = MutableStateFlow<String?>(null)
    val dismissedId: StateFlow<String?> = _dismissedId.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            runCatching {
                val server = serverRepo.getActive() ?: return@launch
                val ms = registry.get(server)
                ms.keepReadingBooks(null).firstOrNull()
                    ?: ms.onDeckBooks(null).firstOrNull { it.readProgress != null && it.readProgress.completed.not() }
            }.onSuccess { _continueBook.value = it }
        }
    }

    fun dismiss() { _dismissedId.value = _continueBook.value?.id }
}

@Composable
fun KomaAppShell(
    onOpenReader: (bookId: String, mediaType: MediaType) -> Unit,
    onAddServer: () -> Unit,
    viewModel: AppShellViewModel = hiltViewModel(),
) {
    var selectedTab by rememberSaveable { mutableStateOf(KomaTab.HOME) }
    val tabNavControllers = KomaTab.entries.associateWith { rememberNavController() }
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val continueBook by viewModel.continueBook.collectAsStateWithLifecycle()
    val dismissedId by viewModel.dismissedId.collectAsStateWithLifecycle()

    // Refresh whenever we come back from the reader.
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    val onTabClick: (KomaTab) -> Unit = { tab ->
        if (selectedTab == tab) {
            tabNavControllers[tab]?.let { nc ->
                nc.graph.startDestinationRoute?.let { nc.popBackStack(it, inclusive = false) }
            }
        } else {
            selectedTab = tab
        }
    }

    val book = continueBook
    val showContinue = appearance.showContinueBar && selectedTab.showsContinueBar &&
        book != null && book.id != dismissedId

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column {
                AnimatedVisibility(
                    visible = showContinue,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    if (book != null) {
                        ContinueReadingBar(
                            book = book,
                            floating = appearance.dockStyle == DockStyle.FLOATING,
                            onOpen = { onOpenReader(book.id, book.mediaType) },
                            onDismiss = viewModel::dismiss,
                        )
                    }
                }
                when (appearance.dockStyle) {
                    DockStyle.FLOATING -> FloatingDock(selectedTab, onTabClick)
                    DockStyle.CLASSIC -> ClassicDock(selectedTab, onTabClick)
                }
            }
        },
    ) { padding ->
        val navController = tabNavControllers.getValue(selectedTab)
        val modifier = Modifier.padding(padding)
        when (selectedTab) {
            KomaTab.HOME -> HomeTabNav(navController, onOpenReader, modifier)
            KomaTab.LIBRARY -> LibraryTabNav(navController, onOpenReader, modifier)
            KomaTab.OFFLINE -> OfflineScreen(
                modifier = modifier,
                onOpenReader = { bookId, mediaType -> onOpenReader(bookId, MediaType.valueOf(mediaType)) },
            )
            KomaTab.SERVER -> ServerScreen(onSwitchServer = onAddServer, modifier = modifier)
            KomaTab.SETTINGS -> SettingsScreen(modifier = modifier)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Docks
// ---------------------------------------------------------------------------------------------

@Composable
private fun FloatingDock(selected: KomaTab, onClick: (KomaTab) -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp, top = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .shadow(18.dp, RoundedCornerShape(32.dp), ambientColor = Color.Black, spotColor = Color.Black),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KomaTab.entries.forEach { tab ->
                    DockItem(tab = tab, selected = tab == selected, onClick = { onClick(tab) }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DockItem(tab: KomaTab, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val pill by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent,
        label = "pill",
    )
    val tint by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "tint",
    )
    val labelAlpha by animateFloatAsState(if (selected) 1f else 0.7f, label = "labelAlpha")
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = androidx.compose.material3.ripple(bounded = true),
                onClick = onClick,
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(pill)
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Icon(
                if (selected) tab.selectedIcon else tab.icon,
                contentDescription = tab.label,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            tab.label,
            style = MaterialTheme.typography.labelSmall,
            color = tint.copy(alpha = labelAlpha),
            maxLines = 1,
        )
    }
}

@Composable
private fun ClassicDock(selected: KomaTab, onClick: (KomaTab) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        KomaTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onClick(tab) },
                icon = { Icon(if (tab == selected) tab.selectedIcon else tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label, maxLines = 1) },
            )
        }
    }
}

/** Compact "now reading" bar, tinted by the current cover (Symfonium compact player analogue). */
@Composable
private fun ContinueReadingBar(
    book: Book,
    floating: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = rememberCoverColors(book.thumbUrl)
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val bg by animateColorAsState(
        colors?.muted?.let { androidx.compose.ui.graphics.lerp(base, it, 0.55f) } ?: base,
        label = "barBg",
    )
    val accent by animateColorAsState(colors?.accent ?: MaterialTheme.colorScheme.primary, label = "barAccent")
    val fraction = book.progressFraction()
    val shape = RoundedCornerShape(if (floating) 20.dp else 0.dp)

    Surface(
        onClick = onOpen,
        shape = shape,
        color = bg,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (floating) 16.dp else 0.dp)
            .padding(top = if (floating) 4.dp else 0.dp),
    ) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverImage(
                    url = book.thumbUrl,
                    contentDescription = null,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .height(46.dp)
                        .aspectRatio(2f / 3f),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        book.seriesTitle.ifBlank { book.title },
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        buildString {
                            append(book.displayTitle())
                            if (book.pageCount > 0) append(" · ${(fraction * 100).toInt()}%")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    onClick = onOpen,
                    shape = CircleShape,
                    color = accent,
                    contentColor = colors?.onAccent ?: MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume reading")
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Hide", tint = Color.White.copy(alpha = 0.6f))
                }
            }
            // progress hairline along the bottom edge
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.White.copy(alpha = 0.12f)),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction)
                        .background(accent),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Per-tab nav graphs
// ---------------------------------------------------------------------------------------------

@Composable
private fun HomeTabNav(
    navController: NavHostController,
    onOpenReader: (bookId: String, mediaType: MediaType) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(navController = navController, startDestination = "home_dashboard", modifier = modifier) {
        composable("home_dashboard") {
            DashboardScreen(
                onBookClick = { bookId, mediaType -> onOpenReader(bookId, mediaType) },
                onSeriesClick = { seriesId -> navController.navigate("home_series_detail/$seriesId") },
                onSeeAllLibraries = { },
                onSeeAll = { libraryId -> navController.navigate("home_series_list/$libraryId") },
            )
        }
        composable("home_series_detail/{seriesId}") {
            SeriesDetailScreen(
                onBookClick = { bookId, mediaType -> onOpenReader(bookId, mediaType) },
                onBack = { navController.popBackStack() },
            )
        }
        composable("home_series_list/{libraryId}") {
            SeriesListScreen(
                onSeriesClick = { seriesId -> navController.navigate("home_series_detail/$seriesId") },
                onBack = { navController.popBackStack() },
            )
        }
    }
}

@Composable
private fun LibraryTabNav(
    navController: NavHostController,
    onOpenReader: (bookId: String, mediaType: MediaType) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(navController = navController, startDestination = "library_root", modifier = modifier) {
        composable("library_root") {
            SeriesListScreen(
                onSeriesClick = { seriesId -> navController.navigate("library_series_detail/$seriesId") },
                onBack = null,
                onOpenCollections = { navController.navigate("collections") },
                onOpenReadLists = { navController.navigate("readlists") },
            )
        }
        composable("library_series_detail/{seriesId}") {
            SeriesDetailScreen(
                onBookClick = { bookId, mediaType -> onOpenReader(bookId, mediaType) },
                onBack = { navController.popBackStack() },
            )
        }
        composable("collections") {
            CollectionsScreen(
                onOpenCollection = { id, name -> navController.navigate("collection/$id/${Uri.encode(name)}") },
                onBack = { navController.popBackStack() },
            )
        }
        composable("collection/{collectionId}/{name}") { entry ->
            CollectionDetailScreen(
                title = Uri.decode(entry.arguments?.getString("name").orEmpty()),
                onSeriesClick = { seriesId -> navController.navigate("library_series_detail/$seriesId") },
                onBack = { navController.popBackStack() },
            )
        }
        composable("readlists") {
            ReadListsScreen(
                onOpenReadList = { id, name -> navController.navigate("readlist/$id/${Uri.encode(name)}") },
                onBack = { navController.popBackStack() },
            )
        }
        composable("readlist/{readListId}/{name}") { entry ->
            ReadListDetailScreen(
                title = Uri.decode(entry.arguments?.getString("name").orEmpty()),
                onBookClick = { bookId, mediaType -> onOpenReader(bookId, mediaType) },
                onBack = { navController.popBackStack() },
            )
        }
    }
}
