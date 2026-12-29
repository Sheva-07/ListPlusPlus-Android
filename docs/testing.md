# List++ testen

Die Tests liegen im Modul app unter `src/test` und `src/androidTest`. Die lokalen Tests sind in dieselben Pakete aufgeteilt wie die App, gemeinsame Helfer stehen in `testing/`.

## Lokale Tests

Die JUnit-Tests prüfen die Zuordnungen, die JSON-Migration, Suche, Termine, die Archive der Sicherungen, die ViewModel-Logik und die Reihenfolge der Schreibvorgänge. `MemoryStorage` ersetzt den Gerätespeicher durch einen Speicher im Arbeitsspeicher, `kotlinx-coroutines-test` steuert die Coroutines. Geprüft wird unter anderem, dass ein fehlgeschlagener Schreibvorgang wiederholt werden kann. `AppModuleTest` stellt sicher, dass Koin zu jeder ViewModel-API das passende ViewModel liefert.

`DocumentFormatTest` hält das gespeicherte Format fest: Laden und Speichern darf kein Feld verändern. Schlägt er fehl, könnten echte Daten betroffen sein. Dann den Code anpassen, nicht den Test. `LegacyDocumentTest` prüft ebenso, dass Dokumente früherer Versionen lesbar bleiben.

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

## UI-Tests

`InventoryUiTest` bedient die Compose-Oberfläche auf einem Gerät oder Emulator. `FakeRunner` startet statt `ListApplication` eine `TestApplication`. Sie ersetzt im Koin-Modul den Speicher durch ein `FakeInventory` und verwendet eigene Einstellungen. Das Testinventar verwendet erfundene Daten. Keine privaten JSON-Dateien oder Fotos als Testdaten ablegen.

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
