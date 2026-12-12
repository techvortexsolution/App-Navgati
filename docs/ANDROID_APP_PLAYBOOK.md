# Android App Playbook (general, reusable)

A step-by-step script for taking **any** Android app from idea to Play Store release: name and package, design, icon, storage, notifications, Firebase, in-app updates, privacy, store listing, testing and docs.
It was distilled from a real project, but nothing here is tied to one app. Replace every `{{PLACEHOLDER}}`.

How to use it:
- **By hand:** work through the phases in order and tick the checklists.
- **With Claude:** paste the *Master prompt* (section 0) at the start of a session and attach this file. Then ask for one phase at a time ("do Phase 8").

---

## 0. Inputs sheet + master prompt

Fill this in before you start:

| Input | Example | Notes |
|---|---|---|
| `{{APP_NAME}}` | `FuelFinder` | Short, unique, easy to say. See Phase 1 |
| `{{PLAY_TITLE}}` | `FuelFinder: CNG & Petrol Pumps` | ≤ 30 characters, brand + 1–2 ranking keywords |
| `{{KEYWORDS}}` | `cng pump near me, petrol pump, fuel log` | Primary + secondary ranking keywords (Phase 13a) |
| `{{PACKAGE}}` | `com.yourcompany.fuelfinder` | **Can never change after the first upload** |
| `{{COMPANY}}` | `yourcompany` | Reverse-domain prefix you own or control |
| `{{SUPPORT_EMAIL}}` | `support@…` | Shown in Settings, privacy policy, store |
| `{{BRAND_COLORS}}` | `#02C884 → #01A4FE` | 2–3 gradient stops |
| `{{BUSINESS_MODEL}}` | free / no ads / no sign-in | Decides SDKs and the Data-safety form |
| `{{TEST_DEVICE}}` | realme RMX5313, Android 16, 360dp | Test only on the attached device unless told otherwise |
| `google-services.json` | from Firebase console | Firebase project with the **same** package name |

**Master prompt** (paste into a new Claude session):

```text
I'm building an Android app. Follow docs/ANDROID_APP_PLAYBOOK.md phase by phase.
App name: {{APP_NAME}} · Play title: {{PLAY_TITLE}} · Package: {{PACKAGE}} · Model: {{BUSINESS_MODEL}}
Ranking keywords: {{KEYWORDS}} (they must appear in the title, short + full description and every screenshot caption)
Brand colours: {{BRAND_COLORS}} · Support email: {{SUPPORT_EMAIL}}
Stack: Kotlin + Jetpack Compose + Material 3, minSdk 24, target the latest SDK.
Test only on the attached device ({{TEST_DEVICE}}) over adb; the screen sleeps quickly,
so keep it awake (wake + key event every ~8 min) during long test runs.
After each phase: build, install, screenshot the result, fix what looks wrong,
then update README / DEVELOPER_GUIDE / CHANGELOG. Keep my privacy policy truthful.
Start with Phase 1.
```

---

## Phase 1. App name and package name

- [ ] **Search for name conflicts** before writing code: Play Store search, Google, trademark registry (India: ipindia.gov.in; global: WIPO Global Brand Database). Also check names that are **one letter apart or sound alike**: a sound-alike of a competitor risks a trademark complaint or a Play "impersonation" rejection.
- [ ] Pick a name that is unique, short (1–2 words), pronounceable in your target languages, and has a free `.com`/social handle if you care.
- [ ] **Play title** (≤ 30 chars): `Brand: Keyword & Keyword`, using the primary ranking keywords from Phase 13a (do that research now if the name depends on it). Don't use "Free", "#1", "Best" or emoji in the title.
- [ ] **Package name** `com.{{COMPANY}}.{{appname}}`: lowercase, no hyphens. It is permanent on Play and must match the Firebase app.
- [ ] Set `namespace` = `applicationId` = `{{PACKAGE}}` in `app/build.gradle.kts`, and keep the source folder in sync (`app/src/main/java/com/{{COMPANY}}/{{appname}}`).
- [ ] The display name lives in **one** place: `res/values/strings.xml → app_name`. Never hard-code it elsewhere; read it with `getString(R.string.app_name)`.
- [ ] **Renaming before release:** move the source folder, change `namespace`/`applicationId`, update every `package` / `import` line (`grep -rl old.package | xargs sed -i '' 's/old\.package/new.package/g'`), update the manifest, Firebase app, prefs/backup file names, docs. Do it **before** the first upload; afterwards it is a new app.

