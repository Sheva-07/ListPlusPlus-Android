# <img src="docs/logo.svg" width="40" height="40" alt=""> List++

[Deutsch](README.md)

[![Checks](https://github.com/Sheva-07/ListPlusPlus-Android/actions/workflows/checks.yml/badge.svg?branch=master)](https://github.com/Sheva-07/ListPlusPlus-Android/actions/workflows/checks.yml)

An Android app for lists in which an entry can belong to several tags. Lines show what is connected to what. There are also comments with appointments and phone numbers, photos, an agenda, a search and backups as ZIP files.

| Overview | Filter | Entry |
|---|---|---|
| ![Overview](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/Home_0e5f423e_0.png) | ![Filter](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/HomeFiltered_0e5f423e_0.png) | ![Entry](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/Item_0e5f423e_0.png) |
| **Comment** | **Agenda** | **Search** |
| ![Comment](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/Comment_0e5f423e_0.png) | ![Agenda](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AgendaScreenshotsKt/Agenda_0e5f423e_0.png) | ![Search](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/SearchScreenshotsKt/Search_0e5f423e_0.png) |

The user interface is in German. The pictures show invented test data and come from the screenshot tests, so they always match the current state. The others are under [All views](#all-views).

## Technology

- Kotlin, Jetpack Compose with Material 3, a single activity
- Navigation Compose with type-safe routes (kotlinx.serialization)
- Coroutines and Flow
- ViewModel, SavedStateHandle, DataStore
- Koin, Coil, zip4j
- Gradle with Kotlin DSL and a version catalog
- JUnit, Turbine, kotlinx-coroutines-test, Compose UI tests
- Compose Preview Screenshot Testing, GitHub Actions
- minSdk 31, targetSdk 37

## Structure

```
app/src/main/java/de/myxes/listplusplus/
  domain/        What the app is about, without Android, Compose or JSON
    model/         Inventory, tags, entries, appointments
    logic/         Rules: filter, search, agenda, comments, phone numbers
  data/          Everything that is stored
    inventory/     The inventory: InventoryRepository, JSON format, versions, save queue
    photos/        Photos
    backup/        Backups
    settings/      Settings
    legacy/        Reads data of earlier versions, nothing else
  ui/            What you see, one package per area
    app/           Navigation, loading, message about a failed save
    home/          Overview, with the two columns, lines, dragging and swiping in board/
    item/          View of one entry, with its photos in photos/
    comment/       Edit a comment, insert an appointment or a phone number
    agenda/        Appointments
    search/        Search
    backup/        Create and load a backup
    edit/          Create, rename and delete, used by several screens
    components/    Shared building blocks such as buttons and dialogs
    theme/         Colors and type
    preview/       Invented data for the Compose previews
  di/            Koin module that connects everything
```

An area with state of its own consists of three files:

| File | Content |
|---|---|
| `HomeScreen.kt` | Composables. They show the state and report actions. |
| `HomeViewModelApi.kt` | The contract in between: state, events and functions |
| `HomeViewModel.kt` | The implementation |

The app follows MVVM. `ui` knows `domain` and `data`, `data` knows `domain`, and `domain` knows neither of them. Composables only use the APIs of their view models, never a repository. Only `data` reads and writes files. Data flows in one direction:

1. A composable reports an action to the view model, on the overview as a `HomeEvent`.
2. `InventoryRepository` changes the model and publishes an immutable `InventoryState` as a `StateFlow`.
3. The UI reads it with `collectAsStateWithLifecycle`.
4. `SaveQueue` writes the new state in the background.

## View model APIs and previews

Every view model has an abstract class as its API, for example `AgendaViewModelApi` for `AgendaViewModel`. The composables only ask Koin for the API. `di/AppModule.kt` binds the real view model to it, `ui/preview/ScreenPreview.kt` one with invented data. This way Android Studio shows every screen as a Compose preview without the app running. The `@Preview` functions are at the end of each screen's file.

## Screenshot tests

The repository contains a reference image of every view. The tests draw the views again without an emulator and compare them with it. Even a shift by a few pixels makes them fail. A change only reaches master through a pull request in which the screenshot tests, unit tests and lint have passed.

If a view is meant to look different, its reference image is renewed in the same pull request, where GitHub shows both versions side by side. The steps are in [docs/testing.md](docs/testing.md#screenshot-tests) (German).

## Coroutines and flows

| Task | Solution | Code |
|---|---|---|
| Writes must not overtake each other | A `Channel` that exactly one coroutine in the application scope works through. Closing a screen does not cancel a save. | `data/inventory/SaveQueue.kt` |
| Show a failed save | A `StateFlow<Boolean>`; the UI offers to try again | `data/inventory/SaveQueue.kt` |
| One-time events (scroll to the new entry) | A `Channel` with `receiveAsFlow`, so that they are not repeated on rotation | `ui/edit/EditViewModel.kt` |
| Search while typing | `combine` of search index and input, `stateIn` with `WhileSubscribed`. The index is only rebuilt when the data changes. | `ui/search/SearchViewModel.kt` |
| Settings | DataStore as a flow, including the migration of the earlier SharedPreferences | `data/settings/SettingsRepository.kt` |

## Smooth dragging

While an entry is being dragged, its position changes with every touch event. It is therefore only read during placement and drawing (`ui/home/board/BoardState.kt`), so the rows are not recomposed. `app/compose-stability.conf` lists the types that Compose may treat as immutable. This keeps the model free of Compose annotations.

## Decisions

- **JSON files instead of Room.** The app can still read older versions of the data, and every save creates a new version. Migrating the data was not worth the risk.
- **Koin instead of Hilt.** It is enough for a module of this size, and in tests a second module replaces the storage and the settings.
- **Custom connection lines and dragging.** There is no ready-made Compose component for this (`ui/home/board/`).

## Build and test

You need JDK 25 and the Android SDK.

```powershell
.\gradlew.bat :app:assembleDebug
```

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
```

```powershell
.\gradlew.bat :app:testDebugScreenshotTestDefaultTestSuite
```

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

The device tests run under their own app ID `de.myxes.listplusplus.uitest`, so that an installed List++ and its data stay untouched. More in [docs/testing.md](docs/testing.md) (German).

## All views

The reference images of the screenshot tests, in addition to the six at the top. Behind bottom sheets the tests only draw a grey area.

### Overview

| Add | Menu | Still empty | Saving failed |
|---|---|---|---|
| ![Add](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/HomeAddMenu_0e5f423e_0.png) | ![Menu](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/HomeMoreMenu_0e5f423e_0.png) | ![Still empty](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/HomeEmpty_0e5f423e_0.png) | ![Saving failed](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AppScreenshotsKt/Unsaved_0e5f423e_0.png) |
| **Loading failed** |  |  |  |
| ![Loading failed](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AppScreenshotsKt/LoadFailed_0e5f423e_0.png) |  |  |  |

### Editing entries and tags

| New entry | Rename | Options of an entry | Delete an entry |
|---|---|---|---|
| ![New entry](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/NewEntry_0e5f423e_0.png) | ![Rename](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/RenameEntry_0e5f423e_0.png) | ![Options of an entry](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/EntryOptions_0e5f423e_0.png) | ![Delete an entry](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/DeleteEntry_0e5f423e_0.png) |
| **New tag** | **Options of a tag** | **Delete a tag** |  |
| ![New tag](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/NewTag_0e5f423e_0.png) | ![Options of a tag](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/TagOptions_0e5f423e_0.png) | ![Delete a tag](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/DeleteTag_0e5f423e_0.png) |  |

### Entry

| With photos | Without a comment | Choose tags | Search a tag |
|---|---|---|---|
| ![With photos](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemWithPhotos_0e5f423e_0.png) | ![Without a comment](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemWithoutComment_0e5f423e_0.png) | ![Choose tags](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemTags_0e5f423e_0.png) | ![Search a tag](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemTagSearch_0e5f423e_0.png) |
| **Add a photo** | **View photos** |  |  |
| ![Add a photo](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemAddPhoto_0e5f423e_0.png) | ![View photos](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemGallery_0e5f423e_0.png) |  |  |

| Entry in landscape |
|---|
| ![Entry in landscape](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemWide_1484fb20_0.png) |

### Comment

| Still empty | Insert | Appointment | Phone number |
|---|---|---|---|
| ![Still empty](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentEmpty_0e5f423e_0.png) | ![Insert](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentAddMenu_0e5f423e_0.png) | ![Appointment](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentAppointment_0e5f423e_0.png) | ![Phone number](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentPhone_0e5f423e_0.png) |
| **Leave without saving** |  |  |  |
| ![Leave without saving](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentUnsaved_0e5f423e_0.png) |  |  |  |

### Agenda and search

| Past appointments | No appointments | Recent searches | No hits |
|---|---|---|---|
| ![Past appointments](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AgendaScreenshotsKt/AgendaPast_0e5f423e_0.png) | ![No appointments](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AgendaScreenshotsKt/AgendaEmpty_0e5f423e_0.png) | ![Recent searches](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/SearchScreenshotsKt/SearchRecent_0e5f423e_0.png) | ![No hits](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/SearchScreenshotsKt/SearchWithoutHits_0e5f423e_0.png) |

### Backups

| In progress | Ready | Load | Unreadable file |
|---|---|---|---|
| ![In progress](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupWorking_0e5f423e_0.png) | ![Ready](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupReady_0e5f423e_0.png) | ![Load](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupLoad_0e5f423e_0.png) | ![Unreadable file](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupUnreadable_0e5f423e_0.png) |
| **Saving failed** |  |  |  |
| ![Saving failed](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupExportFailed_0e5f423e_0.png) |  |  |  |
