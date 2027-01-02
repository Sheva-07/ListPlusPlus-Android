# <img src="docs/logo.svg" width="40" height="40" alt=""> List++

[Deutsch](README.md)

[![Checks](https://github.com/Sheva-07/ListPlusPlus-Android/actions/workflows/checks.yml/badge.svg?branch=master)](https://github.com/Sheva-07/ListPlusPlus-Android/actions/workflows/checks.yml)

An Android app with two lists that work together through drag and drop: I drag an entry onto a tag, and a colored line shows that the two belong together.

<img src="docs/drag-and-drop.gif" width="280" alt="The entry “Jacke” is dragged onto the tag “Camping”. Then a line connects the two.">

An entry can belong to several tags. There are also comments with appointments and phone numbers, photos, an agenda, a search and backups as ZIP files.

I have been developing List++ in my own time since 2019, first in Java with XML layouts, now entirely in Kotlin and Compose. The code has been public since December 2026.

| Overview | Filter | Entry |
|---|---|---|
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/Home_0e5f423e_0.png" width="190" alt="Overview"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/HomeFiltered_0e5f423e_0.png" width="190" alt="Filter"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/Item_0e5f423e_0.png" width="190" alt="Entry"> |
| **Comment** | **Agenda** | **Search** |
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/Comment_0e5f423e_0.png" width="190" alt="Comment"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AgendaScreenshotsKt/Agenda_0e5f423e_0.png" width="190" alt="Agenda"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/SearchScreenshotsKt/Search_0e5f423e_0.png" width="190" alt="Search"> |

The user interface is in German. All pictures show invented data. The still images come from the screenshot tests, so they always match the current state. The others are under [All views](#all-views).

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
    model/         Lists, tags, entries, appointments
    logic/         Rules: filter, search, agenda, comments, phone numbers
  data/          Everything that is stored
    lists/         The lists: ListRepository, JSON format, versions, save queue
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
2. `ListRepository` changes the model and publishes an immutable `ListState` as a `StateFlow`.
3. The UI reads it with `collectAsStateWithLifecycle`.
4. `SaveQueue` writes the new state in the background.

What only concerns the display stays in `ui`: `HomeViewModel` knows whether the lines are visible, `ui/home/board/LineColors.kt` remembers their colors.

## View model APIs and previews

Every view model has an abstract class as its API, for example `AgendaViewModelApi` for `AgendaViewModel`. The composables only ask Koin for the API. `di/AppModule.kt` binds the real view model to it, `ui/preview/ScreenPreview.kt` one with invented data. This way Android Studio shows every screen as a Compose preview without the app running. The `@Preview` functions are at the end of each screen's file.

## Screenshot tests

The repository contains a reference image of every view. The tests draw the views again without an emulator and compare them with it. Even a shift by a few pixels makes them fail. A change only reaches master through a pull request in which the screenshot tests, unit tests and lint have passed.

If a view is meant to look different, its reference image is renewed in the same pull request, where GitHub shows both versions side by side. The steps are in [docs/testing.md](docs/testing.md#screenshot-tests) (German).

## Coroutines and flows

| Task | Solution | Code |
|---|---|---|
| Writes must not overtake each other | A `Channel` that exactly one coroutine in the application scope works through. Closing a screen does not cancel a save. | `data/lists/SaveQueue.kt` |
| Show a failed save | A `StateFlow<Boolean>`; the UI offers to try again | `data/lists/SaveQueue.kt` |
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

The device tests operate the app on a device or emulator and also check the dragging. GitHub runs them for every pull request. They run under their own app ID `de.myxes.listplusplus.uitest`, so that an installed List++ and its data stay untouched. More in [docs/testing.md](docs/testing.md) (German).

## All views

The reference images of the screenshot tests, in addition to the six at the top. Behind bottom sheets the tests only draw a grey area.

### Overview

| Add | Menu | Still empty | Saving failed |
|---|---|---|---|
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/HomeAddMenu_0e5f423e_0.png" width="135" alt="Add"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/HomeMoreMenu_0e5f423e_0.png" width="135" alt="Menu"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/HomeEmpty_0e5f423e_0.png" width="135" alt="Still empty"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AppScreenshotsKt/Unsaved_0e5f423e_0.png" width="135" alt="Saving failed"> |
| **Loading failed** |  |  |  |
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AppScreenshotsKt/LoadFailed_0e5f423e_0.png" width="135" alt="Loading failed"> |  |  |  |

### Editing entries and tags

| New entry | Rename | Options of an<br>entry | Delete an entry |
|---|---|---|---|
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/NewEntry_0e5f423e_0.png" width="135" alt="New entry"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/RenameEntry_0e5f423e_0.png" width="135" alt="Rename"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/EntryOptions_0e5f423e_0.png" width="135" alt="Options of an entry"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/DeleteEntry_0e5f423e_0.png" width="135" alt="Delete an entry"> |
| **New tag** | **Options of a tag** | **Delete a tag** |  |
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/NewTag_0e5f423e_0.png" width="135" alt="New tag"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/TagOptions_0e5f423e_0.png" width="135" alt="Options of a tag"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/DeleteTag_0e5f423e_0.png" width="135" alt="Delete a tag"> |  |

### Entry

| With photos | Without a<br>comment | Choose tags | Search a tag |
|---|---|---|---|
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemWithPhotos_0e5f423e_0.png" width="135" alt="With photos"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemWithoutComment_0e5f423e_0.png" width="135" alt="Without a comment"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemTags_0e5f423e_0.png" width="135" alt="Choose tags"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemTagSearch_0e5f423e_0.png" width="135" alt="Search a tag"> |
| **Add a photo** | **View photos** |  |  |
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemAddPhoto_0e5f423e_0.png" width="135" alt="Add a photo"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemGallery_0e5f423e_0.png" width="135" alt="View photos"> |  |  |

| Entry in landscape |
|---|
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemWide_1484fb20_0.png" width="640" alt="Entry in landscape"> |

### Comment

| Still empty | Insert | Appointment | Phone number |
|---|---|---|---|
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentEmpty_0e5f423e_0.png" width="135" alt="Still empty"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentAddMenu_0e5f423e_0.png" width="135" alt="Insert"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentAppointment_0e5f423e_0.png" width="135" alt="Appointment"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentPhone_0e5f423e_0.png" width="135" alt="Phone number"> |
| **Leave without<br>saving** |  |  |  |
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentUnsaved_0e5f423e_0.png" width="135" alt="Leave without saving"> |  |  |  |

### Agenda and search

| Past<br>appointments | No appointments | Recent searches | No hits |
|---|---|---|---|
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AgendaScreenshotsKt/AgendaPast_0e5f423e_0.png" width="135" alt="Past appointments"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AgendaScreenshotsKt/AgendaEmpty_0e5f423e_0.png" width="135" alt="No appointments"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/SearchScreenshotsKt/SearchRecent_0e5f423e_0.png" width="135" alt="Recent searches"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/SearchScreenshotsKt/SearchWithoutHits_0e5f423e_0.png" width="135" alt="No hits"> |

### Backups

| In progress | Ready | Load | Unreadable file |
|---|---|---|---|
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupWorking_0e5f423e_0.png" width="135" alt="In progress"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupReady_0e5f423e_0.png" width="135" alt="Ready"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupLoad_0e5f423e_0.png" width="135" alt="Load"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupUnreadable_0e5f423e_0.png" width="135" alt="Unreadable file"> |
| **Saving failed** |  |  |  |
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupExportFailed_0e5f423e_0.png" width="135" alt="Saving failed"> |  |  |  |