---

## Phase 2. Project setup (build hygiene)

- [ ] Version catalog `gradle/libs.versions.toml` for every dependency and plugin.
- [ ] `compileSdk` / `targetSdk` = latest stable; `minSdk 24` covers ~99% of devices.
- [ ] `versionCode` (integer, +1 for **every** upload) and `versionName` (`1.0.0`, semantic).
- [ ] **Kotlin version must be ≥ the metadata version of your libraries.** Symptom: *"Module was compiled with an incompatible version of Kotlin. The binary version of its metadata is X, expected Y"* → raise `kotlin` in the catalog to ≥ X.
- [ ] Check latest versions from the source instead of guessing:
  ```bash
  curl -s https://dl.google.com/android/maven2/com/google/firebase/firebase-bom/maven-metadata.xml | grep -o '<version>[^<]*' | tail -5
  ```
- [ ] Manifest/platform readiness for new Android versions:
  - `enableEdgeToEdge()` and handle insets (`WindowInsets.navigationBars`, `safeDrawing`).
  - `android:enableOnBackInvokedCallback="true"` (predictive back).
  - No orientation lock, `resizeableActivity` on, handle config changes, cap content width on tablets (`widthIn(max = …)`).
  - `networkSecurityConfig` (no cleartext), `localeConfig`.
  - All `PendingIntent`s `FLAG_IMMUTABLE`; explicit `ClipData` + URI grants when sharing files.
- [ ] Release build: signing config + R8 (`isMinifyEnabled = true`) with keep rules for reflection-based libraries. Test the **release** build before uploading.

---

## Phase 3. App design (UI system)

**Foundation**
- [ ] Material 3 + a `Theme.kt` with: several colour palettes, light/dark/system mode, optional AMOLED black, optional dynamic colour (Android 12+).
- [ ] A brand gradient object (`Brand(start, end)`) exposed through a `CompositionLocal` for heroes, buttons and dialogs.
- [ ] One typeface (e.g. a Google Font) bundled in `res/font`, wired into `Typography`.
- [ ] **Root of the app is a `Surface(color = background)`**, not a plain `Box`, so every `Text` gets `onBackground` by default (otherwise text turns black on dark backgrounds).

**Responsive sizing**
- [ ] Use a scale unit (e.g. Intuit **sdp/ssp** bridged to Compose as `.sdp` / `.ssp`, reference width ~390dp) so 360dp phones and tablets both look right.
- [ ] Small-screen rules: flexible content gets `Modifier.weight(1f)`; buttons get `maxLines = 1, softWrap = false` (otherwise "Go" wraps to "G/o").

**Navigation**
- [ ] Bottom bar with 4–5 tabs + a simple screen stack (`nav.push(Screen.X)`, `nav.pop()`), or Navigation-Compose.
- [ ] `BackHandler`: pop stack → go to the home tab → exit.
- [ ] Provide the bottom-bar height + nav-bar inset as a `CompositionLocal` (`LocalBottomInset`). **Anything floating (snackbars, cards) must add it**, or it hides behind the system nav bar.
- [ ] Modal bottom sheets are separate windows: hide them while another screen is pushed on top.

**Compose gotchas we hit**
- [ ] `onSizeChanged` must come **before** `padding` in a modifier chain if you want the outer size.
- [ ] Horizontal chip rows: scroll the selected chip into view (`onPlaced` + `animateScrollTo`); `bringIntoViewRequester` before layout does nothing.
- [ ] Empty states, loading states, and error states for every list/screen.
- [ ] Haptics through one helper that respects a user setting.

**Standard screens for most apps**
- [ ] Splash (system splash API) → onboarding (3–4 slides, only first launch) → home.
- [ ] Settings: appearance, preferences, notifications, privacy/diagnostics switch, your data (backup/restore/export/clear), about (rate, share, contact, privacy policy, terms, licences, version).
- [ ] Licences screen (every third-party library and data source, with its licence).

---

## Phase 4. App icon and brand assets

