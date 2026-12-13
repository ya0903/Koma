package com.koma.client.ui.readlists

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
import androidx.compose.material.icons.automirrored.rounded.ListAlt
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
import com.koma.client.domain.model.ReadList
import com.koma.client.domain.repo.ServerRepository
import com.koma.client.ui.components.BrowseCard
import com.koma.client.ui.components.EmptyState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ReadListsUiState {
    data object Loading : ReadListsUiState
    data class Loaded(val readLists: List<ReadList>) : ReadListsUiState
    data class Error(val message: String) : ReadListsUiState
}

@HiltViewModel
class ReadListsViewModel @Inject constructor(
    private val serverRepo: ServerRepository,
    private val registry: MediaServerRegistry,
) : ViewModel() {
    private val _state = MutableStateFlow<ReadListsUiState>(ReadListsUiState.Loading)
    val state: StateFlow<ReadListsUiState> = _state.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = ReadListsUiState.Loading
            runCatching {
                val server = serverRepo.getActive() ?: error("No active server")
                registry.get(server).readLists(null)
            }.onSuccess { _state.value = ReadListsUiState.Loaded(it) }
                .onFailure { _state.value = ReadListsUiState.Error(it.message ?: "Failed to load read lists") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadListsScreen(
    onOpenReadList: (readListId: String, name: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReadListsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Read lists", style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        when (val s = state) {
            is ReadListsUiState.Loading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator()
            }
            is ReadListsUiState.Error -> EmptyState(
                icon = Icons.AutoMirrored.Rounded.ListAlt,
                title = "Couldn't load read lists",
                subtitle = s.message,
                modifier = Modifier.padding(padding),
                onRetry = viewModel::load,
            )
            is ReadListsUiState.Loaded -> if (s.readLists.isEmpty()) {
                EmptyState(
                    icon = Icons.AutoMirrored.Rounded.ListAlt,
                    title = "No read lists",
                    subtitle = "Read lists you create on the server appear here.",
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
                    items(s.readLists, key = { it.id }) { rl ->
                        BrowseCard(
                            title = rl.name,
                            subtitle = "${rl.bookCount} books",
                            thumbUrl = rl.thumbUrl,
                            count = rl.bookCount,
                            onClick = { onOpenReadList(rl.id, rl.name) },
                        )
                    }
                }
            }
        }
    }
}
