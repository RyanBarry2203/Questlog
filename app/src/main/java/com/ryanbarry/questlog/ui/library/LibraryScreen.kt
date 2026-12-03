package com.ryanbarry.questlog.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ryanbarry.questlog.R
import com.ryanbarry.questlog.data.local.GameStatus
import com.ryanbarry.questlog.data.local.GameSummary
import com.ryanbarry.questlog.ui.common.CoverImage
import com.ryanbarry.questlog.ui.common.EmptyState
import com.ryanbarry.questlog.ui.common.RatingStars
import com.ryanbarry.questlog.ui.common.StatusBadge
import com.ryanbarry.questlog.ui.common.formatPlayTime

/** Route: connects the ViewModel to the stateless [LibraryScreen]. */
@Composable
fun LibraryRoute(
    viewModel: LibraryViewModel,
    onAddGame: () -> Unit,
    onOpenGame: (Long) -> Unit,
    onOpenStats: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val randomPick by viewModel.randomPick.collectAsStateWithLifecycle()

    // Accelerometer on only while this screen is at least STARTED; off when you leave it or the app.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.listenForShakes()
        }
    }

    LibraryScreen(
        uiState = uiState,
        onFilterChange = viewModel::onFilterChange,
        onQueryChange = viewModel::onQueryChange,
        onPickRandom = viewModel::pickRandomBacklogGame,
        onAddGame = onAddGame,
        onOpenGame = onOpenGame,
        onOpenStats = onOpenStats,
        headerContent = {
            if (!uiState.libraryIsEmpty && !uiState.isLoading) {
                Text(
                    text = if (viewModel.shakeAvailable) {
                        "Can't decide? Shake your phone to pick a backlog game."
                    } else {
                        "Shake-to-pick needs an accelerometer. Use the dice button instead."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                )
            }
        },
    )

    randomPick?.let { pick ->
        RandomPickDialog(
            pick = pick,
            onOpenGame = { id ->
                viewModel.dismissRandomPick()
                onOpenGame(id)
            },
            onRollAgain = viewModel::pickRandomBacklogGame,
            onDismiss = viewModel::dismissRandomPick,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    onFilterChange: (GameStatus?) -> Unit,
    onQueryChange: (String) -> Unit,
    onPickRandom: () -> Unit,
    onAddGame: () -> Unit,
    onOpenGame: (Long) -> Unit,
    onOpenStats: () -> Unit,
    modifier: Modifier = Modifier,
    headerContent: @Composable () -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Questlog") },
                actions = {
                    IconButton(onClick = onPickRandom) {
                        Icon(painterResource(R.drawable.ic_dice), contentDescription = "Pick a random backlog game")
                    }
                    IconButton(onClick = onOpenStats) {
                        Icon(painterResource(R.drawable.ic_stats), contentDescription = "Stats and settings")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddGame) {
                Icon(Icons.Filled.Add, contentDescription = "Add game")
            }
        },
    ) { innerPadding ->
        Column(Modifier.padding(innerPadding).fillMaxSize()) {
            headerContent()
            when {
                uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                uiState.libraryIsEmpty -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = painterResource(R.drawable.ic_controller),
                        title = "Your library is empty",
                        message = "Add the games you're playing, finished or want to play next.",
                        actionLabel = "Add your first game",
                        onAction = onAddGame,
                    )
                }
                uiState.noMatches -> {
                    SearchAndFilters(uiState, onQueryChange, onFilterChange)
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyState(
                            icon = painterResource(R.drawable.ic_controller),
                            title = "No matching games",
                            message = "Try a different search or filter.",
                        )
                    }
                }
                // Search and filters sit inside the grid so they scroll away with the games.
                // In landscape this leaves the short screen height for the games themselves.
                else -> GameGrid(uiState.visibleGames, onOpenGame) {
                    // The grid already pads its sides, so the header adds no side padding of its own.
                    Column { SearchAndFilters(uiState, onQueryChange, onFilterChange, sidePadding = 0.dp) }
                }
            }
        }
    }
}

@Composable
private fun SearchAndFilters(
    uiState: LibraryUiState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (GameStatus?) -> Unit,
    sidePadding: Dp = 16.dp,
) {
    OutlinedTextField(
        value = uiState.query,
        onValueChange = onQueryChange,
        placeholder = { Text("Search your library") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (uiState.query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                }
            }
        },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = sidePadding)
            .testTag("librarySearch"),
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = sidePadding, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = uiState.statusFilter == null,
                onClick = { onFilterChange(null) },
                label = { Text("All (${uiState.allGames.size})") },
            )
        }
        items(GameStatus.entries) { status ->
            val count = uiState.allGames.count { it.game.status == status }
            FilterChip(
                selected = uiState.statusFilter == status,
                onClick = { onFilterChange(status) },
                label = { Text("${status.label} ($count)") },
            )
        }
    }
}

/** Adaptive grid: two columns on a portrait phone, more as the width grows in landscape. */
@Composable
private fun GameGrid(
    games: List<GameSummary>,
    onOpenGame: (Long) -> Unit,
    header: @Composable () -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("gameGrid"),
    ) {
        // The header spans every column, so it sits above the cards and scrolls with them.
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) { header() }
        items(games, key = { it.game.id }) { summary ->
            GameCard(summary, onClick = { onOpenGame(summary.game.id) })
        }
    }
}

@Composable
private fun GameCard(summary: GameSummary, onClick: () -> Unit) {
    val game = summary.game
    Card(onClick = onClick) {
        CoverImage(
            photoPath = game.coverPhotoPath,
            title = game.title,
            modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f),
        )
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(game.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                "${game.platform.label} · ${formatPlayTime(summary.totalMinutes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusBadge(game.status)
                if (game.rating != null) RatingStars(game.rating, starSize = 14.dp)
            }
        }
    }
}

@Composable
private fun RandomPickDialog(
    pick: RandomPick,
    onOpenGame: (Long) -> Unit,
    onRollAgain: () -> Unit,
    onDismiss: () -> Unit,
) {
    when (pick) {
        RandomPick.BacklogEmpty -> AlertDialog(
            onDismissRequest = onDismiss,
            icon = { Icon(painterResource(R.drawable.ic_dice), contentDescription = null) },
            title = { Text("Nothing in your backlog") },
            text = { Text("Add a game with the Backlog status and Questlog can pick one for you.") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
        )
        is RandomPick.Found -> AlertDialog(
            onDismissRequest = onDismiss,
            icon = { Icon(painterResource(R.drawable.ic_dice), contentDescription = null) },
            title = { Text("Play this next?") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    CoverImage(
                        photoPath = pick.game.game.coverPhotoPath,
                        title = pick.game.game.title,
                        modifier = Modifier.size(120.dp).clickable { onOpenGame(pick.game.game.id) },
                    )
                    Text(
                        pick.game.game.title,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    Text(pick.game.game.platform.label, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = { TextButton(onClick = { onOpenGame(pick.game.game.id) }) { Text("View game") } },
            dismissButton = { TextButton(onClick = onRollAgain) { Text("Roll again") } },
        )
    }
}