- [ ] **Icon prompt template** (for an image AI):
  ```text
  Professional Android app icon for "{{APP_NAME}}", a {{ONE-LINE PURPOSE}} app.
  Single bold white symbol: {{SYMBOL, e.g. location pin with fuel nozzle}}, centred,
  on a smooth {{BRAND_COLORS}} diagonal gradient. Flat, modern, minimal, no text,
  no letters, no border, no shadow clutter, full-bleed square 1024×1024,
  symbol inside the central 60% so it survives circle/squircle masks.
  ```
- [ ] From one full-bleed square source, generate:
  - **Adaptive icon** (108dp canvas): background = gradient drawable, foreground = symbol inside the central **66dp** safe zone (use ~58dp to be safe).
  - **Monochrome** layer (themed icons, Android 13+).
  - Legacy `ic_launcher` / `ic_launcher_round` (mdpi→xxxhdpi).
  - Splash icon (same foreground).
  - **Notification small icon**: white silhouette on transparent, per density (`drawable-*dpi/ic_stat_{{appname}}.png`). A coloured icon shows as a white blob.
  - **Play Store icon** 512×512 PNG (32-bit, no transparency needed).
- [ ] Delete old vector `ic_launcher_foreground.xml` if you switch to PNGs (resource name clash).
- [ ] Script it (Swift/Python/ImageMagick) so a new source image regenerates everything in one command.

---

## Phase 5. Data and storage (privacy-first)

- [ ] Local storage: Room for large/relational data; SharedPreferences + JSON (or DataStore) for small apps. One store object as the single source of truth, observable by Compose.
- [ ] **Adding a field:** default value in the data class, write it in `toJson()`, read with `opt*()` + default in `from()` so old data and old backups still load.
- [ ] Backup & restore through the **system file picker (SAF)**: no storage permission needed.
- [ ] Export (CSV) via share sheet; "Clear all data" in Settings.
- [ ] Small generic helpers you'll reuse: `flag(key)/setFlag(key)` (one-time things like "permission asked") and `number(key)/setNumber(key)` (timestamps like "update snoozed at").
- [ ] Dates: Material `DatePicker` works in **UTC midnight**; convert to/from local time or you save the previous day in some time zones.
- [ ] Numbers in editable fields: use a locale-independent formatter (no grouping separators).

---

## Phase 6. Notifications (shared plumbing)

- [ ] **Channels** created at startup, one per purpose (e.g. `reminders`, `tips`, `news`), with user-readable names and descriptions in `strings.xml`.
- [ ] **One `post()` helper**: checks permission, builds an explicit intent to `MainActivity` with `SINGLE_TOP | CLEAR_TOP`, puts a **string map** of deep-link extras, immutable `PendingIntent`, small icon `ic_stat_…`, brand colour, `BigTextStyle`, `autoCancel`.
- [ ] **Deep-link extras contract** (same keys for local notifications, FCM data and shortcuts):

  | Key | Value | Effect |
  |---|---|---|
  | `nav_tab` | `"0"`…`"4"` | switch tab |
  | `nav_screen` | `"settings"`, `"tool:X"` … | push a screen |
  | `source` | `"push"`, `"tip_3_am"` | analytics only |

- [ ] **Read `nav_tab` as Int *or* String.** FCM data extras are always strings; `getIntExtra` silently returns the default:
  ```kotlin
  @Suppress("DEPRECATION")
  val tab = intent.extras?.get("nav_tab")?.toString()?.toIntOrNull()
  ```
- [ ] Activity is `singleTop`; route `onNewIntent` the same way. When a target arrives, **clear pushed screens first**, then switch tab / push screen.
- [ ] **POST_NOTIFICATIONS (Android 13+):** ask **once** on the first home visit (after onboarding, ~1 s delay), remember it with `flag("notif_asked")`; ask again only from a notification switch in Settings.

---

## Phase 7. Local scheduled notifications (e.g. daily tips at fixed times)

Example spec: *"weekly repeating, a different message each day at 9:30 am and 6:30 pm"*.

- [ ] Content: `Map<DAY_OF_WEEK, Pair<morningTip, eveningTip>>` (14 tips), each with title, text and a deep-link target.
- [ ] **Schedule only the next slot**, then reschedule from the receiver (no repeating alarms; they drift and die on reboot):
  ```kotlin
  am.setWindow(AlarmManager.RTC_WAKEUP, nextSlotMillis, 10 * 60_000L, pendingIntent)
  ```
  - `setWindow` with a 10-minute window is the minimum on Android 12+ and needs **no** exact-alarm permission. Don't request `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` for tips: Play restricts them to alarm/calendar apps.
  - Skip a tip that arrives more than ~2 h late (phone was off).
  - Use distinct notification ids per slot (e.g. 9001 am, 9002 pm).
