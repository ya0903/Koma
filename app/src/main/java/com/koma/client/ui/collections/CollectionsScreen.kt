package com.koma.client.ui.collections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koma.client.data.server.MediaServerRegistry
import com.koma.client.domain.model.Collection
import com.koma.client.domain.repo.ServerRepository
import com.koma.client.ui.components.BrowseCard
import com.koma.client.ui.components.EmptyState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface CollectionsUiState {
    data object Loading : CollectionsUiState
    data class Loaded(val collections: List<Collection>) : CollectionsUiState
    data class Error(val message: String) : CollectionsUiState
}

@HiltViewModel
class CollectionsViewModel @Inject constructor(
    private val serverRepo: ServerRepository,
    private val registry: MediaServerRegistry,
) : ViewModel() {
    private val _state = MutableStateFlow<CollectionsUiState>(CollectionsUiState.Loading)
    val state: StateFlow<CollectionsUiState> = _state.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = CollectionsUiState.Loading
            runCatching {
                val server = serverRepo.getActive() ?: error("No active server")
                registry.get(server).collections(null)
            }.onSuccess { _state.value = CollectionsUiState.Loaded(it) }
                .onFailure { _state.value = CollectionsUiState.Error(it.message ?: "Failed to load collections") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionsScreen(
    onOpenCollection: (collectionId: String, name: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CollectionsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Collections", style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        when (val s = state) {
            is CollectionsUiState.Loading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator()
            }
            is CollectionsUiState.Error -> EmptyState(
                icon = Icons.Rounded.Dashboard,
                title = "Couldn't load collections",
                subtitle = s.message,
                modifier = Modifier.padding(padding),
                onRetry = viewModel::load,
            )
            is CollectionsUiState.Loaded -> if (s.collections.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.Dashboard,
                    title = "No collections",
                    subtitle = "Collections you create on the server appear here.",
                    modifier = Modifier.padding(padding),
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.padding(padding),
                ) {
                    items(s.collections, key = { it.id }) { c ->
                        BrowseCard(
                            title = c.name,
                            subtitle = "${c.seriesCount} series",
                            thumbUrl = c.thumbUrl,
                            count = c.seriesCount,
                            onClick = { onOpenCollection(c.id, c.name) },
                        )
                    }
                }
            }
        }
    }
}
