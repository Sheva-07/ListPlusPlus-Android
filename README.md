# <img src="docs/logo.svg" width="40" height="40" alt=""> List++

[English](README.en.md)

[![Prüfungen](https://github.com/Sheva-07/ListPlusPlus-Android/actions/workflows/checks.yml/badge.svg?branch=master)](https://github.com/Sheva-07/ListPlusPlus-Android/actions/workflows/checks.yml)

Eine Android-App für Listen, bei der ein Eintrag zu mehreren Tags gehören kann. Linien zeigen, was womit verbunden ist. Dazu kommen Kommentare mit Terminen und Telefonnummern, Fotos, eine Agenda, eine Suche und Sicherungen als ZIP-Datei.

| Übersicht | Filter | Eintrag |
|---|---|---|
| ![Übersicht](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/Home_0e5f423e_0.png) | ![Filter](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/HomeFiltered_0e5f423e_0.png) | ![Eintrag](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/Item_0e5f423e_0.png) |
| **Kommentar** | **Agenda** | **Suche** |
| ![Kommentar](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/Comment_0e5f423e_0.png) | ![Agenda](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AgendaScreenshotsKt/Agenda_0e5f423e_0.png) | ![Suche](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/SearchScreenshotsKt/Search_0e5f423e_0.png) |

Die Bilder zeigen erfundene Testdaten und stammen aus den Screenshot-Tests. Sie entsprechen deshalb immer dem aktuellen Stand. Alle weiteren stehen unter [Alle Ansichten](#alle-ansichten).

## Technik

- Kotlin, Jetpack Compose mit Material 3, eine Activity
- Navigation Compose mit typsicheren Routen (kotlinx.serialization)
- Coroutines und Flow
- ViewModel, SavedStateHandle, DataStore
- Koin, Coil, zip4j
- Gradle mit Kotlin DSL und Version Catalog
- JUnit, Turbine, kotlinx-coroutines-test, Compose UI Tests
- Compose Preview Screenshot Testing, GitHub Actions
- minSdk 31, targetSdk 37

## Aufbau

```
app/src/main/java/de/myxes/listplusplus/
  domain/        Was die App ausmacht, ohne Android, Compose und JSON
    model/         Inventar, Tags, Einträge, Termine
    logic/         Regeln: Filter, Suche, Terminübersicht, Kommentare, Telefonnummern
  data/          Alles, was gespeichert wird
    inventory/     Das Inventar: InventoryRepository, JSON-Format, Versionen, Warteschlange
    photos/        Fotos
    backup/        Sicherungen
    settings/      Einstellungen
    legacy/        Liest Daten früherer Versionen, sonst nichts
  ui/            Was man sieht, je Bereich ein Paket
    app/           Navigation, Laden, Meldung bei fehlgeschlagenem Speichern
    home/          Übersicht, in board/ die beiden Spalten mit Linien, Ziehen und Wischen
    item/          Ansicht eines Eintrags, in photos/ dessen Fotos
    comment/       Kommentar bearbeiten, Termin und Telefonnummer einfügen
    agenda/        Termine
    search/        Suche
    backup/        Sicherung erstellen und laden
    edit/          Anlegen, Umbenennen und Löschen, von mehreren Bildschirmen benutzt
    components/    Gemeinsame Bausteine wie Knöpfe und Dialoge
    theme/         Farben und Schrift
    preview/       Erfundene Daten für die Compose Previews
  di/            Koin-Modul, das alles verbindet
```

Ein Bereich mit eigenem Zustand besteht aus drei Dateien:

| Datei | Inhalt |
|---|---|
| `HomeScreen.kt` | Composables. Sie zeigen den Zustand und melden Aktionen. |
| `HomeViewModelApi.kt` | Der Vertrag dazwischen: Zustand, Ereignisse und Funktionen |
| `HomeViewModel.kt` | Die Umsetzung |

Die App folgt MVVM. `ui` kennt `domain` und `data`, `data` kennt `domain`, `domain` kennt keines der beiden. Composables benutzen nur die APIs ihrer ViewModels, nie ein Repository. Dateien liest und schreibt nur `data`. Die Daten fließen in eine Richtung:

1. Ein Composable meldet eine Aktion an das ViewModel, auf der Übersicht als `HomeEvent`.
2. `InventoryRepository` ändert das Modell und veröffentlicht einen unveränderlichen `InventoryState` als `StateFlow`.
3. Die Oberfläche liest ihn mit `collectAsStateWithLifecycle`.
4. `SaveQueue` schreibt den neuen Stand im Hintergrund.

## ViewModel-APIs und Vorschau

Jedes ViewModel hat eine abstrakte Klasse als API, zum Beispiel `AgendaViewModelApi` für `AgendaViewModel`. Die Composables fragen Koin nur nach der API. `di/AppModule.kt` bindet das echte ViewModel daran, `ui/preview/ScreenPreview.kt` eines mit erfundenen Daten. So zeigt Android Studio jeden Bildschirm als Compose Preview, ohne dass die App läuft. Die `@Preview`-Funktionen stehen jeweils am Ende der Datei des Bildschirms.

## Screenshot-Tests

Zu jeder Ansicht liegt ein Referenzbild im Repository. Die Tests zeichnen die Ansichten ohne Emulator neu und vergleichen sie damit. Schon eine Verschiebung um wenige Pixel lässt sie fehlschlagen. In den Master kommt eine Änderung nur über einen Pull Request, in dem Screenshot-Tests, Unit-Tests und Lint bestanden sind.

Soll eine Ansicht künftig anders aussehen, wird ihr Referenzbild im selben Pull Request erneuert. Dort zeigt GitHub beide Fassungen nebeneinander. Der Ablauf steht in [docs/testing.md](docs/testing.md#screenshot-tests).

## Coroutines und Flows

| Aufgabe | Lösung | Code |
|---|---|---|
| Schreibvorgänge dürfen sich nicht überholen | Ein `Channel`, den genau eine Coroutine im Application-Scope abarbeitet. Das Schließen eines Bildschirms bricht kein Speichern ab. | `data/inventory/SaveQueue.kt` |
| Fehlgeschlagenes Speichern anzeigen | `StateFlow<Boolean>`, die Oberfläche bietet „Erneut versuchen“ an | `data/inventory/SaveQueue.kt` |
| Einmalige Ereignisse (zum neuen Eintrag scrollen) | `Channel` mit `receiveAsFlow`, damit sie sich beim Drehen nicht wiederholen | `ui/edit/EditViewModel.kt` |
| Suche beim Tippen | `combine` aus Suchindex und Eingabe, `stateIn` mit `WhileSubscribed`. Der Index entsteht nur bei Datenänderungen neu. | `ui/search/SearchViewModel.kt` |
| Einstellungen | DataStore als Flow, inklusive Migration der früheren SharedPreferences | `data/settings/SettingsRepository.kt` |

## Flüssiges Ziehen

Während ein Eintrag gezogen wird, ändert sich seine Position mit jeder Berührung. Sie wird deshalb nur beim Platzieren und Zeichnen gelesen (`ui/home/board/BoardState.kt`), sodass die Zeilen dabei nicht neu zusammengesetzt werden. Welche Typen Compose als unveränderlich ansehen darf, steht in `app/compose-stability.conf`. So braucht das Modell keine Compose-Annotationen.

## Entscheidungen

- **JSON-Dateien statt Room.** Die App liest ältere Stände weiter, und jeder Speichervorgang legt eine neue Version an. Eine Migration der Daten war das Risiko nicht wert.
- **Koin statt Hilt.** Für ein Modul dieser Größe reicht es, und in Tests ersetzt ein zweites Modul den Speicher und die Einstellungen.
- **Verbindungslinien und Ziehen selbst gebaut.** Dafür gibt es keine fertige Compose-Komponente (`ui/home/board/`).

## Bauen und testen

Benötigt werden JDK 25 und das Android SDK.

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

Die Gerätetests laufen unter der eigenen App-ID `de.myxes.listplusplus.uitest`, damit eine installierte List++ und ihre Daten unberührt bleiben. Mehr dazu in [docs/testing.md](docs/testing.md).

## Alle Ansichten

Die Referenzbilder der Screenshot-Tests, zusätzlich zu den sechs am Anfang. Hinter Bottom Sheets zeichnen die Tests nur eine graue Fläche.

### Übersicht

| Anlegen | Menü | Noch leer | Speichern fehlgeschlagen |
|---|---|---|---|
| ![Anlegen](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/HomeAddMenu_0e5f423e_0.png) | ![Menü](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/HomeMoreMenu_0e5f423e_0.png) | ![Noch leer](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/HomeEmpty_0e5f423e_0.png) | ![Speichern fehlgeschlagen](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AppScreenshotsKt/Unsaved_0e5f423e_0.png) |
| **Laden fehlgeschlagen** |  |  |  |
| ![Laden fehlgeschlagen](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AppScreenshotsKt/LoadFailed_0e5f423e_0.png) |  |  |  |

### Einträge und Tags bearbeiten

| Neuer Eintrag | Umbenennen | Optionen eines Eintrags | Eintrag löschen |
|---|---|---|---|
| ![Neuer Eintrag](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/NewEntry_0e5f423e_0.png) | ![Umbenennen](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/RenameEntry_0e5f423e_0.png) | ![Optionen eines Eintrags](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/EntryOptions_0e5f423e_0.png) | ![Eintrag löschen](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/DeleteEntry_0e5f423e_0.png) |
| **Neuer Tag** | **Optionen eines Tags** | **Tag löschen** |  |
| ![Neuer Tag](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/NewTag_0e5f423e_0.png) | ![Optionen eines Tags](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/TagOptions_0e5f423e_0.png) | ![Tag löschen](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/DeleteTag_0e5f423e_0.png) |  |

### Eintrag

| Mit Fotos | Ohne Kommentar | Tags wählen | Tag suchen |
|---|---|---|---|
| ![Mit Fotos](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemWithPhotos_0e5f423e_0.png) | ![Ohne Kommentar](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemWithoutComment_0e5f423e_0.png) | ![Tags wählen](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemTags_0e5f423e_0.png) | ![Tag suchen](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemTagSearch_0e5f423e_0.png) |
| **Foto hinzufügen** | **Fotos ansehen** |  |  |
| ![Foto hinzufügen](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemAddPhoto_0e5f423e_0.png) | ![Fotos ansehen](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemGallery_0e5f423e_0.png) |  |  |

| Eintrag im Querformat |
|---|
| ![Eintrag im Querformat](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemWide_1484fb20_0.png) |

### Kommentar

| Noch leer | Einfügen | Termin | Telefonnummer |
|---|---|---|---|
| ![Noch leer](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentEmpty_0e5f423e_0.png) | ![Einfügen](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentAddMenu_0e5f423e_0.png) | ![Termin](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentAppointment_0e5f423e_0.png) | ![Telefonnummer](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentPhone_0e5f423e_0.png) |
| **Ungespeichert verlassen** |  |  |  |
| ![Ungespeichert verlassen](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentUnsaved_0e5f423e_0.png) |  |  |  |

### Agenda und Suche

| Vergangene Termine | Keine Termine | Zuletzt gesucht | Keine Treffer |
|---|---|---|---|
| ![Vergangene Termine](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AgendaScreenshotsKt/AgendaPast_0e5f423e_0.png) | ![Keine Termine](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AgendaScreenshotsKt/AgendaEmpty_0e5f423e_0.png) | ![Zuletzt gesucht](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/SearchScreenshotsKt/SearchRecent_0e5f423e_0.png) | ![Keine Treffer](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/SearchScreenshotsKt/SearchWithoutHits_0e5f423e_0.png) |

### Sicherungen

| In Arbeit | Fertig | Laden | Datei nicht lesbar |
|---|---|---|---|
| ![In Arbeit](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupWorking_0e5f423e_0.png) | ![Fertig](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupReady_0e5f423e_0.png) | ![Laden](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupLoad_0e5f423e_0.png) | ![Datei nicht lesbar](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupUnreadable_0e5f423e_0.png) |
| **Speichern fehlgeschlagen** |  |  |  |
| ![Speichern fehlgeschlagen](app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupExportFailed_0e5f423e_0.png) |  |  |  |
