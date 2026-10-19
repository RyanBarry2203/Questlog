package com.ryanbarry.questlog.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ryanbarry.questlog.AppContainer
import com.ryanbarry.questlog.data.local.GameEntity
import com.ryanbarry.questlog.data.local.PlaySessionEntity
import com.ryanbarry.questlog.data.photo.PhotoStorage
import com.ryanbarry.questlog.data.repository.GameRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GameDetailUiState(
    val isLoading: Boolean = true,
    val game: GameEntity? = null,
    val sessions: List<PlaySessionEntity> = emptyList(),
    /** True once the game has been deleted, so the screen knows to navigate back. */
    val isDeleted: Boolean = false,
    val errorMessage: String? = null,
) {
    val totalMinutes: Int get() = sessions.sumOf { it.durationMinutes }
    val notFound: Boolean get() = !isLoading && game == null && !isDeleted
}

class GameDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: GameRepository,
    private val photoStorage: PhotoStorage,
) : ViewModel() {

    // The key matches the property name in GameDetailRoute, which Navigation writes into SavedStateHandle.
    private val gameId: Long = checkNotNull(savedStateHandle["gameId"])

    private val isDeleted = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<GameDetailUiState> = combine(
        repository.observeGame(gameId),
        repository.observeSessions(gameId),
        isDeleted,
        errorMessage,
    ) { game, sessions, deleted, error ->
        GameDetailUiState(isLoading = false, game = game, sessions = sessions, isDeleted = deleted, errorMessage = error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GameDetailUiState())

    fun deleteGame() {
        val game = uiState.value.game ?: return
        viewModelScope.launch {
            runCatching { repository.deleteGame(game) }
                .onSuccess {
                    photoStorage.delete(game.coverPhotoPath)
                    isDeleted.value = true
                }
                .onFailure { errorMessage.value = "Couldn't delete the game. Please try again." }
        }
    }

    fun deleteSession(session: PlaySessionEntity) {
        viewModelScope.launch {
            runCatching { repository.deleteSession(session) }
                .onFailure { errorMessage.value = "Couldn't delete the session. Please try again." }
        }
    }

    fun errorShown() {
        errorMessage.value = null
    }

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer {
                GameDetailViewModel(createSavedStateHandle(), container.gameRepository, container.photoStorage)
            }
        }
    }
}
