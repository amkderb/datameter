# Data Meter

A data usage meter for Android: tracks mobile data and Wi-Fi separately and merged, per-app usage, a monthly cycle quota with add-on bundles, a safe daily budget, alerts at 50/80/90% and near the limit, an ongoing live notification, a home-screen widget, history charts and CSV/JSON export. Fully offline, no Google Play services.

- Package: com.ace.datameter
- Kotlin + Jetpack Compose Material3, minSdk 26, targetSdk 35
- Look: dark ink navy, emerald + gold accents, serif bold headers
- Numbers come from Android's NetworkStatsManager (Usage Access permission on this phone). A demo mode gives sample numbers for previews.
- Android 11+ does not let a normal app switch mobile data off without root, so Data Meter warns you and gives a one-tap shortcut to the phone's data settings instead.
- Builds: GitHub Actions `Build APK` publishes signed APKs to release `latest`; `Gauntlet` runs emulator UI tests.
- Version 1.5 (versionCode 6).

What is new in 1.5:
- Bundle calculator card: at your current pace it says how much you'll be over by renewal and the cheapest number of 500 MB bundles that covers it, with one tap to add them.
- Bundle warnings: a bundle sends an alert when it passes half used, when it's almost gone (under 20% left, shown as ALMOST GONE on the card) and when it's used up.
- Auto low-data at 90%: a switch in MORE that turns low-data mode on by itself when you pass 90% of your data.
- Daily budget reminder: pick a time (HH:MM) and get a notification each day with today's usage, budget and what's left today; SEND NOW tests it.
- Weekly report: a card on HISTORY with the last 7 days (mobile, wi-fi, a day, top app) and a SEND WEEKLY REPORT notification; a Sunday 18:00 notification can be switched on in MORE.
- Per-app limit suggestion: when an app with no limit passes 50% of your plan, the APPS tab suggests a limit and sets it in one tap.
- History and app detail 30 DAYS toggle next to THIS CYCLE; the LAST 6 CYCLES card gets a CYCLES VS PLAN chart with a dashed plan line.
- Carrier presets (VODAFONE 750 MB, ETISALAT 1 GB, ORANGE 750 MB, WE 1 GB) in MORE > PLAN.
- Widget shows today's remaining budget and a daily budget bar next to the cycle bar; Backup JSON now includes the reminder and auto low-data settings.
- 171 hidden eggs (23 new for the 1.5 additions), daily hint in MORE and the egg log.

What is new in 1.4:
- Renewal day accepts 1-31: days 29-31 clamp to the last day of shorter months, so a plan that renews on the 30th works all year.
- Bundle remaining detail: each bundle shows how much of it is left (usage above your plan quota eats bundles first) and the BUNDLES card shows "Bundles left: X of Y".
- History chart average line: a dashed line marks the daily average on the History and app detail charts.
- Wi-Fi pace and projection on the WI-FI tab; the BOTH tab notes how much data Wi-Fi carried without touching the plan.
- Low-data suggestion card once you pass 80% of the cycle quota (one tap turns low-data mode on).
- Quick plan presets in the quick edit dialog (250 MB, 500 MB, 750 MB, 1 GB, 2 GB, 5 GB).
- APPS tab LAST 7 DAYS card: top 5 apps by mobile + wi-fi over the last 7 days.
- Share a cycle report card image (PNG) from the CYCLE REPORT card.
- The home-screen widget follows the light theme and resizes down smaller (140 x 90 dp).
- 148 hidden eggs (12 new for the 1.4 additions), daily hint in MORE and the egg log.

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
