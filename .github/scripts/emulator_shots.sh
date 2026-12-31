#!/usr/bin/env bash
# ABD.Star: install the debug APK on the booted emulator, open the editor in a few states
# and photograph each one. The debug build carries TestHooks: the "xml" intent extra opens a
# project from a scene file, "select" picks the layer and "openeffects" opens the effects
# browser, so no blind tapping is needed to reach those states.
set -uo pipefail

PKG=${PKG:-com.abd.star}
ACT=${ACT:-app.absentmotion.MainActivity}
LAUNCHER=${LAUNCHER:-com.android.launcher3}
APK=${APK:-build/shots/abds-x86_64-debug.apk}
OUT=${OUT:-build/shots}
SETTLE=${SETTLE:-12}
LOG=$OUT/emulator.log

mkdir -p "$OUT"
: > "$LOG"
say() { echo "[shots] $*" | tee -a "$LOG"; }

shot() {
  adb exec-out screencap -p > "$OUT/$1.png" 2>>"$LOG" && say "screenshot $1" || say "screenshot $1 FAILED"
}

dump() {
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  adb shell cat /sdcard/ui.xml > "$OUT/ui-$1.xml" 2>>"$LOG"
}

# centre of the first node carrying this text, on one line, or nothing
where() {
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || return 0
  adb shell cat /sdcard/ui.xml 2>/dev/null | python3 -c '
import re, sys
xml = sys.stdin.read()
m = re.search(r"(?:text|content-desc)=\"[^\"]*" + re.escape(sys.argv[1]) + r"[^\"]*\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", xml)
if m:
    x1, y1, x2, y2 = map(int, m.groups())
    print((x1 + x2) // 2, (y1 + y2) // 2)
' "$1"
}

# a slow emulator makes the launcher report that it is not responding, and its dialog covers
# exactly the timeline. Clear it before every picture.
clear_dialog() {
  adb shell am force-stop "$LAUNCHER" >> "$LOG" 2>&1
  local at
  at=$(where "responding")
  if [ -n "$at" ]; then
    say "an app is not responding, tapping Wait at $at"
    adb shell input tap $at >> "$LOG" 2>&1
    sleep 2
  fi
  local ok
  ok=$(where "OK")
  if [ -n "$ok" ]; then
    say "dismissing a system dialog at $ok"
    adb shell input tap $ok >> "$LOG" 2>&1
    sleep 1
  fi
}

# what the project itself now says about the effect ranges, read from the saved project
state() {
  local file
  file=$(adb shell "run-as $PKG sh -c 'find files -name \"*.xml\" | head -n 1'" 2>/dev/null | tr -d '\r')
  if [ -z "$file" ]; then say "state: no saved project found"; return; fi
  adb exec-out "run-as $PKG cat $file" > /tmp/scene.xml 2>/dev/null
  grep -o 'id="absent[^"]*"[^>]*' /tmp/scene.xml | head -n 4 | sed 's/^/[shots] effect: /' | tee -a "$LOG"
}

alive() {
  if adb shell pidof "$PKG" > /dev/null 2>&1; then say "app is running"; else say "APP IS NOT RUNNING"; fi
}

push_asset() {
  adb shell "run-as $PKG sh -c 'cat > files/$2'" < "$1" && say "pushed $1 as files/$2" || say "could not push $1"
}

launch() {
  adb shell am force-stop "$PKG" >> "$LOG" 2>&1
  adb shell am force-stop "$LAUNCHER" >> "$LOG" 2>&1
  sleep 1
  adb shell am start -W -n "$PKG/$ACT" "$@" >> "$LOG" 2>&1
  sleep "$SETTLE"
  clear_dialog
  alive
}

say "device: $(adb shell wm size | tr -d '\r')"
say "density: $(adb shell wm density | tr -d '\r')"
say "sdk: $(adb shell getprop ro.build.version.sdk | tr -d '\r')"

adb install -r "$APK" >> "$LOG" 2>&1 && say "installed $APK" || { say "INSTALL FAILED"; adb logcat -d -t 200 >> "$LOG"; exit 1; }

for p in READ_MEDIA_IMAGES READ_MEDIA_VIDEO READ_MEDIA_AUDIO POST_NOTIFICATIONS CAMERA RECORD_AUDIO; do
  adb shell pm grant "$PKG" "android.permission.$p" >> "$LOG" 2>&1
done
adb shell settings put global window_animation_scale 0 >> "$LOG" 2>&1
adb shell settings put global transition_animation_scale 0 >> "$LOG" 2>&1
adb shell settings put global animator_duration_scale 0 >> "$LOG" 2>&1
adb shell settings put global hide_error_dialogs 1 >> "$LOG" 2>&1
SIZE=$(adb shell wm size | tr -d '\r' | awk -F'[: x]+' '{print $(NF-1)" "$NF}')
W=${SIZE%% *}
H=${SIZE##* }
say "screen ${W}x${H}"

# 1. the app as it opens: the project list
launch
shot 01-home

# 2. one clip on the timeline, selected
push_asset .github/scripts/shots/clip.xml clip.xml
launch --es xml "/data/user/0/$PKG/files/clip.xml" --el select 1
shot 02-clip

# 3. the same clip with two effects: their bars are rows under the clip
push_asset .github/scripts/shots/effects.xml effects.xml
launch --es xml "/data/user/0/$PKG/files/effects.xml" --el select 1
shot 03-effects

# 4. the effects library open in the bottom area
launch --es xml "/data/user/0/$PKG/files/effects.xml" --el select 1 --ez openeffects true
shot 04-library

# 5. tapping the preview must not hide the tool rows
launch --es xml "/data/user/0/$PKG/files/effects.xml" --el select 1
adb shell input tap $((W / 2)) $((H / 4)) >> "$LOG" 2>&1
sleep 4
clear_dialog
shot 05-tap-preview

# 6. the effects panel for the first effect: proves the scene really carries two effects
launch --es xml "/data/user/0/$PKG/files/effects.xml" --el select 1 --ei effect 0
shot 06-effect-panel

# 7. a project the repository already uses in its own tests, with effects on every shape
push_asset testdata/alight/effects-fixture.xml fixture.xml
launch --es xml "/data/user/0/$PKG/files/fixture.xml" --el select 1
shot 07-fixture

# 8. add two effects through the interface itself: reveal the Effects tile in the tool
# strip, open the library, tap the first effect twice, then look at the timeline
launch --es xml "/data/user/0/$PKG/files/clip.xml" --el select 1
shot 08-clip-before
STRIP=$((H - 300))
for i in 1 2 3; do
  at=$(where "Effects")
  [ -n "$at" ] && break
  say "scrolling the tool strip"
  adb shell input swipe 950 $STRIP 200 $STRIP 300 >> "$LOG" 2>&1
  sleep 1
done
at=$(where "Effects")
if [ -n "$at" ]; then
  say "opening the effects library at $at"
  adb shell input tap $at >> "$LOG" 2>&1
  sleep 4
  clear_dialog
  shot 09-effects-open
  dump 09-effects-open
  for i in 1 2; do
    card=$(where "Blur")
    [ -z "$card" ] && card=$(where "Glow")
    if [ -z "$card" ]; then say "no effect card found"; break; fi
    say "adding an effect at $card"
    adb shell input tap $card >> "$LOG" 2>&1
    sleep 3
    clear_dialog
  done
  shot 10-after-adding
else
  say "no Effects tile in the tool strip"
fi

# 9. back to the scene with the two known bars, then the measured gestures
launch --es xml "/data/user/0/$PKG/files/effects.xml" --el select 1
shot 10b-gestures-start
state

if [ -f .github/scripts/shots/taps.txt ]; then
  mapfile -t TAPS < .github/scripts/shots/taps.txt
  for line in "${TAPS[@]}"; do
    set -- $line
    name=${1:-}
    [ -n "$name" ] || continue
    case "$name" in \#*) continue ;; esac
    say "tap $name at ${2:-},${3:-}"
    adb shell input tap "${2:-0}" "${3:-0}" < /dev/null >> "$LOG" 2>&1
    sleep 3
    clear_dialog
    shot "$name"
    state
  done
fi

# 10. drags on the timeline, one "name x1 y1 x2 y2 ms" per line, to prove the effect bars
# really move and trim and that the change is stored on the effect
if [ -f .github/scripts/shots/swipes.txt ]; then
  mapfile -t SWIPES < .github/scripts/shots/swipes.txt
  for line in "${SWIPES[@]}"; do
    set -- $line
    name=${1:-}
    [ -n "$name" ] || continue
    case "$name" in \#*) continue ;; esac
    say "swipe $name ${2:-},${3:-} -> ${4:-},${5:-} in ${6:-600}ms"
    adb shell input swipe "${2:-0}" "${3:-0}" "${4:-0}" "${5:-0}" "${6:-600}" < /dev/null >> "$LOG" 2>&1
    sleep 2
    clear_dialog
    shot "$name"
    state
  done
fi

# 11. undo the trim with the play bar's own button
at=$(where "Undo")
if [ -n "$at" ]; then
  say "undo at $at"
  adb shell input tap $at < /dev/null >> "$LOG" 2>&1
  sleep 3
  clear_dialog
  shot 14-undo
  state
else
  say "no Undo button found"
fi

# 12. taps that only make sense after the drags, one "name x y" per line
if [ -f .github/scripts/shots/after.txt ]; then
  mapfile -t AFTER < .github/scripts/shots/after.txt
  for line in "${AFTER[@]}"; do
    set -- $line
    name=${1:-}
    [ -n "$name" ] || continue
    case "$name" in \#*) continue ;; esac
    say "tap $name at ${2:-},${3:-}"
    adb shell input tap "${2:-0}" "${3:-0}" < /dev/null >> "$LOG" 2>&1
    sleep 3
    clear_dialog
    shot "$name"
    state
  done
fi

say "logcat tail"
adb logcat -d -t 400 >> "$LOG" 2>&1
say "done"

# The rows above the tool strip: row 0 is the selected clip, then one row per effect on it.
