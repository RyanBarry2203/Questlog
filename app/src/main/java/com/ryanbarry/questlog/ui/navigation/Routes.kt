package com.ryanbarry.questlog.ui.navigation

import kotlinx.serialization.Serializable

// Type-safe Navigation Compose destinations. Each route carries only the ids a screen needs;
// the screen's ViewModel loads everything else from Room, so state can always be rebuilt.

/** 0 means "no id": a new game or new session rather than editing an existing one. */
const val NEW_ID = 0L

@Serializable
object LibraryRoute

@Serializable
data class GameDetailRoute(val gameId: Long)

@Serializable
data class GameEditorRoute(val gameId: Long = NEW_ID)

@Serializable
data class SessionEditorRoute(val gameId: Long, val sessionId: Long = NEW_ID)

@Serializable
object StatsRoute

@Serializable
object CameraRoute
