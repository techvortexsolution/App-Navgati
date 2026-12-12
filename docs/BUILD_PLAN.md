# PumpKhoj: single-phase build plan

> Status: approved by the owner, implemented in one phase.
> Platform: Android (Kotlin + Jetpack Compose, Material 3), minSdk 24, target/compile 37.
> Business model: **100 % free, no sign-in, no ads, no in-app purchases.** Since 1.2.0: Firebase Analytics, Crashlytics and push with a user opt-out; no ad ID.

---

## 1. Reference analysis: Nawgati (`in.cng.ecoconnect` v6.1.4)

**How it was analysed:** I installed the app on a Redmi Note 8 Pro and opened it to the home screen. I unpacked the APKS (base + arm64 + xhdpi + en splits) and dumped the manifest. I mapped the Flutter assets, about 600 files. I read all 1,000+ English UI strings (`assets/translations/en.json`).

| Area | What the reference app does |
|---|---|
| Tech | Flutter, Google Maps, Firebase, AppsFlyer attribution, ML Kit OCR + barcode, Razorpay-style payments, Play Billing |
| Permissions | Fine, coarse and **background** location, camera, mic, notifications, NFC, AD_ID, ad-services topics |
| Auth | **Mandatory** mobile number + OTP, then name and email. Four onboarding slides on the login screen |
| Home | Full-screen Google map. A vehicle card (fuel type, filter) on top. "Fuel now" CTA. "Search for Locations" with Home/Work/Add saved places. A sponsored card (Google AI Plus) in the bottom sheet |
| Bottom bar | Profile · Map · Contribute · Fuel Logs |
| Stations | Wait time, best-nearby and best-on-the-way ranking, CNG station types (mother/daughter/online), amenities (19 types), EV connectors (14 types), reviews with tags and photos, reporting, add station (photo/video/PDF) |
| Fuel logs | Quantity, price, odometer, full/partial, seating, AC, city/highway split, receipt and video upload, monthly spend, sort and filter |
| Compliance | PUC, traffic challans, insurance and CNG hydrotest look-ups by registration number |
| Monetisation | Coins → vouchers store, subscription, wallet, ads ("ads" translation keys) |
| Languages | EN, HI, GU, MR, TA, TE, KN, SI, AR |

## 2. Market research summary (Play Store and web, Dec 2026)

Competitors reviewed: Nawgati, Fuel@IOC / IndianOil ONE, HP Pay, HelloBPCL/UFill, CarInfo, Park+, Statiq, Tata Power EZ Charge, PlugShare, GasBuddy, Fuelio, Drivvo, Simply Auto.

**Top pain points in the category**
1. Stale or wrong station data (closed stations, broken chargers, "ghost listings").
2. Forced login and OTP failures.
3. Ads covering the map, and paywalls for basics (backup, ad removal).
4. Bloated, slow, crash-prone apps; poor location detection.
5. Privacy worries (phone numbers, RC/FASTag data, heavy tracking).
6. Too many wallets and apps.
7. No usable offline mode on highways.

**Where we win (our positioning):** *"Find fuel, track every fill-up, never miss a renewal. Free forever, no login, no ads, data stays on your phone."*

## 3. Product scope (everything ships in this single phase)

### 3.1 App shell
- **App icon**: an original adaptive icon. A white location pin with a fuel-drop cut-out on a mint-to-sky gradient. Monochrome layer for Android 13 themed icons, plus legacy PNGs.
- **Splash**: Android 12+ system splash (brand colour and icon) hands off to an animated Compose splash (logo pop, wordmark, tagline) in the user's chosen theme.
- **Onboarding (4 pages, no Skip button)**: Find fuel nearby → Track every fill-up → Smart tools & reminders → Make it yours (live theme picker). Only *Next* and *Get started*. Shown once.
- **Floating pill bottom bar** with 5 tabs: **Explore · Logs · Tools · Garage · Settings**. The selected tab expands into a labelled pill.

### 3.2 Explore (home)
- OpenStreetMap map (osmdroid, no API key). Dark tiles in dark mode.
- **Offline station pack (bundled):** 20,148 petrol, diesel, CNG, LPG and EV stations across India from OpenStreetMap, 393 KB, built by `tools/build_station_pack.py`. Nearby search runs on the device, so results are instant and work with no signal.
- **Live refresh:** after the offline results show, the app races the public Overpass mirrors and merges any newer data. If every mirror fails, the offline results stay on screen silently.
- Fuel types come from OSM `fuel:*` tags, or are inferred from name and brand (e.g. IGL/MGL/Adani → CNG; oil-company sites with "CNG" → Petrol/Diesel/CNG). Inferred types show a "likely" hint.
- Fuel filter chips with counts, a "Search this area" button, locate-me, and a map/list toggle.
- A swipeable carousel of station cards. Tapping a card or marker opens a detail sheet: fuels, distance, hours, phone, operator, **Navigate** (Google Maps / any maps app), Share, Save, **Log fuel here**, and **Fix on OpenStreetMap** (community correction, no backend).
- Reminder-due banner (links to Garage).
- Works without location permission: the user can pan and search any area.

