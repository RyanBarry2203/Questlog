package com.ryanbarry.questlog.ui.session

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ryanbarry.questlog.AppContainer
import com.ryanbarry.questlog.data.local.PlaySessionEntity
import com.ryanbarry.questlog.data.repository.GameRepository
import com.ryanbarry.questlog.domain.SessionValidator
import com.ryanbarry.questlog.ui.common.toEpochMillisUtc
import com.ryanbarry.questlog.ui.common.toLocalDateUtc
import com.ryanbarry.questlog.ui.navigation.NEW_ID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class SessionEditorUiState(
    val isLoading: Boolean = true,
    val isEditing: Boolean = false,
    val gameTitle: String = "",
    val playedOn: LocalDate = LocalDate.now(),
    val hoursText: String = "",
    val minutesText: String = "",
    val note: String = "",
    val durationError: String? = null,
    val dateError: String? = null,
    val noteError: String? = null,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val errorMessage: String? = null,
)

class SessionEditorViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: GameRepository,
    private val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {

    private val gameId: Long = checkNotNull(savedStateHandle["gameId"])
    private val sessionId: Long = savedStateHandle["sessionId"] ?: NEW_ID

    private val _uiState = MutableStateFlow(SessionEditorUiState(isEditing = sessionId != NEW_ID, playedOn = today()))
    val uiState: StateFlow<SessionEditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val game = repository.getGame(gameId)
            val session = if (sessionId != NEW_ID) repository.getSession(sessionId) else null
            _uiState.update { state ->
                when {
                    game == null -> state.copy(isLoading = false, errorMessage = "This game no longer exists.")
                    session == null -> state.copy(isLoading = false, gameTitle = game.title)
                    else -> state.copy(
                        isLoading = false,
                        gameTitle = game.title,
                        playedOn = session.playedAt.toLocalDateUtc(),
                        hoursText = (session.durationMinutes / 60).takeIf { it > 0 }?.toString() ?: "",
                        minutesText = (session.durationMinutes % 60).takeIf { it > 0 }?.toString() ?: "",
                        note = session.note,
                    )
                }
            }
        }
    }

    // Only digits are accepted, so the keyboard can't put letters or signs into the duration.
    fun onHoursChange(text: String) {
        if (text.all(Char::isDigit) && text.length <= 2) _uiState.update { it.copy(hoursText = text, durationError = null) }
    }

    fun onMinutesChange(text: String) {
        if (text.all(Char::isDigit) && text.length <= 3) _uiState.update { it.copy(minutesText = text, durationError = null) }
    }

    fun onDateChange(date: LocalDate) = _uiState.update { it.copy(playedOn = date, dateError = null) }

    fun onNoteChange(note: String) = _uiState.update { it.copy(note = note, noteError = null) }

    fun errorShown() = _uiState.update { it.copy(errorMessage = null) }

    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        val validation = SessionValidator.validate(state.hoursText, state.minutesText, state.playedOn, state.note, today())
        if (!validation.isValid) {
            _uiState.update {
                it.copy(durationError = validation.durationError, dateError = validation.dateError, noteError = validation.noteError)
            }
            return
        }
        val minutes = requireNotNull(SessionValidator.totalMinutes(state.hoursText, state.minutesText))

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                repository.saveSession(
                    PlaySessionEntity(
                        id = sessionId,
                        gameId = gameId,
                        playedAt = state.playedOn.toEpochMillisUtc(),
                        durationMinutes = minutes,
                        note = state.note.trim(),
                    ),
                )
                _uiState.update { it.copy(isSaving = false, isSaved = true) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, errorMessage = "Couldn't save the session. Please try again.") }
            }
        }
    }

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer { SessionEditorViewModel(createSavedStateHandle(), container.gameRepository) }
        }
    }
}
