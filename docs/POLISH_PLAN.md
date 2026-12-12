# Polish pass: audit and fix script (v1.1)

One pass covering: naming, bug and UI fixes, premium visual polish, unique features, and Android 17 (API 37) readiness.

## 1. Name proposals
"Navgati" sounds almost the same as the reference brand "Nawgati". Shortlist below. None of these turned up as a Play Store fuel app in a quick search (Dec 2026). Run a proper trademark (IP India) and Play search before you lock a name.

**Decision (2026-12-09):** renamed to **PumpKhoj**. Play title `PumpKhoj: CNG & Petrol Near Me`, package `com.vortex.pumpkhoj`. Store copy is in `docs/PLAY_STORE_LISTING.txt`.

| Name | Why | Store title idea |
|---|---|---|
| **Fuelora** ★ | Coined and ownable; "fuel" + "aura". Easy to say in Hindi and English | Fuelora: CNG, Petrol & EV Finder |
| Refilo | Short and friendly; about the refill moment | Refilo: Fuel Finder & Mileage Log |
| Indhan Go | Hindi for "fuel"; local feel (generic word, weaker trademark) | Indhan Go: CNG & Petrol Pumps |
| Pumpora | Distinctive; reads like "pump" | Pumpora: Fuel Stations & Expenses |
| Tankwise | Descriptive, but "FuelWise" already exists in AU, so medium risk | Tankwise: Fuel Log & Stations |

Avoid: Nawgati look-alikes, oil-company names (IOCL/HP/BPCL), "RTO/Vahan/Govt", Tankly, FuelMate, FuelWise, FuelBook (all exist).

## 2. Market: what makes us different (and was built in this pass)
The category's pain points are forced login, ads, paywalls for backup, stale station data, online-only apps, and nagging subscriptions. Things no major competitor offers together, free:

1. **Offline station pack**: 20k stations across India, instant, no signal needed. *(v1.0)*
2. **Private station notes**: mark a station "CNG available / long queue / dry / closed / charger down" with wait time. Notes show on map pins and cards, and the app learns your usual wait by time of day. Crowd apps are stale; your own memory isn't. **(new)**
3. **Offline station search**: find any station by name, brand or area across India, with no internet. **(new)**
4. **Free backup and restore**: a full JSON backup to any folder or cloud drive through the system file picker. Competitors charge for this. **(new)**
5. **Renewal alerts**: real notifications 7 days before, 1 day before, and on the due day for PUC, insurance, CNG hydrotest and others. Works offline through WorkManager. **(new)**
6. **Eco footprint**: monthly CO₂ and g/km per vehicle, with an eco grade. **(new)**
7. **Range & refuel tool**: fuel level → remaining range, cost to fill, and a "refuel within" hint. **(new)**
8. **App shortcuts**: long-press the icon for Log fuel, Nearby CNG, or Road SOS. **(new)**
9. Theme Store, Road SOS, trip, CNG and EV calculators, CSV export. *(v1.0)*

## 3. Bug and UI audit → fixes
| # | Issue | Fix |
|---|---|---|
| 1 | Date-picker values are UTC midnight, so dates shift by a day in UTC− timezones | Convert UTC ↔ local date on every picker |
| 2 | Calculator prefill uses a locale formatter, then strips commas. In comma-decimal locales the value breaks | Plain `Locale.US` formatting for editable numbers |
| 3 | WebView reloads on every recomposition, so the scroll position resets | Load only when the themed HTML changes |
| 4 | Permission denied permanently → "Allow location" does nothing | Show "Open settings" and re-check on resume |
| 5 | Rotation or resize recreates the activity, which drops the open screen and the map | `configChanges` handled by Compose; state survives |
| 6 | Map has no OSM attribution (licence requirement) | Attribution chip on the map |
| 7 | Dense cities: overlapping pins | Zoom-aware clustering with count bubbles; tap to zoom in |
| 8 | Raw OSM tiles look busy; inverted dark map looks off | Light: soft desaturation. Dark: invert + 180° hue rotate, so water stays blue |
| 9 | List-mode top padding was hard-coded | Measured header height |
| 10 | Tablets and foldables: content stretched edge to edge | Max content width, centred; floating bar capped |
| 11 | Share sheet without `ClipData`, so the URI grant is implicit | Explicit ClipData + grant flag (required in Android 18) |
| 12 | Default fuel filter changed in Settings never reached Explore | Explore follows the setting |
| 13 | Onboarding illustration has a fixed 300 dp, so it clips in landscape | Scales with available space; richer scenes |

