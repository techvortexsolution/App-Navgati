# Google Play graphics: screenshots and feature graphic

- **Phone screenshots (8):** the master copies now live in the team's **Figma** file. The PNGs were removed from the repo; regenerate them with the script in §3. Each is 1080×1920 (9:16) and a 24-bit PNG with no alpha, within Play's limits of 320–3840 px per side and a 2:1 maximum ratio. Upload them in the numbered order below.
- **Feature graphic (promo banner):** the master copy also lives in **Figma**; regenerate the PNGs into `docs/promo/` with the script in §4.

## 1. Market analysis: what goes on the screenshots

**What the research says (Dec 2026)**
- **Play keywords come from text fields only.** Google Play ranks on the title, the short description and the full description. There is no evidence that Play reads text inside screenshots. Apple's reported OCR of screenshot captions is disputed and covers the App Store only. So the captions repeat our ranking keywords to **confirm the search intent** for someone who searched that phrase. They are not there to rank by themselves. The keywords that rank already sit in the title and descriptions (`docs/PLAY_STORE_LISTING.txt`).
- **The first three screenshots do most of the work.** Most users never scroll further. Order the frames by what people search for most and by the strongest differentiator.
- **Use short, benefit-led captions** that are readable at thumbnail size, with no "best app" superlatives and no keyword stuffing. One headline (keyword highlighted) plus one sub-line per frame.

**Competitor screenshot patterns** (Nawgati, Fuel@IOC/IndianOil ONE, HP Pay, HelloBPCL, Park+, CarInfo, Statiq, Fuelio)
| Pattern | Our response |
|---|---|
| The oil-company apps lead with payments, loyalty and wallet screens | We lead with **finding fuel**, the job users came to do |
| Nawgati leads with the map, CNG queues and a login/OTP flow | We show the map first, then the **queue notes** (our private version of wait times) and say **No login** outright |
| CarInfo and Park+ bury fuel features under RC lookups, challans and ads | Renewals get their own frame, with **no ads** |
| Fuelio, Drivvo and other mileage trackers are generic global apps with no India stations | We pair **₹, km/kg and CNG** with an India station map in one app |
| Pain points in reviews: stale data, forced login, ads, no offline mode | Covered in frames 1, 4 and 8: offline pack, offline search, no ads and no login |

**Keyword targets** (Indian search intent; each one appears in the title, the descriptions and one screenshot caption)
`CNG pump near me` · `petrol pump near me` · `CNG station` · `fuel station` · `EV charging` · `fuel log` · `mileage tracker` · `CNG vs petrol` · `PUC reminder` · `insurance reminder` · `no ads` · `offline`

## 2. The eight frames

| # | File | Headline (keyword in yellow) | Sub-line | Screen shown | Why it's in this slot |
|---|---|---|---|---|---|
| 1 | `01_cng_petrol_pump_near_me.png` | **CNG & Petrol Pump** Near Me | 20,000+ stations across India · works offline | Explore map, Ahmedabad, all fuels | Matches the #1 search ("… near me") and shows the core job at once |
| 2 | `02_nearest_cng_station.png` | Find the Nearest **CNG Station** | Sorted by distance · one tap to navigate | List view, CNG filter | CNG owners are the most engaged segment in the category |
| 3 | `03_queue_wait_time_notes.png` | Know the **Queue** Before You Go | Private notes on wait time, morning to night | Station sheet with notes and wait profile | Our unique feature, answering the category's top pain (CNG queues) |
| 4 | `04_offline_fuel_station_search.png` | **Search Fuel Stations** Offline | Petrol, diesel, CNG & EV · no internet needed | Offline search "cng", 60 results | Highway and low-signal use; mentions EV |
| 5 | `05_fuel_log_mileage_tracker.png` | **Fuel Log & Mileage** Tracker | Monthly spend, km/kg and cost per km | Logs dashboard | Second-largest search intent (mileage/fuel log) |
| 6 | `06_cng_vs_petrol_calculator.png` | **CNG vs Petrol** Savings Calculator | Monthly savings and CNG kit payback | CNG vs Petrol tool | Popular query from people deciding whether to fit a CNG kit |
| 7 | `07_puc_insurance_reminder.png` | **PUC & Insurance** Reminders | Never miss a renewal, hydrotest or service | Garage → Renewals | Retention feature; PUC/insurance searches are common |
| 8 | `08_free_no_ads_no_login.png` | **No Ads. No Login.** 100% Free | 8 free themes & dark mode · fully private | Explore map in dark mode | Ends on the trust differentiator against ad-heavy, login-first rivals |

The demo data is fictional: the vehicles "City Car" and "Weekend Bike", sample fill-ups, notes and reminders. The map location is Ahmedabad, not the developer's location. Station names come from OpenStreetMap; no brand logos are used, and none of the captions names a company.

## 3. Regenerate (after UI changes)

1. Install a **debug** build on a phone (the frames were made on a 720×1600 realme), and turn on the clean status bar:
   ```bash
   adb shell settings put global sysui_demo_allowed 1
   adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0941
   adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
   adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false
   ```
