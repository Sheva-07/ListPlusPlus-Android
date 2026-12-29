# <img src="docs/logo.svg" width="40" height="40" alt=""> List++

[English](README.en.md)

Eine Android-App für Listen, bei der ein Eintrag zu mehreren Tags gehören kann. Linien zeigen, was womit verbunden ist. Dazu kommen Kommentare mit Terminen und Telefonnummern, Fotos, eine Agenda, eine Suche und Sicherungen als ZIP-Datei.

| Übersicht | Filter | Eintrag |
|---|---|---|
| ![Übersicht](docs/screenshots/home.png) | ![Filter](docs/screenshots/filter.png) | ![Eintrag](docs/screenshots/item.png) |
| **Kommentar** | **Agenda** | **Suche** |
| ![Kommentar](docs/screenshots/editor.png) | ![Agenda](docs/screenshots/agenda.png) | ![Suche](docs/screenshots/search.png) |

Die Bilder zeigen erfundene Testdaten.

## Technik

- Kotlin, Jetpack Compose mit Material 3, eine Activity
- Navigation Compose mit typsicheren Routen (kotlinx.serialization)
- Coroutines und Flow
- ViewModel, SavedStateHandle, DataStore
- Koin, Coil, zip4j
- Gradle mit Kotlin DSL und Version Catalog
- JUnit, Turbine, kotlinx-coroutines-test, Compose UI Tests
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
.\gradlew.bat :app:connectedDebugAndroidTest
```

Die Gerätetests laufen unter der eigenen App-ID `de.myxes.listplusplus.uitest`, damit eine installierte List++ und ihre Daten unberührt bleiben. Mehr dazu in [docs/testing.md](docs/testing.md).
