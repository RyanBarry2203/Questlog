package com.ryanbarry.questlog.ui

import android.content.Context
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkManager
import com.ryanbarry.questlog.AppContainer
import com.ryanbarry.questlog.data.local.QuestlogDatabase
import com.ryanbarry.questlog.data.photo.PhotoStorage
import com.ryanbarry.questlog.data.repository.GameRepository
import com.ryanbarry.questlog.data.repository.OfflineGameRepository
import com.ryanbarry.questlog.domain.GameValidator
import com.ryanbarry.questlog.sensors.AndroidDeviceSensors
import com.ryanbarry.questlog.sensors.DeviceSensors
import com.ryanbarry.questlog.ui.navigation.QuestlogNavHost
import com.ryanbarry.questlog.ui.theme.QuestlogTheme
import com.ryanbarry.questlog.work.AndroidReminderNotifier
import com.ryanbarry.questlog.work.ReminderScheduler
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * End-to-end UI test of the main user journey through real screens and real navigation,
 * backed by an in-memory database so it never touches the user's data.
 */
@RunWith(AndroidJUnit4::class)
class AddGameFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var database: QuestlogDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, QuestlogDatabase::class.java).build()
        val container = object : AppContainer {
            override val gameRepository: GameRepository = OfflineGameRepository(database)
            override val photoStorage = PhotoStorage(File(context.cacheDir, "test-covers"))
            override val deviceSensors: DeviceSensors = AndroidDeviceSensors(context)
            override val reminderNotifier = AndroidReminderNotifier(context)
            override val reminderScheduler by lazy { ReminderScheduler(WorkManager.getInstance(context)) }
        }
        composeRule.setContent {
            QuestlogTheme { QuestlogNavHost(container) }
        }
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun addGame_validationThenSave_thenLogSession_movesItToPlaying() {
        composeRule.onNodeWithText("Your library is empty").assertExists()
        composeRule.onNodeWithText("Add your first game").performClick()

        // Saving an empty form shows validation errors and stays on the form.
        composeRule.onNodeWithText("Add to library").performClick()
        composeRule.onNodeWithText(GameValidator.TITLE_REQUIRED).assertExists()
        composeRule.onNodeWithText(GameValidator.PLATFORM_REQUIRED).assertExists()

        composeRule.onNodeWithTag("titleField").performTextInput("Celeste")
        composeRule.onNodeWithTag("platformField").performClick()
        composeRule.onNodeWithText("Nintendo Switch").performClick()
        composeRule.onNodeWithText("Add to library").performClick()

        // Saving runs off the main thread, so wait until the editor has closed.
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasText("Add to library")).fetchSemanticsNodes().isEmpty()
        }

        // Back on the library with the new game in the grid, still in the Backlog.
        composeRule.onNodeWithText("Celeste").assertExists().performClick()
        composeRule.onNodeWithText("Backlog").assertExists()

        // The detail screen loads from Room off the main thread, so wait for it before tapping.
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasContentDescription("Log session")).fetchSemanticsNodes().isNotEmpty()
        }

        // Log a session: the game moves to Playing and the time shows on the detail screen.
        composeRule.onNodeWithContentDescription("Log session").performClick()
        composeRule.onNodeWithTag("minutesField").performTextInput("45")
        composeRule.onNode(hasText("Log session") and hasClickAction()).performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTextExists("Playing")
        }
        // 45m shows twice: in the game's total time played and in the new session's row.
        composeRule.onAllNodesWithText("45m")[0].assertExists()
    }

    @Test
    fun cancelAddGame_returnsToEmptyLibrary_withoutSaving() {
        composeRule.onNodeWithContentDescription("Add game").performClick()
        composeRule.onNodeWithTag("titleField").performTextInput("Not saved")
        composeRule.onNodeWithContentDescription("Cancel").performClick()

        composeRule.onNodeWithText("Your library is empty").assertExists()
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextExists(text: String) =
        onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
}