### 3.3 Logs (fuel and expense tracker)
- Add, edit and delete fill-ups: vehicle, fuel, date, quantity ⇄ price ⇄ total auto-calc, odometer, full/partial, station, note.
- Dashboard: this month's spend with change vs last month, average efficiency (km/L, km/kg, km/kWh using the full-to-full method), cost per km, total spend.
- 6-month spend bar chart and a fuel-mix bar, filtered by vehicle.
- **CSV export** through the share sheet.

### 3.4 Tools (features beyond the reference)
1. **Trip cost planner**: distance, efficiency, price, round trip, tolls, split per person.
2. **CNG vs Petrol savings**: monthly savings, yearly savings, kit payback in months.
3. **EV charging cost**: battery, from% → to%, tariff, losses, range added, comparison with petrol.
4. **Mileage calculator**: km/L, L/100 km, mpg, cost/km.
5. **Unit converter**: distance, volume, efficiency, tyre pressure.
6. **Road SOS**: one-tap dial for 112, 108, 1033 (NHAI), 101; share my live location.
7. **Eco-driving tips**, plus a "tip of the day" card.

### 3.5 Garage
- Multiple vehicles (car, bike, scooter, auto, truck) with fuel, registration, tank size and colour. One vehicle is active.
- **Renewal reminders** for PUC, insurance, service, CNG hydrotest (3-yearly), fitness and custom, with day countdowns and colour-coded urgency.
- Saved stations.

### 3.6 Settings (the Settings tab stays selected in the bottom bar)
- **Appearance**: Theme Store (8 free palettes with live previews), mode (System / Light / Dark), AMOLED black, Wallpaper colours (Android 12+).
- **Preferences**: default fuel filter, search radius (2–25 km), km/miles, currency symbol, haptics.
- **Data**: export CSV, clear all data (with confirmation).
- **Support**: rate app, share app, send feedback.
- **Legal**: **Privacy Policy** and **Terms & Conditions**. Each opens a new in-app screen that renders the HTML from `assets/` **themed to the current palette and mode**. Also open-data attribution.
- **About**: app version (read from the package), "Free · No ads · No login" badge.

### 3.7 Theme Store
Eight hand-tuned palettes: Eco Mint (default), Deep Ocean, Saffron Sunrise, Grape Night, Coral Reef, Forest Trail, Graphite, Cyber Lime. Each one generates full light and dark Material 3 schemes and a brand gradient. All are free, applied instantly, and persisted.

## 4. Architecture

```
com.vortex.pumpkhoj
├─ MainActivity.kt            edge-to-edge, hosts PumpKhojApp
├─ data/
│  ├─ Models.kt               FuelType, Vehicle, FuelLog, Reminder, Station, Settings (+JSON)
│  ├─ AppStore.kt             SharedPreferences + JSON persistence, Compose state
│  ├─ Stats.kt                mileage/spend maths
│  ├─ OfflineStations.kt      bundled India pack (assets/stations_in.dat, gzip TSV) + radius search
│  ├─ StationApi.kt           live Overpass refresh (mirror race) + parsing + fuel inference
│  └─ LocationHelper.kt       LocationManagerCompat (no Play Services)
└─ ui/
   ├─ theme/                  palettes → ColorSchemes, typography
   ├─ App.kt                  splash → onboarding → main shell, navigator, back handling
   ├─ components/             bottom bar, cards, chips, fields, charts
   └─ screens/                Splash, Onboarding, Explore(+Map,+StationSheet), Logs, AddLog,
                              Tools(+7 tools), Garage, EditVehicle, EditReminder,
                              Settings, ThemeStore, WebDoc
assets/privacy_policy.html, assets/terms_conditions.html   (themed through {{tokens}})
assets/stations_in.dat                                     (offline station pack)
tools/build_station_pack.py                                (refreshes the pack from OSM; re-run every few months)
```

- **No own backend.** All user data (vehicles, logs, notes) stays on the device in SharedPreferences.
- **Network:** OSM map tiles, Overpass station queries, Firebase (Analytics, Crashlytics, FCM) and Google Play (in-app update check).
- **Dependencies:** Compose BOM, Material 3, material-icons-extended, lifecycle-runtime-compose, osmdroid, WorkManager, Firebase BoM (analytics, crashlytics, messaging), Play app-update. No ads SDKs, no Google Maps.
- **Permissions:** INTERNET, ACCESS_NETWORK_STATE, ACCESS_FINE/COARSE_LOCATION (foreground only), POST_NOTIFICATIONS, RECEIVE_BOOT_COMPLETED (re-arm daily tips), plus WAKE_LOCK / c2dm RECEIVE / install-referrer merged in by Firebase. AD_ID and AdServices permissions are explicitly removed.