2. Seed the demo state (debug-only extras, see DEVELOPER_GUIDE §11):
   ```bash
   adb shell pm clear com.vortex.pumpkhoj
   adb shell pm grant com.vortex.pumpkhoj android.permission.ACCESS_FINE_LOCATION
   adb shell am start -n com.vortex.pumpkhoj/.MainActivity --ez d_skip_intro true --ez d_demo true --ez d_notes true --es d_search "23.0225,72.5714" --ef d_zoom 13.3 --ei d_hour 9
   ```
3. Capture each screen with `adb exec-out screencap -p > raw/<name>.png`. The names are listed in `slides` in the script: `s1_map`, `s2_cng_list` (add `--es nav_fuel CNG`, then tap the list button), `s3_sheet` (open the first CNG card and swipe the sheet up), `s4_search` (`--es d_screen search`, type "cng"), `s5_logs` (`--ei d_tab 1`), `s6_cng_calc` (`--es d_screen tool:CNG`), `s7_renewals` (`--ei d_tab 3`, then Renewals), and `s8_dark_map` (`--es d_mode DARK`).
4. Compose:
   ```bash
   swift tools/make_store_screenshots.swift raw app/src/main/res/font/jakarta.ttf docs/play_screenshots
   ```
5. Turn demo mode off: `adb shell am broadcast -a com.android.systemui.demo -e command exit`.

Headlines and sub-lines live in the `slides` array in `tools/make_store_screenshots.swift`. Text in `[brackets]` is highlighted, and `\n` forces a line break. Keep headlines to two lines and sub-lines to one.

**Localisation:** when a Hindi listing is added, translate the `slides` copy and generate a second set, for example `docs/play_screenshots/hi/`.

## 4. Feature graphic (promo banner, 1024×500)

Masters are in Figma (PNG files removed from the repo). The script writes these files to `docs/promo/`:

| File | Use |
|---|---|
| `feature_graphic_1024x500.png` | **Upload this** (Play Console → Store listing → Feature graphic). 24-bit PNG, no alpha |
| `feature_graphic_background.png` | Same art without text, for restyling the copy in Figma |
| `feature_graphic_safe_zone_overlay.png` | Transparent guide to place on top in Figma. **Never upload it** |

Design: split layout. **Left (copy):** small app icon with the "PumpKhoj" name, the keyword headline "**CNG** & Petrol / Pumps Near You", the line "20,000+ stations across India, even offline" and three check pills (No ads · No login · Fuel log). **Right (hero):** a stylised vector city map (blocks, river, arterial roads; no real map tiles, so no attribution needed) with a "you are here" dot, a dotted route to a brand-gradient fuel pin, a "Short queue · 5 min" note chip and a floating station card ("City CNG Station", a made-up name, with CNG/Petrol pills and a Go button). No device frame, no company names, no "free"/"best" wording. It is rendered at 2× and downsampled for crisp edges, and it stays readable at thumbnail size.

Regenerate with `swift tools/make_feature_graphic.swift app/src/main/res/font/jakarta.ttf app/src/main/res/mipmap-xxxhdpi/ic_launcher.png docs/promo`.

### ⚠️ Play Console padding / cutoff zones: keep key content in the centre
Google shows the feature graphic in several formats (the video cover, large app collections, ads) and **crops or overlays its edges** in some of them. Its help page shows red "cutoff zones" and says to keep the brand logo, app name, main slogan and main UI out of them and to keep the focal point near the centre. **Google publishes no pixel values**, so we use a conservative safe zone:

```
1024 × 500 canvas
┌──────────────────────────────────────────┐  ← 56 px top margin
│ 112 px ┌──────────────────────────┐ 112 px│
│        │   SAFE ZONE 800 × 388    │       │  logo, app name, slogan, chips
│        │   (x 112–912, y 56–444)  │       │  must stay inside
│        └──────────────────────────┘       │
└──────────────────────────────────────────┘  ← 56 px bottom margin
```

- **Inside the safe zone:** app name, headline, sub-line, benefit pills, hero pin, note chip and station card. Anything that must be read goes here.
- **Outside it:** only background art (the right part of the map, small decorative pins, contour rings). Losing it to a crop does no harm.
- **Promo video:** if you add a YouTube promo video later, Play puts a **play button in the centre** of the graphic whenever the video doesn't autoplay. The dashed circle on the overlay marks it. In this layout the centre falls in the gap between the headline and the map, so no text is covered.
- **Test it small:** shrink the graphic to about 1 inch wide. The name and slogan should still read.

### Play's other guidance for preview graphics ("highly recommended"; affects featuring, not publishing)
- Avoid ranking, price or promo claims such as "Best", "#1", "Top", "New", **"Free"**, "Sale" or "Million downloads". The banner says "No ads · No login" instead of "free". **Screenshot 8's headline "100% Free" falls under this guidance**: in Figma, consider changing it to "No Ads. No Login." with the sub-line "Private by design", so the listing stays eligible for featured placements.
- No device frames or phone imagery in the feature graphic, no store badges, and no third-party logos or trademarks.
- Use vibrant colours rather than pure white, black or dark grey backgrounds, and extend the app icon's branding instead of copying it.
- Alt text, at most 140 characters: *"PumpKhoj: find CNG, petrol, diesel and EV pumps near you, works offline, with fuel log and no ads."*

Source: Play Console Help, "Add preview assets to showcase your app" (support.google.com/googleplay/android-developer/answer/9866151), read Dec 2026.