- [ ] Receivers in the manifest:
  - `TipReceiver` (exported=false): post tip → schedule next.
  - `RescheduleReceiver` (exported=true) for `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED` + `RECEIVE_BOOT_COMPLETED` permission.
  - Also reschedule on every app launch (idempotent).
- [ ] Settings switch "Daily tips (9:30 am & 6:30 pm)": on = schedule (ask permission first), off = cancel.
- [ ] Periodic background checks (e.g. "renewal due in 7 days") → **WorkManager** unique periodic work with `KEEP`; de-duplicate by (item, due date, stage).
- [ ] Test:
  ```bash
  adb shell dumpsys alarm | grep TipReceiver
  ```
  The pending section is at the top; matches further down are alarm history. Installing a new APK and force-stopping the app **clears its alarms** (the package-replaced receiver re-arms them).

---

## Phase 8. Firebase (Analytics, Crashlytics, Cloud Messaging)

**Setup**
- [ ] Firebase console → add Android app with **exactly** `{{PACKAGE}}` → download `google-services.json` → put it in `app/`.
- [ ] Catalog: `firebase-bom`, `firebase-analytics`, `firebase-crashlytics`, `firebase-messaging` (no `-ktx` modules in recent BoMs); plugins `com.google.gms.google-services` and `com.google.firebase.crashlytics` (root `apply false`, app applies both).
- [ ] Build once; fix the Kotlin version if needed (Phase 2).

**Privacy defaults (manifest)**
```xml
<uses-permission android:name="com.google.android.gms.permission.AD_ID" tools:node="remove"/>
<uses-permission android:name="android.permission.ACCESS_ADSERVICES_AD_ID" tools:node="remove"/>
<uses-permission android:name="android.permission.ACCESS_ADSERVICES_ATTRIBUTION" tools:node="remove"/>
<uses-permission android:name="android.permission.ACCESS_ADSERVICES_TOPICS" tools:node="remove"/>
<meta-data android:name="google_analytics_adid_collection_enabled" android:value="false"/>
<meta-data android:name="google_analytics_default_allow_ad_personalization_signals" android:value="false"/>
<meta-data android:name="firebase_crashlytics_collection_enabled" android:value="${crashlyticsEnabled}"/>
```
(Skip the AD_ID removal only if the app really shows ads.) Verify in the **merged** manifest: `app/build/intermediates/merged_manifests/*/AndroidManifest.xml`.

**Analytics + Crashlytics (one `Telemetry` object)**
- [ ] `init(ctx)`, `apply(enabled)`, `screen(name)`, `event(name, vararg pairs)`, `record(throwable)`.
- [ ] **One user switch**: Settings → "Share usage & crash reports" (default on) → `setAnalyticsCollectionEnabled(on)` + `isCrashlyticsCollectionEnabled = on`.
- [ ] **Crashlytics off in debug**: `manifestPlaceholders["crashlyticsEnabled"] = "false"` in `debug {}`, `"true"` in `release {}`.
- [ ] Debug test crash hook that **persists** its opt-in (the report uploads on the *next* launch; an in-memory flag gets reset before upload).
- [ ] Log `screen_view` from the navigation layer (tab + top screen names), plus events for the features that matter (saved, opened, shared, navigated, theme applied, notification opened, update prompt shown/accepted).
- [ ] **No personal data in events**: no search text, coordinates, names, notes, IDs, amounts. Cap strings at 100 chars.

**Cloud Messaging (push)**
- [ ] `class PushService : FirebaseMessagingService` (manifest: `exported=false`, `com.google.firebase.MESSAGING_EVENT`):
  - `onNewToken` → re-sync topic; `onMessageReceived` → title/body from `notification` or `data`, pass deep-link keys, post on the `news` channel.
