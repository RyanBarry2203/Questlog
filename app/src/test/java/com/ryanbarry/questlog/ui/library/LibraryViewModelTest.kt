package com.ryanbarry.questlog.ui.library

import androidx.lifecycle.SavedStateHandle
import com.ryanbarry.questlog.data.local.GameStatus
import com.ryanbarry.questlog.testing.FakeDeviceSensors
import com.ryanbarry.questlog.testing.FakeGameRepository
import com.ryanbarry.questlog.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeGameRepository()
    private val sensors = FakeDeviceSensors()

    private fun createViewModel() = LibraryViewModel(SavedStateHandle(), repository, sensors, Random(42))

    @Test
    fun emptyLibrary_reportsEmptyState() = runTest {
        val viewModel = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        assertTrue(viewModel.uiState.value.libraryIsEmpty)
    }

    @Test
    fun statusFilter_showsOnlyThatStatus() = runTest {
        repository.addGame("Hades", GameStatus.COMPLETED)
        repository.addGame("Celeste", GameStatus.BACKLOG)
        val viewModel = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        viewModel.onFilterChange(GameStatus.BACKLOG)

        assertEquals(listOf("Celeste"), viewModel.uiState.value.visibleGames.map { it.game.title })
    }

    @Test
    fun search_isCaseInsensitive_andShowsNoMatchesState() = runTest {
        repository.addGame("Hollow Knight", GameStatus.PLAYING)
        val viewModel = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        viewModel.onQueryChange("hollow")
        assertEquals(1, viewModel.uiState.value.visibleGames.size)

        viewModel.onQueryChange("zelda")
        assertTrue(viewModel.uiState.value.noMatches)
    }

    @Test
    fun randomPick_onlyChoosesBacklogGames() = runTest {
        repository.addGame("Playing game", GameStatus.PLAYING)
        repository.addGame("Backlog game", GameStatus.BACKLOG)
        val viewModel = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        repeat(10) {
            viewModel.pickRandomBacklogGame()
            val pick = viewModel.randomPick.value as RandomPick.Found
            assertEquals("Backlog game", pick.game.game.title)
        }
    }

    @Test
    fun randomPick_withEmptyBacklog_saysSo() = runTest {
        repository.addGame("Done", GameStatus.COMPLETED)
        val viewModel = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        viewModel.pickRandomBacklogGame()

        assertEquals(RandomPick.BacklogEmpty, viewModel.randomPick.value)
    }

    @Test
    fun shake_triggersRandomPick_onlyWhileNoDialogIsOpen() = runTest {
        repository.addGame("Backlog game", GameStatus.BACKLOG)
        val viewModel = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.listenForShakes() }
        assertNull(viewModel.randomPick.value)

        sensors.shakes.emit(Unit)
        assertTrue(viewModel.randomPick.value is RandomPick.Found)

        viewModel.dismissRandomPick()
        assertNull(viewModel.randomPick.value)
    }
}
