# Changelog

All notable changes to PumpKhoj. Versions match `versionName` / `versionCode` in `app/build.gradle.kts`.

## 1.2.0 (versionCode 3) · 9 Dec 2026

### New
- **Daily tips:** a short fuel-saving or feature tip at **9:30 am** and **6:30 pm**, a different pair for each day of the week. Tapping a tip opens the right screen (Trip planner, CNG tools, Add fill-up …). Survives reboot, app update and time-zone changes. Settings → *Daily tips* to switch off.
- **News & updates push notifications** (Firebase Cloud Messaging, topic `all`) with deep-link data keys. Settings → *News & updates* to switch off.
- **In-app updates:** when a newer version is on Google Play, a custom dialog appears on the home screen. The update downloads in the background with a progress card, then *Restart* finishes it. *Later* snoozes it for 2 days; high-priority or 30-day-old versions require the update.
- **Firebase Analytics** (screens and feature events, no personal data) and **Crashlytics** (release builds). One switch: Settings → *Share usage & crash reports*.
- Notification permission is requested once on the first home visit (Android 13+).

### Privacy
- Privacy policy rewritten for Firebase: what is sent, why, the Google links, and how to opt out. "No tracking" became "No ad tracking"; the advertising ID, ad-personalisation signals and AdServices permissions are switched off/removed.
- Licences screen lists Firebase and Play In-App Updates.

### Fixes
- A notification or shortcut that targets a tab now closes any screen that was open on top, so you land where it says.
- `nav_tab` is accepted as a string as well as a number (FCM custom data is always strings).

### Build
- Kotlin 2.2.10 → **2.4.21** (needed by Firebase BoM 35.2.0), google-services 4.6.0, Crashlytics Gradle plugin 3.0.8, Play app-update 2.1.0.

## 1.1.0 (versionCode 2) · 9 Dec 2026 · first public release candidate

### Renamed
- App renamed from **Navgati** to **PumpKhoj**; package `com.vortex.navgati` → `com.vortex.pumpkhoj` (the old name was one letter from a competitor's brand). Saved-data file and backup format renamed to match (nothing was published under the old name).

### New features
- **Private station notes:** status (available, long queue, no fuel, charger down, closed, great), wait time, and a morning/afternoon/evening/night wait profile; shown as dots on map pins and on cards.
- **Offline station search** across all 20,148 bundled stations.
- **Backup & restore** to a JSON file the user picks (system file picker, no storage permission).
- **Renewal alerts** on the device (WorkManager): 7 days, 1 day, due and overdue, de-duplicated; Settings toggle requests notification permission on Android 13+.
- **Eco footprint** card in Logs (CO₂ and A+ to D grade).
- **Range & refuel** tool.
- **New app icon:** location pin with fuel nozzle on an emerald-to-sky-blue gradient; adaptive, themed (monochrome), splash, notification and Play Store versions.
- **Launcher shortcuts:** Log fuel, CNG near me, Road SOS.
- **Open-source licences & data** screen: OSM attribution, shareable ODbL station database, Fix the map, full licence texts.

### Improvements
- Responsive sizing on every screen through Intuit **sdp/ssp** (reference width 390dp).
- Plus Jakarta Sans typeface; redrawn onboarding illustrations; styled light/dark map tiles; zoom-aware pin clustering; status-badged pins; search pill; OSM attribution chip.
- **Location on Android 12+/13+:** fused + network + GPS asked in parallel (GPS only with precise permission), 20 s timeout, sensible fallback; clear **Location is turned off** card with *Turn on location* and automatic retry when you return.
- **OpenStreetMap fair use:** live station refresh only on tap, one server at a time, 24 h cache, ≥10 s between requests; identifying User-Agent for map tiles and Overpass; 2 tile download threads, 200 MB tile cache.
- Landscape layout for Explore; side-inset handling; map buttons can no longer overlap cards; failed refresh shows a short message instead of hiding results.
- Android 17 (API 37) readiness: no orientation lock, resizeable, full config-change handling, readable max content width, network security config, locale config, predictive back, explicit `ClipData` URI grants, immutable PendingIntents.

### Fixes
- Date pickers saved the previous day in some time zones (UTC ↔ local conversion).
- Pre-filled numbers broke on locales using a decimal comma.
- Privacy/Terms pages reloaded on every recomposition.
- No way back after permanently denying location ("Open settings" now offered).
- Explore filter now follows the *Default fuel* setting.
- List mode no longer hides the first rows under the header.
- Dark mode: Explore title was drawn in black on the dark map.
- List view: first station hidden under the renewals chip (header height measured without status bar/padding); floating buttons covered the cards' Go buttons (now one centred **Map** pill).
- Selected fuel chip (e.g. CNG from the shortcut) is scrolled into view.
- A station sheet stayed on top of screens opened from a shortcut or notification.
- Search placeholder wrapped onto two lines; station card **Go** button wrapped to "G/o" on 360dp screens.

## 1.0.0 (versionCode 1) · 9 Dec 2026 · internal
- First build: splash, onboarding (no Skip), Explore map/list with offline station pack, fuel logs, tools, garage and renewals, Settings with Theme Store and themed Privacy/Terms pages.
