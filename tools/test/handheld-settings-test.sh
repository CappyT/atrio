#!/usr/bin/env bash
# Tests tools/handheld-settings with a fake adb on a folder of its own. No device is used.
HERE=$(cd "$(dirname "$0")" && pwd)
TOOL=$HERE/../handheld-settings
BASE=$(mktemp -d) || exit 1
trap 'rm -rf "${BASE:?}"' EXIT
export HS_KEYS=0 HS_SETTLE=0 HS_LIMIT=2 HS_BOOT=0 HS_REPLY_TRIES=4 PATH="$BASE/bin:$PATH"
mkdir -p "$BASE/bin"
fails=0
number=0

fake() { cat > "$BASE/bin/$1"; chmod +x "$BASE/bin/$1"; }
fake adb <<'F'
#!/bin/sh
case $1 in
  shell) shift; sh -c "$*" ;;
  push|pull) cp -r "$2" "$3" ;;
  reboot) echo boot >> $W/boots; if [ -e $W/installed ]; then echo 7 > $W/pid; else : > $W/pid; fi ;;
esac
F
fake am <<'F'
#!/bin/sh
[ -e $W/no-root ] && exit 0
while [ $# -gt 0 ]; do [ "$1" = cmd ] && sh -c "$2"; shift; done
F
fake pm <<'F'
#!/bin/sh
case $1 in
  list) [ -e $W/installed ] && echo package:com.rp.settings ;;
  uninstall) grep -v '^vendor_' $W/settings-system > $W/s; cp $W/s $W/settings-system; rm -f $W/installed; mv $W/user_de $W/gone-de; mv $W/data $W/gone-ce; echo Success ;;
esac
F
fake settings <<'F'
#!/bin/sh
case $1 in
  list) cat $W/settings-$2 ;;
  put) [ -e $W/frozen ] || { grep -v "^$3=" $W/settings-$2 > $W/s; echo "$3=$4" >> $W/s; cp $W/s $W/settings-$2; } ;;
esac
F
fake cmd <<'F'
#!/bin/sh
touch $W/installed
mkdir -p $HS_DE/shared_prefs $HS_CE
F
fake dumpsys <<'F'
#!/bin/sh
case $1 in
  package) cat $W/receiver ;;
  accessibility) echo 'Bound services:{Service[label=Atrio' ;;
esac
F
fake logcat <<'F'
#!/bin/sh
[ -e $W/driver ] && [ ! -e $W/installed ] && printf 'fan applied: x\nwatchdog start: 0\n'
F
fake getprop <<< $'#!/bin/sh\necho 1'
fake pidof <<< $'#!/bin/sh\ncat $W/pid'
fake chown <<< $'#!/bin/sh\nexit 0'
fake restorecon <<< $'#!/bin/sh\nexit 0'

# A new console for each case, so no case needs a cleanup.
console() {
  number=$((number + 1))
  export W=$BASE/$number
  export HS_STORE=$W/store HS_TMP=$W/tmp/hs HS_DE=$W/user_de/0/com.rp.settings HS_CE=$W/data/com.rp.settings
  mkdir -p "$W/tmp" "$HS_DE/shared_prefs" "$HS_DE/cache" "$HS_CE/files"
  echo curve > "$HS_DE/shared_prefs/config.xml"
  echo prefs > "$HS_DE/shared_prefs/app one.xml"
  echo junk > "$HS_DE/cache/x"
  echo ce > "$HS_CE/files/a"
  touch "$W/installed" "$W/driver"
  echo FanBootReceiver > "$W/receiver"
  echo 7 > "$W/pid"
  printf '%s\n' vendor_swap=1 "vendor_text=it's a=b \$x" fan_mode=4 > "$W/settings-system"
  echo adb=1 > "$W/settings-secure"; echo boot=2 > "$W/settings-global"
}
tool() { "$TOOL" "$1" > "$W/out" 2>&1; rc=$?; }
ok() {
  if eval "$2"; then echo "ok   $1"; else echo "FAIL $1 (rc=$rc)"; sed 's/^/       /' "$W/out"; fails=$((fails + 1)); fi
}
complete() { find "$HS_STORE" -name complete 2>/dev/null | wc -l; }
curve() { cat "$HS_DE/shared_prefs/config.xml" 2>/dev/null; }