## 4. Premium visual layer
- **Typeface:** Plus Jakarta Sans (OFL) across the type scale, with tuned weights and tracking.
- **Onboarding:** illustrated scenes drawn in Canvas (map with route and pins, spend chart, renewal calendar, theme swatches). No stock art.
- **Map:** styled tiles, clustering, status-badged pins, attribution.
- **Explore header:** search pill and source chip ("Offline pack" / "Live").

## 5. Android 17 (API 37) readiness
- **Large screens:** the portrait lock is ignored at sw ≥ 600 dp (Android 16 rule, no opt-out at 37). The lock is removed and the layouts are responsive.
- **IME after a config change:** config changes are handled in-process, so IME state is kept.
- **Certificate Transparency** is on by default. All hosts used are public CAs with CT; a failed Overpass server falls back to one other server, sequentially.
- **Cleartext:** blocked by `network_security_config`.
- **ECH:** no change needed (HttpURLConnection sends GREASE only).
- **Background activity launch:** notification PendingIntents are `FLAG_IMMUTABLE` with no BAL mode.
- **Implicit URI grants:** explicit `FLAG_GRANT_READ_URI_PERMISSION` + ClipData.
- **Predictive back:** `enableOnBackInvokedCallback="true"`; all back handling goes through `BackHandler`.
- No reflection, no native code, and no static-final writes, so the MessageQueue and static-field changes don't apply.

## 6. Status: implemented in v1.1.0 (versionCode 2)

| Area | Done |
|---|---|
| Android 17 | Orientation lock removed + `resizeableActivity`; full `configChanges`; 600.sdp content width / 480.sdp bottom bar; `networkSecurityConfig` (no cleartext, system CAs); `localeConfig`; predictive back; explicit `ClipData` URI grant on CSV share; `FLAG_IMMUTABLE` PendingIntents; `POST_NOTIFICATIONS` runtime request |
| Bugs | DatePicker UTC↔local (AddLog, EditReminder); `Locale.US` plain prefills (Tools, Garage); WebView reloads only on HTML change; "Open settings" for permanently denied location + re-check on resume; filter follows *Default fuel*; list-mode header measured instead of 190dp |
| Visuals | Responsive sizing with Intuit sdp/ssp (see DEVELOPER_GUIDE §8); Plus Jakarta Sans variable font; styled map tiles (soft light, true dark with blue water); zoom-aware clustering; status-badged teardrop pins with cached bitmaps; OSM attribution chip; source chip (Offline / Live); search pill; Canvas onboarding scenes that scale to any screen |
| Unique features | Private station notes (status, wait, time-of-day wait profile; shown on pins and cards) · offline full-text search over 20,148 stations · Backup/Restore JSON via the system file picker · on-device renewal alerts (WorkManager, 7d/1d/due/overdue, deduped) · Eco footprint card with A+…D grade · Range & refuel tool · launcher shortcuts (Log fuel, CNG near me, Road SOS) |

QA hooks (debug builds only): `--es d_screen search|tool:RANGE|theme|privacy|terms|addlog|vehicle|reminder|select`, `--ei d_tab N`, `--es d_search "lat,lon"`, `--ez d_demo true`, `--ez d_reset true`.
Production intents: `nav_tab`, `nav_screen`, `nav_fuel` (shortcuts, notification taps).

## 7. Follow-up pass (same day, still v1.1.0)

| Area | Change |
|---|---|
| Name | Renamed **Navgati → PumpKhoj**, package `com.vortex.pumpkhoj` (too close to "Nawgati"). Store copy: `docs/PLAY_STORE_LISTING.txt` |
| Responsive | Every UI size goes through Intuit sdp/ssp (`.sdp`/`.ssp`, reference width 390dp, clamp 0.75–1.5) |
| Location (Android 12+/13+) | `LocationHelper.locate()` asks FUSED + NETWORK + GPS in parallel (GPS only with FINE), 20 s timeout, stale fallback; distinct **Location is turned off** card with *Turn on location* and auto-retry on resume |
| OpenStreetMap compliance | Overpass only on manual refresh, one server at a time, 24 h cache, ≥10 s gap; identifying User-Agent for tiles and Overpass; ODbL notice in the station pack + in-app *Get the station database*; *Open-source licences & data* screen with full licence texts |
| Layout fixes | Rail anchored above the bottom cards; landscape Explore layout (header left, cards right); horizontal safe-drawing insets; info-card buttons wrap; station card **Go** button never squeezed |
| Docs | `docs/DEVELOPER_GUIDE.md` (how everything works), `docs/CHANGELOG.md`, `README.md` |
