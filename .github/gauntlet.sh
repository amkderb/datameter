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
check "home bundles title" "BUNDLES" "$OUT/01-home.xml"
check "home add bundle button" "+ 500 MB bundle (15 EGP)" "$OUT/01-home.xml"
# 1.2: the home is longer (today-vs-budget + forecast cards), so TOP APPS sits below the fold
scroll_down
sleep 1
dump_ui 01-home-b
check_any "home top apps title" "TOP APPS" "$OUT/01-home.xml" "$OUT/01-home-b.xml"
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
check "more renew label" "RENEWS ON DAY (1-28)" "$OUT/02-more.xml"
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
tap_text "METER" exact || true
sleep 4
scroll_top
shot 03-home-demo 1
dump_ui 03-home-demo
check "demo banner" "DEMO DATA · sample numbers" "$OUT/03-home-demo.xml"
scroll_down
sleep 1
dump_ui 03-home-demo-b
check_any "demo top apps" "TOP APPS" "$OUT/03-home-demo.xml" "$OUT/03-home-demo-b.xml"
check_any "demo youtube row" "YouTube" "$OUT/03-home-demo.xml" "$OUT/03-home-demo-b.xml"
scroll_top
check "demo left stat" "LEFT" "$OUT/03-home-demo.xml"
check "demo per day stat" "PER DAY" "$OUT/03-home-demo.xml"
check "demo forecast" "FORECAST · AT THIS PACE" "$OUT/03-home-demo.xml"
check "demo today budget" "TODAY vs DAILY BUDGET" "$OUT/03-home-demo.xml"

# ---------- 3. add a bundle ----------
tap_scroll "+ 500 MB bundle (15 EGP)" 4 || true
sleep 3
dump_ui 04-bundle
check_any "bundle row added" "500 MB · 15 EGP" "$OUT/04-bundle.xml" "$OUT/03-home-demo.xml"
scroll_down
sleep 1
dump_ui 04-bundle-b
check_any "bundle row added scrolled" "500 MB · 15 EGP" "$OUT/04-bundle.xml" "$OUT/04-bundle-b.xml"
check_any "bundle 24h button" "+ 500 MB · 24h only (15 EGP)" "$OUT/04-bundle.xml" "$OUT/04-bundle-b.xml"
check_any "bundle remove button" "REMOVE" "$OUT/04-bundle.xml" "$OUT/04-bundle-b.xml"
shot 04-bundle-shot 1
scroll_top

# ---------- 4. WI-FI tab ----------
tap_text "WI-FI" exact || true
sleep 2
dump_ui 05-wifi
check "wifi heading" "WI-FI THIS CYCLE" "$OUT/05-wifi.xml"
check "wifi note" "doesn't count toward" "$OUT/05-wifi.xml"
shot 05-wifi-shot 1

# ---------- 5. BOTH tab ----------
tap_text "BOTH" exact || true
sleep 2
dump_ui 06-both
check "both heading" "COMBINED THIS CYCLE" "$OUT/06-both.xml"
check "both mobile stat" "MOBILE" "$OUT/06-both.xml"
check "both wifi stat" "WI-FI" "$OUT/06-both.xml"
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
adb shell dumpsys notification --noredact 2>/dev/null | grep -F "Data Meter: YouTube hit 100 MB" > "$OUT/appnotif.txt" || true
if [ -s "$OUT/appnotif.txt" ]; then echo "app limit alert fired: YES" >> "$OUT/checks.txt"; else echo "app limit alert fired: NO" >> "$OUT/checks.txt"; fi

# ---------- 7. HISTORY ----------
tap_text "HISTORY" exact || true
sleep 3
dump_ui 08-history
check "history title" "HISTORY" "$OUT/08-history.xml"
check "history daily" "THIS CYCLE · DAILY MOBILE MB" "$OUT/08-history.xml"
check "history six" "LAST 6 CYCLES" "$OUT/08-history.xml"
check "history seven day" "Last 7 days" "$OUT/08-history.xml"
check "history quota compare" "of 750 MB plan" "$OUT/08-history.xml"
shot 08-history-shot 1
# 1.2: daily chart network toggle
tap_text "WI-FI" exact || true
sleep 2
dump_ui 08-history-wifi
check "history wifi chart" "THIS CYCLE · DAILY WI-FI MB" "$OUT/08-history-wifi.xml"
shot 08-history-wifi-shot 1
tap_text "MOBILE" exact || true
sleep 1

# ---------- 8. MORE / settings ----------
tap_text "MORE" exact || true
sleep 2
scroll_top
dump_ui 09-more
check "more live toggle" "Live notification" "$OUT/09-more.xml"
scroll_down
dump_ui 09-more-b
check_any "more permissions" "PERMISSIONS" "$OUT/09-more.xml" "$OUT/09-more-b.xml"
scroll_down
dump_ui 09-more-c
scroll_down
dump_ui 09-more-d
check_any "more export" "EXPORT CSV" "$OUT/09-more-c.xml" "$OUT/09-more-d.xml" "$OUT/09-more-b.xml"
check_any "more ask pally" "ASK PALLY ABOUT MY DATA" "$OUT/09-more-c.xml" "$OUT/09-more-d.xml" "$OUT/09-more-b.xml"
check_any "more tips button" "WHAT USES DATA" "$OUT/09-more-c.xml" "$OUT/09-more-d.xml"
check_any "more about version" "DATA METER v1.2" "$OUT/09-more-c.xml" "$OUT/09-more-d.xml" "$OUT/09-more-b.xml"
check_any "more apps csv" "APPS CSV" "$OUT/09-more-b.xml" "$OUT/09-more-c.xml" "$OUT/09-more-d.xml"
check_any "more tile tip" "Quick Settings" "$OUT/09-more.xml" "$OUT/09-more-b.xml"

# ---------- 9. export CSV writes a file ----------
scroll_top
tap_scroll "EXPORT CSV" 6 || true
sleep 2
adb shell ls /sdcard/Android/data/$PKG/files/exports 2>/dev/null | tr -d '\r' > "$OUT/export_ls.txt" || true
if [ ! -s "$OUT/export_ls.txt" ]; then adb shell run-as $PKG ls files/exports 2>/dev/null | tr -d '\r' > "$OUT/export_ls.txt" || true; fi
if grep -qi "datameter-usage" "$OUT/export_ls.txt"; then echo "csv file written: YES" >> "$OUT/checks.txt"; else echo "csv file written: NO" >> "$OUT/checks.txt"; fi
dump_ui 10-exported
check "export message" "Saved CSV:" "$OUT/10-exported.xml" || true
shot 10-export-shot 1

# ---------- 10. tips screen ----------
scroll_down
sleep 1
if tap_text "WHAT USES DATA" exact; then
  sleep 2
else
  scroll_down
  sleep 1
  tap_text "WHAT USES DATA" exact || true
  sleep 2
fi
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
adb shell dumpsys appwidget 2>/dev/null | grep -F "$PKG" > "$OUT/widget.txt" || true
if [ -s "$OUT/widget.txt" ]; then echo "widget provider registered: YES" >> "$OUT/checks.txt"; else echo "widget provider registered: NO" >> "$OUT/checks.txt"; fi
adb shell dumpsys package "$PKG" 2>/dev/null | grep -F "MeterTile" > "$OUT/tile.txt" || true
if [ -s "$OUT/tile.txt" ]; then echo "tile service registered: YES" >> "$OUT/checks.txt"; else echo "tile service registered: NO" >> "$OUT/checks.txt"; fi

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