console; tool backup
ok "a backup holds each file of both folders, without the caches" \
  '[ $rc = 0 ] && [ "$(find $HS_STORE -path "*/de/*" -type f | wc -l)" = 2 ] && [ -f $HS_STORE/*/ce/files/a ] && grep -q "2 of them preferences" $W/out'
first=$(find "$HS_STORE" -mindepth 1 -maxdepth 1); sleep 1.1
mv "$HS_DE/shared_prefs/config.xml" "$W/moved"; tool backup
ok "a second backup keeps the first and warns" \
  '[ $rc = 0 ] && [ "$(complete)" = 2 ] && [ "$(cat "$first/de/shared_prefs/config.xml")" = curve ] && grep -q WARNING $W/out'

console; touch "$W/no-root"; tool backup
ok "no root gives no backup" '[ $rc != 0 ] && [ "$(complete)" = 0 ]'
console; mv "$W/installed" "$W/not-installed"; tool backup
ok "no backup of an app that is not installed" '[ $rc != 0 ] && [ "$(complete)" = 0 ]'

console; tool remove
ok "no removal without a backup" '[ $rc != 0 ] && [ -e $W/installed ]'
console; tool backup; echo new > "$HS_DE/shared_prefs/config.xml"; tool remove
ok "no removal after a change on the device" '[ $rc != 0 ] && [ -e $W/installed ] && grep -q "changed after" $W/out'
console; tool backup; echo bad > "$(find "$HS_STORE" -name config.xml)"; tool remove
ok "no removal with a damaged backup" '[ $rc != 0 ] && [ -e $W/installed ] && grep -q damaged $W/out'
console; tool backup; : > "$W/receiver"; tool remove
ok "no removal with a build that has no driver" '[ $rc != 0 ] && [ -e $W/installed ] && grep -q "no hardware driver" $W/out'

console; tool backup; tool remove
ok "a removal ends with the driver of Atrio" '[ $rc = 0 ] && [ ! -e $W/installed ] && [ "$(wc -l < $W/boots)" = 1 ]'
tool restore
ok "a restore brings the app and each file back" \
  '[ $rc = 0 ] && [ -e $W/installed ] && [ "$(curve)" = curve ] && [ "$(cat "$HS_DE/shared_prefs/app one.xml")" = prefs ] && [ "$(cat $HS_CE/files/a)" = ce ]'
console; tool backup; mv "$W/driver" "$W/no-driver"; tool remove
ok "a removal with no driver restores by itself" '[ $rc != 0 ] && [ -e $W/installed ] && [ "$(curve)" = curve ]'
console; tool backup; tool remove; touch "$W/no-root"; tool restore
ok "a restore with no root still brings the app back" '[ $rc != 0 ] && [ -e $W/installed ] && [ -s $W/pid ] && grep -q "not its preferences" $W/out'

console; tool backup; before=$(sort "$W/settings-system"); tool remove
ok "the settings keys that the removal deletes come back" \
  '[ $rc = 0 ] && [ "$(sort $W/settings-system)" = "$before" ] && [ "$(grep -c "put back" $W/out)" = 2 ]'
sed -i 's/fan_mode=4/fan_mode=5/' "$W/settings-system"; tool restore
ok "a key that changed after the removal keeps its value" '[ $rc = 0 ] && grep -qx fan_mode=5 $W/settings-system'
console; tool backup; touch "$W/frozen"; tool remove
ok "keys that do not come back give a warning" 'grep -q "did not come back" $W/out && grep -q "system vendor_swap=1" $W/out'
console; tool backup; : > "$W/settings-system"; tool remove
ok "no removal when the settings keys do not read" '[ $rc != 0 ] && [ -e $W/installed ]'

if [ $fails = 0 ]; then echo "all passed"; else echo "$fails failed"; exit 1; fi