- [ ] Default channel, icon and colour meta-data (used when the app is in the background and the system shows the push):
  ```xml
  <meta-data android:name="com.google.firebase.messaging.default_notification_channel_id" android:value="news"/>
  <meta-data android:name="com.google.firebase.messaging.default_notification_icon" android:resource="@drawable/ic_stat_{{appname}}"/>
  <meta-data android:name="com.google.firebase.messaging.default_notification_color" android:resource="@color/brand"/>
  ```
- [ ] Topic `all` subscribed while Settings → "News & updates" is on; unsubscribe when off.
- [ ] Log the FCM token in **debug only** for console test sends.

**Testing commands**
```bash
adb shell setprop debug.firebase.analytics.app {{PACKAGE}}
```
```bash
adb shell setprop log.tag.FA VERBOSE
```
```bash
adb shell setprop log.tag.{{LOG_TAG}} VERBOSE
```
- Analytics → Firebase console → DebugView (events within seconds).
- Crashlytics → trigger the debug crash, reopen app, look for `CctTransportBackend: Status Code: 200` and an empty `files/.crashlytics.v3/*/priority-reports` (`adb shell run-as {{PACKAGE}} ls …`); dashboard shows it in ~5 min.
- Push → Firebase console → Messaging → "Send test message" to the token, then a campaign to topic `all` with custom data `nav_tab` / `nav_screen`.
- Some OEM ROMs (realme/ColorOS, MIUI) hide `Log.d` by default: the third `setprop` above fixes it.

---

## Phase 9. In-app updates (custom dialog when a new build is on Play)

- [ ] Dependency: `com.google.android.play:app-update` + `app-update-ktx`.
- [ ] On every `ON_RESUME`: `appUpdateManager.requestAppUpdateInfo()`.
- [ ] If `UPDATE_AVAILABLE` → show **your own Compose dialog** on the home screen only (not over other screens):
  - Gradient hero + icon, title "A new version is ready", 1–2 lines of benefit, perks row, **Update now** (primary) and **Later**.
  - **Later** snoozes that `availableVersionCode` for ~2 days (`setNumber("update_snooze_<code>", now)`).
  - **Required update** (no Later, not dismissible) when `updatePriority() >= 4` or `clientVersionStalenessDays() >= 30`. Priority is set only via the Play Developer API (`inAppUpdatePriority`), not the Console UI.
