# PumpKhoj: Developer Guide

How the app is put together, how data flows, and how to change things safely.
Read this before touching the code. Product and market context live in `BUILD_PLAN.md` and `POLISH_PLAN.md`.

---

## 1. At a glance

| | |
|---|---|
| What | Fuel / CNG / EV station finder + fuel log + vehicle renewals + calculators. Free, no ads, no sign-in, no own backend (Firebase only for analytics, crashes and push). |
| Language / UI | Kotlin 2.4, Jetpack Compose (BOM 2026.02.01), Material 3 |
| SDK | `minSdk 24`, `compileSdk`/`targetSdk 37` (Android 17) |
| Build | AGP 9.3, Gradle 9.5, version catalog in `gradle/libs.versions.toml` |
| Package | `com.vortex.pumpkhoj` (namespace = applicationId) |
| Storage | `SharedPreferences` + `org.json` (no Room, no DataStore) |
| Maps | osmdroid 6.1.20 with OpenStreetMap tiles (no Google Maps SDK) |
| Firebase | BoM 35.2.0: Analytics, Crashlytics, Cloud Messaging (`app/google-services.json`, project `app-pumpkhoj`) |
| Updates | Google Play In-App Updates 2.1.0 with a custom dialog (`ui/UpdatePrompt.kt`) |
| Station data | Bundled offline pack (20,148 India stations from OSM, ODbL) + manual live refresh from the Overpass API |
| Background | WorkManager (renewal alerts), AlarmManager (daily tips), FCM service (push) |
| Sizing | Intuit **sdp / ssp** libraries via a Compose bridge (`.sdp`, `.ssp`) |

### Build & run

```bash
./gradlew :app:assembleDebug
```

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Release builds are unsigned and have `optimization { enable = false }`. Add signing and turn on R8 (with keep rules for osmdroid, WorkManager) before publishing. When R8 is on, the Crashlytics Gradle plugin uploads the mapping file automatically so stack traces stay readable.

**Kotlin version:** Firebase BoM 35 ships Kotlin 2.4 metadata, so the project needs Kotlin ≥ 2.4 (`kotlin = "2.4.21"` in the catalog). With 2.2 the build fails with *"Module was compiled with an incompatible version of Kotlin"*.

---

## 2. Project layout

```
app/src/main/
├── AndroidManifest.xml            permissions, activity flags, FileProvider, shortcuts
├── assets/
│   ├── stations_in.dat            gzip TSV station pack (see §6). Named .dat because AGP strips .gz
│   ├── privacy_policy.html        themed via {{TOKENS}} (see §9)
│   ├── terms_conditions.html
│   └── open_source_licenses.html  full Apache 2.0 / MIT / OFL texts + ODbL notice (see §6b)
├── res/
│   ├── drawable/                  icon background gradient, shortcut icons (sc_*)
│   ├── drawable-nodpi/ic_logo.png white logo symbol (tinted in Compose)
│   ├── drawable-*dpi/ic_stat_pumpkhoj.png  notification small icon
│   ├── mipmap-*/                  ic_launcher_foreground (adaptive + monochrome + splash), legacy ic_launcher(_round)
│   ├── font/jakarta.ttf           Plus Jakarta Sans variable font (OFL)
│   ├── values*/                   strings, colors, splash theme (v31 = SplashScreen API)
│   └── xml/                       network_security_config, locales_config, shortcuts, file_paths, backup rules
└── java/com/vortex/pumpkhoj/
    ├── MainActivity.kt            entry point, intent routing
    ├── data/                      pure logic + persistence (no Compose UI)
    │   ├── Models.kt              enums + data classes + JSON (de)serialisation
    │   ├── AppStore.kt            single source of truth, snapshot-state lists, persistence
    │   ├── Stats.kt               mileage/spend maths, formatting, dates, CO₂
    │   ├── AppInfo.kt             SUPPORT_EMAIL, version name, identifying User-Agent for OSM servers
    │   ├── StationApi.kt          manual Overpass refresh (sequential fallback, 24 h cache), fuel inference, haversine
    │   ├── OfflineStations.kt     loads stations_in.dat, nearby + full-text search
    │   ├── LocationHelper.kt      permission check + locate() → Found / NoPermission / Disabled / Unavailable
    │   ├── RenewalAlerts.kt       WorkManager worker, notification channel, LaunchKeys
    │   ├── Notifications.kt       channels (renewals, tips, news) + post() with deep-link target
    │   ├── DailyTips.kt           9:30 / 18:30 weekly tips: AlarmManager, TipReceiver, RescheduleReceiver
    │   ├── PushService.kt         FCM service + PushTopics (topic "all")
    │   └── Telemetry.kt           Firebase Analytics + Crashlytics behind the opt-out switch
    └── ui/
        ├── App.kt                 Screen routes, Navigator, PumpKhojApp (splash→onboarding→main), MainShell
        ├── DebugLaunch.kt         LaunchTarget (external navigation) + debug QA hooks/demo data
        ├── UpdatePrompt.kt        Play in-app updates: custom dialog, progress + restart card
        ├── theme/
        │   ├── Theme.kt           8 palettes → light/dark ColorSchemes, LocalBrand gradient, PumpKhojTheme
        │   ├── Type.kt            Jakarta typography (+ scaled())
        │   └── Dimens.kt          sdp/ssp bridge: UiScale, ProvideUiScale, Int.sdp, Int.ssp
        ├── components/Common.kt   shared widgets (bottom bar, cards, chips, fields, charts, Launch intents)
        └── screens/               one file per feature area (see §5)
tools/build_station_pack.py        regenerates assets/stations_in.dat from OSM
tools/make_icons.swift             regenerates every icon from docs/icon/pumpkhoj_icon_source.webp (see §12)
tools/make_store_screenshots.swift builds the 8 Play screenshots (see docs/PLAY_SCREENSHOTS.md)
tools/make_feature_graphic.swift   builds the 1024×500 Play feature graphic + Figma safe-zone overlay
docs/                              this guide, plans, CHANGELOG, Play Store listing text, Play Store icon
```

