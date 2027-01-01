# List++ testen

Die Tests liegen im Modul app unter `src/test`, `src/screenshotTest` und `src/androidTest`. Die lokalen Tests sind in dieselben Pakete aufgeteilt wie die App, gemeinsame Helfer stehen in `testing/`.

## Lokale Tests

Die JUnit-Tests prüfen die Zuordnungen, die JSON-Migration, Suche, Termine, die Archive der Sicherungen, die ViewModel-Logik und die Reihenfolge der Schreibvorgänge. `MemoryStorage` ersetzt den Gerätespeicher durch einen Speicher im Arbeitsspeicher, `kotlinx-coroutines-test` steuert die Coroutines. Geprüft wird unter anderem, dass ein fehlgeschlagener Schreibvorgang wiederholt werden kann. `AppModuleTest` stellt sicher, dass Koin zu jeder ViewModel-API das passende ViewModel liefert.

`DocumentFormatTest` hält das gespeicherte Format fest: Laden und Speichern darf kein Feld verändern. Schlägt er fehl, könnten echte Daten betroffen sein. Dann den Code anpassen, nicht den Test. `LegacyDocumentTest` prüft ebenso, dass Dokumente früherer Versionen lesbar bleiben.

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

## Screenshot-Tests

Jede Funktion mit `@PreviewTest` in `src/screenshotTest` zeichnet eine Ansicht mit den erfundenen Daten der Previews. Der Test vergleicht sie mit ihrem Referenzbild in `src/screenshotTestDefaultDebug/reference`. Ein Emulator ist nicht nötig.

```powershell
.\gradlew.bat :app:testDebugScreenshotTestDefaultTestSuite
```

Bei einer Abweichung zeigt `app/build/reports/tests/testDebugScreenshotTestDefaultTestSuite/index.html` das Referenzbild, die neue Ansicht und den Unterschied. Auf GitHub hängt der Bericht als `screenshot-report` am fehlgeschlagenen Lauf. Nach dem Entpacken liegt er am selben Pfad.

- **Die Abweichung ist ein Fehler:** den Code korrigieren, nicht das Bild.
- **Die Ansicht soll jetzt so aussehen:** die Referenzbilder erneuern, jedes geänderte Bild ansehen und mit der Änderung zusammen einchecken.

```powershell
.\gradlew.bat :app:updateDebugScreenshotTestDefaultTestSuite
```

Eine neue Ansicht braucht eine Funktion mit `@PreviewTest` und `@Phone`, ein Referenzbild und einen Platz in beiden READMEs. `ReadmeGalleryTest` schlägt fehl, wenn dort ein Bild fehlt oder zu einem Bild kein Test mehr gehört.

Damit die Bilder jeden Tag gleich sind, steht das Datum in den Previews fest (`PreviewClock`). Bildschirme fragen das heutige Datum deshalb über `LocalClock` ab, nie direkt mit `LocalDate.now()`.

Die Referenzbilder entstehen unter Windows, und auch GitHub prüft sie unter Windows. Ziehen, Wischen, Animationen und die Systemleisten sind auf den Bildern nicht zu sehen.

## Pull Requests

`master` nimmt nur Pull Requests an. Der Workflow `.github/workflows/checks.yml` prüft jeden mit zwei Jobs, `Unit tests and lint` und `Screenshots`. Beide müssen bestanden sein.

Dazu startet `.github/workflows/device-tests.yml` die Gerätetests in einem Emulator mit Android 15. Nur sie prüfen das Ziehen und Wischen. Über das Zusammenführen entscheiden sie nicht, weil ein Emulator auf GitHub auch ohne Fehler im Code ausfallen kann. Schlagen sie fehl, hängt der Bericht als `device-test-report` am Lauf. Dann die Gerätetests vor Ort starten, bevor die Änderung in den Master kommt.

## UI-Tests

`ListUiTest` bedient die Compose-Oberfläche auf einem Gerät oder Emulator. `FakeRunner` startet statt `ListApplication` eine `TestApplication`. Sie ersetzt im Koin-Modul den Speicher durch ein `FakeLists` und verwendet eigene Einstellungen. Die Testlisten enthalten erfundene Daten. Keine privaten JSON-Dateien oder Fotos als Testdaten ablegen.

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

Gerätetests und `assembleDebug` nicht im selben Aufruf starten, sonst trägt auch die gebaute Debug-APK die Testkennung.

Gradle entfernt nach Gerätetests die getestete App. Deshalb bekommt die Debug-App bei jedem Task mit „AndroidTest“ im Namen automatisch die Kennung `de.myxes.listplusplus.uitest`. Wer die APKs von Hand installiert, baut mit `-PisolatedTestApp`:

```powershell
.\gradlew.bat -PisolatedTestApp :app:assembleDebug :app:assembleDebugAndroidTest
```

`StorageTest` prüft Fotos und Sicherungen mit echten Dateien in den Ordnern der Test-App.

Die Bedienung externer Apps (Kamera, Galerie, Telefon, Teilen) gehört zum manuellen Test.
