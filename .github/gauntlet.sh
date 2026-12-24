#!/usr/bin/env bash
set -uo pipefail

OUT=gauntlet
APK=gauntlet-apk/datameter.apk
PKG=com.ace.datameter

adb() { timeout "${ADB_TIMEOUT:-45}" adb "$@"; }

mkdir -p "$OUT"
ADB_TIMEOUT=90 adb wait-for-device
adb shell input keyevent 82 || true
adb shell settings put global hide_error_dialogs 1 || true
adb shell wm size 1080x2340 > "$OUT/wmsize.txt" 2>&1 || true
sleep 2
ADB_TIMEOUT=300 adb install -r "$APK" > "$OUT/install.txt" 2>&1 || { cat "$OUT/install.txt"; exit 1; }
adb shell pm clear "$PKG" > "$OUT/clear.txt" 2>&1 || true
# Usage Access and notifications granted up front for the emulator, like a user who tapped Allow
adb shell appops set "$PKG" android:get_usage_stats allow > "$OUT/usageappops.txt" 2>&1 || true
adb shell appops set "$PKG" GET_USAGE_STATS allow >> "$OUT/usageappops.txt" 2>&1 || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS > "$OUT/notifperm.txt" 2>&1 || true
adb logcat -c || true
sleep 3

