# <img src="docs/logo.svg" width="40" height="40" alt=""> List++

[English](README.en.md)

[![Prüfungen](https://github.com/Sheva-07/ListPlusPlus-Android/actions/workflows/checks.yml/badge.svg?branch=master)](https://github.com/Sheva-07/ListPlusPlus-Android/actions/workflows/checks.yml)

Eine Android-App mit zwei Listen, die per Drag-and-drop zusammenarbeiten: Ich ziehe einen Eintrag auf einen Tag, und eine farbige Linie zeigt, dass beide zusammengehören.

<img src="docs/drag-and-drop.gif" width="280" alt="Der Eintrag „Jacke“ wird auf den Tag „Camping“ gezogen. Danach verbindet eine Linie die beiden.">

Ein Eintrag kann zu mehreren Tags gehören. Dazu kommen Kommentare mit Terminen und Telefonnummern, Fotos, eine Agenda, eine Suche und Sicherungen als ZIP-Datei.

List++ entwickle ich seit 2019 privat, zuerst in Java mit XML-Layouts, heute vollständig in Kotlin und Compose. Seit Dezember 2026 ist der Code öffentlich.

| Übersicht | Filter | Eintrag |
|---|---|---|
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/Home_0e5f423e_0.png" width="190" alt="Übersicht"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/HomeFiltered_0e5f423e_0.png" width="190" alt="Filter"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/Item_0e5f423e_0.png" width="190" alt="Eintrag"> |
| **Kommentar** | **Agenda** | **Suche** |
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/Comment_0e5f423e_0.png" width="190" alt="Kommentar"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AgendaScreenshotsKt/Agenda_0e5f423e_0.png" width="190" alt="Agenda"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/SearchScreenshotsKt/Search_0e5f423e_0.png" width="190" alt="Suche"> |

Alle Bilder zeigen erfundene Daten. Die Standbilder stammen aus den Screenshot-Tests und entsprechen deshalb immer dem aktuellen Stand. Alle weiteren stehen unter [Alle Ansichten](#alle-ansichten).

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
    model/         Listen, Tags, Einträge, Termine
    logic/         Regeln: Filter, Suche, Terminübersicht, Kommentare, Telefonnummern
  data/          Alles, was gespeichert wird
    lists/         Die Listen: ListRepository, JSON-Format, Versionen, Warteschlange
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
2. `ListRepository` ändert das Modell und veröffentlicht einen unveränderlichen `ListState` als `StateFlow`.
3. Die Oberfläche liest ihn mit `collectAsStateWithLifecycle`.
4. `SaveQueue` schreibt den neuen Stand im Hintergrund.

Was nur die Anzeige betrifft, bleibt in `ui`: Ob die Linien zu sehen sind, weiß `HomeViewModel`, ihre Farben merkt sich `ui/home/board/LineColors.kt`.

## ViewModel-APIs und Vorschau

Jedes ViewModel hat eine abstrakte Klasse als API, zum Beispiel `AgendaViewModelApi` für `AgendaViewModel`. Die Composables fragen Koin nur nach der API. `di/AppModule.kt` bindet das echte ViewModel daran, `ui/preview/ScreenPreview.kt` eines mit erfundenen Daten. So zeigt Android Studio jeden Bildschirm als Compose Preview, ohne dass die App läuft. Die `@Preview`-Funktionen stehen jeweils am Ende der Datei des Bildschirms.

## Screenshot-Tests

Zu jeder Ansicht liegt ein Referenzbild im Repository. Die Tests zeichnen die Ansichten ohne Emulator neu und vergleichen sie damit. Schon eine Verschiebung um wenige Pixel lässt sie fehlschlagen. In den Master kommt eine Änderung nur über einen Pull Request, in dem Screenshot-Tests, Unit-Tests und Lint bestanden sind.

Soll eine Ansicht künftig anders aussehen, wird ihr Referenzbild im selben Pull Request erneuert. Dort zeigt GitHub beide Fassungen nebeneinander. Der Ablauf steht in [docs/testing.md](docs/testing.md#screenshot-tests).

## Coroutines und Flows

| Aufgabe | Lösung | Code |
|---|---|---|
| Schreibvorgänge dürfen sich nicht überholen | Ein `Channel`, den genau eine Coroutine im Application-Scope abarbeitet. Das Schließen eines Bildschirms bricht kein Speichern ab. | `data/lists/SaveQueue.kt` |
| Fehlgeschlagenes Speichern anzeigen | `StateFlow<Boolean>`, die Oberfläche bietet „Erneut versuchen“ an | `data/lists/SaveQueue.kt` |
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

Die Gerätetests bedienen die App auf einem Gerät oder Emulator und prüfen auch das Ziehen. GitHub startet sie bei jedem Pull Request. Sie laufen unter der eigenen App-ID `de.myxes.listplusplus.uitest`, damit eine installierte List++ und ihre Daten unberührt bleiben. Mehr dazu in [docs/testing.md](docs/testing.md).

## Alle Ansichten

Die Referenzbilder der Screenshot-Tests, zusätzlich zu den sechs am Anfang. Hinter Bottom Sheets zeichnen die Tests nur eine graue Fläche.

### Übersicht

| Anlegen | Menü | Noch leer | Speichern<br>fehlgeschlagen |
|---|---|---|---|
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/HomeAddMenu_0e5f423e_0.png" width="135" alt="Anlegen"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/HomeMoreMenu_0e5f423e_0.png" width="135" alt="Menü"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/HomeScreenshotsKt/HomeEmpty_0e5f423e_0.png" width="135" alt="Noch leer"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AppScreenshotsKt/Unsaved_0e5f423e_0.png" width="135" alt="Speichern fehlgeschlagen"> |
| **Laden<br>fehlgeschlagen** |  |  |  |
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AppScreenshotsKt/LoadFailed_0e5f423e_0.png" width="135" alt="Laden fehlgeschlagen"> |  |  |  |

### Einträge und Tags bearbeiten

| Neuer Eintrag | Umbenennen | Optionen eines<br>Eintrags | Eintrag löschen |
|---|---|---|---|
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/NewEntry_0e5f423e_0.png" width="135" alt="Neuer Eintrag"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/RenameEntry_0e5f423e_0.png" width="135" alt="Umbenennen"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/EntryOptions_0e5f423e_0.png" width="135" alt="Optionen eines Eintrags"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/DeleteEntry_0e5f423e_0.png" width="135" alt="Eintrag löschen"> |
| **Neuer Tag** | **Optionen eines<br>Tags** | **Tag löschen** |  |
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/NewTag_0e5f423e_0.png" width="135" alt="Neuer Tag"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/TagOptions_0e5f423e_0.png" width="135" alt="Optionen eines Tags"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/EditScreenshotsKt/DeleteTag_0e5f423e_0.png" width="135" alt="Tag löschen"> |  |

### Eintrag

| Mit Fotos | Ohne Kommentar | Tags wählen | Tag suchen |
|---|---|---|---|
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemWithPhotos_0e5f423e_0.png" width="135" alt="Mit Fotos"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemWithoutComment_0e5f423e_0.png" width="135" alt="Ohne Kommentar"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemTags_0e5f423e_0.png" width="135" alt="Tags wählen"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemTagSearch_0e5f423e_0.png" width="135" alt="Tag suchen"> |
| **Foto hinzufügen** | **Fotos ansehen** |  |  |
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemAddPhoto_0e5f423e_0.png" width="135" alt="Foto hinzufügen"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemGallery_0e5f423e_0.png" width="135" alt="Fotos ansehen"> |  |  |

| Eintrag im Querformat |
|---|
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/ItemScreenshotsKt/ItemWide_1484fb20_0.png" width="640" alt="Eintrag im Querformat"> |

### Kommentar

| Noch leer | Einfügen | Termin | Telefonnummer |
|---|---|---|---|
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentEmpty_0e5f423e_0.png" width="135" alt="Noch leer"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentAddMenu_0e5f423e_0.png" width="135" alt="Einfügen"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentAppointment_0e5f423e_0.png" width="135" alt="Termin"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentPhone_0e5f423e_0.png" width="135" alt="Telefonnummer"> |
| **Ungespeichert<br>verlassen** |  |  |  |
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/CommentScreenshotsKt/CommentUnsaved_0e5f423e_0.png" width="135" alt="Ungespeichert verlassen"> |  |  |  |

### Agenda und Suche

| Vergangene<br>Termine | Keine Termine | Zuletzt gesucht | Keine Treffer |
|---|---|---|---|
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AgendaScreenshotsKt/AgendaPast_0e5f423e_0.png" width="135" alt="Vergangene Termine"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/AgendaScreenshotsKt/AgendaEmpty_0e5f423e_0.png" width="135" alt="Keine Termine"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/SearchScreenshotsKt/SearchRecent_0e5f423e_0.png" width="135" alt="Zuletzt gesucht"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/SearchScreenshotsKt/SearchWithoutHits_0e5f423e_0.png" width="135" alt="Keine Treffer"> |

### Sicherungen

| In Arbeit | Fertig | Laden | Datei nicht<br>lesbar |
|---|---|---|---|
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupWorking_0e5f423e_0.png" width="135" alt="In Arbeit"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupReady_0e5f423e_0.png" width="135" alt="Fertig"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupLoad_0e5f423e_0.png" width="135" alt="Laden"> | <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupUnreadable_0e5f423e_0.png" width="135" alt="Datei nicht lesbar"> |
| **Speichern<br>fehlgeschlagen** |  |  |  |
| <img src="app/src/screenshotTestDefaultDebug/reference/de/myxes/listplusplus/BackupScreenshotsKt/BackupExportFailed_0e5f423e_0.png" width="135" alt="Speichern fehlgeschlagen"> |  |  |  |
