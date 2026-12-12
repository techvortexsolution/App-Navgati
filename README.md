# PumpKhoj

Free Android app for finding petrol, diesel, CNG, LPG and EV stations in India, tracking fill-ups, and remembering vehicle renewals.
No ads, no sign-in, no purchases. Vehicles, logs and notes stay on the phone; anonymous usage stats, crash reports and news pushes go through Firebase (users can switch them off).

- **Developer guide** (architecture, data flow, how to add screens/tools/themes, sizing rules): [docs/DEVELOPER_GUIDE.md](docs/DEVELOPER_GUIDE.md)
- What changed in each release: [docs/CHANGELOG.md](docs/CHANGELOG.md)
- Play Store title, descriptions and release notes (paste-ready): [docs/PLAY_STORE_LISTING.txt](docs/PLAY_STORE_LISTING.txt)
- Play Store screenshots, feature graphic (safe zone), market analysis: [docs/PLAY_SCREENSHOTS.md](docs/PLAY_SCREENSHOTS.md)
- Product & market plan + release checklist: [docs/BUILD_PLAN.md](docs/BUILD_PLAN.md) · polish pass & Android 17 notes: [docs/POLISH_PLAN.md](docs/POLISH_PLAN.md)

Map and station data © OpenStreetMap contributors (ODbL). See Settings → Open-source licences & data.

```bash
./gradlew :app:assembleDebug
```

Kotlin 2.4 · Jetpack Compose · Material 3 · osmdroid · WorkManager · Firebase (Analytics, Crashlytics, FCM) · Play In-App Updates · sdp/ssp · minSdk 24 · targetSdk 37
