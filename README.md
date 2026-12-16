# Questlog

A game backlog tracker for Android, inspired by Backloggd. Built with Kotlin, Jetpack Compose and Material 3.

| | |
|---|---|
| Student | Ryan Barry |
| Module | Mobile Applications (ATU Sligo) |
| Repository | https://github.com/RyanBarry2203/Questlog |
| Clickable prototype | [Questlog prototype on Penpot](https://design.penpot.app/?screen=viewer&file-id=5b5434ad-cdfe-80c3-8009-112f7e38bc70&page-id=5b5434ad-cdfe-80c3-8009-112f7e38bc71&section=interactions&index=0&share-id=0ebc0e03-e49b-4b09-9816-e9e298639e10) (view only, no sign in) |

## Purpose and intended user

Players who own more games than they have time for lose track of what they're playing, what they've finished
and what's next. Questlog is a personal, offline log for that player. They add the games they own or want, track
each one's status, log play sessions, rate what they've played, photograph the box or cartridge as a cover, and get
nudged about games they've stopped playing. When they can't decide what to play, they shake the phone and Questlog
picks something from the backlog.

### Feature summary
- Library of games with status (Playing, Backlog, Wishlist, Completed, Dropped), platform, 1 to 5 star rating and cover photo
- Search and status filters
- Play sessions per game (date, duration, notes) with total play time
- Logging a session on a Backlog or Wishlist game automatically moves it to Playing
- Cover photos taken in-app with CameraX
- Shake to pick a random backlog game (accelerometer)
- Light-sensor flash: in Auto, the camera fires the flash only when the room is dark
- Daily background check (WorkManager) that reminds you about Playing games with no session in 14 days
- Stats: totals, average rating, completion rate, most played game

## Screens

| # | Screen | What the user does | Room operations |
|---|---|---|---|
| 1 | Library (start) | Browse, search and filter games; shake or tap the dice to get a random backlog pick | Read |
| 2 | Game detail | See a game, its cover, rating and sessions; delete the game or a session | Read, Delete |
| 3 | Add / edit game | Enter title, platform, status, rating and cover photo, with validation | Create, Update |
| 4 | Camera | Live preview, flash control, capture a cover photo | (file only; saved with the game in screen 3) |
| 5 | Log / edit session | Pick a date, enter duration and notes, with validation | Create, Update |
| 6 | Stats | Library statistics; turn the daily reminder on or off; run the check now | Read |

Navigation: Library → Detail → Edit game or Log session; Library → Add game → Camera; Library → Stats.
Every screen returns with the system back button or its own back/cancel button (`popBackStack`).

## Technology and dependencies

All versions live in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

| Area | Library |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3 (Compose BOM 2026.09.00) |
| Navigation | Navigation Compose 2.10 with type-safe `@Serializable` routes |
| State | AndroidX Lifecycle ViewModel + `StateFlow`, `SavedStateHandle` |
| Database | Room 2.8 (KSP) |
| Background work | WorkManager 2.12 |
| Camera | CameraX 1.6 (`camera-view` `LifecycleCameraController`) |
| Images | Coil 3 (loads cover photos off the main thread and applies EXIF rotation) |
| Testing | JUnit 4, kotlinx-coroutines-test, AndroidX Test, Compose UI Test, work-testing |
| Build | Android Gradle Plugin 9.4, Gradle 9.8.1, compileSdk 37, minSdk 26, targetSdk 36 |

## Setup, build and run

1. Install Android Studio (2026.2 or newer). It includes the JDK that Gradle uses.
2. Clone the repository and open the `Questlog` folder in Android Studio (File > Open).
3. Let Gradle sync. Android Studio creates `local.properties` with your SDK path; this file is not committed.
4. If prompted, install Android SDK Platform 37 from the SDK Manager.
5. Choose an emulator or a USB-connected phone and press Run.

Command line (from the project folder): `gradlew assembleDebug` builds the APK; `gradlew installDebug` installs it.

## Architecture

Single-activity app. Each screen has a **route** composable that collects the ViewModel's state and a stateless
**screen** composable that only draws state and reports events. That split keeps logic out of the UI and lets the
screens be tested.

```
UI (Compose screens)  ->  ViewModel (StateFlow)  ->  GameRepository  ->  Room DAOs  ->  SQLite
                                     |                          ^
                         DeviceSensors / PhotoStorage           |
                                                    StaleGameReminderWorker (WorkManager)
```

Dependencies are created once in `AppContainer` (manual dependency injection) and passed to ViewModel factories.
Tests pass their own container, for example with an in-memory database.

```
app/src/main/java/com/ryanbarry/questlog/
├── QuestlogApplication.kt, MainActivity.kt, AppContainer.kt
├── data/local/        Room entities, DAOs, database, GameSummary query model
├── data/repository/   GameRepository interface + OfflineGameRepository (Room)
├── data/photo/        PhotoStorage (cover photos in app-private storage)
├── domain/            GameValidator, SessionValidator (pure validation rules)
├── sensors/           DeviceSensors (Sensor Framework flows), ShakeDetector, LightLevel
├── work/              StaleGameReminderWorker, ReminderScheduler, ReminderNotifier, WorkerFactory
└── ui/
    ├── theme/         Material 3 colour schemes (light + dark), typography, shapes
    ├── navigation/    Routes and QuestlogNavHost
    ├── common/        Shared components (cover image, rating stars, status badge, dialogs)
    ├── library/  detail/  editor/  session/  camera/  stats/   (screen + ViewModel each)
```

## Room schema and CRUD flow

Schema JSON is exported to [`app/schemas`](app/schemas).

**games**

| Column | Type | Notes |
|---|---|---|
| id | INTEGER PK | auto-generated |
| title | TEXT | required, 1 to 60 characters; unique per platform (case-insensitive check + unique index) |
| platform | TEXT | enum `Platform` |
| status | TEXT | enum `GameStatus` |
| rating | INTEGER? | 1 to 5, only allowed for Playing, Completed or Dropped |
| coverPhotoPath | TEXT? | file in app-private `files/covers` |
| createdAt, updatedAt | INTEGER | epoch millis |

**play_sessions** (many sessions to one game)

| Column | Type | Notes |
|---|---|---|
| id | INTEGER PK | auto-generated |
| gameId | INTEGER FK → games.id | `ON DELETE CASCADE`, indexed |
| playedAt | INTEGER | UTC midnight of the chosen day; not in the future |
| durationMinutes | INTEGER | 1 to 1440 |
| note | TEXT | up to 280 characters |

`GameDao.observeSummaries()` joins the two tables in one query, returning each game with its total minutes,
session count and last played date.

| Operation | Where in the UI | Code path |
|---|---|---|
| Create game | Add game → Save | `GameEditorViewModel.save()` → `GameRepository.saveGame()` → `GameDao.insert()` |
| Read | Library, Detail, Stats | `observeLibrary()` / `observeGame()` / `observeSessions()` return `Flow`s, so screens update automatically |
| Update game | Detail → Edit → Save | `saveGame()` with an existing id → `GameDao.update()` |
| Delete game | Detail → Delete → confirm | `GameDetailViewModel.deleteGame()` → `GameDao.delete()`; sessions cascade, cover file removed |
| Create / update session | Detail → Log session, or the edit icon on a session | `SessionEditorViewModel.save()` → `saveSession()` (one transaction that also updates the game's status) |
| Delete session | Delete icon on a session → confirm | `GameDetailViewModel.deleteSession()` |

Invalid input shows field errors and nothing is saved. A failed database write shows a snackbar. Empty library,
no search matches, a game with no sessions and a missing game each have their own message.

## WorkManager task

`StaleGameReminderWorker` finds games with status **Playing** whose last activity (latest session, or last edit
if there are no sessions) is more than 14 days old. It posts one notification listing them and returns the result
as output data (`staleCount`, `staleTitles`, `notified`).

| | |
|---|---|
| Started by | The **Daily backlog reminders** switch on the Stats screen (periodic), or the **Check now** button (one-time) |
| Schedule | `PeriodicWorkRequest` every 1 day, unique name `stale-game-reminder-daily`, policy `KEEP` (never duplicated) |
| Constraints | Battery not low (periodic). The manual check runs immediately |
| Retry | Exponential backoff. `Result.retry()` on an exception for up to 3 retries, then `Result.failure()` |
| Evidence | The Stats screen shows the latest manual run's result from `WorkInfo`; Logcat tag `StaleGameReminder`; `StaleGameReminderWorkerTest` |
| Dependency injection | `QuestlogWorkerFactory`, registered through `Configuration.Provider` in `QuestlogApplication` (default initializer removed in the manifest) |

On Android 13+ turning the reminder on asks for notification permission. If the user refuses, the check still runs
and its result still appears on the Stats screen.

## CameraX

**Purpose:** take a cover photo for a game (for example of the box or cartridge) so each game is easy to recognise in the library.

**Flow:** Add/Edit game → *Take cover photo* → Camera screen (live `PreviewView` bound to a `LifecycleCameraController`)
→ shutter → JPEG saved to `files/covers/` → the path is passed back to the editor through the previous back stack
entry's `SavedStateHandle` → the editor shows the photo straight away → it is stored on the game when saved.
The photo then appears on the library card and the detail screen (loaded with Coil).

| Situation | Behaviour |
|---|---|
| Permission not yet granted | System dialog is shown when the camera screen opens |
| Permission denied | Explanation with *Allow camera*; after a permanent denial the button opens the app's system settings. Re-checked when the user returns |
| No camera hardware | "No camera available" message; the game can still be saved without a photo (`uses-feature required="false"`) |
| No back camera | Falls back to the front camera |
| Camera fails to start / capture fails | Snackbar message; the failed file is deleted |
| Lifecycle | `LifecycleCameraController` releases the camera when the app is backgrounded and reopens it on return |
| Unused photos | A photo taken and then replaced, or abandoned by cancelling the editor, is deleted |

## Android sensors

| Sensor | Purpose | Data flow | Unavailable |
|---|---|---|---|
| Accelerometer | Shake the phone on the Library screen to pick a random **Backlog** game | `AndroidDeviceSensors.shakeEvents()` (callbackFlow) → `ShakeDetector` (force above 2.5 g, 1 s cooldown) → `LibraryViewModel.listenForShakes()` → `pickRandomBacklogGame()` → dialog | The hint text says shake isn't available; the dice button still works |
| Light sensor | Decide the flash in **Auto** mode on the camera | `lightLux()` → `LightLevel.fromLux()` (dark under 10 lux, dim under 80) → `CameraViewModel.lightLevel` → `resolveFlash()` → CameraX flash mode; an on-screen chip explains the decision | Auto falls back to CameraX's own auto flash and the chip says there's no light sensor |

**Lifecycle:** each sensor listener is registered when its flow starts being collected and unregistered in
`awaitClose`. The Library collects shakes inside `repeatOnLifecycle(STARTED)`; the camera collects light with
`collectAsStateWithLifecycle` and `WhileSubscribed(5000)`. Sensors are therefore off whenever the screen isn't
visible or the app is in the background.

**Emulator:** Extended controls (…) > Virtual sensors: use *Move* or *Shake* for the accelerometer, and the
*Additional sensors* tab to set Light (lux).

## Testing

Run unit tests: right-click `app/src/test` > Run Tests, or `gradlew testDebugUnitTest`.
Run instrumented tests (needs an emulator or phone): right-click `app/src/androidTest` > Run Tests, or `gradlew connectedDebugAndroidTest`.

### Unit tests (`app/src/test`, run on the JVM)

| Test class | Purpose | Key cases |
|---|---|---|
| `GameValidatorTest` | Game form rules | blank title, 60/61 character boundary, missing platform, rating on a Backlog game, rating outside 1 to 5 |
| `SessionValidatorTest` | Session form rules | hours + minutes parsing, non-numbers, 0 minutes, exactly 24 h vs 24 h 1 m, future date, long note |
| `LibraryViewModelTest` | Library state | empty state, status filter, case-insensitive search, no-matches state, random pick only from Backlog, empty backlog, shake triggers a pick |
| `GameEditorViewModelTest` | Add/edit logic with a fake repository | blank form shows errors and saves nothing, valid save trims the title, duplicate rejected, moving to Backlog clears the rating, edit loads the existing game, database failure shows an error |
| `LibraryStatsTest` | Stats maths | empty library, totals, average rating, completion rate, most played |
| `ShakeDetectorTest` | Shake detection | at rest, strong movement, cooldown, after cooldown |
| `FlashDecisionTest` | Light sensor → flash | lux bands, Auto in dark/dim/bright, no sensor, manual overrides |

### Instrumented tests (`app/src/androidTest`, run on a device)

| Test class | Purpose | Key cases |
|---|---|---|
| `GameRepositoryTest` | Room in memory | full game CRUD, deleting a game cascades to its sessions, summary totals, session moves a Backlog game to Playing, Completed stays Completed, case-insensitive duplicate check, stale-game query |
| `StaleGameReminderWorkerTest` | Worker logic | only stale Playing games are reported and notified, no stale games returns 0, a database error returns `retry` |
| `AddGameFlowTest` | Compose UI + navigation | validation errors on an empty form, add a game, open it, log a session, status becomes Playing; cancel returns without saving |

### Test results

| Suite | Tests | Result |
|---|---|---|
| Unit tests | 37 | All passed (`gradlew testDebugUnitTest`) |
| Instrumented tests | 12 | All passed (`gradlew connectedDebugAndroidTest`, Pixel 7 emulator, API 35) |

## Screenshots

Taken on the Pixel 7 emulator (API 35).

**Portrait, light**

| Library | Game detail | Add game (validation) | Log session | Stats | Camera (low light) |
|---|---|---|---|---|---|
| <img src="docs/screenshots/library-portrait-light.png" width="140"> | <img src="docs/screenshots/detail-portrait-light.png" width="140"> | <img src="docs/screenshots/add-game-validation.png" width="140"> | <img src="docs/screenshots/log-session.png" width="140"> | <img src="docs/screenshots/stats-portrait-light.png" width="140"> | <img src="docs/screenshots/camera-low-light.png" width="140"> |

**Portrait, dark**

| Library | Game detail |
|---|---|
| <img src="docs/screenshots/library-portrait-dark.png" width="140"> | <img src="docs/screenshots/detail-portrait-dark.png" width="140"> |

**Landscape**

| Library, light | Game detail (two panes), light | Library, dark |
|---|---|---|
| <img src="docs/screenshots/library-landscape-light.png" width="300"> | <img src="docs/screenshots/detail-landscape-light.png" width="300"> | <img src="docs/screenshots/library-landscape-dark.png" width="300"> |

## Responsive layouts and themes

- **Portrait and landscape:** the library uses an adaptive grid (`GridCells.Adaptive(150.dp)`), giving 2 columns in
  portrait and more in landscape. The detail and editor screens switch to a two-pane row at widths of 600 dp and up.
  The camera moves its controls from the bottom edge to the right-hand edge in landscape. Forms scroll and are
  width-capped. State lives in ViewModels and `SavedStateHandle`, so rotation keeps form input, filters and dialogs.
- **Light and dark:** complete Material 3 light and dark colour schemes in `ui/theme/Color.kt`, chosen automatically
  from the system setting. Status badges and stars use theme roles, never hard-coded colours. Edge-to-edge system
  bars adapt automatically.

## Known limitations

- Game data is entered by hand. There is no online game database (such as IGDB), so the app works fully offline.
- User-facing text is written in Kotlin rather than `strings.xml`, so the app is English-only.
- The reminder period (14 days) is fixed and can't be changed in the app.
- Dynamic (wallpaper) colour is supported in `QuestlogTheme` but turned off, to keep the brand colours consistent.
