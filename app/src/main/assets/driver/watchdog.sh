# Runs the fan when Atrio does not confirm it. Root starts it: sh watchdog.sh <folder of the heartbeat and the lock>.
# The rules and the reasons are in the design of the change add-hardware-driver, section "Watchdog".
VERSION=2
DIR=$1
ROOT=$2
FAN=$ROOT/sys/class/gpio5_pwm2
STEP=5
LIMIT=15
SPORT=25000
HOT=90000

is_old() {
  at=; from=
  [ -r "$DIR/heartbeat" ] && read -r at from rest < "$DIR/heartbeat"
  case $at in ''|*[!0-9]*) return 0 ;; esac
  [ "$from" = "$BOOT" ] || return 0
  read -r up rest < "$ROOT/proc/uptime"
  now=${up%%.*}
  [ "$at" -gt $((now + 2)) ] || [ $((now - at)) -gt $LIMIT ]
}

on_dp() { [ "$(cat "$ROOT/sys/class/drm/card0-DP-1/status" 2>/dev/null)" = connected ]; }

# Only a clear answer means asleep: a system server that hangs must not keep the fan off.
is_awake() { ! dumpsys power 2>/dev/null | grep -qE 'mWakefulness=(Asleep|Dozing)'; }

is_charging() {
  case $(cat "$ROOT/sys/class/power_supply/battery/status" 2>/dev/null) in Charging|Full) return 0 ;; esac
  return 1
}

find_zones() {
  zones=; gpu=
  for zone in "$ROOT"/sys/class/thermal/thermal_zone*; do
    case $(cat "$zone/type" 2>/dev/null) in
      *cpu*) zones="$zones $zone/temp" ;;
      *gpu*) gpu="$gpu $zone/temp" ;;
    esac
  done
}

is_hot() {
  [ -n "$zones" ] || find_zones
  mean_is_hot $zones || mean_is_hot $gpu
}

mean_is_hot() {
  sum=0; count=0
  for zone in "$@"; do
    degrees=
    read -r degrees < "$zone"
    case $degrees in ''|*[!0-9]*) continue ;; esac
    sum=$((sum + degrees)); count=$((count + 1))
  done 2>/dev/null
  [ $count -gt 0 ] && [ $((sum / count)) -ge $HOT ]
}

run_fan() {
  duty=$(cat "$FAN/duty" 2>/dev/null)
  case $duty in ''|*[!0-9]*) duty=0 ;; esac
  echo 1 > "$FAN/state"
  [ "$duty" -ge $SPORT ] || echo $SPORT > "$FAN/duty"
  mine=1
}

stop_fan() {
  echo 0 > "$FAN/state"
  echo 0 > "$FAN/duty"
  mine=0
}

light_panel() {
  echo 1 > "$ROOT/sys/class/gpio5_pwm2/en_backlight"
  echo 0 > "$ROOT/sys/class/backlight/panel0-backlight/bl_power"
}

watch() {
  BOOT=$(cat "$ROOT/proc/sys/kernel/random/boot_id")
  echo "$$ $BOOT $VERSION" > "$DIR/lock"
  old=0    # old heartbeats in a row while the console is in use
  mine=0   # 1 while the fan runs because of this loop
  zones=; gpu=
  while :; do
    sleep $STEP
    if pidof com.rp.settings > /dev/null 2>&1; then rm -f "$DIR/lock"; exit 0; fi
    # A newer loop took the lock. A missing lock means that Atrio is gone: this loop stays.
    owner=
    [ -r "$DIR/lock" ] && read -r owner rest < "$DIR/lock"
    [ -n "$owner" ] && [ "$owner" != "$$" ] && exit 0

    stale=0; awake=0; used=0
    is_old && stale=1
    if [ $stale = 1 ] || [ $mine = 1 ]; then
      is_awake && awake=1
      if [ $awake = 1 ] || is_charging || on_dp; then used=1; fi
    fi
    # The time asleep does not count: at a wake Atrio needs a moment to confirm the fan.
    if [ $stale = 1 ] && [ $used = 1 ]; then old=$((old + 1)); else old=0; fi

    if is_hot; then
      run_fan
    elif [ $old -ge 2 ]; then
      run_fan
      if [ $awake = 1 ] && ! on_dp; then light_panel; fi
    elif [ $mine = 1 ] && [ $used = 0 ]; then
      stop_fan
    elif [ $stale = 0 ]; then
      mine=0
    fi
  done
}

watch