Rule of thumb: **`data/` never imports Compose UI** (it may use `mutableStateOf` for observable state). **`ui/` never touches SharedPreferences or the network directly**; it goes through `AppStore`, `OfflineStations`, `StationApi`.

---

## 3. App lifecycle & navigation

### Startup
1. `MainActivity.onCreate`
   - `AppStore.init(this)` loads everything from prefs (idempotent, safe to call from workers too).
   - `handle(intent)` turns intent extras into a `LaunchRequest` (see below).
   - `Telemetry.init(this)` applies the *Share usage & crash reports* choice to Firebase Analytics + Crashlytics.
   - `Notifications.ensureChannels(this)` creates the `renewals`, `tips` and `news` channels.
   - `RenewalAlerts.schedule(this)` (unique periodic work, `KEEP` policy, so calling every launch is fine).
   - `DailyTips.schedule(this)` re-arms the next 9:30 / 18:30 tip alarm (idempotent).
   - `PushTopics.sync(this)` subscribes/unsubscribes FCM topic `all` to match *News & updates*.
   - `enableEdgeToEdge()` → `setContent { PumpKhojApp() }`.
2. `PumpKhojApp` wraps everything in `PumpKhojTheme(AppStore.settings)` and shows a 3-stage `AnimatedContent`:
   `0 = SplashScreen` → `1 = OnboardingScreen` (only if `!settings.onboarded`) → `2 = MainShell`.
   If a `LaunchRequest` is pending and the user is onboarded, the splash is skipped.

### Main shell (`ui/App.kt → MainShell`)
- **Tabs** (`rememberSaveable` int): `0 Explore`, `1 Logs`, `2 Tools`, `3 Garage`, `4 Settings`. Rendered with `Crossfade`; `FloatingBottomBar` floats on top.
- **Explore keeps its state across tab switches** via a hoisted `ExploreState` (`remember` in MainShell).
- **Overlay screens** use a tiny custom stack, not Navigation-Compose:

  ```kotlin
  sealed interface Screen { AddLog, ThemeStore, Search, Doc, Tool, EditVehicle, EditReminder }
  val nav = LocalNav.current
  nav.push(Screen.Tool(ToolId.RANGE))   // open
  nav.pop()                             // back
  ```
  The top of the stack is drawn full-screen above the tabs with a horizontal slide. `BackHandler` pops the stack first, then returns to the Explore tab, then lets the system finish the activity (predictive back is enabled in the manifest).

**Adding a screen:** add a case to `Screen`, render it in the `when (screen)` block at the bottom of `MainShell`, and push it from anywhere with `LocalNav.current.push(...)`. Optionally map a string to it in `LaunchTarget.screenFor()` so shortcuts/QA can open it.