SIZE=$(adb shell wm size | tr -d '\r' | grep -o '[0-9]*x[0-9]*' | tail -1)
W=${SIZE%x*}
H=${SIZE#*x}
echo "screen ${W}x${H}" > "$OUT/screen.txt"
: > "$OUT/checks.txt"
: > "$OUT/taps.txt"

check() {
  local name="$1" needle="$2" file="$3"
  if grep -qF -- "$needle" "$file" 2>/dev/null; then
    echo "$name: YES" >> "$OUT/checks.txt"
  else
    echo "$name: NO" >> "$OUT/checks.txt"
  fi
}

check_any() {
  local name="$1" needle="$2"; shift 2
  if grep -qF -- "$needle" "$@" 2>/dev/null; then
    echo "$name: YES" >> "$OUT/checks.txt"
  else
    echo "$name: NO" >> "$OUT/checks.txt"
  fi
}

launch() {
  adb shell am force-stop "$PKG" || true
  sleep 1
  adb shell am start -W -n "$PKG/.MainActivity" "$@" > "$OUT/last_start.txt" 2>&1 || true
}

shot() {
  sleep "$2"
  adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null || true
  if [ ! -s "$OUT/$1.png" ]; then
    sleep 2
    adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null || true
  fi
  echo "shot $1"
}

dump_ui() {
  rm -f "$OUT/$1.xml"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  for _i in 1 2 3; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb pull /sdcard/ui.xml "$OUT/$1.xml" >/dev/null 2>&1 || true
    if [ -s "$OUT/$1.xml" ]; then return 0; fi
    sleep 2
  done
}

kb_shown() {
  if adb shell dumpsys input_method 2>/dev/null | tr -d '\r' | grep -q 'mInputShown=true'; then echo yes; else echo no; fi
}

kb_off() {
  if [ "$(kb_shown)" = "yes" ]; then
    adb shell input keyevent 4 || true
    sleep 1
    echo "keyboard closed with BACK" >> "$OUT/taps.txt"
  fi
}

scroll_down() {
  adb shell input swipe $((W / 2)) $((H * 78 / 100)) $((W / 2)) $((H * 38 / 100)) 320 || true
  sleep 2
}

scroll_top() {
  for _i in 1 2 3; do
    adb shell input swipe $((W / 2)) $((H * 35 / 100)) $((W / 2)) $((H * 86 / 100)) 250 || true
  done
  sleep 2
}

prefs_dump() {
  adb shell run-as "$PKG" cat shared_prefs/datameter.xml 2>/dev/null | tr -d '\r' > "$OUT/prefs.xml" || true
  if [ ! -s "$OUT/prefs.xml" ]; then
    adb shell "run-as $PKG cat /data/data/$PKG/shared_prefs/datameter.xml" 2>/dev/null | tr -d '\r' > "$OUT/prefs.xml" || true
  fi
}

prefs_checks() {
  python3 - "$OUT/prefs.xml" > "$OUT/prefs_checks.txt" <<'PY2'
import sys, re, html, json
try:
    raw = open(sys.argv[1]).read()
except Exception:
    raw = ''
m = re.search(r'<string name="state">(.*?)</string>', raw, re.S)
state = {}
if m:
    try:
        state = json.loads(html.unescape(m.group(1)))
    except Exception:
        state = {}
print('ST_LIGHT=' + str(state.get('lightTheme')))
print('ST_LOW=' + str(state.get('lowData')))
print('ST_DEMO=' + str(state.get('demo')))
print('ST_EGGS=' + str(len(state.get('eggs') or {})))
print('ST_QUOTA=' + str(state.get('quotaMb')))
print('ST_RENEW=' + str(state.get('renewDay')))
print('ST_BUNDLES=' + str(len(state.get('bundles') or [])))
print('ST_LIMITS=' + str(len(state.get('appLimits') or {})))
print('ST_AUTO=' + str(state.get('autoLowData')))
print('ST_DAILY=' + str(state.get('dailyReminder')))
print('ST_TIME=' + str(state.get('dailyTime')))
print('ST_WEEKLY=' + str(state.get('weeklyReport')))
PY2
}

st_val() {
  grep -F "$1=" "$OUT/prefs_checks.txt" 2>/dev/null | head -1 | cut -d= -f2 | tr -d '\r'
}

tap_text() {
  local want="$1"
  local mode="${2:-exact}"
  dump_ui last
  local coords
  coords=$(python3 - "$OUT/last.xml" "$want" "$mode" "$H" "$W" <<'PY'
import sys, re, xml.etree.ElementTree as ET
path, want, mode, H, W = sys.argv[1], sys.argv[2], sys.argv[3], int(sys.argv[4]), int(sys.argv[5])
try:
    root = ET.parse(path).getroot()
except Exception:
    print(''); sys.exit(0)
parent = {c: p for p in root.iter() for c in p}

def own_bounds(n):
    m = re.match(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]', n.get('bounds') or '')
    if not m:
        return None
    x1, y1, x2, y2 = (int(m.group(i)) for i in (1, 2, 3, 4))
    if x2 > x1 and y2 > y1:
        return (x1, y1, x2, y2)
    return None

def bounds(n):
    cur = n
    for _ in range(6):
        if cur is None:
            return None
        b = own_bounds(cur)
        if b is not None:
            return b
        cur = parent.get(cur)
    return None

best_exact = None
best_any = None
for n in root.iter('node'):
    txt = (n.get('text') or '').strip()
    desc = (n.get('content-desc') or '').strip()
    b = bounds(n)
    if b is None:
        continue
    x1, y1, x2, y2 = b
    cx, cy = (x1 + x2) // 2, (y1 + y2) // 2
    if not (10 <= cx < W - 10 and 10 <= cy < H - 10):
        continue
    area = (x2 - x1) * (y2 - y1)
    for cand in (txt, desc):
        if not cand:
            continue
        if cand == want:
            if best_exact is None or area > best_exact[0]:
                best_exact = (area, cx, cy)
        if mode != 'exact' and want.lower() in cand.lower():
            if best_any is None or area > best_any[0]:
                best_any = (area, cx, cy)
best = best_exact if best_exact is not None else (best_any if mode != 'exact' else None)
if best is not None:
    print(f"{best[1]} {best[2]}")
PY
)
  coords=$(echo "$coords" | tr -d '\r' | tail -1)
  if [ -n "$coords" ]; then
    adb shell input tap $coords
    sleep 1
    echo "tapped [$want] at $coords" | tee -a "$OUT/taps.txt"
    return 0
  else
    echo "NOT FOUND: [$want]" | tee -a "$OUT/taps.txt"
    return 1
  fi
}

tap_scroll() {
  local want="$1" tries="${2:-4}"
  for _j in $(seq 1 "$tries"); do
    if tap_text "$want" exact; then return 0; fi
    scroll_down
  done
  return 1
}

# ---------- 1. home (usage access granted by appops) ----------
launch
sleep 4
shot 01-home 1
dump_ui 01-home
check "home title" "DATA METER" "$OUT/01-home.xml"
check "home cycle" "days left" "$OUT/01-home.xml"
check "tab mobile" "MOBILE" "$OUT/01-home.xml"
check "tab wifi" "WI-FI" "$OUT/01-home.xml"
check "tab both" "BOTH" "$OUT/01-home.xml"
check "home left stat" "LEFT" "$OUT/01-home.xml"
check "home today stat" "TODAY" "$OUT/01-home.xml"
check "home per day stat" "PER DAY" "$OUT/01-home.xml"
# 1.3: the home grew (quick edit + low-data row, forecast, bundles), so scroll through it
scroll_down
sleep 1
dump_ui 01-home-b
scroll_down
sleep 1
dump_ui 01-home-c
scroll_down
sleep 1
dump_ui 01-home-d
scroll_down
sleep 1
dump_ui 01-home-e
HOME1X="$OUT/01-home.xml $OUT/01-home-b.xml $OUT/01-home-c.xml $OUT/01-home-d.xml $OUT/01-home-e.xml"
check_any "home bundles title" "BUNDLES" $HOME1X
check_any "home add bundle button" "+ 500 MB bundle (15 EGP)" $HOME1X
check_any "home bundle calculator" "BUNDLE CALCULATOR" $HOME1X
check_any "home bundle calculator best" "covers it with" $HOME1X
check_any "home top apps title" "TOP APPS" $HOME1X
check_any "home quick edit button" "SET DATA LIMIT" $HOME1X
check_any "home lowdata button" "LOW-DATA: OFF" $HOME1X
scroll_top
check "home synced" "synced" "$OUT/01-home.xml"
check "home today budget" "TODAY vs DAILY BUDGET" "$OUT/01-home.xml"
check "home forecast" "FORECAST · AT THIS PACE" "$OUT/01-home.xml"

# ---------- 2. demo mode through the Demo data switch ----------
tap_text "MORE" exact || true
sleep 3
dump_ui 02-more
check "more plan" "PLAN" "$OUT/02-more.xml"
check "more quota label" "MONTHLY QUOTA (MB)" "$OUT/02-more.xml"
check "more renew label" "RENEWS ON DAY (1-31)" "$OUT/02-more.xml"
check "more save plan" "SAVE PLAN" "$OUT/02-more.xml"
check "more demo toggle" "Demo data" "$OUT/02-more.xml"
scroll_down
sleep 1
if ! tap_text "Demo data" exact; then
  scroll_top
  tap_scroll "Demo data" 4 || true
fi
sleep 3
dump_ui 02-more-demo-on
# 1.5: auto low-data at 90% switch
tap_scroll "Auto low-data at 90%" 4 || true
sleep 2
dump_ui 02-more-auto-on
prefs_dump
prefs_checks
if [ "$(st_val ST_AUTO)" = "True" ]; then echo "auto lowdata persisted: YES" >> "$OUT/checks.txt"; else echo "auto lowdata persisted: NO" >> "$OUT/checks.txt"; fi
tap_text "METER" exact || true
sleep 4
scroll_top
shot 03-home-demo 1
dump_ui 03-home-demo
check "demo banner" "DEMO DATA · sample numbers" "$OUT/03-home-demo.xml"
scroll_down
sleep 1
dump_ui 03-home-demo-b
scroll_down
sleep 1
dump_ui 03-home-demo-c
scroll_down
sleep 1
dump_ui 03-home-demo-d
scroll_down
sleep 1
dump_ui 03-home-demo-e
DEMOX="$OUT/03-home-demo.xml $OUT/03-home-demo-b.xml $OUT/03-home-demo-c.xml $OUT/03-home-demo-d.xml $OUT/03-home-demo-e.xml"
check_any "demo top apps" "TOP APPS" $DEMOX
check_any "demo youtube row" "YouTube" $DEMOX
check_any "demo bundles title" "BUNDLES" $DEMOX
check_any "demo custom bundle button" "ADD CUSTOM BUNDLE" $DEMOX
scroll_top
check "demo left stat" "LEFT" "$OUT/03-home-demo.xml"
check "demo per day stat" "PER DAY" "$OUT/03-home-demo.xml"
check "demo forecast" "FORECAST · AT THIS PACE" "$OUT/03-home-demo.xml"
check "demo today budget" "TODAY vs DAILY BUDGET" "$OUT/03-home-demo.xml"

# ---------- 2b. quick edit plan from METER ----------
tap_scroll "SET DATA LIMIT" 4 || true
sleep 2
dump_ui 03b-quickedit
check_any "quick edit dialog" "QUICK EDIT PLAN" "$OUT/03b-quickedit.xml"
check_any "quick edit quota field" "MONTHLY QUOTA (MB)" "$OUT/03b-quickedit.xml"
check_any "quick edit renew field" "RENEWS ON DAY (1-31)" "$OUT/03b-quickedit.xml"
tap_text "SAVE" exact || true
sleep 3
scroll_top
dump_ui 03c-quickedit-saved
check "quick edit closed" "DATA METER" "$OUT/03c-quickedit-saved.xml"
# 1.4: quota presets in the quick edit dialog + low-data suggestion above 80% (set 250 MB, see the card, restore 750 MB)
tap_scroll "SET DATA LIMIT" 4 || true
sleep 2
dump_ui 03d-preset-dialog
check_any "quick preset 250" "250 MB" "$OUT/03d-preset-dialog.xml"
check_any "quick preset 1 GB" "1 GB" "$OUT/03d-preset-dialog.xml"
tap_text "250 MB" exact || true
sleep 1
tap_text "SAVE" exact || true
sleep 3
scroll_top
dump_ui 03d-lowdata-top
scroll_down
sleep 1
dump_ui 03d-lowdata-b
scroll_down
sleep 1
dump_ui 03d-lowdata-c
check_any "lowdata suggestion card" "LOW-DATA SUGGESTED" "$OUT/03d-lowdata-top.xml" "$OUT/03d-lowdata-b.xml" "$OUT/03d-lowdata-c.xml"
check_any "lowdata suggest button" "TURN ON LOW-DATA" "$OUT/03d-lowdata-top.xml" "$OUT/03d-lowdata-b.xml" "$OUT/03d-lowdata-c.xml"
shot 03-lowdata-suggest-shot 1
# 1.5: per-app limit suggestion at 250 MB plan
tap_text "APPS" exact || true
sleep 3
dump_ui 03e-apps-suggest
scroll_down
sleep 1
dump_ui 03e-apps-suggest-b
check_any "limit suggested card" "LIMIT SUGGESTED" "$OUT/03e-apps-suggest.xml" "$OUT/03e-apps-suggest-b.xml"
check_any "limit suggested button" "SET LIMIT ·" "$OUT/03e-apps-suggest.xml" "$OUT/03e-apps-suggest-b.xml"
tap_text "METER" exact || true
sleep 2
scroll_top
sleep 1
tap_scroll "SET DATA LIMIT" 4 || true
sleep 2
tap_text "750 MB" exact || true
sleep 1
tap_text "SAVE" exact || true
sleep 3
scroll_top
# 1.5: auto low-data at 90% turns on by itself at 250 MB
tap_text "MORE" exact || true
sleep 3
scroll_top
tap_scroll "Auto low-data at 90%" 4 || true
sleep 2
dump_ui 03f-auto-on
prefs_dump
prefs_checks
if [ "$(st_val ST_AUTO)" = "True" ]; then echo "auto lowdata persisted: YES" >> "$OUT/checks.txt"; else echo "auto lowdata persisted: NO" >> "$OUT/checks.txt"; fi
tap_text "METER" exact || true
sleep 3
scroll_top
tap_scroll "SET DATA LIMIT" 4 || true
sleep 2
tap_text "250 MB" exact || true
sleep 1
tap_text "SAVE" exact || true
sleep 4
scroll_top
dump_ui 03f-auto-top
scroll_down
sleep 1
dump_ui 03f-auto-b
scroll_down
sleep 1
dump_ui 03f-auto-c
check_any "auto lowdata card" "LOW-DATA MODE ON" "$OUT/03f-auto-top.xml" "$OUT/03f-auto-b.xml" "$OUT/03f-auto-c.xml"
prefs_dump
prefs_checks
if [ "$(st_val ST_LOW)" = "True" ]; then echo "auto lowdata fired: YES" >> "$OUT/checks.txt"; else echo "auto lowdata fired: NO" >> "$OUT/checks.txt"; fi
adb shell dumpsys notification --noredact 2>/dev/null | grep -F "Data Meter: low-data mode on" > "$OUT/autolow-notif.txt" || true
if [ -s "$OUT/autolow-notif.txt" ]; then echo "auto lowdata notified: YES" >> "$OUT/checks.txt"; else echo "auto lowdata notified: NO" >> "$OUT/checks.txt"; fi
shot 03-auto-lowdata-shot 1
scroll_top
sleep 1
tap_scroll "TURN OFF" 4 || true
sleep 3
prefs_dump
prefs_checks
if [ "$(st_val ST_LOW)" = "False" ]; then echo "auto lowdata off persisted: YES" >> "$OUT/checks.txt"; else echo "auto lowdata off persisted: NO" >> "$OUT/checks.txt"; fi
scroll_top
sleep 1
tap_scroll "SET DATA LIMIT" 4 || true
sleep 2
tap_text "750 MB" exact || true
sleep 1
tap_text "SAVE" exact || true
sleep 3
scroll_top

# ---------- 3. add a bundle ----------
tap_scroll "+ 500 MB bundle (15 EGP)" 5 || true
sleep 3
dump_ui 04-bundle
scroll_down
sleep 1
dump_ui 04-bundle-b
check_any "bundle row added" "500 MB · 15 EGP" "$OUT/04-bundle.xml" "$OUT/04-bundle-b.xml" "$OUT/03-home-demo-c.xml"
check_any "bundle 24h button" "+ 500 MB · 24h only (15 EGP)" "$OUT/04-bundle.xml" "$OUT/04-bundle-b.xml"
check_any "bundle remove button" "REMOVE" "$OUT/04-bundle.xml" "$OUT/04-bundle-b.xml"
check_any "bundle left line 500" "Bundles left: 500 MB of 500 MB" "$OUT/04-bundle.xml" "$OUT/04-bundle-b.xml"
check_any "bundle left per bundle" "500 MB left" "$OUT/04-bundle.xml" "$OUT/04-bundle-b.xml"
shot 04-bundle-shot 1
# 1.3: custom bundle dialog
tap_scroll "ADD CUSTOM BUNDLE" 3 || true
sleep 2
dump_ui 04c-custom-dialog
check_any "custom bundle dialog" "CUSTOM BUNDLE" "$OUT/04c-custom-dialog.xml"
check_any "custom bundle size field" "SIZE (MB)" "$OUT/04c-custom-dialog.xml"
check_any "custom bundle cost field" "COST (EGP)" "$OUT/04c-custom-dialog.xml"
check_any "custom bundle hours field" "LASTS (HOURS, 0 = CYCLE)" "$OUT/04c-custom-dialog.xml"
tap_text "ADD" exact || true
sleep 4
dump_ui 04d-custom-added
scroll_down
sleep 1
dump_ui 04d-custom-added-b
scroll_down
sleep 1
dump_ui 04d-custom-added-c
BUNX="$OUT/04-bundle.xml $OUT/04-bundle-b.xml $OUT/04d-custom-added.xml $OUT/04d-custom-added-b.xml $OUT/04d-custom-added-c.xml"
check_any "custom bundle added total" "1000 MB bundles" "$OUT/04d-custom-added.xml" "$OUT/04d-custom-added-b.xml" "$OUT/04d-custom-added-c.xml"
check_any "bundle left line total" "Bundles left: 1000 MB of 1000 MB" "$OUT/04d-custom-added.xml" "$OUT/04d-custom-added-b.xml" "$OUT/04d-custom-added-c.xml"
check_any "bundle calculator card" "BUNDLE CALCULATOR" $BUNX
check_any "bundle calculator best line" "covers it with" $BUNX
shot 04-custom-shot 1
# 1.3: the 6 hour custom bundle is in its last 6 hours, so the ending-soon alert fires
adb shell dumpsys notification --noredact 2>/dev/null | grep -F "Data Meter: bundle ending soon" > "$OUT/bundlenotif.txt" || true
if [ -s "$OUT/bundlenotif.txt" ]; then echo "bundle ending soon alert fired: YES" >> "$OUT/checks.txt"; else echo "bundle ending soon alert fired: NO" >> "$OUT/checks.txt"; fi
scroll_top

# ---------- 4. WI-FI tab ----------
tap_text "WI-FI" exact || true
sleep 2
dump_ui 05-wifi
check "wifi heading" "WI-FI THIS CYCLE" "$OUT/05-wifi.xml"
check "wifi note" "doesn't count toward" "$OUT/05-wifi.xml"
check "wifi pace stat" "WI-FI PACE" "$OUT/05-wifi.xml"
check "wifi projected stat" "PROJECTED" "$OUT/05-wifi.xml"
shot 05-wifi-shot 1

# ---------- 5. BOTH tab ----------
tap_text "BOTH" exact || true
sleep 2
dump_ui 06-both
check "both heading" "COMBINED THIS CYCLE" "$OUT/06-both.xml"
check "both mobile stat" "MOBILE" "$OUT/06-both.xml"
check "both wifi stat" "WI-FI" "$OUT/06-both.xml"
check "both wifi free line" "none of it touched" "$OUT/06-both.xml"
shot 06-both-shot 1

# ---------- 6. APPS ----------
tap_text "APPS" exact || true
sleep 3
dump_ui 07-apps
check "apps title" "APPS" "$OUT/07-apps.xml"
check "apps biggest" "BIGGEST: YOUTUBE" "$OUT/07-apps.xml"
check "apps youtube" "YouTube" "$OUT/07-apps.xml"
check "apps chrome" "Chrome" "$OUT/07-apps.xml"
check "apps alert button" "SET ALERT LIMIT" "$OUT/07-apps.xml"
shot 07-apps-shot 1
# 1.2: per-app alert limit dialog
# 1.3: app detail screen (tap an app row)
tap_text "YouTube" exact || true
sleep 4
dump_ui 07b-appdetail
check_any "app detail title" "APP DETAIL" "$OUT/07b-appdetail.xml"
check_any "app detail cycle" "THIS CYCLE" "$OUT/07b-appdetail.xml"
check_any "app detail last cycle" "LAST CYCLE" "$OUT/07b-appdetail.xml"
scroll_down
sleep 1
dump_ui 07b-appdetail-b
check_any "app detail daily chart" "THIS CYCLE · DAILY MOBILE MB" "$OUT/07b-appdetail.xml" "$OUT/07b-appdetail-b.xml"
check_any "app detail chart chips" "BOTH" "$OUT/07b-appdetail.xml" "$OUT/07b-appdetail-b.xml"
check_any "app detail alert limit" "ALERT LIMIT" "$OUT/07b-appdetail.xml" "$OUT/07b-appdetail-b.xml"
check_any "app detail avg line" "Dashed line" "$OUT/07b-appdetail.xml" "$OUT/07b-appdetail-b.xml"
shot 07-appdetail-shot 1
# 1.5: app detail last 30 days
tap_text "30 DAYS" exact || true
sleep 6
dump_ui 07b2-appdetail-30
scroll_down
sleep 1
dump_ui 07b2-appdetail-30-b
check_any "app detail 30 days title" "LAST 30 DAYS · DAILY MOBILE MB" "$OUT/07b2-appdetail-30.xml" "$OUT/07b2-appdetail-30-b.xml"
check_any "app detail 30 days avg" "Dashed line" "$OUT/07b2-appdetail-30.xml" "$OUT/07b2-appdetail-30-b.xml"
scroll_top
sleep 1
tap_text "← BACK" exact || true
sleep 2
tap_text "SET ALERT LIMIT" exact || true
sleep 2
dump_ui 07-apps-limit-dialog
check "limit dialog title" "ALERT FOR YOUTUBE" "$OUT/07-apps-limit-dialog.xml"
check "limit dialog field" "LIMIT (MB)" "$OUT/07-apps-limit-dialog.xml"
tap_text "SET" exact || true
sleep 3
dump_ui 07-apps-limit-set
check_any "app limit set row" "EDIT LIMIT · 100 MB" "$OUT/07-apps-limit-set.xml" "$OUT/07-apps.xml"
check_any "app limit shown in row" "alert at 100 MB" "$OUT/07-apps-limit-set.xml" "$OUT/07-apps.xml"
shot 07-apps-limit-shot 1
# 1.5: the app limit notification is checked later from the final notification dump (timing race fix)
# 1.4: LAST 7 DAYS card at the bottom of APPS
scroll_top
sleep 1
scroll_down
sleep 1
dump_ui 07c-week-apps-1
scroll_down
sleep 1
dump_ui 07c-week-apps-2
scroll_down
sleep 1
dump_ui 07c-week-apps-3
check_any "apps last 7 days card" "LAST 7 DAYS" "$OUT/07c-week-apps-1.xml" "$OUT/07c-week-apps-2.xml" "$OUT/07c-week-apps-3.xml"
check_any "apps last 7 days note" "Top 5 apps over the last 7 days" "$OUT/07c-week-apps-1.xml" "$OUT/07c-week-apps-2.xml" "$OUT/07c-week-apps-3.xml"

# ---------- 7. HISTORY ----------
tap_text "HISTORY" exact || true
sleep 4
dump_ui 08-history
check "history title" "HISTORY" "$OUT/08-history.xml"
check "history daily" "THIS CYCLE · DAILY MOBILE MB" "$OUT/08-history.xml"
check "history seven day" "Last 7 days" "$OUT/08-history.xml"
check_any "history avg line note" "Dashed line" "$OUT/08-history.xml" "$OUT/08-history-wifi.xml"
shot 08-history-shot 1
# 1.2: daily chart network toggle
tap_text "WI-FI" exact || true
sleep 2
dump_ui 08-history-wifi
check "history wifi chart" "THIS CYCLE · DAILY WI-FI MB" "$OUT/08-history-wifi.xml"
shot 08-history-wifi-shot 1
tap_text "MOBILE" exact || true
sleep 1
# 1.5: history 30 day view toggle
tap_text "30 DAYS" exact || true
sleep 2
dump_ui 08-history-30
check_any "history 30 days chart" "LAST 30 DAYS · DAILY MOBILE MB" "$OUT/08-history-30.xml"
shot 08-history-30-shot 1
tap_text "THIS CYCLE" exact || true
sleep 2
# 1.3: week compare, today by hour heatmap and cycle report sit below the daily chart
scroll_down
sleep 1
dump_ui 08-history-b
scroll_down
sleep 1
dump_ui 08-history-c
scroll_down
sleep 1
dump_ui 08-history-d
scroll_down
sleep 1
dump_ui 08-history-e
scroll_down
sleep 1
dump_ui 08-history-f
scroll_down
sleep 1
dump_ui 08-history-g
HISTX="$OUT/08-history.xml $OUT/08-history-b.xml $OUT/08-history-c.xml $OUT/08-history-d.xml $OUT/08-history-e.xml $OUT/08-history-f.xml $OUT/08-history-g.xml"
check_any "history quota compare" "of 750 MB plan" $HISTX
check_any "history week compare" "THIS WEEK vs LAST WEEK" $HISTX
check_any "history weekly report" "WEEKLY REPORT" $HISTX
check_any "history weekly send button" "SEND WEEKLY REPORT" $HISTX
check_any "history hour heat" "TODAY BY HOUR" $HISTX
check_any "history hour heat 24h" "23:00" $HISTX
check_any "history cycle report" "CYCLE REPORT" $HISTX
check_any "history rank" "vs the safe pace" $HISTX
check_any "history best day" "BEST DAY" $HISTX
check_any "history busiest app" "BUSIEST APP" $HISTX
check_any "history six" "LAST 6 CYCLES" "$OUT/08-history-b.xml" "$OUT/08-history-c.xml" "$OUT/08-history-d.xml" "$OUT/08-history-e.xml" "$OUT/08-history-f.xml" "$OUT/08-history-g.xml"
check_any "history cycles chart" "CYCLES VS PLAN" $HISTX
check_any "history report card button" "SHARE REPORT CARD" $HISTX
shot 08-history-report-shot 1
# 1.4: share the report card PNG, dismiss the share sheet, check the file was written
scroll_top
sleep 1
tap_scroll "SHARE REPORT CARD" 8 || true
sleep 2
adb shell input keyevent 4 || true
sleep 1
adb shell ls /sdcard/Android/data/$PKG/files/exports 2>/dev/null | tr -d '\r' > "$OUT/report_ls.txt" || true
if [ ! -s "$OUT/report_ls.txt" ]; then adb shell run-as $PKG ls files/exports 2>/dev/null | tr -d '\r' > "$OUT/report_ls.txt" || true; fi
if grep -qi "datameter-report" "$OUT/report_ls.txt"; then echo "report card png written: YES" >> "$OUT/checks.txt"; else echo "report card png written: NO" >> "$OUT/checks.txt"; fi
# 1.5: send the weekly report notification from the History card
scroll_top
sleep 1
tap_scroll "SEND WEEKLY REPORT" 8 || true
sleep 2
adb shell dumpsys notification --noredact 2>/dev/null | grep -F "Data Meter: weekly report" > "$OUT/weeklynotif.txt" || true
if [ -s "$OUT/weeklynotif.txt" ]; then echo "weekly report notified: YES" >> "$OUT/checks.txt"; else echo "weekly report notified: NO" >> "$OUT/checks.txt"; fi

# ---------- 7b. 1.5: low quota shows the bundle almost-gone warning ----------
tap_text "METER" exact || true
sleep 3
scroll_top
sleep 1
tap_scroll "SET DATA LIMIT" 4 || true
sleep 2
tap_text "750" exact || true
sleep 1
adb shell input keyevent 123 || true
sleep 1
adb shell input keyevent 67 || true
adb shell input keyevent 67 || true
adb shell input keyevent 67 || true
adb shell input text "1" || true
sleep 1
kb_off
tap_text "SAVE" exact || true
sleep 4
scroll_top
sleep 1
dump_ui 07d-low-top
scroll_down
sleep 1
dump_ui 07d-low-b
scroll_down
sleep 1
dump_ui 07d-low-c
check_any "bundle almost gone label" "ALMOST GONE" "$OUT/07d-low-top.xml" "$OUT/07d-low-b.xml" "$OUT/07d-low-c.xml"
adb shell dumpsys notification --noredact 2>/dev/null | grep -F "Data Meter: bundle almost gone" > "$OUT/bundlewarn-notif.txt" || true
if [ -s "$OUT/bundlewarn-notif.txt" ]; then echo "bundle warning notified: YES" >> "$OUT/checks.txt"; else echo "bundle warning notified: NO" >> "$OUT/checks.txt"; fi
shot 07d-bundle-warn-shot 1
scroll_top
sleep 1
tap_scroll "SET DATA LIMIT" 4 || true
sleep 2
tap_text "750 MB" exact || true
sleep 1
tap_text "SAVE" exact || true
sleep 3
scroll_top

# ---------- 8. MORE / settings ----------
tap_text "MORE" exact || true
sleep 3
scroll_top
dump_ui 09-more
check_any "more plan saved banner" "Plan saved: 750 MB on day 10" "$OUT/09-more.xml"
# 1.5: carrier preset
tap_scroll "VODAFONE 750 MB" 4 || true
sleep 2
scroll_top
sleep 1
dump_ui 09a-preset
check_any "carrier preset banner" "Preset saved: Vodafone 750 MB" "$OUT/09a-preset.xml" "$OUT/09-more.xml"
scroll_top
sleep 1
dump_ui 09-more2
check_any "more live toggle" "Live notification" "$OUT/09-more.xml" "$OUT/09-more2.xml" "$OUT/09-more-b.xml"
check_any "more lowdata toggle" "Low-data mode" "$OUT/09-more2.xml" "$OUT/09-more-b.xml"
check_any "more auto lowdata switch" "Auto low-data at 90%" "$OUT/09-more2.xml" "$OUT/09-more-b.xml"
check_any "more daily reminder switch" "Daily budget reminder" "$OUT/09-more2.xml" "$OUT/09-more-b.xml"
check_any "more weekly report switch" "Weekly report" "$OUT/09-more2.xml" "$OUT/09-more-b.xml"
check_any "more carrier presets" "CARRIER PRESETS" "$OUT/09-more.xml" "$OUT/09-more2.xml"
check_any "more preset vodafone" "VODAFONE 750 MB" "$OUT/09-more.xml" "$OUT/09-more2.xml" "$OUT/09a-preset.xml"
scroll_down
dump_ui 09-more-b
scroll_down
dump_ui 09-more-c
scroll_down
dump_ui 09-more-d
scroll_down
dump_ui 09-more-e
scroll_down
dump_ui 09-more-f
scroll_down
dump_ui 09-more-g
scroll_down
dump_ui 09-more-h
MOREX="$OUT/09-more.xml $OUT/09-more2.xml $OUT/09a-preset.xml $OUT/09-more-b.xml $OUT/09-more-c.xml $OUT/09-more-d.xml $OUT/09-more-e.xml $OUT/09-more-f.xml $OUT/09-more-g.xml $OUT/09-more-h.xml"
check_any "more permissions" "PERMISSIONS" $MOREX
check_any "more export" "EXPORT CSV" $MOREX
check_any "more ask pally" "ASK PALLY ABOUT MY DATA" $MOREX
check_any "more tips button" "WHAT USES DATA" $MOREX
check_any "more about version" "DATA METER v1.5" $MOREX
check_any "more apps csv" "APPS CSV" $MOREX
check_any "more tile tip" "Quick Settings" $MOREX
check_any "more display light" "Light theme" $MOREX
check_any "more cycles csv" "CYCLES CSV" $MOREX
check_any "more share summary" "SHARE SUMMARY" $MOREX
check_any "more egg hunt" "EGG HUNT" $MOREX
check_any "more egg log button" "EGG LOG" $MOREX

# 1.3: light theme toggle + persisted (from the top of MORE, not the bottom)
scroll_top
sleep 1
tap_scroll "Light theme" 4 || true
sleep 2
dump_ui 09g-light-on
prefs_dump
prefs_checks
if [ "$(st_val ST_LIGHT)" = "True" ]; then echo "light theme persisted: YES" >> "$OUT/checks.txt"; else echo "light theme persisted: NO" >> "$OUT/checks.txt"; fi
adb shell run-as "$PKG" cat shared_prefs/datameter_snap.xml 2>/dev/null | tr -d '\r' | grep -F 'name="light" value="true"' > "$OUT/snap_light.txt" || true
if [ -s "$OUT/snap_light.txt" ]; then echo "widget light variant synced: YES" >> "$OUT/checks.txt"; else echo "widget light variant synced: NO" >> "$OUT/checks.txt"; fi
shot 09-light-shot 1
scroll_top
sleep 1
tap_scroll "Light theme" 4 || true
sleep 2
prefs_dump
prefs_checks
if [ "$(st_val ST_LIGHT)" = "False" ]; then echo "light theme off persisted: YES" >> "$OUT/checks.txt"; else echo "light theme off persisted: NO" >> "$OUT/checks.txt"; fi

# 1.5: daily budget reminder switch, SEND NOW notification, weekly report switch
scroll_top
sleep 1
tap_scroll "Daily budget reminder" 4 || true
sleep 2
dump_ui 09i-daily-on
tap_scroll "SEND NOW" 3 || true
sleep 2
adb shell dumpsys notification --noredact 2>/dev/null | grep -F "Data Meter: daily budget" > "$OUT/dailybudget-notif.txt" || true
if [ -s "$OUT/dailybudget-notif.txt" ]; then echo "daily budget reminder notified: YES" >> "$OUT/checks.txt"; else echo "daily budget reminder notified: NO" >> "$OUT/checks.txt"; fi
scroll_top
sleep 1
tap_scroll "Weekly report" 4 || true
sleep 2
prefs_dump
prefs_checks
if [ "$(st_val ST_DAILY)" = "True" ]; then echo "daily reminder persisted: YES" >> "$OUT/checks.txt"; else echo "daily reminder persisted: NO" >> "$OUT/checks.txt"; fi
if [ "$(st_val ST_WEEKLY)" = "True" ]; then echo "weekly report persisted: YES" >> "$OUT/checks.txt"; else echo "weekly report persisted: NO" >> "$OUT/checks.txt"; fi
if [ "$(st_val ST_TIME)" = "08:00" ]; then echo "daily reminder time saved: YES" >> "$OUT/checks.txt"; else echo "daily reminder time saved: NO" >> "$OUT/checks.txt"; fi
adb shell dumpsys alarm 2>/dev/null | grep -F "$PKG" > "$OUT/alarm.txt" || true
if [ -s "$OUT/alarm.txt" ]; then echo "reminders scheduled: YES" >> "$OUT/checks.txt"; else echo "reminders scheduled: NO" >> "$OUT/checks.txt"; fi

# 1.3: egg log screen (never sent as a shot)
tap_scroll "EGG LOG" 6 || true
sleep 2
dump_ui 09h-egglog
check_any "egg log title" "EGG LOG" "$OUT/09h-egglog.xml"
check_any "egg log counter" "/171" "$OUT/09h-egglog.xml"
check_any "egg log hidden slots" "???" "$OUT/09h-egglog.xml"
tap_text "← BACK" exact || true
sleep 2

# 1.3: low-data mode from the MORE switch, danger card on METER, off from the card
scroll_top
sleep 1
tap_scroll "Low-data mode" 4 || true
sleep 2
tap_text "METER" exact || true
sleep 3
tap_text "MOBILE" exact || true
sleep 2
scroll_top
dump_ui 14-lowdata-top
scroll_down
sleep 1
dump_ui 14-lowdata-b
scroll_down
sleep 1
dump_ui 14-lowdata-c
check_any "lowdata on button" "LOW-DATA: ON" "$OUT/14-lowdata-top.xml" "$OUT/14-lowdata-b.xml" "$OUT/14-lowdata-c.xml"
check_any "lowdata card" "LOW-DATA MODE ON" "$OUT/14-lowdata-top.xml" "$OUT/14-lowdata-b.xml" "$OUT/14-lowdata-c.xml"
check_any "lowdata open settings button" "OPEN DATA SETTINGS" "$OUT/14-lowdata-top.xml" "$OUT/14-lowdata-b.xml" "$OUT/14-lowdata-c.xml"
shot 14-lowdata-shot 1
scroll_top
sleep 1
tap_scroll "TURN OFF" 3 || true
sleep 3
prefs_dump
prefs_checks
if [ "$(st_val ST_LOW)" = "False" ]; then echo "lowdata off persisted: YES" >> "$OUT/checks.txt"; else echo "lowdata off persisted: NO" >> "$OUT/checks.txt"; fi

# back to MORE for the exports
tap_text "MORE" exact || true
sleep 3
scroll_top

# ---------- 9. exports write files ----------
tap_scroll "CYCLES CSV" 6 || true
sleep 3
scroll_top
sleep 1
dump_ui 10-cycles-exported
check_any "cycles export message" "Saved cycles CSV:" "$OUT/10-cycles-exported.xml"
tap_scroll "EXPORT CSV" 6 || true
sleep 3
adb shell ls /sdcard/Android/data/$PKG/files/exports 2>/dev/null | tr -d '\r' > "$OUT/export_ls.txt" || true
if [ ! -s "$OUT/export_ls.txt" ]; then adb shell run-as $PKG ls files/exports 2>/dev/null | tr -d '\r' > "$OUT/export_ls.txt" || true; fi
if grep -qi "datameter-usage" "$OUT/export_ls.txt"; then echo "csv file written: YES" >> "$OUT/checks.txt"; else echo "csv file written: NO" >> "$OUT/checks.txt"; fi
if grep -qi "datameter-cycles" "$OUT/export_ls.txt"; then echo "cycles csv written: YES" >> "$OUT/checks.txt"; else echo "cycles csv written: NO" >> "$OUT/checks.txt"; fi
scroll_top
sleep 1
dump_ui 10-exported
check_any "export message" "Saved CSV:" "$OUT/10-exported.xml"
shot 10-export-shot 1

# ---------- 10. tips screen ----------
tap_scroll "WHAT USES DATA" 8 || true
sleep 2
dump_ui 11-tips
check "tips title" "WHAT USES DATA" "$OUT/11-tips.xml"
check "tips video tip" "Video is the biggest eater" "$OUT/11-tips.xml"
check "tips back button" "← BACK" "$OUT/11-tips.xml"
shot 11-tips-shot 1
tap_text "← BACK" exact || true
sleep 2

# ---------- 11. live notification and widget provider ----------
adb shell dumpsys notification --noredact 2>/dev/null | grep -F "Data Meter" > "$OUT/notif.txt" || true
if [ -s "$OUT/notif.txt" ]; then echo "live notification present: YES" >> "$OUT/checks.txt"; else echo "live notification present: NO" >> "$OUT/checks.txt"; fi
if grep -qF "Data Meter: YouTube hit 100 MB" "$OUT/notif.txt" 2>/dev/null; then echo "app limit alert fired: YES" >> "$OUT/checks.txt"; else echo "app limit alert fired: NO" >> "$OUT/checks.txt"; fi
adb shell run-as "$PKG" cat shared_prefs/datameter_snap.xml 2>/dev/null | tr -d '\r' > "$OUT/snap.xml" || true
if grep -qF 'name="todayLeft"' "$OUT/snap.xml"; then echo "widget today left synced: YES" >> "$OUT/checks.txt"; else echo "widget today left synced: NO" >> "$OUT/checks.txt"; fi
if grep -qF 'name="budgetBar"' "$OUT/snap.xml"; then echo "widget budget bar synced: YES" >> "$OUT/checks.txt"; else echo "widget budget bar synced: NO" >> "$OUT/checks.txt"; fi
adb shell dumpsys appwidget 2>/dev/null | grep -F "$PKG" > "$OUT/widget.txt" || true
if [ -s "$OUT/widget.txt" ]; then echo "widget provider registered: YES" >> "$OUT/checks.txt"; else echo "widget provider registered: NO" >> "$OUT/checks.txt"; fi
adb shell dumpsys package "$PKG" 2>/dev/null | grep -F "MeterTile" > "$OUT/tile.txt" || true
if [ -s "$OUT/tile.txt" ]; then echo "tile service registered: YES" >> "$OUT/checks.txt"; else echo "tile service registered: NO" >> "$OUT/checks.txt"; fi

# ---------- 11b. persisted state checks ----------
prefs_dump
prefs_checks
if [ "$(st_val ST_EGGS)" -gt 0 ] 2>/dev/null; then echo "eggs persisted: YES" >> "$OUT/checks.txt"; else echo "eggs persisted: NO" >> "$OUT/checks.txt"; fi
if [ "$(st_val ST_QUOTA)" = "750" ] && [ "$(st_val ST_RENEW)" = "10" ]; then echo "plan persisted: YES" >> "$OUT/checks.txt"; else echo "plan persisted: NO" >> "$OUT/checks.txt"; fi
if [ "$(st_val ST_BUNDLES)" = "2" ]; then echo "bundles persisted: YES" >> "$OUT/checks.txt"; else echo "bundles persisted: NO" >> "$OUT/checks.txt"; fi
if [ "$(st_val ST_LIMITS)" -ge 1 ] 2>/dev/null; then echo "app limit persisted: YES" >> "$OUT/checks.txt"; else echo "app limit persisted: NO" >> "$OUT/checks.txt"; fi

# ---------- 12. usage access onboarding screen ----------
adb shell am force-stop "$PKG" || true
adb shell appops set "$PKG" android:get_usage_stats default || true
adb shell pm clear "$PKG" > /dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS > /dev/null 2>&1 || true
sleep 1
launch
sleep 4
shot 12-access 1
dump_ui 12-access
check "access title" "DATA METER" "$OUT/12-access.xml"
check "access permission card" "ONE PERMISSION TO START" "$OUT/12-access.xml"
check "access open button" "OPEN USAGE ACCESS" "$OUT/12-access.xml"
check "access check button" "CHECK AGAIN" "$OUT/12-access.xml"
check "access demo button" "TRY WITH DEMO DATA" "$OUT/12-access.xml"
tap_text "TRY WITH DEMO DATA" exact || true
sleep 4
dump_ui 13-access-demo
check "access demo opens app" "DEMO DATA · sample numbers" "$OUT/13-access-demo.xml"
shot 13-access-demo-shot 1

# ---------- logs ----------
adb logcat -d | grep -i "FATAL EXCEPTION" > "$OUT/crash.txt" || true
adb logcat -d > "$OUT/logcat.txt" || true
PID=$(adb shell pidof "$PKG" | tr -d '\r' || true)
echo "pid: $PID" > "$OUT/pid.txt"
if [ -n "$PID" ]; then echo "app alive at end: YES" >> "$OUT/checks.txt"; else echo "app alive at end: NO" >> "$OUT/checks.txt"; fi
if [ -s "$OUT/crash.txt" ]; then echo "crash: YES" >> "$OUT/checks.txt"; else echo "crash: NO" >> "$OUT/checks.txt"; fi
echo "--- checks ---"
cat "$OUT/checks.txt" || true
echo "--- taps ---"
cat "$OUT/taps.txt" || true
if [ -s "$OUT/crash.txt" ]; then exit 1; fi
exit 0
