package com.ryanbarry.questlog.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ryanbarry.questlog.AppContainer
import com.ryanbarry.questlog.data.local.GameStatus
import com.ryanbarry.questlog.data.local.GameSummary
import com.ryanbarry.questlog.data.repository.GameRepository
import com.ryanbarry.questlog.sensors.DeviceSensors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlin.random.Random

/** Result of "pick something from my backlog for me". */
sealed interface RandomPick {
    data class Found(val game: GameSummary) : RandomPick
    data object BacklogEmpty : RandomPick
}

data class LibraryUiState(
    val isLoading: Boolean = true,
    val allGames: List<GameSummary> = emptyList(),
    val visibleGames: List<GameSummary> = emptyList(),
    val statusFilter: GameStatus? = null,
    val query: String = "",
) {
    val libraryIsEmpty: Boolean get() = !isLoading && allGames.isEmpty()
    val noMatches: Boolean get() = !isLoading && allGames.isNotEmpty() && visibleGames.isEmpty()
}

class LibraryViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val repository: GameRepository,
    private val sensors: DeviceSensors,
    private val random: Random = Random.Default,
) : ViewModel() {

    /** Without an accelerometer the dice button in the top bar still works; the hint just changes. */
    val shakeAvailable: Boolean = sensors.hasAccelerometer

    // Filter and search text live in SavedStateHandle, so they survive rotation and process death.
    private val statusFilter = savedStateHandle.getStateFlow<GameStatus?>(KEY_FILTER, null)
    private val query = savedStateHandle.getStateFlow(KEY_QUERY, "")

    val uiState: StateFlow<LibraryUiState> =
        combine(repository.observeLibrary(), statusFilter, query) { games, filter, text ->
            LibraryUiState(
                isLoading = false,
                allGames = games,
                visibleGames = filterGames(games, filter, text),
                statusFilter = filter,
                query = text,
            )
        }.stateIn(
            scope = viewModelScope,
            // Keep the Room query alive for 5s after the UI stops collecting, so a rotation
            // doesn't tear down and restart it.
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = LibraryUiState(),
        )

    private val _randomPick = MutableStateFlow<RandomPick?>(null)
    val randomPick: StateFlow<RandomPick?> = _randomPick.asStateFlow()

    fun onFilterChange(status: GameStatus?) {
        savedStateHandle[KEY_FILTER] = status
    }

    fun onQueryChange(text: String) {
        savedStateHandle[KEY_QUERY] = text
    }

    /** Picks a random game from the whole backlog (ignoring the current filter). */
    fun pickRandomBacklogGame() {
        val backlog = uiState.value.allGames.filter { it.game.status == GameStatus.BACKLOG }
        _randomPick.value = if (backlog.isEmpty()) RandomPick.BacklogEmpty else RandomPick.Found(backlog.random(random))
    }

    fun dismissRandomPick() {
        _randomPick.value = null
    }

    /**
     * Shake the phone to roll a random backlog game. The screen calls this inside repeatOnLifecycle,
     * so the accelerometer is only registered while the Library is visible. Shakes are ignored
     * while a pick dialog is already open, so one shake can't stack dialogs.
     */
    suspend fun listenForShakes() {
        sensors.shakeEvents().collect {
            if (_randomPick.value == null && !uiState.value.isLoading) pickRandomBacklogGame()
        }
    }

    companion object {
        private const val KEY_FILTER = "statusFilter"
        private const val KEY_QUERY = "query"

        fun filterGames(games: List<GameSummary>, status: GameStatus?, query: String): List<GameSummary> {
            val text = query.trim()
            return games.filter { summary ->
                (status == null || summary.game.status == status) &&
                    (text.isEmpty() || summary.game.title.contains(text, ignoreCase = true))
            }
        }

        fun factory(container: AppContainer) = viewModelFactory {
            initializer { LibraryViewModel(createSavedStateHandle(), container.gameRepository, container.deviceSensors) }
        }
    }
}