### External navigation (shortcuts, notifications, QA)
`MainActivity.handle()` reads extras → `LaunchTarget.pending = LaunchRequest(tab, screen, fuel, select)`.
`MainShell` observes `LaunchTarget.pending` in a `LaunchedEffect`, applies it, and clears it. Activity is `singleTop`, so `onNewIntent` routes the same way while the app is open.

| Extra (production) | Type | Effect |
|---|---|---|
| `nav_tab` | int **or** string | switch tab `0`–`4` (Explore, Logs, Tools, Garage, Settings). FCM data and tips send it as a string; `handle()` accepts both |
| `nav_screen` | string | `addlog`, `search`, `theme`, `privacy`, `terms`, `vehicle`, `reminder`, `tool:<ToolId>` |
| `nav_fuel` | string | `FuelType` name, sets the Explore filter (e.g. `CNG`) |

| `source` | string | analytics only: logged as `notification_open` (`push`, `tip_<dow>_<am|pm>`) |

A target with a tab or screen **clears pushed screens first**, so a notification always lands where it says. Constants are in `data/RenewalAlerts.kt → LaunchKeys`. Launcher shortcuts are declared in `res/xml/shortcuts.xml`. Notifications are built by `data/Notifications.kt → post()`, which turns a `Map<String,String>` target into these extras.

---

## 4. Data layer

### Models (`data/Models.kt`)
- `FuelType` (PETROL, DIESEL, CNG, EV, LPG): label, unit (`L`/`kg`/`kWh`), colour, map glyph.
- `VehicleType`, `ReminderKind` (with default renewal interval in months), `ThemeMode`, `NoteStatus`.
- `Settings`: palette, mode, AMOLED, dynamic colour, onboarded, miles, currency, default fuel, radius, haptics, active vehicle, renewal alerts.
- `Vehicle`, `FuelLog`, `Reminder`, `Station`, `StationNote`. Each has `toJson()` + `companion from(JSONObject)`.
  **When adding a field:** add it to the data class with a default, to `toJson()`, and read it with `opt*()` + a default in `from()` so old saved data and old backups still load.

### AppStore (`data/AppStore.kt`), the single source of truth
- `settings` is a `mutableStateOf<Settings>`; lists are `mutableStateListOf` (`vehicles`, `logs`, `reminders`, `saved`, `notes`). Compose reads them directly and recomposes on change.
- Every mutation (`upsertLog`, `deleteVehicle`, `toggleSaved`, `addNote`, `updateSettings { it.copy(...) }` …) updates the in-memory list **and** writes that list as a JSON array to the `pumpkhoj_store` SharedPreferences file.
- `backupJson()` / `restore(json)`: whole-app export/import (format `{"app":"pumpkhoj","format":1,...}`), used by Settings via the system file picker (SAF), so no storage permission is needed.
- `alertShown/markAlertShown`: de-duplication keys for renewal notifications.
- `clearAllData()` wipes all lists and the active vehicle; other settings are kept.

Data volume is small (hundreds of logs), so JSON-in-prefs is deliberate: zero schema migrations, trivial backups. If logs ever grow into the tens of thousands, move to Room.

### Maths & formatting (`data/Stats.kt`)
- `computeStats(logs)`: **full-to-full** mileage method: efficiency is distance between two full-tank fills ÷ fuel added since the previous full fill. Also cost per distance, totals.
- `monthlySpend` (last 6 months), `daysUntil`, `fmtDate`, `money`, `num` (locale-aware display), `plain` (**locale-independent**, use it for any value pre-filled into an editable text field).
- **Dates:** Material `DatePicker` works in **UTC midnight**; the app stores **local** epoch millis. Always convert with `localToPickerUtc()` / `pickerUtcToLocal()`.
- Eco: `co2PerUnitKg` per fuel, `co2Kg`, `gramsPerKm`, `ecoGrade`.

