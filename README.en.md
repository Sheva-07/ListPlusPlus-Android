# <img src="docs/logo.svg" width="40" height="40" alt=""> List++

[Deutsch](README.md)

An Android app for lists in which an entry can belong to several tags. Lines show what is connected to what. There are also comments with appointments and phone numbers, photos, an agenda, a search and backups as ZIP files.

| Overview | Filter | Entry |
|---|---|---|
| ![Overview](docs/screenshots/home.png) | ![Filter](docs/screenshots/filter.png) | ![Entry](docs/screenshots/item.png) |
| **Comment** | **Agenda** | **Search** |
| ![Comment](docs/screenshots/editor.png) | ![Agenda](docs/screenshots/agenda.png) | ![Search](docs/screenshots/search.png) |

The user interface is in German. The pictures show invented test data.

## Technology

- Kotlin, Jetpack Compose with Material 3, a single activity
- Navigation Compose with type-safe routes (kotlinx.serialization)
- Coroutines and Flow
- ViewModel, SavedStateHandle, DataStore
- Koin, Coil, zip4j
- Gradle with Kotlin DSL and a version catalog
- JUnit, Turbine, kotlinx-coroutines-test, Compose UI tests
- minSdk 31, targetSdk 37

## Structure

```
app/src/main/java/de/myxes/listplusplus/
  domain/  Model and rules (tags, entries, search, appointments), without Android, Compose or JSON
  data/    InventoryStore, JSON format, storage, photos, backups, settings
  di/      Koin module
  ui/      One package per area with composables and view model
```

The app follows MVVM: composables only know their view models, and view models only know `data` and `domain`. Only `data` reads and writes files. Data flows in one direction:

1. A composable reports an action to the view model, on the overview as an `InventoryEvent`.
2. `InventoryStore` changes the model and publishes an immutable `InventoryState` as a `StateFlow`.
3. The UI reads it with `collectAsStateWithLifecycle`.
4. `InventorySession` writes the new state in the background.

## Coroutines and flows

| Task | Solution | Code |
|---|---|---|
| Writes must not overtake each other | A `Channel` that exactly one coroutine in the application scope works through. Closing a screen does not cancel a save. | `data/InventorySession.kt` |
| Show a failed save | A `StateFlow<Boolean>`; the UI offers to try again | `data/InventorySession.kt` |
| One-time events (scroll to the new entry) | A `Channel` with `receiveAsFlow`, so that they are not repeated on rotation | `ui/home/InventoryViewModel.kt` |
| Search while typing | `combine` of search index and input, `stateIn` with `WhileSubscribed`. The index is only rebuilt when the data changes. | `ui/search/SearchViewModel.kt` |
| Settings | DataStore as a flow, including the migration of the earlier SharedPreferences | `data/SettingsRepository.kt` |

## Smooth dragging

While an entry is being dragged, its position changes with every touch event. It is therefore only read during placement and drawing (`ui/home/BoardState.kt`), so the rows are not recomposed. `app/compose-stability.conf` lists the types that Compose may treat as immutable. This keeps the model free of Compose annotations.

## Decisions

- **JSON files instead of Room.** The app can still read older versions of the data, and every save creates a new version. Migrating the data was not worth the risk.
- **Koin instead of Hilt.** It is enough for a module of this size, and in tests a second module replaces the storage and the settings.
- **Custom connection lines and dragging.** There is no ready-made Compose component for this (`ui/home/`).

## Build and test

You need JDK 25 and the Android SDK.

```powershell
.\gradlew.bat :app:assembleDebug
```

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
```

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

The device tests run under their own app ID `de.myxes.listplusplus.uitest`, so that an installed List++ and its data stay untouched. More in [docs/testing.md](docs/testing.md) (German).
