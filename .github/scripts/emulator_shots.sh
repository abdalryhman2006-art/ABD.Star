#!/usr/bin/env bash
# ABD.Star: install the debug APK on the booted emulator, open the editor in a few states
# and photograph each one. Written for the debug build, which carries TestHooks: the "xml"
# intent extra opens a project from a scene file, "select" picks the layer and "openeffects"
# opens the effects browser, so no blind tapping is needed to reach those states.
set -uo pipefail

PKG=${PKG:-com.abd.star}
ACT=${ACT:-app.absentmotion.MainActivity}
APK=${APK:-build/shots/abds-x86_64-debug.apk}
OUT=${OUT:-build/shots}
SETTLE=${SETTLE:-9}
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
  say "ui dump $1"
}

alive() {
  if adb shell pidof "$PKG" > /dev/null 2>&1; then say "app is running"; else say "APP IS NOT RUNNING"; fi
}

push_asset() {
  adb shell "run-as $PKG sh -c 'cat > files/$2'" < "$1" && say "pushed $1 as files/$2" || say "could not push $1"
}

launch() {
  adb shell am force-stop "$PKG" >> "$LOG" 2>&1
  sleep 1
  adb shell am start -W -n "$PKG/$ACT" "$@" >> "$LOG" 2>&1
  sleep "$SETTLE"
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

# 1. the app as it opens: the project list
launch
shot 01-home
dump 01-home

# 2. one clip on the timeline, selected
push_asset .github/scripts/shots/clip.xml clip.xml
launch --es xml "/data/user/0/$PKG/files/clip.xml" --ei select 1
shot 02-clip
dump 02-clip

# 3. the same clip with two effects: their bars are rows under the clip
push_asset .github/scripts/shots/effects.xml effects.xml
launch --es xml "/data/user/0/$PKG/files/effects.xml" --ei select 1
shot 03-effects
dump 03-effects

# 4. the effects library open in the bottom area
launch --es xml "/data/user/0/$PKG/files/effects.xml" --ei select 1 --ez openeffects true
shot 04-library
dump 04-library

# 5. tapping the preview must not hide the tool rows
launch --es xml "/data/user/0/$PKG/files/effects.xml" --ei select 1
SIZE=$(adb shell wm size | tr -d '\r' | awk -F'[: x]+' '{print $(NF-1)" "$NF}')
W=${SIZE%% *}
H=${SIZE##* }
say "screen ${W}x${H}"
adb shell input tap $((W / 2)) $((H / 4)) >> "$LOG" 2>&1
sleep 4
shot 05-tap-preview
dump 05-tap-preview

# 6. extra taps measured from the screenshots above, one "name x y" per line
if [ -f .github/scripts/shots/taps.txt ]; then
  while read -r name x y; do
    [ -n "${name:-}" ] || continue
    case "$name" in \#*) continue ;; esac
    say "tap $name at $x,$y"
    adb shell input tap "$x" "$y" >> "$LOG" 2>&1
    sleep 3
    shot "$name"
    dump "$name"
  done < .github/scripts/shots/taps.txt
fi

say "logcat tail"
adb logcat -d -t 400 >> "$LOG" 2>&1
say "done"
