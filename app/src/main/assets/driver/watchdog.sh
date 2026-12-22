# Runs the fan when Atrio does not confirm it. Root starts it: sh watchdog.sh <folder of the heartbeat and the lock>.
# The rules and the reasons are in the design of the change add-hardware-driver, section "Watchdog".
VERSION=1
DIR=$1
ROOT=$2
FAN=$ROOT/sys/class/gpio5_pwm2
STEP=5
LIMIT=20
SPORT=25000
HOT=90000

uptime_now() { read -r up rest < "$ROOT/proc/uptime"; echo "${up%%.*}"; }

is_old() {
  at=; from=
  [ -r "$DIR/heartbeat" ] && read -r at from rest < "$DIR/heartbeat"
  case $at in ''|*[!0-9]*) return 0 ;; esac
  [ "$from" = "$BOOT" ] || return 0
  now=$(uptime_now)
  [ "$at" -gt $((now + 2)) ] || [ $((now - at)) -gt $LIMIT ]
}

on_dp() { [ "$(cat "$ROOT/sys/class/drm/card0-DP-1/status" 2>/dev/null)" = connected ]; }

is_awake() { dumpsys power 2>/dev/null | grep -qE 'mWakefulness=(Awake|Dreaming)'; }

is_charging() {
  case $(cat "$ROOT/sys/class/power_supply/battery/status" 2>/dev/null) in Charging|Full) return 0 ;; esac
  return 1
}

is_hot() {
  sum=0; count=0
  for zone in "$ROOT"/sys/class/thermal/thermal_zone*; do
    case $(cat "$zone/type" 2>/dev/null) in *cpu*) ;; *) continue ;; esac
    degrees=$(cat "$zone/temp" 2>/dev/null)
    case $degrees in ''|*[!0-9]*) continue ;; esac
    sum=$((sum + degrees)); count=$((count + 1))
  done
  [ $count -gt 0 ] && [ $((sum / count)) -ge $HOT ]
}

run_fan() {
  duty=$(cat "$FAN/duty" 2>/dev/null)
  case $duty in ''|*[!0-9]*) duty=0 ;; esac
  # A duty with the state 0 is not a running fan, so the state goes first.
  echo 1 > "$FAN/state"
  [ "$duty" -ge $SPORT ] || echo $SPORT > "$FAN/duty"
}

light_panel() {
  echo 1 > "$ROOT/sys/class/gpio5_pwm2/en_backlight"
  echo 0 > "$ROOT/sys/class/backlight/panel0-backlight/bl_power"
}

watch() {
  BOOT=$(cat "$ROOT/proc/sys/kernel/random/boot_id")
  echo "$$ $BOOT $VERSION" > "$DIR/lock"
  old=0
  while :; do
    sleep $STEP
    if pidof com.rp.settings > /dev/null 2>&1; then rm -f "$DIR/lock"; exit 0; fi
    # A newer loop took the lock. A missing lock means that Atrio is gone: this loop stays.
    owner=
    [ -r "$DIR/lock" ] && read -r owner rest < "$DIR/lock"
    [ -n "$owner" ] && [ "$owner" != "$$" ] && exit 0
    if is_old; then old=$((old + 1)); else old=0; fi
    if [ $old -ge 2 ]; then
      if is_awake; then
        run_fan
        on_dp || light_panel
      elif is_charging || on_dp; then
        run_fan
      fi
    fi
    if is_hot; then run_fan; fi
  done
}

watch
