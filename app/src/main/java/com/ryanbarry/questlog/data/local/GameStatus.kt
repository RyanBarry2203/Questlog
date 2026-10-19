package com.ryanbarry.questlog.data.local

/**
 * Where a game sits in the player's journey. Stored by name in Room (Room's built-in enum support).
 */
enum class GameStatus(val label: String) {
    PLAYING("Playing"),
    BACKLOG("Backlog"),
    WISHLIST("Wishlist"),
    COMPLETED("Completed"),
    DROPPED("Dropped");

    /** A rating only makes sense once the player has actually played the game. */
    val canBeRated: Boolean
        get() = this == PLAYING || this == COMPLETED || this == DROPPED

    /** Logging a play session on a game you haven't started yet means you've started it. */
    val isUnstarted: Boolean
        get() = this == BACKLOG || this == WISHLIST
}

enum class Platform(val label: String) {
    PC("PC"),
    PLAYSTATION("PlayStation"),
    XBOX("Xbox"),
    SWITCH("Nintendo Switch"),
    MOBILE("Mobile"),
    OTHER("Other"),
}
