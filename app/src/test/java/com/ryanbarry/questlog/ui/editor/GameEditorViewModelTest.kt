package com.ryanbarry.questlog.ui.editor

import androidx.lifecycle.SavedStateHandle
import com.ryanbarry.questlog.data.local.GameStatus
import com.ryanbarry.questlog.data.local.Platform
import com.ryanbarry.questlog.data.photo.PhotoStorage
import com.ryanbarry.questlog.domain.GameValidator
import com.ryanbarry.questlog.testing.FakeGameRepository
import com.ryanbarry.questlog.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GameEditorViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val repository = FakeGameRepository()

    private fun createViewModel(gameId: Long = 0L) = GameEditorViewModel(
        SavedStateHandle(mapOf("gameId" to gameId)),
        repository,
        PhotoStorage(tempFolder.root),
    )

    @Test
    fun saveWithBlankForm_showsErrors_andSavesNothing() = runTest {
        val viewModel = createViewModel()

        viewModel.save()

        val state = viewModel.uiState.value
        assertEquals(GameValidator.TITLE_REQUIRED, state.titleError)
        assertEquals(GameValidator.PLATFORM_REQUIRED, state.platformError)
        assertFalse(state.isSaved)
        assertNull(repository.getGame(1))
    }

    @Test
    fun saveValidGame_trimsTitle_andMarksSaved() = runTest {
        val viewModel = createViewModel()
        viewModel.onTitleChange("  Outer Wilds  ")
        viewModel.onPlatformChange(Platform.PC)
        viewModel.onStatusChange(GameStatus.COMPLETED)
        viewModel.onRatingChange(5)

        viewModel.save()

        assertTrue(viewModel.uiState.value.isSaved)
        val saved = repository.getGame(1)!!
        assertEquals("Outer Wilds", saved.title)
        assertEquals(5, saved.rating)
    }

    @Test
    fun duplicateTitleOnSamePlatform_isRejected() = runTest {
        repository.addGame("Hades", GameStatus.COMPLETED, Platform.SWITCH)
        val viewModel = createViewModel()
        viewModel.onTitleChange("hades")
        viewModel.onPlatformChange(Platform.SWITCH)

        viewModel.save()

        assertEquals(GameValidator.DUPLICATE_TITLE, viewModel.uiState.value.titleError)
        assertFalse(viewModel.uiState.value.isSaved)
    }

    @Test
    fun movingToBacklog_clearsRating() = runTest {
        val viewModel = createViewModel()
        viewModel.onStatusChange(GameStatus.COMPLETED)
        viewModel.onRatingChange(4)

        viewModel.onStatusChange(GameStatus.BACKLOG)

        assertNull(viewModel.uiState.value.rating)
    }

    @Test
    fun editMode_loadsExistingGame() = runTest {
        val id = repository.addGame("Celeste", GameStatus.PLAYING, Platform.SWITCH, rating = 4)

        val state = createViewModel(gameId = id).uiState.value

        assertTrue(state.isEditing)
        assertEquals("Celeste", state.title)
        assertEquals(Platform.SWITCH, state.platform)
        assertEquals(4, state.rating)
    }

    @Test
    fun databaseFailure_showsErrorMessage() = runTest {
        repository.failWrites = true
        val viewModel = createViewModel()
        viewModel.onTitleChange("Tunic")
        viewModel.onPlatformChange(Platform.XBOX)

        viewModel.save()

        assertFalse(viewModel.uiState.value.isSaved)
        assertTrue(viewModel.uiState.value.errorMessage != null)
    }
}
