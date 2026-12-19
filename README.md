# TraceWeb Pro

Professional Android Browser, Network Inspector, HAR 1.2 Recorder, HAR File Analyzer, Resource Manager, and Download Manager.

## Version
- **Current Release:** `v2.0.0` (Build `5`)
- **Package ID:** `com.fs.harbrowser` (preserved for seamless in-place updates from v1.x)
- **Signing Keystore:** Persistent `keystore/har-browser-release.jks` (not committed to Git)

## Architecture (`src/com/fs/traceweb/`)
- `app/AppContainer.java` — Dependency container, thread pool, main-thread handler.
- `theme/ThemeManager.java` — Centralized Dark, Light, AMOLED, System themes, custom accent & toolbar colors, compact mode, font scale.
- `settings/SettingsManager.java` — Persistent settings across Appearance, Browser, Inspector, HAR, Privacy, Storage, and Updates.
- `security/SecurityUtils.java` — URL validation, safe external intents, HTTPS checks, sensitive header/cookie/query-param redaction, SHA-256 verification.
- `storage/StorageManager.java` — Structured `TraceWeb/` directories, storage metrics, and rotating diagnostic log.
- `har/` — `HarEntryMeta`, streaming `HarRecorder` (Start/Pause/Resume/Stop/Save/Rename/Duplicate/Delete, 200–300 MB support, limits, redaction), and standalone `HarAnalyzer` (KPIs, distributions, waterfall, JSON/CSV reports).
- `data/` — `BrowserDataStore` (Bookmarks w/ folders + JSON import/export, History grouped by date + selective delete, Recent Searches) & `AnalyticsStore` (actual daily stats).
- `resources/ResourceManager.java` — Categorized page + HAR resource scanner and cancellable ZIP exporter with manifest.
- `downloads/DownloadManagerPro.java` — Background download manager with progress, speed, retry, cancel, open/share, delete.
- `updates/UpdateManager.java` — GitHub Releases checker (Stable/Beta), SHA-256 & package compatibility check, user-confirmed install.
- `tabs/BrowserTab.java` — Multi-tab & private browsing state.
- `ui/components/UiComponents.java` — Reusable cards, badges, stat tiles, `Canvas` bar chart, and waterfall timeline view.
- `ui/screens/` — `DashboardView`, `InspectorScreen`, `AnalyzerScreen`, `RecordingsScreen`, `ResourcesScreen`, `DownloadsScreen`, `BookmarksHistoryScreen`, `AnalyticsScreen`, `SettingsScreen`, `TabsDialog`.

## Build Instructions
```powershell
powershell -ExecutionPolicy Bypass -File build.ps1
```
Requires JDK 17 and Android SDK (`build-tools/34.0.0`, `platforms/android-34`).

## Capture Limitations
Android WebView does not expose raw DNS/TCP/TLS socket timings or every low-level subresource response body. TraceWeb Pro transparently documents these limits in the Network Inspector and captures HTTP Fetch/XHR and navigation data without modifying website responses.
