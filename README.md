# Data Meter

A data usage meter for Android: tracks mobile data and Wi-Fi separately and merged, per-app usage, a monthly cycle quota with add-on bundles, a safe daily budget, alerts at 50/80/90% and near the limit, an ongoing live notification, a home-screen widget, history charts and CSV/JSON export. Fully offline, no Google Play services.

- Package: com.ace.datameter
- Kotlin + Jetpack Compose Material3, minSdk 26, targetSdk 35
- Look: dark ink navy, emerald + gold accents, serif bold headers
- Numbers come from Android's NetworkStatsManager (Usage Access permission on this phone). A demo mode gives sample numbers for previews.
- Android 11+ does not let a normal app switch mobile data off without root, so Data Meter warns you and gives a one-tap shortcut to the phone's data settings instead.
- Builds: GitHub Actions `Build APK` publishes signed APKs to release `latest`; `Gauntlet` runs emulator UI tests.
- Version 1.3 (versionCode 4).

What is new in 1.3:
- Light theme: a white day palette for the whole app (MORE > DISPLAY > Light theme), dark night ink stays the default.
- System look: gold corner brackets on every card, animated usage ring and budget bar, animated hour heatmap.
- Low-data mode: a switch on MORE and on METER that keeps mobile data for messages only and shows a red LOW-DATA card with a shortcut to the phone's data settings.
- Quick edit plan: SET DATA LIMIT right on METER opens a small dialog for the monthly quota and renewal day.
- Custom bundles: add any bundle you buy (MB, cost, hours); a bundle in its last 6 hours sends a "bundle ending soon" reminder.
- App detail screen: tap any app for this cycle's mobile / wi-fi / total, a per-day chart with MOBILE / WI-FI / BOTH, last cycle's total and its own alert limit.
- History extras: THIS WEEK vs LAST WEEK compare, TODAY BY HOUR heatmap (24 bars), and a CYCLE REPORT card with a pace rank (S to D), daily average, projected total, best day and busiest app.
- CYCLES CSV export (last 12 cycles: start, end, mobile, wi-fi, total, plan) and SHARE SUMMARY.
- 136 hidden eggs scattered across taps, tabs, toggles, exports and odd hours, with a daily hint in MORE and a full egg log (found ones scratched off, the rest stay hidden).

What is new in 1.2:
- Forecast card: at your current pace, the date you'll run out (or how much you'll finish with), and the safe daily pace.
- Today vs daily budget bar on the Mobile tab, with how much of today's allowance is left.
- History daily chart switches between MOBILE, WI-FI and BOTH; last 7 days average; past cycles show total and % of the plan.
- Per-app alert limits: set an MB limit on any app, one alert per cycle when it crosses it.
- Run-out alert when the pace says you'll finish the quota before renewal.
- Quick Settings tile showing % left (opens the app on tap).
- Widget now shows today's used data and the last sync time; header shows synced time.
- APPS CSV export (name, package, mobile MB, wifi MB, total MB) and share.
- 24h bundles show the exact expiry time.

What is new in 1.1:
- Tapping the whole row of a setting toggles it, not only the small switch.
- Cleaner app names for system entries (Google Play Services, Network Stack, Android System).
- A second bundle option: + 500 MB for 24 hours only.
- Apps tab wording for the BOTH tab reads naturally.
- Gauntlet now tests demo mode through the Demo data switch and re-grants notification permission after clearing data.
