# Data Meter

A data usage meter for Android: tracks mobile data and Wi-Fi separately and merged, per-app usage, a monthly cycle quota with add-on bundles, a safe daily budget, alerts at 50/80/90% and near the limit, an ongoing live notification, a home-screen widget, history charts and CSV/JSON export. Fully offline, no Google Play services.

- Package: com.ace.datameter
- Kotlin + Jetpack Compose Material3, minSdk 26, targetSdk 35
- Look: dark ink navy, emerald + gold accents, serif bold headers
- Numbers come from Android's NetworkStatsManager (Usage Access permission on this phone). A demo mode gives sample numbers for previews.
- Android 11+ does not let a normal app switch mobile data off without root, so Data Meter warns you and gives a one-tap shortcut to the phone's data settings instead.
- Builds: GitHub Actions `Build APK` publishes signed APKs to release `latest`; `Gauntlet` runs emulator UI tests.
- Version 1.1 (versionCode 2).

What is new in 1.1:
- Tapping the whole row of a setting toggles it, not only the small switch.
- Cleaner app names for system entries (Google Play Services, Network Stack, Android System).
- A second bundle option: + 500 MB for 24 hours only.
- Apps tab wording for the BOTH tab reads naturally.
- Gauntlet now tests demo mode through the Demo data switch and re-grants notification permission after clearing data.
