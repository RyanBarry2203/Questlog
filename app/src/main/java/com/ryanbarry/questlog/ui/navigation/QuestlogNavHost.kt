package com.ryanbarry.questlog.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ryanbarry.questlog.AppContainer
import com.ryanbarry.questlog.ui.camera.CameraRoute
import com.ryanbarry.questlog.ui.camera.CameraViewModel
import com.ryanbarry.questlog.ui.detail.GameDetailRoute
import com.ryanbarry.questlog.ui.detail.GameDetailViewModel
import com.ryanbarry.questlog.ui.editor.GameEditorRoute
import com.ryanbarry.questlog.ui.editor.GameEditorViewModel
import com.ryanbarry.questlog.ui.library.LibraryRoute
import com.ryanbarry.questlog.ui.library.LibraryViewModel
import com.ryanbarry.questlog.ui.session.SessionEditorRoute
import com.ryanbarry.questlog.ui.session.SessionEditorViewModel
import com.ryanbarry.questlog.ui.stats.StatsRoute
import com.ryanbarry.questlog.ui.stats.StatsViewModel

/**
 * The app's navigation graph. Library is the start destination; every other screen is reached
 * from it and returns with popBackStack, so the system back button and the in-app back/cancel
 * buttons always behave the same way.
 */
@Composable
fun QuestlogNavHost(
    container: AppContainer,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(navController = navController, startDestination = LibraryRoute, modifier = modifier) {

        composable<LibraryRoute> {
            LibraryRoute(
                viewModel = viewModel(factory = LibraryViewModel.factory(container)),
                onAddGame = { navController.navigate(GameEditorRoute()) },
                onOpenGame = { id -> navController.navigate(GameDetailRoute(id)) },
                onOpenStats = { navController.navigate(StatsRoute) },
            )
        }

        composable<GameDetailRoute> {
            GameDetailRoute(
                viewModel = viewModel(factory = GameDetailViewModel.factory(container)),
                onBack = { navController.popBackStack() },
                onEditGame = { id -> navController.navigate(GameEditorRoute(id)) },
                onAddSession = { gameId -> navController.navigate(SessionEditorRoute(gameId)) },
                onEditSession = { gameId, sessionId -> navController.navigate(SessionEditorRoute(gameId, sessionId)) },
            )
        }

        composable<GameEditorRoute> { entry ->
            val editorViewModel: GameEditorViewModel = viewModel(factory = GameEditorViewModel.factory(container))

            // The camera writes the photo path into this back stack entry's own SavedStateHandle.
            // That is a different handle from the ViewModel's, so read it here and pass it on.
            val capturedPhoto by entry.savedStateHandle
                .getStateFlow<String?>(GameEditorViewModel.CAPTURED_PHOTO_KEY, null)
                .collectAsStateWithLifecycle()
            LaunchedEffect(capturedPhoto) {
                capturedPhoto?.let { path ->
                    editorViewModel.onPhotoCaptured(path)
                    entry.savedStateHandle[GameEditorViewModel.CAPTURED_PHOTO_KEY] = null
                }
            }

            GameEditorRoute(
                viewModel = editorViewModel,
                onClose = { navController.popBackStack() },
                onTakePhoto = { navController.navigate(CameraRoute) },
            )
        }

        composable<CameraRoute> {
            CameraRoute(
                viewModel = viewModel(factory = CameraViewModel.factory(container)),
                onPhotoCaptured = { path ->
                    // Return the result to the editor through its SavedStateHandle, then go back to it.
                    navController.previousBackStackEntry?.savedStateHandle?.set(GameEditorViewModel.CAPTURED_PHOTO_KEY, path)
                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable<SessionEditorRoute> {
            SessionEditorRoute(
                viewModel = viewModel(factory = SessionEditorViewModel.factory(container)),
                onClose = { navController.popBackStack() },
            )
        }

        composable<StatsRoute> {
            StatsRoute(
                viewModel = viewModel(factory = StatsViewModel.factory(container)),
                onBack = { navController.popBackStack() },
            )
        }
    }
}