### Location (`data/LocationHelper.kt`)
Platform `LocationManager` only (no Play Services). `locate(ctx)` returns a `LocationResult`:
`Found`, `NoPermission`, `Disabled` (phone's Location switch off), or `Unavailable` (no fix in time).
- Uses a last-known fix if < 5 min old; otherwise asks **FUSED (API 31+), NETWORK and GPS in parallel** and takes the first fix (20 s timeout), falling back to a last-known fix < 6 h old.
- GPS is only used when FINE is granted: Android 12+ users can grant *approximate* only, and GPS would then throw.
- Explore shows a "Location is turned off → Turn on location" card for `Disabled` and retries automatically on `ON_RESUME`; it offers "Open settings" after a permanent permission denial. Road SOS uses the same results.

### Renewal alerts (`data/RenewalAlerts.kt`)
`RenewalWorker` runs every 12 h. For each reminder it computes a stage (`7d`, `1d`, `due`, `overdue`) and posts at most one notification per *(reminder, due date, stage)*. PendingIntents are `FLAG_IMMUTABLE`. Respects `settings.renewalAlerts` and the Android 13+ `POST_NOTIFICATIONS` permission.

**Notification permission (Android 13+):** asked **once** on the first visit to the home screen (`MainShell`, flag `notif_asked`), and again from any notification switch in Settings if it is still missing.

### Daily tips (`data/DailyTips.kt`)
- Two local notifications a day, **9:30 am** and **6:30 pm**, with a different pair for each weekday (14 tips, a weekly cycle keyed by `Calendar.DAY_OF_WEEK`). Each tip deep-links somewhere useful (`tab(i)`, `screen("tool:TRIP")`, `addlog` …). Edit the `TIPS` map to change texts.
- Only the **next** slot is scheduled: `AlarmManager.setWindow(RTC_WAKEUP, slot, 10 min)`. `TipReceiver` posts the tip, then schedules the following slot. No `SCHEDULE_EXACT_ALARM` permission (Play restricts it), so a tip can arrive up to 10 min after the slot; one more than 2 h late (phone was off) is skipped.
- `RescheduleReceiver` re-arms after reboot, app update, time or time-zone change; every app launch also re-arms. Turning *Daily tips* off cancels the alarm.
- Notification ids `9001` (am) / `9002` (pm), channel `tips`. On phones with aggressive battery savers (realme/ColorOS, MIUI) alarms still fire while the app is idle but not after a *force stop*.

### Analytics & crash reports (`data/Telemetry.kt`)
- `Telemetry.screen(name)` (called from `MainShell` for every tab / pushed screen: `explore`, `logs`, `tool_trip`, `doc_privacy_policy` …) and `Telemetry.event(name, "key" to value)`.
- Events today: `fuel_log_saved`, `reminder_saved`, `vehicle_saved`, `station_note_added`, `station_open`, `navigate_start`, `osm_refresh`, `search_result_open`, `theme_applied`, `tip_posted`, `notification_open`, `notification_permission`, `update_*`.
- **Never put personal data in events:** no search text, coordinates, station names, notes, vehicle numbers or amounts. Strings are capped at 100 chars.
- One user switch, *Settings → Share usage & crash reports* (`settings.shareDiagnostics`, default on), drives both SDKs. Advertising ID and ad-personalisation signals are off in the manifest, and the AD_ID / AdServices permissions are removed with `tools:node="remove"`.
- **Crashlytics is off in debug builds** (manifest placeholder `crashlyticsEnabled`), so developer crashes don't pollute the dashboard. Use `d_crash` (§11) to send a test crash.

### Push notifications (`data/PushService.kt`)
- Every install subscribes to FCM topic **`all`** while *News & updates* is on (`PushTopics.sync`). Send from **Firebase console → Messaging → New campaign → Notifications**, target *Topic* `all` (or *Single device* with the token printed in debug logcat as `FCM token: …`).
- Optional **custom data** keys: `nav_tab` (`0`–`4`), `nav_screen` (`addlog`, `tool:CNG`, `theme` … see `LaunchTarget.screenFor`), `nav_fuel` (`CNG`, `EV` …).
- App in **foreground**: `PushService.onMessageReceived` shows it on the `news` channel with our icon. App in **background**: the system shows it (default channel `news`, icon `ic_stat_pumpkhoj`, colour `brand` from the manifest) and the tap delivers the data keys as string extras.

### In-app updates (`ui/UpdatePrompt.kt`)
- On every resume, `AppUpdateManager.requestAppUpdateInfo()` checks Play. If a newer build is available, a **custom dialog** shows on the home screen (Explore, nothing pushed).
- *Update now* → **flexible** download with our progress card above the bottom bar → *Update ready · Restart* card → `completeUpdate()`. **Later** snoozes that version for 2 days.
- **Required update** (no *Later*, Play's immediate full-screen flow) when the release's in-app update priority is **≥ 4** or the installed version is **≥ 30 days** stale. Priority can only be set through the Play Developer API (`inAppUpdatePriority` on the track release); the Console UI can't set it.
- Works only for installs **from Google Play**. To test for real: upload build N to *Internal testing*, install it from Play, then upload N+1 and reopen the app (Play may take a few minutes; clearing the Play Store cache helps). Locally, use `d_update` (§11).

---

## 5. Screens (`ui/screens/`)

| File | What it does | Notes |
|---|---|---|
| `Intro.kt` | Splash (animated logo) and 4-page onboarding, **no Skip button by design** | Illustrations are Canvas scenes sized from `BoxWithConstraints` so they fit any screen; last page has a live palette picker; "Get started" asks for location |
| `ExploreScreen.kt` | Home: map or list of nearby stations, fuel filter chips, search pill, station cards, station bottom sheet, private notes dialog | Logic in `ExploreState.search()` (§6). Header height is measured (`onSizeChanged`) so list mode never hides under it. Rail buttons (list/map, **refresh from OSM**, my location) sit in the bottom column just above the cards so they can never overlap them. `BoxWithConstraints`: on short, wide windows (landscape phones, `maxHeight < 480dp`) the header takes the left half, the rail becomes a row at the top-right and cards go bottom-right. Overlays add horizontal `safeDrawing` insets (side nav bar / cutout). One-off messages use `ExploreState.notice` (shown as a toast) instead of the error card, so stations stay visible. Location states: see §4 |
| `ExploreMap.kt` | osmdroid `MapView` inside `AndroidView` | Tile colour filters (`MapStyle`), grid clustering below zoom 15, pin bitmaps drawn on a Canvas and cached by key, lifecycle-aware `onResume/onPause` |
| `SearchScreen.kt` | Offline full-text station search | `OfflineStations.search()`; picking a result moves the map and opens the sheet |
| `LogsScreen.kt` | Spend hero, stat tiles, 6-month bar chart, fuel mix, eco card, grouped log list, CSV export | CSV goes through `FileProvider` + explicit `ClipData` grant |
| `AddLogScreen.kt` | Add/edit a fill-up | Quantity ⇄ price ⇄ total auto-calculate; last price pre-filled |
| `ToolsScreen.kt` | Tools grid + `ToolScreen` router | `enum ToolId`; each tool is a private composable (Trip, CNG vs Petrol, EV, Range & refuel, Mileage, Converter, SOS, Tips) |
| `GarageScreen.kt` | Vehicles / Renewals / Saved segments, edit vehicle, edit reminder | Active vehicle drives defaults across the app |
| `SettingsScreen.kt` | Settings tab, Theme Store, WebView docs | Backup/restore, alerts toggle, export, legal pages, version |
| `LicensesScreen.kt` | Settings → Open-source licences & data | OSM attribution, **Get the station database** (shares the ODbL pack via FileProvider), Fix the map, component/licence list, full texts via `WebDocScreen` |

**Adding a tool:** add an entry to `enum ToolId` (title, subtitle, icon, two gradient colours), add a branch in `ToolScreen`'s `when (id)`, write a `private fun XxxTool()`. The grid picks it up automatically.

---

## 6. Station data pipeline

```
Explore opens / user taps "Search this area"
        │
        ▼
ExploreState.search(lat, lon)
  1. OfflineStations.nearby(...)   ← instant, from assets/stations_in.dat (works offline)
     → shown immediately, source = "Offline pack"
  2. Live refresh ONLY when the user taps the refresh rail button (or the pack has nothing here):
     StationApi.fetch(ctx, ...)    ← Overpass, one server at a time, 24 h disk cache, ≥10 s gap
     → merged by OSM id over the offline results, source = "Updated from OSM"
  3. errors only shown if BOTH produced nothing
```

- **Offline pack** (`assets/stations_in.dat`): gzip, TSV. Header lines start with `#` (`#date`, `#source`). Row:
  `id  lat  lon  name  brand  fuels  inferred  hours  phone  operator  address`, where `fuels` is a string of letters `P D C E L` (Petrol, Diesel, CNG, EV, LPG).
  Loaded lazily once (behind a `Mutex`) into float arrays for fast distance filtering; rows are parsed only for hits.
- **Live API** (`StationApi`): manual refresh only. Tries `overpass-api.de`, then one fallback server, **sequentially** (never parallel), caches each ~1 km area for 24 h in `cacheDir/overpass/`, and spaces requests ≥10 s apart. The public servers allow ~10,000 queries/day for **all users of the app combined**; for real scale point `StationApi.endpoints` at a paid or self-hosted Overpass.
- **Fuel inference:** OSM rarely tags fuel types. `inferFuels()` uses explicit `fuel:*` tags first, then brand/name rules (CNG distributors → CNG; oil-company brands → Petrol/Diesel/CNG). Inferred results set `station.inferred = true` and the UI shows "likely".
- **Regenerate the pack:**

  ```bash
  python3 tools/build_station_pack.py
  ```
  (or `--input dump.json` to build from a saved Overpass export). Writes `app/src/main/assets/stations_in.dat`. Update the `#date` header line. The Search screen shows the station count from the pack (`OfflineStations.size`).

---

## 6b. OpenStreetMap compliance (read before changing data or map code)

| Obligation | Where it's handled |
|---|---|
| Attribution "© OpenStreetMap contributors" + link | Map chip (`ExploreScreen`), Settings → Open-source licences & data, store listing |
| ODbL share-alike for the bundled derived database | `stations_in.dat` header carries the ODbL notice (`#license`); `LicensesScreen` → *Get the station database* shares the file; `tools/build_station_pack.py` documents how it is made |
| Tile usage policy | `AppInfo.userAgent()` identifies the app (adds the support email once it is real), 2 download threads, 200 MB cache, no bulk prefetch. Swap `MapTiles.source` (ExploreMap.kt) to a commercial/self-hosted tile server before heavy use |
| Overpass fair use | Manual refresh, sequential fallback, 24 h cache, ≥10 s gap (see §6) |
| Third-party licences | `assets/open_source_licenses.html` (full Apache 2.0, MIT, OFL texts) + `LicensesScreen` list. Add any new library there |

## 7. Theming

- `Theme.kt` defines **8 palettes** (`mint`, `ocean`, `saffron`, `grape`, `coral`, `forest`, `graphite`, `lime`). Each `AppPalette(primary, secondary, accent)` is expanded into full Material 3 light and dark `ColorScheme`s (`lightSchemeFor`, `darkSchemeFor(amoled)`).
- `PumpKhojTheme(settings)` picks: dynamic colour (Android 12+, if enabled) → palette scheme; System/Light/Dark mode; AMOLED black. It also sets status/navigation bar icon contrast.
- `LocalBrand.current` gives the brand gradient (`gradient`, `start`, `end`, `isDark`) used by hero cards, icons, illustrations and the map pins' accent.
- **Adding a palette:** append an `AppPalette(...)` to `Palettes`. It appears in the Theme Store and onboarding automatically.
- Splash/launcher colours are static XML (`res/values/colors.xml`, `values-v31/themes.xml`).

Always use `MaterialTheme.colorScheme.*` or `LocalBrand`, never hard-coded colours (except semantic fuel/status colours defined on the enums).

---

## 8. Responsive sizing: sdp / ssp (important)

All UI sizes use **`.sdp`** (spacing, sizes, radii) and **`.ssp`** (text) from `ui/theme/Dimens.kt`, backed by Intuit's `com.intuit.sdp:sdp-android` and `com.intuit.ssp:ssp-android`.

How it works:
1. The libraries ship `values-sw300dp … values-sw1080dp` buckets where `_Nsdp = N × bucketWidth / 300`.
2. `UiScale.update()` reads `_300sdp` and `_100ssp` from the bucket Android selected for the current window and converts that into one factor relative to **`REFERENCE_DP = 390`** (the width the UI was designed and verified on, Redmi Note 8 Pro, sw392).
3. `ProvideUiScale` (inside `PumpKhojTheme`) exposes the factor through `LocalSdpScale` / `LocalSspScale` and recomputes it when `smallestScreenWidthDp` changes (fold/unfold, split-screen, resize).
4. `Typography` is scaled once with `AppTypography.scaled(factor)`, so `MaterialTheme.typography.*` is already responsive.

| Screen (smallest width) | Factor | `16.sdp` |
|---|---|---|
| 300 dp (small phone) | 0.77 | 12.3 dp |
| 360 dp | 0.92 | 14.8 dp |
| 390 dp (reference) | 1.00 | 16 dp |
| 600 dp (7" tablet) | 1.50 (cap) | 24 dp |

The factor is clamped to **0.75–1.5** so tablets do not look like a magnified phone; beyond that, layouts use `MaxContentWidth` (`600.sdp`) and a `480.sdp` bottom bar to keep content in a readable column. The user's system font size still applies on top of `.ssp` (accessibility is preserved).

**Rules for new code**
- Write `16.sdp`, `14.ssp`, never `16.dp` / `14.sp` for literal sizes in Compose.
- `.sdp`/`.ssp` are `@Composable` getters. Outside composition (e.g. inside `remember {}`, `staticCompositionLocalOf {}`, draw lambdas) read the value first in composable scope: `val h = 170.sdp; remember { mutableStateOf(h) }`.
- Inside `Canvas`/`DrawScope`, multiply by the scale you computed outside (see `Intro.kt`, which shadows `density`).
- Non-Compose code (map bitmaps in `ExploreMap.kt`) uses `UiScale.size`.
- Use `MaterialTheme.typography.*` for text whenever possible instead of raw `fontSize`.

---

## 9. Legal pages & themed HTML

`WebDocScreen` loads an HTML asset, replaces tokens with the current theme, and loads it once (reloads only if the HTML changes). JavaScript and file access are disabled; links open in the external browser.

Tokens: `{{BG}} {{SURFACE}} {{TEXT}} {{MUTED}} {{PRIMARY}} {{ON_PRIMARY}} {{ACCENT}} {{BORDER}} {{CHIP}} {{ON_CHIP}} {{SCHEME}} {{APP_NAME}} {{EMAIL}} {{VERSION}}`.

Assets: `privacy_policy.html`, `terms_conditions.html`, `open_source_licenses.html`. In-page `#anchor` links are not used because the WebView client sends every navigation to the external browser.

Before release, set `SUPPORT_EMAIL` in `data/AppInfo.kt` (currently `support@example.com`). It feeds Settings, the HTML pages (`{{EMAIL}}`) and, once it is a real address, the User-Agent sent to OSM servers.

---

## 10. Android 17 (API 37) notes

| Change | How the app handles it |
|---|---|
| Orientation/resizability locks ignored on large screens | No portrait lock, `resizeableActivity=true`, `configChanges` cover size/density/fold so Compose relayouts without recreation; sdp scaling + `MaxContentWidth` |
| Cleartext deprecation, Certificate Transparency default | `network_security_config.xml`: cleartext off, system CAs only; all endpoints are HTTPS |
| Implicit URI grants going away | CSV share sets explicit `ClipData` + `FLAG_GRANT_READ_URI_PERMISSION` |
| Background activity launch hardening | Only `PendingIntent.getActivity(..., FLAG_IMMUTABLE)` from our own notification |
| Predictive back | `enableOnBackInvokedCallback="true"`, all back handling via `BackHandler` |
| Notification permission (13+) | Requested from the Settings "Renewal alerts" toggle |
| Per-app language | `locales_config.xml` (English today; add `values-hi/` etc. and list them there) |

---

## 11. Debug / QA hooks

Only active when the APK is debuggable (`FLAG_DEBUGGABLE`), handled in `MainActivity.readDebugExtras()`:

```bash
adb shell am start -n com.vortex.pumpkhoj/.MainActivity --ez d_skip_intro true --ez d_demo true --es d_search "28.6139,77.2090"
```

| Extra | Effect |
|---|---|
| `--ez d_reset true` | wipe data + settings (back to onboarding) |
| `--ez d_skip_intro true` | mark onboarded |
| `--ez d_demo true` | seed 2 vehicles, 22 logs, 3 renewals (`DebugLaunch.seedDemo`) |
| `--ei d_tab N` | open tab N |
| `--es d_screen X` | open overlay (`theme`, `privacy`, `terms`, `licenses`, `addlog`, `vehicle`, `reminder`, `search`, `tool:RANGE` …) or `select` (open first station sheet) |
| `--es d_search "lat,lon"` | fake location + search there (no GPS/permission needed) |
| `--es d_mode DARK` / `--es d_palette grape` | theme (mode is the enum name: `SYSTEM`, `LIGHT`, `DARK`) |
| `--ef d_zoom 13.3` | initial map zoom for `d_search` (default 14) |
| `--ei d_hour 9` | fixed hour for the Explore greeting ("Good morning") |
| `--ez d_notes true` | after the first `d_search`, seed realistic past station notes (fills the wait profile) |
| `--es nav_fuel CNG` | start Explore with a fuel filter (production extra, also used by the CNG shortcut) |
| `--ez d_update true` | simulate a Play update with `FakeAppUpdateManager`: dialog → download progress → *Restart* |
| `--es d_tip_now am` / `pm` | post today's morning / evening tip immediately |
| `--ei d_tip_in 30` | schedule a real tip alarm in 30 s (same 10-min window as production) |
| `--ez d_crash true` | allow Crashlytics in this debug build and crash after 3 s; reopen the app to upload, then check the Crashlytics dashboard (first report can take ~5 min) |
| `--ez d_crash_off true` | turn the debug Crashlytics opt-in off again |

**Firebase debugging on a device:**

```bash
adb shell setprop debug.firebase.analytics.app com.vortex.pumpkhoj
```

```bash
adb shell setprop log.tag.PumpKhoj VERBOSE
```

The first makes events appear in *Firebase console → Analytics → DebugView* within seconds (undo with `.none.`). The second shows the app's own debug lines (`event …`, `FCM token: …`, `Daily tip scheduled for …`), which realme/ColorOS hides by default. Check tip alarms with `adb shell dumpsys alarm | grep TipReceiver`.

These exist because some devices (MIUI) block `adb shell input`, `pm grant`, `pm clear` and `wm density`. On other phones (e.g. realme/ColorOS) you can grant location directly:

```bash
adb shell pm grant com.vortex.pumpkhoj android.permission.ACCESS_FINE_LOCATION
```

### Devices verified so far

| Device | Android | Smallest width | sdp scale | Notes |
|---|---|---|---|---|
| Redmi Note 8 Pro (MIUI) | 10 | 392dp (sw390 bucket) | 1.00 (reference) | Full feature pass in portrait |
| realme RMX5313 (ColorOS) | 16 | 360dp (sw360 bucket) | 0.92 | Fresh install/onboarding, location off → "Turn on location" card, real location fix, OSM refresh failure toast, licences + ODbL share, card layout. 1.2.0: notification permission prompt, Analytics events, Crashlytics test crash upload (HTTP 200), FCM token + topic subscribe/unsubscribe, tip notifications + tap routing, real tip alarm firing and rescheduling, alarm re-armed after app update, fake in-app update flow (light + dark), all Settings switches |

Not yet seen on a device: Explore's landscape layout, tablets, foldables.

---

## 12. Conventions & gotchas

- **State:** UI reads `AppStore` directly; screen-local state uses `remember`/`rememberSaveable`. No ViewModels: the app is small and `AppStore` is process-wide.
- **Editable numbers:** pre-fill with `plain()`, parse with `String.dbl()`; never `num()` (it adds grouping separators / locale commas).
- **Dates:** convert around DatePicker (§4).
- **Assets:** don't name assets `*.gz` (AGP strips the extension).
- **Map:** osmdroid gets `AppInfo.userAgent()` and must be paused/detached with the lifecycle (done in `OsmMap`). The OSM tile servers have a usage policy; change `MapTiles.source` (ExploreMap.kt) to a commercial or self-hosted tile provider before large-scale launch, and keep the attribution chip.
- **Small screens:** in tight rows give flexible content `Modifier.weight(1f)` and keep buttons `maxLines = 1, softWrap = false` (the station card's **Go** button wrapped to "G/o" on a 360dp phone before this rule).
- **App icon:** the source artwork is `docs/icon/pumpkhoj_icon_source.webp` (full-bleed square, white symbol on gradient). To change it, replace that file and run `swift tools/make_icons.swift docs/icon/pumpkhoj_icon_source.webp app/src/main/res docs` on a Mac; then update the gradient colours it prints in `drawable/ic_launcher_background.xml`. The symbol must stay inside the central 66dp of the 108dp adaptive canvas (the script uses 58dp).
- **Text colour:** the app root is a `Surface`, so `Text` without an explicit colour gets `onBackground`. Text in a plain `Box`/`Column` outside it would default to black (it was invisible on the dark map).
- **Modal sheets** are separate windows: hide them while another screen is pushed (`nav.stack.isEmpty()`), as Explore does for the station sheet.
- **New libraries:** add them to `LicensesScreen.components` and `assets/open_source_licenses.html`.
- **Haptics:** use `rememberHaptic()` (respects the user setting).
- **Intents to other apps:** go through `Launch` in `Common.kt` (navigate, open, dial, share, email).
- **No ads, accounts or own servers.** Firebase (Analytics, Crashlytics, FCM) and Play in-app updates are the only things that talk to Google. Anything new that sends data off-device must be added to `privacy_policy.html` **and** the Play Data-safety form (see `BUILD_PLAN.md`).
- **`google-services.json`** is in `app/`. It identifies the Firebase project; it is not a secret, but don't publish it in a public repo without restricting the API key in Google Cloud.