## 5. Findings during the build (9 Dec 2026)
- The reference app's onboarding slides sit on its *login* screen. Ours needs no login and has no Skip button.
- The public `overpass-api.de` was overloaded (502s, 30–40 s queues) and reported this network as banned. Two mirrors returned error pages. The mail.ru mirror's certificate isn't trusted on Android 10. **A Play Store app can't depend on live Overpass alone**, which is why the offline pack is the primary source.
- OSM coverage varies a lot: about 120 stations within 5 km of central Delhi, but only 3 within 5 km of central Rajkot. The default radius is 10 km. Users can fix gaps through "Fix on OpenStreetMap".
- **QA hooks (debug builds only):** `adb shell am start -n com.vortex.pumpkhoj/.MainActivity` with `--ez d_skip_intro true`, `--ez d_demo true` (sample data), `--ei d_tab 0..4`, `--es d_screen theme|privacy|terms|addlog|vehicle|reminder|tool:CNG|select`, `--es d_search "lat,lon"`, `--es d_mode DARK`, `--es d_palette grape`, `--ez d_reset true`. They're ignored in release builds (FLAG_DEBUGGABLE check).

## 6. Release checklist (owner)
- [x] **Name/trademark:** (resolved: renamed to PumpKhoj, `com.vortex.pumpkhoj`) "Navgati" sounds almost the same as "Nawgati". Market research flags a risk of a trademark complaint or a Play impersonation flag. Consider a distinct name, e.g. "<Name>: CNG, Petrol & EV Finder". To change it, edit one string: `app_name` in `res/values/strings.xml`.
- [ ] Set `SUPPORT_EMAIL` in `data/AppInfo.kt` (feeds Settings, all HTML pages and the OSM User-Agent).
- [ ] Host `privacy_policy.html` at a public URL (Play Console requires one).
- [x] Play listing text: final title, short/full description and release notes in `docs/PLAY_STORE_LISTING.txt` (replace `[SUPPORT EMAIL]`).
- [ ] Hindi localisation of the app and store listing.
- [ ] Data-safety form (Firebase added in 1.2.0). Declare **collected, not shared, encrypted in transit**; deletion on request by email; analytics/crash data optional (Settings switch):
  - *Location → Approximate location*: yes (Overpass refresh coordinates). Purpose: app functionality. Optional.
  - *App activity → App interactions*: yes (Firebase Analytics events). Purpose: analytics. Optional (Settings switch).
  - *App info and performance → Crash logs, Diagnostics*: yes (Crashlytics). Purpose: analytics/app functionality. Optional.
  - *Device or other IDs*: yes (Firebase app-instance ID, installation ID, FCM token). Purpose: analytics, app functionality (push).
  - Not collected: personal info, financial info, messages, photos, contacts, advertising ID. **Ads: No.**
- [ ] Firebase console: Analytics → Data retention set to the shortest option (2 months); Analytics data sharing settings all off.
- [ ] Firebase console → Crashlytics: open it once and confirm the test crash from the realme (`PumpKhoj test crash (debug QA)`) arrived; mark it closed.
- [ ] Test push: Firebase console → Messaging → *Send test message* to the token in debug logcat, then a campaign to topic `all`.
- [ ] Test in-app updates for real: Internal testing track → install 1.2.0 from Play → upload 1.2.1 → reopen the app.
- [ ] If the repo becomes public: restrict the API key from `app/google-services.json` to the Android app (package + SHA-1) in Google Cloud.
- [x] OSM attribution + ODbL: map chip and Settings → Open-source licences & data (station database shareable in-app).
- [ ] Before scaling: OSM's tile-usage policy needs permission for heavy app traffic on `tile.openstreetmap.org`, and the public Overpass servers allow ~10,000 queries/day for all users combined. Switch `MapTiles.source` (ExploreMap.kt) to a tile provider you have an agreement with (or self-host), and point `StationApi.endpoints` at a paid or self-hosted Overpass.
- [ ] Refresh the station pack before each release: `python3 tools/build_station_pack.py` (or `--input saved.json`).
- [x] `docs/play_store_icon_512.png`: new icon, full-bleed 512×512 square (Play rounds the corners itself).
- [x] 8 phone screenshots (masters in Figma; regenerate via `tools/make_store_screenshots.swift`).
- [x] Feature graphic (master in Figma; regenerate via `tools/make_feature_graphic.swift`, safe-zone notes in `docs/PLAY_SCREENSHOTS.md` §4).
- [ ] Consider replacing "100% Free" on screenshot 8 (Play advises against "Free" in preview graphics).
- [ ] Release signing config + R8 (currently disabled in `app/build.gradle.kts`).
