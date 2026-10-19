package com.ryanbarry.questlog.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ryanbarry.questlog.AppContainer
import com.ryanbarry.questlog.data.local.GameStatus
import com.ryanbarry.questlog.data.local.GameSummary
import com.ryanbarry.questlog.data.repository.GameRepository
import com.ryanbarry.questlog.work.ReminderCheckStatus
import com.ryanbarry.questlog.work.ReminderScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Numbers computed from the whole library. A plain function of the data, so it is easy to unit test. */
data class LibraryStats(
    val totalGames: Int,
    val countByStatus: Map<GameStatus, Int>,
    val totalMinutes: Int,
    val averageRating: Double?,
    /** Completed games as a share of games that have been started (Playing, Completed or Dropped). */
    val completionRate: Int?,
    val mostPlayed: GameSummary?,
) {
    companion object {
        fun from(games: List<GameSummary>): LibraryStats {
            val ratings = games.mapNotNull { it.game.rating }
            val counts = GameStatus.entries.associateWith { status -> games.count { it.game.status == status } }
            val started = counts.getValue(GameStatus.PLAYING) + counts.getValue(GameStatus.COMPLETED) +
                counts.getValue(GameStatus.DROPPED)
            return LibraryStats(
                totalGames = games.size,
                countByStatus = counts,
                totalMinutes = games.sumOf { it.totalMinutes },
                averageRating = if (ratings.isEmpty()) null else ratings.average(),
                completionRate = if (started == 0) null else counts.getValue(GameStatus.COMPLETED) * 100 / started,
                mostPlayed = games.filter { it.totalMinutes > 0 }.maxByOrNull { it.totalMinutes },
            )
        }
    }
}

data class StatsUiState(
    val isLoading: Boolean = true,
    val stats: LibraryStats? = null,
    val remindersEnabled: Boolean = false,
    val lastCheck: ReminderCheckStatus? = null,
)

class StatsViewModel(
    repository: GameRepository,
    private val scheduler: ReminderScheduler,
) : ViewModel() {

    val uiState: StateFlow<StatsUiState> = combine(
        repository.observeLibrary(),
        scheduler.remindersEnabled,
        scheduler.lastManualCheck,
    ) { games, enabled, lastCheck ->
        StatsUiState(isLoading = false, stats = LibraryStats.from(games), remindersEnabled = enabled, lastCheck = lastCheck)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun setRemindersEnabled(enabled: Boolean) {
        if (enabled) scheduler.enableDailyReminders() else scheduler.disableDailyReminders()
    }

    fun runCheckNow() = scheduler.runCheckNow()

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer { StatsViewModel(container.gameRepository, container.reminderScheduler) }
        }
    }
}
