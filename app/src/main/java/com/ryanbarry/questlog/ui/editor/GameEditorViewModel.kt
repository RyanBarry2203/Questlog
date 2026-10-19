package com.ryanbarry.questlog.ui.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ryanbarry.questlog.AppContainer
import com.ryanbarry.questlog.data.local.GameEntity
import com.ryanbarry.questlog.data.local.GameStatus
import com.ryanbarry.questlog.data.local.Platform
import com.ryanbarry.questlog.data.photo.PhotoStorage
import com.ryanbarry.questlog.data.repository.GameRepository
import com.ryanbarry.questlog.domain.GameInput
import com.ryanbarry.questlog.domain.GameValidator
import com.ryanbarry.questlog.ui.navigation.NEW_ID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GameEditorUiState(
    val isLoading: Boolean = false,
    val isEditing: Boolean = false,
    val title: String = "",
    val platform: Platform? = null,
    val status: GameStatus = GameStatus.BACKLOG,
    val rating: Int? = null,
    val coverPhotoPath: String? = null,
    val titleError: String? = null,
    val platformError: String? = null,
    val ratingError: String? = null,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val errorMessage: String? = null,
)

class GameEditorViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val repository: GameRepository,
    private val photoStorage: PhotoStorage,
) : ViewModel() {

    private val gameId: Long = savedStateHandle["gameId"] ?: NEW_ID
    private var existingGame: GameEntity? = null

    /** Photos taken in this editor that haven't been saved yet. Cleaned up if the user cancels. */
    private val unsavedPhotos = mutableSetOf<String>()

    private val _uiState = MutableStateFlow(GameEditorUiState(isLoading = gameId != NEW_ID, isEditing = gameId != NEW_ID))
    val uiState: StateFlow<GameEditorUiState> = _uiState.asStateFlow()

    init {
        if (gameId != NEW_ID) loadGame()
        observeCapturedPhoto()
    }

    private fun loadGame() = viewModelScope.launch {
        val game = repository.getGame(gameId)
        existingGame = game
        _uiState.update {
            if (game == null) {
                it.copy(isLoading = false, errorMessage = "This game no longer exists.")
            } else {
                it.copy(
                    isLoading = false,
                    title = game.title,
                    platform = game.platform,
                    status = game.status,
                    rating = game.rating,
                    coverPhotoPath = game.coverPhotoPath,
                )
            }
        }
    }

    /**
     * The camera screen hands its result back by writing the photo path into this
     * destination's SavedStateHandle (the same handle this ViewModel receives).
     */
    private fun observeCapturedPhoto() = viewModelScope.launch {
        savedStateHandle.getStateFlow<String?>(CAPTURED_PHOTO_KEY, null).collect { path ->
            if (path != null) {
                onPhotoCaptured(path)
                savedStateHandle[CAPTURED_PHOTO_KEY] = null
            }
        }
    }

    fun onTitleChange(title: String) = _uiState.update { it.copy(title = title, titleError = null) }

    fun onPlatformChange(platform: Platform) = _uiState.update { it.copy(platform = platform, platformError = null) }

    /** Moving to a status that can't be rated (Backlog, Wishlist) clears the rating instead of showing an error. */
    fun onStatusChange(status: GameStatus) = _uiState.update {
        it.copy(status = status, rating = if (status.canBeRated) it.rating else null, ratingError = null)
    }

    fun onRatingChange(rating: Int?) = _uiState.update { it.copy(rating = rating, ratingError = null) }

    fun onPhotoCaptured(path: String) {
        replaceUnsavedPhoto()
        unsavedPhotos += path
        _uiState.update { it.copy(coverPhotoPath = path) }
    }

    fun onRemovePhoto() {
        replaceUnsavedPhoto()
        _uiState.update { it.copy(coverPhotoPath = null) }
    }

    /** A photo taken earlier in this editor that is being replaced is never needed again. */
    private fun replaceUnsavedPhoto() {
        val current = _uiState.value.coverPhotoPath
        if (current != null && current in unsavedPhotos) {
            photoStorage.delete(current)
            unsavedPhotos -= current
        }
    }

    fun errorShown() = _uiState.update { it.copy(errorMessage = null) }

    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        val validation = GameValidator.validate(GameInput(state.title, state.platform, state.status, state.rating))
        if (!validation.isValid) {
            _uiState.update {
                it.copy(
                    titleError = validation.titleError,
                    platformError = validation.platformError,
                    ratingError = validation.ratingError,
                )
            }
            return
        }
        val platform = requireNotNull(state.platform)
        val title = state.title.trim()

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                if (repository.isDuplicate(title, platform, excludeId = gameId)) {
                    _uiState.update { it.copy(isSaving = false, titleError = GameValidator.DUPLICATE_TITLE) }
                    return@launch
                }
                val base = existingGame ?: GameEntity(
                    title = title, platform = platform, status = state.status, createdAt = 0, updatedAt = 0,
                )
                repository.saveGame(
                    base.copy(
                        title = title,
                        platform = platform,
                        status = state.status,
                        rating = state.rating,
                        coverPhotoPath = state.coverPhotoPath,
                    ),
                )
                // The old cover is only deleted after the new one is safely saved.
                val oldPhoto = existingGame?.coverPhotoPath
                if (oldPhoto != null && oldPhoto != state.coverPhotoPath) photoStorage.delete(oldPhoto)
                unsavedPhotos.clear()
                _uiState.update { it.copy(isSaving = false, isSaved = true) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, errorMessage = "Couldn't save the game. Please try again.") }
            }
        }
    }

    override fun onCleared() {
        // Leaving without saving: don't leave orphan photo files behind.
        unsavedPhotos.forEach(photoStorage::delete)
    }

    companion object {
        const val CAPTURED_PHOTO_KEY = "capturedPhotoPath"

        fun factory(container: AppContainer) = viewModelFactory {
            initializer {
                GameEditorViewModel(createSavedStateHandle(), container.gameRepository, container.photoStorage)
            }
        }
    }
}
