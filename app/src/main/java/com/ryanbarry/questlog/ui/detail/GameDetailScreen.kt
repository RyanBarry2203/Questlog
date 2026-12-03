package com.ryanbarry.questlog.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ryanbarry.questlog.R
import com.ryanbarry.questlog.data.local.GameEntity
import com.ryanbarry.questlog.data.local.PlaySessionEntity
import com.ryanbarry.questlog.ui.common.ConfirmDeleteDialog
import com.ryanbarry.questlog.ui.common.CoverImage
import com.ryanbarry.questlog.ui.common.EmptyState
import com.ryanbarry.questlog.ui.common.RatingStars
import com.ryanbarry.questlog.ui.common.StatItem
import com.ryanbarry.questlog.ui.common.StatusBadge
import com.ryanbarry.questlog.ui.common.formatForDisplay
import com.ryanbarry.questlog.ui.common.formatPlayTime
import com.ryanbarry.questlog.ui.common.toLocalDateUtc

@Composable
fun GameDetailRoute(
    viewModel: GameDetailViewModel,
    onBack: () -> Unit,
    onEditGame: (Long) -> Unit,
    onAddSession: (Long) -> Unit,
    onEditSession: (gameId: Long, sessionId: Long) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Deleting is a state change rather than a one-off event, so it also survives rotation.
    LaunchedEffect(uiState.isDeleted) {
        if (uiState.isDeleted) onBack()
    }

    GameDetailScreen(
        uiState = uiState,
        onBack = onBack,
        onEditGame = onEditGame,
        onDeleteGame = viewModel::deleteGame,
        onAddSession = onAddSession,
        onEditSession = onEditSession,
        onDeleteSession = viewModel::deleteSession,
        onErrorShown = viewModel::errorShown,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameDetailScreen(
    uiState: GameDetailUiState,
    onBack: () -> Unit,
    onEditGame: (Long) -> Unit,
    onDeleteGame: () -> Unit,
    onAddSession: (Long) -> Unit,
    onEditSession: (gameId: Long, sessionId: Long) -> Unit,
    onDeleteSession: (PlaySessionEntity) -> Unit,
    onErrorShown: () -> Unit,
) {
    val game = uiState.game
    var confirmDeleteGame by rememberSaveable { mutableStateOf(false) }
    var sessionToDelete by remember { mutableStateOf<PlaySessionEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            onErrorShown()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(game?.title ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (game != null) {
                        IconButton(onClick = { onEditGame(game.id) }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit game")
                        }
                        IconButton(onClick = { confirmDeleteGame = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete game")
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (game != null) {
                // The extended FAB doesn't expose its text label to accessibility services,
                // so give it a content description that TalkBack (and UI tests) can find.
                ExtendedFloatingActionButton(
                    onClick = { onAddSession(game.id) },
                    modifier = Modifier.semantics { contentDescription = "Log session" },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Log session") },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(Modifier.padding(innerPadding).fillMaxSize()) {
            when {
                uiState.isLoading || uiState.isDeleted -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                game == null -> EmptyState(
                    icon = painterResource(R.drawable.ic_controller),
                    title = "Game not found",
                    message = "It may have been deleted.",
                    actionLabel = "Back to library",
                    onAction = onBack,
                    modifier = Modifier.align(Alignment.Center),
                )
                else -> DetailContent(
                    game = game,
                    uiState = uiState,
                    onEditSession = { onEditSession(game.id, it.id) },
                    onDeleteSession = { sessionToDelete = it },
                )
            }
        }
    }

    if (confirmDeleteGame && game != null) {
        ConfirmDeleteDialog(
            title = "Delete ${game.title}?",
            message = "This also deletes its ${uiState.sessions.size} logged session(s) and cover photo. This can't be undone.",
            onConfirm = {
                confirmDeleteGame = false
                onDeleteGame()
            },
            onDismiss = { confirmDeleteGame = false },
        )
    }
    sessionToDelete?.let { session ->
        ConfirmDeleteDialog(
            title = "Delete this session?",
            message = "${formatPlayTime(session.durationMinutes)} on ${session.playedAt.toLocalDateUtc().formatForDisplay()} will be removed.",
            onConfirm = {
                sessionToDelete = null
                onDeleteSession(session)
            },
            onDismiss = { sessionToDelete = null },
        )
    }
}

/**
 * Wide windows (landscape, tablets) show the game info and the session list side by side;
 * narrow windows stack them in one scrolling list.
 */
@Composable
private fun DetailContent(
    game: GameEntity,
    uiState: GameDetailUiState,
    onEditSession: (PlaySessionEntity) -> Unit,
    onDeleteSession: (PlaySessionEntity) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= 600.dp) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(
                    Modifier
                        .weight(0.4f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, bottom = 16.dp),
                ) {
                    GameHeader(game, uiState)
                }
                LazyColumn(Modifier.weight(0.6f).fillMaxHeight(), contentPadding = PaddingValues(bottom = 88.dp)) {
                    sessionItems(uiState.sessions, onEditSession, onDeleteSession)
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
                item { GameHeader(game, uiState, Modifier.padding(horizontal = 16.dp)) }
                sessionItems(uiState.sessions, onEditSession, onDeleteSession)
            }
        }
    }
}

@Composable
private fun GameHeader(game: GameEntity, uiState: GameDetailUiState, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ElevatedCard {
            CoverImage(
                photoPath = game.coverPhotoPath,
                title = game.title,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f),
            )
        }
        Text(game.title, style = MaterialTheme.typography.headlineSmall)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatusBadge(game.status)
            Text(game.platform.label, style = MaterialTheme.typography.bodyMedium)
        }
        RatingStars(game.rating, starSize = 24.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            StatItem("Time played", formatPlayTime(uiState.totalMinutes))
            StatItem("Sessions", uiState.sessions.size.toString())
        }
        Text(
            "Play sessions",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

private fun LazyListScope.sessionItems(
    sessions: List<PlaySessionEntity>,
    onEditSession: (PlaySessionEntity) -> Unit,
    onDeleteSession: (PlaySessionEntity) -> Unit,
) {
    if (sessions.isEmpty()) {
        item {
            Text(
                "No sessions yet. Tap \"Log session\" after you play.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
    items(sessions, key = { it.id }) { session ->
        ListItem(
            headlineContent = { Text(formatPlayTime(session.durationMinutes)) },
            supportingContent = {
                val date = session.playedAt.toLocalDateUtc().formatForDisplay()
                Text(if (session.note.isBlank()) date else "$date · ${session.note}", maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            trailingContent = {
                Row {
                    IconButton(onClick = { onEditSession(session) }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit session")
                    }
                    IconButton(onClick = { onDeleteSession(session) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete session")
                    }
                }
            },
        )
    }
}