- [ ] **Update now** → `FLEXIBLE` (background download) unless required/not allowed → `IMMEDIATE`. Launch with `rememberLauncherForActivityResult(StartIntentSenderForResult())`.
- [ ] `InstallStateUpdatedListener`: show a progress card above the bottom bar → when `DOWNLOADED`, a "Update ready · Restart" card → `completeUpdate()`. On resume, if already `DOWNLOADED`, show the restart card; if `DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS`, resume the immediate flow.
- [ ] Debug hook that swaps in **`FakeAppUpdateManager`** (ships in the same library) to simulate: available → accept → download progress → downloaded → install.
- [ ] Real test (only works for Play installs): upload build N to **Internal testing** → install from Play → upload N+1 → reopen the app (clear the Play Store cache if it doesn't show).

---

## Phase 10. Debug / QA hooks

Read extras in `MainActivity` **only when `FLAG_DEBUGGABLE`**. They make every state reachable with one adb command (and work on phones that block `adb input`):

| Extra | Purpose |
|---|---|
| `d_reset`, `d_skip_intro`, `d_demo` | wipe / skip onboarding / seed realistic demo data |
| `d_tab N`, `d_screen X` | open any tab/screen |
| `d_mode DARK`, `d_palette X` | theme |
| `d_search "lat,lon"`, `d_zoom`, `d_hour` | fake location / map zoom / time of day (for screenshots) |
| `d_update` | fake Play update flow |
| `d_tip_now am`, `d_tip_in 30` | post a scheduled notification now / in 30 s |
| `d_crash`, `d_crash_off` | Crashlytics test crash on/off |

```bash
adb shell am start -n {{PACKAGE}}/.MainActivity --ez d_skip_intro true --ez d_demo true
```

---

## Phase 11. Testing on the device

- [ ] Test on the attached real device only (unless asked otherwise). Install with `adb install -r`, grant permissions with `adb shell pm grant`, reset with `adb shell pm clear`.
- [ ] **Keep the screen awake** during long runs (some devices sleep after a short timeout):
  ```bash
  while true; do adb shell input keyevent KEYCODE_WAKEUP; adb shell input keyevent KEYCODE_SHIFT_LEFT; sleep 480; done
  ```
- [ ] Screenshots after each step: `adb exec-out screencap -p > shot.png`, and read them critically (overlaps, cut text, dark mode, 360dp width).
- [ ] Pitfalls we hit:
  - A system permission dialog sits on top of your activity; `am force-stop` then kills the app underneath it and later launches look "broken".
  - `am start` right after `force-stop` can hit the dying process; wait or launch twice.
  - Tap coordinates from a scaled screenshot must be scaled back to device pixels.
  - Installing a new APK wipes notifications and alarms (re-armed by the package-replaced receiver).
- [ ] Per feature checklist: fresh install + onboarding, permissions allow/deny, location off/on, offline, light/dark, every Settings switch actually takes effect, every notification opens the right screen, release build compiles and the merged manifest has only the permissions you expect.

---

## Phase 12. Privacy, legal and the Data-safety form

- [ ] In-app HTML pages (themed, placeholders like `{{APP_NAME}}`, `{{EMAIL}}`, `{{VERSION}}` filled at runtime): **Privacy policy**, **Terms**, **Open-source licences**. Host the privacy policy at a public URL too (Play requires one).
- [ ] The policy must list **every** off-device data flow: each SDK (what, why, link to its policy), what stays on the phone, how to opt out, retention, children, user rights (DPDP Act 2023 / GDPR), contact.
- [ ] **Keep claims truthful**: adding Firebase means "no tracking / no analytics / all data stays on your phone" must change everywhere: policy, Settings subtitles, store listing, code comments.
- [ ] Play **Data-safety** form for a Firebase app without ads (typical):
  - App activity → App interactions (Analytics), App info & performance → Crash logs + Diagnostics (Crashlytics), Device or other IDs (app-instance ID, installation ID, FCM token). Plus location only if you send it anywhere.
  - Collected, **not shared**, encrypted in transit, optional (opt-out switch), deletion on request by email. Ads: **No**.
- [ ] Firebase console: Analytics data retention → shortest; data-sharing settings → off.
- [ ] Licence check: read the `<license>` in each library's POM rather than guessing (e.g. Crashlytics/FCM Apache 2.0, Analytics "Android SDK License", Play app-update "Play Core SDK Terms").
- [ ] `google-services.json` isn't a secret, but restrict its API key (package + SHA-1) before making the repo public.

---

## Phase 13. Play Store listing and graphics (with ranking keywords)

**Rule: the app name, short description, full description and every screenshot caption must carry ranking keywords.** Do the keyword research first; everything else in this phase is built from that list.

### 13a. Keyword research (before writing any text)
- [ ] **Market analysis**: top 5–10 competitors' titles, short descriptions, screenshot styles, ratings, and complaints in 1–2★ reviews (your feature hooks).
- [ ] Collect candidate keywords from: Play search autocomplete (type your core word, note every suggestion), competitor titles and short descriptions, review wording (how users describe the problem), and local-language/Hinglish variants (e.g. "petrol pump", "cng pump near me").
- [ ] Build a **keyword sheet** with 3 tiers:

  | Tier | Count | Example | Where it must appear |
  |---|---|---|---|
  | Primary | 1–2 | `cng pump near me`, `petrol pump` | App name/title, short description, first line of full description, screenshot 1 caption |
  | Secondary | 4–6 | `fuel log`, `mileage calculator`, `ev charging station` | Short description (1 more), full description headings, screenshot 2–6 captions |
  | Long-tail | 8–15 | `cng savings calculator`, `puc reminder`, `trip fuel cost` | Full description body, remaining captions, release notes |

- [ ] Prefer keywords with real search volume **and** that your app truly delivers. Don't target competitor brand names (policy violation).

### 13b. Where each keyword goes
- [ ] **App name / Play title (≤ 30 chars)**: `Brand: Primary Keyword & Secondary`, e.g. `PumpKhoj: CNG & Petrol Pumps`. This is the strongest ranking signal. Keep the launcher name (`app_name`) short; the long keyword title is only on Play.
- [ ] **Short description (≤ 80 chars)**: primary + 1–2 secondary keywords in a natural benefit sentence, e.g. "Find CNG, petrol & EV pumps near you. Track mileage & renewals."
- [ ] **Full description (≤ 4000 chars)**:
  - Primary keyword in the **first sentence**; the first 2–3 lines show above "More" and weigh the most.
  - One section per feature, headed by a secondary keyword (e.g. `⛽ CNG PUMP FINDER`, `📊 FUEL LOG & MILEAGE TRACKER`).
  - Repeat the primary keyword ~3–5 times and each secondary 2–3 times across 4000 chars, naturally. **No keyword lists or stuffing**: Play penalises it and it can get the listing rejected.
  - End with a trust/privacy line and a support contact.
- [ ] **Screenshot captions**: every one of the 8 screenshots gets a 3–6 word caption at the top built around one keyword from the sheet ("Find CNG Pumps Near You", "Track Fuel Mileage", "PUC & Insurance Reminders"). Captions mainly drive **conversion** (Play doesn't officially rank on image text), and higher install conversion improves ranking, so they still carry keywords.
- [ ] **Release notes, developer name, in-app strings for App Actions/shortcuts**: reuse keywords where natural.
- [ ] **Localised listings** (e.g. Hindi): translate the keywords people actually search in that language, not a word-for-word translation.
- [ ] Note the character count next to each field in `docs/PLAY_STORE_LISTING.txt`, plus a short table of "keyword → title / short / full / screenshot #" so coverage is visible at a glance.

### 13c. Text and graphics
- [ ] Text (`docs/PLAY_STORE_LISTING.txt`): title ≤ 30, short description ≤ 80, full description ≤ 4000, release notes ≤ 500, all written from the keyword sheet (13b).
- [ ] **Screenshots**: 8 at 1080×1920 (9:16). Each = one feature + its keyword caption (13b). Use the real app with demo data via debug hooks; frame them in a device mockup if you like. Order: primary-keyword feature first → differentiators → trust/privacy.
- [ ] **Feature graphic** 1024×500: keep text/logo inside the central **safe zone (~800×388**, i.e. ≥ 112 px left/right, ≥ 56 px top/bottom) because Play crops and overlays buttons. Split layout (headline left, product visual right) reads best; render at 2× and downscale for crisp edges.
- [ ] Avoid in store graphics: "Free", "#1", "Best", rankings, prices, calls to action like "Download now", third-party logos you don't own.
- [ ] 512×512 icon (Phase 4).

---

## Phase 14. Release

- [ ] Bump `versionCode` (+1) and `versionName`; update CHANGELOG and release notes.
- [ ] Signing key (Play App Signing), R8 on, release build tested on the device; Crashlytics mapping upload works with R8.
- [ ] Internal testing → closed testing (new personal accounts need 12+ testers for 14 days before production) → production with staged rollout.
- [ ] Fill: content rating, target audience, Data safety, ads declaration, app access, privacy policy URL, contact email.
- [ ] After release: watch Crashlytics + Android vitals; use in-app update priority for critical fixes.

---

## Phase 15. Docs every project keeps

| File | Contents |
|---|---|
| `README.md` | one paragraph, build command, links to the docs below |
| `docs/DEVELOPER_GUIDE.md` | at-a-glance table, project layout, startup sequence, navigation + deep-link extras, data layer, notifications/tips/push/updates, theming, sizing, debug hooks, devices verified, conventions & gotchas |
| `docs/CHANGELOG.md` | per version: New / Improvements / Privacy / Fixes / Build |
| `docs/BUILD_PLAN.md` | product & market plan, findings, release checklist (with Data-safety answers) |
| `docs/PLAY_STORE_LISTING.txt` | paste-ready title, descriptions, release notes (with char counts) |
| `docs/PLAY_SCREENSHOTS.md` | screenshot plan, captions, feature-graphic safe zone, how to regenerate |

Update them at the end of every phase, not only at release.

---

## Quick order of work (TL;DR)

1. Name + package (check conflicts; plan the keyword title) → 2. Project setup → 3. Design system + screens → 4. Icon set → 5. Storage + backup → 6. Notification plumbing → 7. Scheduled local notifications → 8. Firebase (Analytics, Crashlytics, FCM) with opt-out → 9. In-app updates → 10. Debug hooks → 11. Device testing → 12. Privacy policy + Data safety → 13. Keyword research → title, descriptions and screenshot captions built from it → 14. Release → 15. Docs (continuously).
