#!/system/bin/sh
# Stock settings and verified Odin2 LED groups. No flashing or boot hooks.
set -u
OP=${1:-}
D=/data/local/odin-controls
R=$D/run
B=$D/recovery
fail() { echo "ERROR $*"; exit 1; }
get() { settings --user 0 get system "$1"; }
put() {
 settings --user 0 put system "$1" "$2" >/dev/null 2>&1 || return 1
 [ "$(get "$1")" = "$2" ]
}
stage_segments() {
 helper=${0%/*}/ring-segments
 [ -f "$helper" ] && [ ! -L "$helper" ] || fail 'Segment helper missing'
 mkdir -p "$D" && chmod 700 "$D" || fail 'Cannot protect segment helper'
 [ ! -L "$D/ring-segments" ] && [ ! -L "$D/ring-segments.new" ] || fail 'Unsafe segment helper path'
 cp "$helper" "$D/ring-segments.new" && chmod 700 "$D/ring-segments.new" && mv "$D/ring-segments.new" "$D/ring-segments" || fail 'Cannot stage segment helper'
}
restore_key() {
 value=$(cat "$1" 2>/dev/null) || return 1
 if [ "$value" = null ]; then
  settings --user 0 delete system "$2" >/dev/null 2>&1 && [ "$(get "$2")" = null ]
 else put "$2" "$value"; fi
}
now() { cut -d. -f1 /proc/uptime; }
number() { case "$1" in ''|*[!0-9]*) return 1;; esac; }
valid_temperature_source() {
 case "$1" in cpu-average|cpu-max|gpu-max|battery) [ "$model" = Odin3 ];; *) number "$1" && [ "${#1}" -le 3 ];; esac
}
read_temperature() {
 valid_temperature_source "$1" || return 1
 case "$1" in
 cpu-average|cpu-max|gpu-max|battery)
  awk -v source="$1" 'BEGIN {
   for (i=1;i<ARGC;i++) {
    path=ARGV[i]; if((getline type < path)!=1)exit 1;close(path);type=tolower(type)
    match_source=(source ~ /^cpu-/ ? type ~ /cpu/ : source=="gpu-max" ? type ~ /^(gpuss-|gpu-)/ || type=="gpu" : type=="battery")
    if(!match_source)continue
    sub(/type$/, "temp", path);if((getline raw < path)!=1)exit 1;close(path)
    if(raw !~ /^[0-9]+([.][0-9]+)?$/)exit 1
    temp=raw+0;if(temp>250)temp/=1000;if(temp<=0||temp>250)exit 1
    temperatures[type]=temp
   }
   for(type in temperatures){value=temperatures[type];sum+=value;count++;if(value>hottest)hottest=value}
   if(!count)exit 1
   print int(source=="cpu-average"?sum/count:hottest)
  }' /sys/devices/virtual/thermal/thermal_zone*/type
 ;;
 *)
  raw=$(cat "/sys/class/thermal/thermal_zone$1/temp" 2>/dev/null) || return 1
  number "$raw" || return 1
  if [ "$raw" -ge 1000 ]; then echo "$((raw/1000))";else echo "$raw";fi
 ;;
 esac
}
valid_ramp() {
 case "$1" in off|both|up|down) ;; *) return 1;; esac
 number "$2" && [ "$2" -ge 1 ] && [ "$2" -le 20 ]
}
ramp_percent() {
 awk -v target="$percent" -v previous="$previous_percent" -v elapsed="$elapsed" -v rate="$ramp_rate" -v mode="$ramp_mode" -v minimum="$min_speed" 'BEGIN {
  if(target==0||mode=="off"){print target;exit}
  step=int(rate*elapsed)
  if(target>previous&&(mode=="both"||mode=="up")){limit=previous+step;if(limit<minimum)limit=minimum;if(target>limit)target=limit}
  if(target<previous&&(mode=="both"||mode=="down")){limit=previous-step;if(target<limit)target=limit}
  print target
 }'
}
valid_token() { [ "${#1}" -eq 32 ] || return 1; case "$1" in *[!a-f0-9]*) return 1;; esac; }
valid_points() {
 printf '%s\n' "$1" | awk -F, -v extended="${2:-standard}" 'NF<3||NF>8{exit 1} {last=34;speed=0;for(i=1;i<=NF;i++){if($i !~ /^[0-9]+:[0-9]+$/)exit 1;split($i,p,":");if(p[1]<35||p[1]>78||p[1]<last+1||p[2]<speed||p[2]>100||(p[2]!=0&&(p[2]<(extended=="extended"?10:50)||p[2]>(extended=="extended"?100:70))))exit 1;last=p[1];speed=p[2]}if(speed<(extended=="extended"?10:50))exit 1}'
}
points_percent() {
 awk -v curve="$points" -v temp="$temp" -v was="$was" 'BEGIN{n=split(curve,a,",");first=0;for(i=1;i<=n;i++){split(a[i],p,":");t[i]=p[1]+0;s[i]=p[2]+0;if(!first&&s[i]>0)first=i}if(!was&&temp<t[first]){print 0;exit}if(temp<=t[1]){print s[1];exit}for(i=2;i<=n;i++)if(temp<=t[i]){if(s[i-1]==0){print (was&&temp>t[i-1]?s[i]:temp<t[i]?0:s[i]);exit}print int(s[i-1]+(s[i]-s[i-1])*(temp-t[i-1])/(t[i]-t[i-1]));exit}print s[n]}'
}
gate() {
 [ "$(id -u)" = 0 ] || fail 'OEM service did not provide root'
 model=$(getprop ro.product.model);sdk=$(getprop ro.build.version.sdk)
 case "$model:$sdk" in
  Odin3:35) lighting=rings;;
  Odin2:33)
   [ "$(getprop ro.build.display.id)" = Odin2_Custom_V1.0.0.400 ] || fail 'Odin 2 support currently requires firmware 400'
   lighting=shared;;
  *) fail 'Supported targets: Odin 3 Android 15 or Odin 2 Android 13 firmware 400';;
 esac
 [ "$(am get-current-user 2>/dev/null)" = 0 ] || fail 'Switch to the primary Android user'
 [ ! -L "$D" ] || fail 'Refusing a symlink at the session directory'
 if [ -e "$D" ]; then
  [ -d "$D" ] && [ "$(stat -c %u "$D")" = 0 ] || fail 'Existing session directory is not owned by root'
 fi
}
fan_gate() {
 [ -r /sys/class/gpio5_pwm2/state ] && [ -r /sys/class/gpio5_pwm2/duty ] || fail 'Expected stock fan interface not found'
 [ -w /sys/class/gpio5_pwm2/state ] && [ -w /sys/class/gpio5_pwm2/duty ] || fail 'Fan interface is not writable in this security context'
}
snapshot() { get "$2" > "$1"; [ -s "$1" ]; }
save_lighting() {
 mkdir -p "$D" && chmod 700 "$D" || fail 'Cannot protect lighting snapshot'
 if [ ! -d "$D/lights" ]; then
  mkdir "$D/lights.pending" || fail 'An incomplete lighting snapshot exists; inspect before continuing'
  if [ "$lighting" = shared ]; then
   snapshot "$D/lights.pending/colors" led_light_picker_color && snapshot "$D/lights.pending/left" left_joystick_light_enabled && snapshot "$D/lights.pending/right" right_joystick_light_enabled || fail 'Cannot save original lighting'
   mkdir "$D/lights.pending/handles" && snapshot "$D/lights.pending/handles/left" left_handle_light_enabled && snapshot "$D/lights.pending/handles/right" right_handle_light_enabled || fail 'Cannot save original side-light settings'
   echo shared > "$D/lights.pending/format"
  else
   snapshot "$D/lights.pending/colors" joystick_led_light_picker_color && snapshot "$D/lights.pending/enabled" joystick_light_enabled || fail 'Cannot save original lighting'
  fi
  snapshot "$D/lights.pending/brightness" led_light_brightness_percent || fail 'Cannot save original brightness'
  mv "$D/lights.pending" "$D/lights" || fail 'Cannot commit original lighting snapshot'
 fi
 # Older previews did not change side enables or snapshot them. Capture both
 # atomically before the first explicit side-light request in an older journal.
 if [ "$lighting" = shared ] && { [ "$side" != keep ] || [ "$OP" = light-zones ] || [ "$OP" = light-one ]; } && [ ! -d "$D/lights/handles" ]; then
  mkdir "$D/lights/handles.pending" && snapshot "$D/lights/handles.pending/left" left_handle_light_enabled && snapshot "$D/lights/handles.pending/right" right_handle_light_enabled || fail 'Cannot extend original side-light snapshot'
  mv "$D/lights/handles.pending" "$D/lights/handles" || fail 'Cannot commit side-light snapshot'
 fi
}
write_zone() {
  level=${4:-$brightness}
  r=$(( ((0x$3 >> 16) & 255) * level / 100 ))
  g=$(( ((0x$3 >> 8) & 255) * level / 100 ))
  b=$(( (0x$3 & 255) * level / 100 ))
  echo "$2-$r:$g:$b:255" > "$1"
 }

backup_keys() {
 if [ "$lighting" = shared ]; then echo 'fan_mode fan_speed smart_fan_mode_switch led_light_picker_color led_light_brightness_percent left_joystick_light_enabled right_joystick_light_enabled left_handle_light_enabled right_handle_light_enabled';else echo 'fan_mode fan_speed smart_fan_mode_switch joystick_led_light_picker_color led_light_brightness_percent joystick_light_enabled';fi
}
validate_backup() {
 path=$1
 [ -d "$path" ] && [ ! -L "$path" ] && [ "$(stat -c %u "$path")" = 0 ] || fail 'Recovery backup is missing or not protected'
 [ "$(cat "$path/model")" = "$model" ] && [ "$(cat "$path/sdk")" = "$sdk" ] || fail 'Recovery backup belongs to another device or Android version'
 if [ "$(cat "$path/build")" != "$(getprop ro.build.display.id)" ]; then
  # Preserve the original recovery baseline across compatible Odin 3 OTAs.
  # Never replace its provenance or checksum with the currently applied values.
  [ "$model:$sdk" = Odin3:35 ] && [ "$(getprop ro.soc.model)" = CQ8725S ] || fail 'Recovery backup firmware is incompatible'
  fan_gate
  [ "$(cat /sys/class/gpio5_pwm2/period)" = 50000 ] || fail 'Recovery fan interface changed'
  [ -w /sys/class/sn3112l/led/brightness ] && [ -w /sys/class/sn3112r/led/brightness ] || fail 'Recovery lighting interfaces changed'
 fi
 for key in $(backup_keys) created; do [ -s "$path/$key" ] || fail 'Recovery backup is incomplete';done
 (cd "$path" && sha256sum -c SHA256SUMS >/dev/null 2>&1) || fail 'Recovery backup integrity check failed'
 case "$(cat "$path/fan_mode")" in null|0|1|4|5|6) ;; *) fail 'Invalid saved fan mode';; esac
 speed=$(cat "$path/fan_speed");[ "$speed" = null ] || { number "$speed" && [ "$speed" -le 50000 ]; } || fail 'Invalid saved fan speed'
 case "$(cat "$path/smart_fan_mode_switch")" in null|0|1) ;; *) fail 'Invalid saved fan setting';; esac
}
create_backup() {
 if [ -d "$B" ]; then validate_backup "$B";return;fi
 umask 077
 mkdir -p "$D" && chmod 700 "$D" || fail 'Cannot protect recovery storage'
 pending=$B.pending
 mkdir "$pending" || fail 'An incomplete setup backup exists; original records retained'
 for key in $(backup_keys); do snapshot "$pending/$key" "$key" || fail 'Cannot snapshot recovery settings';done
 if [ -d "$R" ]; then
  if [ -f "$R/smart" ]; then cat "$R/smart" > "$pending/smart_fan_mode_switch" || fail 'Cannot preserve original Smart mode';fi
  cat "$R/mode" > "$pending/fan_mode" && cat "$R/speed" > "$pending/fan_speed" || fail 'Cannot preserve original fan session settings'
 fi
 if [ -d "$D/lights" ]; then
  if [ "$lighting" = shared ]; then
   cat "$D/lights/colors" > "$pending/led_light_picker_color" && cat "$D/lights/brightness" > "$pending/led_light_brightness_percent" && cat "$D/lights/left" > "$pending/left_joystick_light_enabled" && cat "$D/lights/right" > "$pending/right_joystick_light_enabled" || fail 'Cannot preserve original lighting settings'
   if [ -d "$D/lights/handles" ]; then cat "$D/lights/handles/left" > "$pending/left_handle_light_enabled" && cat "$D/lights/handles/right" > "$pending/right_handle_light_enabled" || fail 'Cannot preserve original side-light settings';fi
  else
   cat "$D/lights/colors" > "$pending/joystick_led_light_picker_color" && cat "$D/lights/brightness" > "$pending/led_light_brightness_percent" && cat "$D/lights/enabled" > "$pending/joystick_light_enabled" || fail 'Cannot preserve original lighting settings'
  fi
 fi
 printf '%s' "$model" > "$pending/model";printf '%s' "$sdk" > "$pending/sdk";getprop ro.build.display.id > "$pending/build";date -u +%Y-%m-%dT%H:%M:%SZ > "$pending/created"
 (cd "$pending" && sha256sum $(backup_keys) model sdk build created > SHA256SUMS) || fail 'Cannot verify setup backup'
 validate_backup "$pending"
 mv "$pending" "$B" || fail 'Cannot commit setup backup'
}
clear_light_journal() {
 [ -d "$D/lights" ] || return 0
 if [ -d "$D/lights/handles" ]; then rm -f "$D/lights/handles/left" "$D/lights/handles/right";rmdir "$D/lights/handles" || fail 'Unexpected side-light snapshot files; retained';fi
 rm -f "$D/lights/colors" "$D/lights/brightness" "$D/lights/enabled" "$D/lights/left" "$D/lights/right" "$D/lights/format" "$D/lights/direct" "$D/lights/active-l" "$D/lights/active-r"
 rmdir "$D/lights" || fail 'Unexpected lighting snapshot files; retained'
}
restore_backup_lights() {
 validate_backup "$B"
 if [ "$lighting" = shared ]; then
  echo 0 > /sys/class/sn3112l/led/enable && echo 0 > /sys/class/sn3112r/led/enable || fail 'Controller reset failed; backup retained'
  put right_handle_light_enabled 0 && put left_handle_light_enabled 0 && put right_joystick_light_enabled 0 && put left_joystick_light_enabled 0 || fail 'Lighting reset failed; backup retained'
  for key in led_light_picker_color led_light_brightness_percent right_handle_light_enabled left_handle_light_enabled right_joystick_light_enabled left_joystick_light_enabled; do restore_key "$B/$key" "$key" || fail 'Lighting recovery failed; backup retained for retry';done
 else
  put joystick_light_enabled '0,0' || fail 'Lighting reset failed; backup retained'
  for key in joystick_led_light_picker_color led_light_brightness_percent joystick_light_enabled; do restore_key "$B/$key" "$key" || fail 'Lighting recovery failed; backup retained for retry';done
 fi
 clear_light_journal
}
cleanup() {
 result=$?
 # A concurrent Stop may signal us after cleanup has already started. Keep
 # restoration uninterrupted instead of resetting TERM to its default action.
 trap - EXIT
 trap '' INT TERM
 recovery=0
 if [ -f "$R/armed" ] && [ "$reason" != system-control-changed ]; then
  if [ "$reason" = stopped ]; then
   if ! { restore_key "$R/speed" fan_speed && { [ ! -f "$R/smart" ] || restore_key "$R/smart" smart_fan_mode_switch; } && restore_key "$R/mode" fan_mode; }; then
    reason=restore-failed;recovery=1
    put smart_fan_mode_switch 1 || reason=restore-and-automatic-failed
    put fan_mode 4 || reason=restore-and-automatic-failed
   fi
  else
   restore_key "$R/speed" fan_speed || { reason="$reason-speed-restore-failed";recovery=1; }
   put smart_fan_mode_switch 1 || { reason="$reason-smart-switch-failed";recovery=1; }
   put fan_mode 4 || { reason="$reason-automatic-failed";recovery=1; }
  fi
 fi
 printf '%s' "$reason" > "$D/last-result"
 if [ "$recovery" -eq 1 ]; then
  # Keep original values so a later explicit Stop can retry restoration.
  printf '%s' "$reason | recovery required; original settings retained" > "$R/status"
  touch "$R/recovery"
  echo "ERROR $reason; original settings retained. Retry Stop & restore."
  exit 1
 fi
 rm -f "$R/armed" "$R/mode" "$R/speed" "$R/smart" "$R/token" "$R/lease" "$R/lease.tmp" "$R/stop" "$R/config" "$R/config.tmp" "$R/pid" "$R/status" "$R/status.tmp" "$R/recovery"
 rmdir "$R" 2>/dev/null || true
 [ "$OP" != stop ] || echo 'OK Previous fan settings restored'
 exit "$result"
}
gate
case "$OP" in
 performance-*) . "$(dirname "$0")/performance.sh";performance_main "$@";exit $?;;
esac
case "${1:-}" in
fan-screen)
 [ "$#" -eq 2 ] || fail 'Invalid screen state'
 case "$2" in
 off)
  mkdir -p "$D" && chmod 700 "$D" && touch "$D/fan-screen-off" || fail 'Cannot guard sleeping fan'
  sh "$0" stop > "$D/screen-stop.log" 2>&1 || fail 'Cannot stop custom fan for sleep'
  put smart_fan_mode_switch 1 && put fan_mode 4 || fail 'Cannot confirm Smart cooling for sleep'
  echo 'OK OEM Smart cooling active for screen off'
 ;;
 on) rm -f "$D/fan-screen-off";echo 'OK Fan screen guard released';;
 *) fail 'Invalid screen state';;
 esac
 ;;
fan-sensors)
 available=
 for sensor in cpu-average cpu-max gpu-max battery;do
  if read_temperature "$sensor" >/dev/null;then available="${available}${available:+,}$sensor";fi
 done
 [ -n "$available" ] || fail 'No supported temperature sources available'
 echo "OK $available"
 ;;
fan-temperature)
 [ "$#" -eq 2 ] || fail 'Invalid temperature request'
 reading=$(read_temperature "$2") || fail 'Temperature source unavailable'
 echo "OK $reading"
 ;;
oem-sensor)
 if [ "$model" = Odin3 ]; then
  read_temperature cpu-average >/dev/null || fail 'CPU temperature average unavailable'
  echo 'OK cpu-average'
  exit 0
 fi
 # Same ordered discovery as the Odin2 OEM CpuTemperatureUtils. Stop rather
 # than silently using a different source if an unsupported alternate wins.
 for path in /sys/class/thermal/thermal_zone1/temp /sys/devices/system/cpu/cpu0/cpufreq/cpu_temp /sys/devices/system/cpu/cpu0/cpufreq/FakeShmoo_cpu_temp /sys/class/thermal/thermal_zone0/temp /sys/class/i2c-adapter/i2c-4/4-004c/temperature /sys/devices/platform/tegra-i2c.3/i2c-4/4-004c/temperature /sys/devices/platform/omap/omap_temp_sensor.0/temperature /sys/devices/platform/tegra_tmon/temp1_input /sys/kernel/debug/tegra_thermal/temp_tj /sys/devices/platform/s5p-tmu/temperature /sys/class/hwmon/hwmon0/device/temp1_input /sys/class/thermal/thermal_zone3/temp /sys/class/thermal/thermal_zone4/temp; do
  raw=$(cat "$path" 2>/dev/null) || continue
  printf '%s\n' "$raw" | awk '{if($0 !~ /^-?[0-9]+([.][0-9]+)?$/)exit 1;t=$1;if(t < -30 || t > 250)t=t/1000;exit !(t>=-30&&t<=250&&t!=0)}' || continue
  case "$path" in /sys/class/thermal/thermal_zone*/temp) zone=${path%/temp};zone=${zone##*thermal_zone};echo "OK $zone";exit 0;; *) fail 'The OEM temperature source is not a supported thermal-zone interface';; esac
 done
 fail 'The OEM temperature source is unavailable'
 ;;
stock-fan)
 [ "$#" -eq 2 ] || fail 'Invalid stock fan request'
 case "$2" in 0|1|4|5) ;; *) fail 'Unknown stock fan mode';; esac
 fan_gate
 create_backup
 sh "$0" stop > "$D/stock-stop.log" 2>&1 || fail 'Cannot stop custom cooling'
 mode=$2;smart=0;[ "$mode" != 4 ] || smart=1
 put smart_fan_mode_switch "$smart" && put fan_mode "$mode" || fail 'Stock fan mode could not be applied'
 echo 'OK Stock fan mode selected'
 ;;
start2|update2)
 [ ! -f "$D/fan-screen-off" ] || fail 'Screen is off; OEM Smart cooling retained'
 [ "$#" -eq 2 ] && valid_token "$2" || fail 'Invalid session token'
 read -r kind zone off on full low high manual points range ramp_mode ramp_rate extra < "$(dirname "$0")/curve.cfg" || fail 'Curve configuration is missing'
 [ -z "${extra:-}" ] || fail 'Unexpected curve fields'
 ramp_mode=${ramp_mode:-off};ramp_rate=${ramp_rate:-5};valid_ramp "$ramp_mode" "$ramp_rate" || fail 'Invalid fan ramp'
 range=${range:-standard};case "$range" in standard) min_speed=50;max_speed=70;; extended) min_speed=10;max_speed=100;; *) fail 'Invalid fan range';; esac
 case "$kind" in curve|manual) ;; *) fail 'Invalid curve mode';; esac
 for n in "$off" "$on" "$full" "$low" "$high" "$manual"; do number "$n" || fail 'Invalid curve configuration';done
 valid_temperature_source "$zone" && [ "$manual" -ge "$min_speed" ] && [ "$manual" -le "$max_speed" ] || fail 'Invalid sensor or manual speed'
 valid_points "$points" "$range" || fail 'Invalid curve points'
 fan_gate
 [ "$(cat /sys/class/gpio5_pwm2/period)" = 50000 ] || fail 'Unexpected fan PWM period'
 read_temperature "$zone" >/dev/null || fail 'Temperature sensor unavailable'
 if [ "$OP" = start2 ]; then
  started=$(RAVEN_FAN_POINTS="$points" RAVEN_FAN_RAMP="$ramp_mode" RAVEN_FAN_RATE="$ramp_rate" sh "$0" start "$2" "$kind" "$zone" 45 50 75 50 70 "$manual" "$range") || fail "$started"
 else
  [ "$(cat "$R/token" 2>/dev/null)" = "$2" ] && [ ! -f "$R/stop" ] || fail 'Fan session ended'
 fi
 printf '%s %s %s %s %s %s %s %s %s %s %s %s\n' "$kind" "$zone" 45 50 75 50 70 "$manual" "$points" "$range" "$ramp_mode" "$ramp_rate" > "$R/config.tmp" && mv "$R/config.tmp" "$R/config" || fail 'Cannot update protected curve'
 echo 'OK Cooling profile applied'
 ;;
backup-create)
 create_backup
 catalog=$D/stock-fan-v1
 if [ ! -d "$catalog" ]; then
  umask 077;mkdir "$catalog.pending" || fail 'Incomplete stock fan catalog retained'
  printf 'model=%s\nbuild=%s\nQuiet=1\nSmart=4\nSport=5\n' "$model" "$(getprop ro.build.display.id)" > "$catalog.pending/modes"
  if [ "$model" = Odin2 ]; then printf 'period=50000\nQuiet duty=5000\nSport duty=25000\nSmart uses stock temperature algorithm; no editable firmware curve file\n' >> "$catalog.pending/modes";fi
  (cd "$catalog.pending" && sha256sum modes > SHA256SUMS) && mv "$catalog.pending" "$catalog" || fail 'Cannot retain stock fan catalog'
 fi
 (cd "$catalog" && sha256sum -c SHA256SUMS >/dev/null 2>&1) || fail 'Stock fan catalog integrity check failed'
 echo "OK Recovery backup ready: $(cat "$B/created")"
 ;;
backup-status)
 validate_backup "$B"
 echo "OK Recovery backup ready: $(cat "$B/created")"
 ;;
backup-firmware)
 # Read provenance even when a changed interface prevents recovery validation.
 [ -d "$B" ] && [ ! -L "$B" ] && [ "$(stat -c %u "$B")" = 0 ] || fail 'Recovery backup missing'
 (cd "$B" && sha256sum -c SHA256SUMS >/dev/null 2>&1) || fail 'Recovery backup integrity check failed'
 echo "OK $(cat "$B/build")"
 ;;
fan-recover)
 validate_backup "$B"
 sh "$0" stop > "$D/recovery-stop.log" 2>&1 || fail 'Stop the current fan session before recovery'
 [ ! -d "$R" ] || fail 'Fan session stop is not confirmed'
 if ! { restore_key "$B/fan_speed" fan_speed && restore_key "$B/smart_fan_mode_switch" smart_fan_mode_switch && restore_key "$B/fan_mode" fan_mode; }; then put fan_mode 4 || true;fail 'Fan recovery failed; automatic cooling requested and backup retained';fi
 echo 'OK Fan settings restored from setup backup'
 ;;
probe)
 fan_gate
 mode=$(get fan_mode);speed=$(get fan_speed)
 case "$mode" in null|0|1|4|5|6) ;; *) fail 'Unrecognized OEM fan mode';; esac
 [ "$(cat /sys/class/gpio5_pwm2/period)" = 50000 ] || fail 'Unexpected fan PWM period'
 echo "OK model=$model sdk=$sdk lighting=$lighting fan_mode=$mode fan_speed=$speed side_left=$(get left_handle_light_enabled) side_right=$(get right_handle_light_enabled) SELinux=$(getenforce)"
 ;;
start)
 [ ! -f "$D/fan-screen-off" ] || fail 'Screen is off; OEM Smart cooling retained'
 fan_gate
 [ "$(cat /sys/class/gpio5_pwm2/period)" = 50000 ] || fail 'Unexpected fan PWM period'
 [ "$#" -eq 10 ] || [ "$#" -eq 11 ] || fail 'Invalid session parameters'
 token=$2;kind=$3;zone=$4;off=$5;on=$6;full=$7;low=$8;high=$9;manual=${10}
 range=${11:-standard};case "$range" in standard) min_speed=50;max_speed=70;; extended) min_speed=10;max_speed=100;; *) fail 'Invalid fan range';; esac
 valid_token "$token" || fail 'Invalid session token'
 for n in "$off" "$on" "$full" "$low" "$high" "$manual"; do number "$n" || fail 'Non-numeric policy'; done
 valid_temperature_source "$zone" && [ "$off" -ge 35 ] && [ "$on" -ge 40 ] && [ "$off" -lt "$on" ] && [ "$on" -lt "$full" ] && [ "$full" -le 78 ] || fail 'Invalid temperature curve'
 [ "$low" -ge 50 ] && [ "$low" -le "$high" ] && [ "$high" -le 70 ] && [ "$manual" -ge "$min_speed" ] && [ "$manual" -le "$max_speed" ] || fail 'Invalid PWM range'
 case "$kind" in curve|manual) ;; *) fail 'Invalid control mode';; esac
 read_temperature "$zone" >/dev/null || fail 'Selected temperature sensor is unavailable'
 umask 077
 mkdir -p "$D" || fail 'Cannot create session directory'
 chmod 700 "$D" || fail 'Cannot protect session directory'
 mkdir "$R" 2>/dev/null || fail 'A session or recovery journal already exists. Stop and restore it first.'
 reason=start-failed
 trap cleanup EXIT INT TERM
 snapshot "$R/mode" fan_mode && snapshot "$R/speed" fan_speed && snapshot "$R/smart" smart_fan_mode_switch || fail 'Cannot snapshot stock settings'
 printf '%s' "$token" > "$R/token"
 initial_points=${RAVEN_FAN_POINTS:--};ramp_mode=${RAVEN_FAN_RAMP:-off};ramp_rate=${RAVEN_FAN_RATE:-5}
 valid_ramp "$ramp_mode" "$ramp_rate" || fail 'Invalid fan ramp'
 [ "$initial_points" = - ] || valid_points "$initial_points" "$range" || fail 'Invalid initial curve'
 printf '%s %s %s %s %s %s %s %s %s %s %s %s\n' "$kind" "$zone" "$off" "$on" "$full" "$low" "$high" "$manual" "$initial_points" "$range" "$ramp_mode" "$ramp_rate" > "$R/config"
 now > "$R/lease"
 cp "$0" "$D/hardware.sh" && chmod 700 "$D/hardware.sh" || fail 'Cannot stage session controller'
 # The protected root-owned copy is the only background executable.
 nohup sh "$D/hardware.sh" loop "$token" </dev/null >"$D/loop.log" 2>&1 &
 pid=$!;echo "$pid" > "$R/pid"
 kill -0 "$pid" 2>/dev/null || fail 'Controller did not start'
 trap - EXIT INT TERM
 echo 'OK Session started; waiting for sensor validation'
 ;;
lease)
 [ "$#" -eq 2 ] && valid_token "$2" && [ "$(cat "$R/token" 2>/dev/null)" = "$2" ] || fail 'Session ended'
 [ ! -f "$R/stop" ] || fail 'Session is stopping'
 now > "$R/lease.tmp" && mv "$R/lease.tmp" "$R/lease" || fail 'Cannot renew lease'
 echo "OK $(cat "$R/status" 2>/dev/null)"
 ;;
loop)
 [ "$#" -eq 2 ] && valid_token "$2" && [ "$(cat "$R/token" 2>/dev/null)" = "$2" ] || fail 'Invalid background session'
 read -r kind zone off on full low high manual points range ramp_mode ramp_rate extra < "$R/config"
 reason=controller-error
 trap cleanup EXIT
 trap 'if [ -f "$D/fan-screen-off" ];then reason=screen-off;else reason=stopped;fi;exit 0' INT TERM
 touch "$R/armed"
 was=0;last_start=0;expected_mode=;expected_speed=;output_mismatch=0;previous_percent=0;ramp_last_time=
 while :; do
  [ ! -f "$D/fan-screen-off" ] || { reason=screen-off;exit 0; }
  [ ! -f "$R/stop" ] || { reason=stopped; exit 0; }
  [ "$(am get-current-user 2>/dev/null)" = 0 ] || { reason=user-changed; exit 0; }
  if [ -n "$expected_mode" ] && { [ "$(get fan_mode)" != "$expected_mode" ] || [ "$(get fan_speed)" != "$expected_speed" ] || [ "$(get smart_fan_mode_switch)" = 1 ]; }; then reason=system-control-changed;exit 0;fi
  read -r kind zone off on full low high manual points range ramp_mode ramp_rate extra < "$R/config" || { reason=invalid-policy;exit 0; }
  ramp_mode=${ramp_mode:-off};ramp_rate=${ramp_rate:-5};valid_ramp "$ramp_mode" "$ramp_rate" || { reason=invalid-policy;exit 0; }
  range=${range:-standard};case "$range" in standard) min_speed=50;max_speed=70;; extended) min_speed=10;max_speed=100;; *) reason=invalid-policy;exit 0;; esac
  number "$manual" && [ "$manual" -ge "$min_speed" ] && [ "$manual" -le "$max_speed" ] && [ -z "${extra:-}" ] || { reason=invalid-policy;exit 0; }
  [ "${points:-}" != - ] || points=
  if [ -n "${points:-}" ]; then valid_points "$points" "$range" || { reason=invalid-policy;exit 0; };fi
  [ "$(cat /sys/class/gpio5_pwm2/period)" = 50000 ] || { reason=pwm-period-changed;exit 0; }
  # Game Assistant can use the OEM fan provider without changing the global
  # mode. Give stock writes time to settle, then yield on persistent changes.
  if [ "$model" = Odin3 ] && [ -n "$expected_mode" ]; then
   actual_state=$(cat /sys/class/gpio5_pwm2/state 2>/dev/null)
   actual_duty=$(cat /sys/class/gpio5_pwm2/duty 2>/dev/null)
   if { [ "$expected_mode" = 0 ] && [ "$actual_state" = 0 ]; } ||
      { [ "$expected_mode" = 6 ] && [ "$actual_state" = 1 ] && [ "$actual_duty" = "$expected_speed" ]; }; then
    output_mismatch=0
   else
    output_mismatch=$((output_mismatch+1))
    [ "$output_mismatch" -lt 2 ] || { reason=system-control-changed;exit 0; }
   fi
  fi
  time=$(now);lease=$(cat "$R/lease" 2>/dev/null)
  number "$time" && number "$lease" || { reason=lease-invalid; exit 0; }
  [ "$((time-lease))" -le 15 ] && [ "$time" -ge "$lease" ] || { reason=app-lease-expired; exit 0; }
  temp=$(read_temperature "$zone") || { reason=sensor-unavailable; exit 0; }
  [ "$temp" -gt 0 ] && [ "$temp" -lt 80 ] || { reason=temperature-fallback; exit 0; }
  case "$zone" in gpu-max|battery)
   safety=$(read_temperature cpu-max) || { reason=cpu-sensor-unavailable;exit 0; }
   [ "$safety" -gt 0 ] && [ "$safety" -lt 80 ] || { reason=temperature-fallback;exit 0; }
  ;;esac
  if [ "$output_mismatch" -gt 0 ]; then sleep 3;continue;fi
  if [ "$kind" = manual ]; then percent=$manual
  elif [ -n "${points:-}" ]; then percent=$(points_percent)
  elif [ "$temp" -le "$off" ] || { [ "$was" -eq 0 ] && [ "$temp" -lt "$on" ]; }; then percent=0
  elif [ "$temp" -le "$on" ]; then percent=$low
  elif [ "$temp" -ge "$full" ]; then percent=$high
  else percent=$((low+(high-low)*(temp-on)/(full-on))); fi
  number "$percent" && [ "$percent" -le "$max_speed" ] && { [ "$percent" -eq 0 ] || [ "$percent" -ge "$min_speed" ]; } || { reason=invalid-output;exit 0; }
  # Once running, avoid cycling the motor for at least 20 seconds.
  if [ "$percent" -eq 0 ] && [ "$was" -eq 1 ] && [ "$((time-last_start))" -lt 20 ]; then percent=$low; fi
  if [ -z "$ramp_last_time" ];then elapsed=3;else elapsed=$((time-ramp_last_time));fi
  [ "$elapsed" -ge 0 ] || { reason=clock-invalid;exit 0; }
  [ "$elapsed" -le 15 ] || elapsed=15
  percent=$(ramp_percent);previous_percent=$percent;ramp_last_time=$time
  [ ! -f "$D/fan-screen-off" ] || { reason=screen-off;exit 0; }
  touch "$R/armed"
  put smart_fan_mode_switch 0 || exit 1
  if [ "$percent" -eq 0 ]; then
   [ "$(get fan_mode)" = 0 ] || put fan_mode 0 || exit 1
   was=0
  else
   [ "$was" -ne 0 ] || last_start=$time
   duty=$((percent*500))
   [ "$(get fan_speed)" = "$duty" ] || put fan_speed "$duty" || exit 1
   [ "$(get fan_mode)" = 6 ] || put fan_mode 6 || exit 1
   was=1
  fi
  if [ "$percent" -eq 0 ]; then expected_mode=0;expected_speed=$(get fan_speed);else expected_mode=6;expected_speed=$duty;fi
  # Lease and diagnostics must see a complete sample while the loop publishes.
  printf '%s°C · fan speed %s%%' "$temp" "$percent" > "$R/status.tmp" &&
   mv "$R/status.tmp" "$R/status" || { reason=status-write-failed; exit 0; }
  sleep 3
 done
 ;;
stop)
 if [ -d "$R" ]; then
  if [ -f "$R/recovery" ]; then reason=stopped;cleanup; fi
  touch "$R/stop"
  pid=$(cat "$R/pid" 2>/dev/null || true);token=$(cat "$R/token" 2>/dev/null || true)
  if number "$pid" && valid_token "$token" && tr '\000' ' ' < "/proc/$pid/cmdline" 2>/dev/null | grep -Fq "$D/hardware.sh loop $token"; then
   kill -TERM "$pid" 2>/dev/null || true
  elif ! number "$pid" || [ ! -d "/proc/$pid" ]; then reason=stopped;cleanup; fi
  count=0
  while [ -d "$R" ] && [ ! -f "$R/recovery" ] && [ "$count" -lt 50 ]; do sleep 0.1;count=$((count+1));done
  [ ! -d "$R" ] || fail "Stop not confirmed: $(cat "$R/status" 2>/dev/null). Original settings retained; retry Stop & restore."
 fi
 echo "OK No active fan session | $(cat "$D/last-result" 2>/dev/null)"
 ;;
status)
 if [ -d "$R" ]; then echo "OK $(cat "$R/status" 2>/dev/null)";else echo "OK Inactive | $(cat "$D/last-result" 2>/dev/null)";fi
 ;;
light-segments-probe|light-segments|light-segments-sleep)
 [ "$lighting" = rings ] || fail 'Individual ring segments require compatible Odin 3 controllers'
 stage_segments
 if [ "$OP" = light-segments-probe ]; then "$D/ring-segments" probe;exit $?;fi
 if [ "$OP" = light-segments-sleep ]; then "$D/ring-segments" 000000000000000000000000000000000000000000000000 0,0;exit $?;fi
 { [ "$#" -eq 3 ] || [ "$#" -eq 4 ]; } && [ "${#2}" -eq 48 ] || fail 'Invalid segment colors'
 chase_positions=${4:-}
 case "$chase_positions" in ''|frame|[0-3s],[0-3s]) ;; *) fail 'Invalid chase positions';; esac
 if [ "$chase_positions" = frame ]; then
  frame_file=${0%/*}/segment-output.txt
  [ -f "$frame_file" ] && [ ! -L "$frame_file" ] || fail 'Ring animation frame missing'
  output_frame=$(cat "$frame_file")
  [ "${#output_frame}" -eq 48 ] || fail 'Invalid ring animation frame'
  case "$output_frame" in *[!0-9A-Fa-f]*) fail 'Invalid ring animation frame';; esac
 fi
 case "$2" in *[!0-9A-Fa-f]*) fail 'Invalid segment colors';; esac
 case "$3" in 0,0|0,1|1,0|1,1) ;; *) fail 'Invalid ring enables';; esac
 # Empty rings must remain off in OEM wake settings, not merely in PWM output.
 left_rgb=$(printf '%s' "$2" | cut -c1-24);right_rgb=$(printf '%s' "$2" | cut -c25-48)
 left_on=${3%,*};right_on=${3#*,}
 [ "$left_rgb" != 000000000000000000000000 ] || left_on=0
 [ "$right_rgb" != 000000000000000000000000 ] || right_on=0
 set -- "$1" "$2" "$left_on,$right_on"
 "$D/ring-segments" probe >/dev/null || fail 'Compatible segment controllers unavailable'
 save_lighting
  # Enabling the stock mask queues asynchronous whole-ring driver writes.
 # Let that transition settle before replacing the PWM channels; picker gestures
 # with an unchanged mask avoid both the stock write and this transition delay.
 old_mask=$(get joystick_light_enabled)
 old_colors=$(get joystick_led_light_picker_color)
 expected_colors='#000000,#000000'
 if [ "$old_colors" != "$expected_colors" ]; then
  put joystick_led_light_picker_color "$expected_colors" || fail 'Cannot protect segment wake color'
 fi
 expected_brightness=$(get led_light_brightness_percent)
 if [ "$old_mask" != "$3" ]; then
  put joystick_light_enabled "$3" || fail 'Cannot set ring enables'
 fi
 if [ "$old_mask" != "$3" ] || [ "$old_colors" != "$expected_colors" ]; then sleep 0.25;fi
 [ "$(get joystick_light_enabled)" = "$3" ] && [ "$(get joystick_led_light_picker_color)" = "$expected_colors" ] && [ "$(get led_light_brightness_percent)" = "$expected_brightness" ] || fail 'Stock lighting changed; retry the segment profile'
 if [ "$chase_positions" = frame ]; then
  result=$("$D/ring-segments" "$output_frame" "$3") || { put joystick_light_enabled '0,0' >/dev/null;fail 'Segment write failed; lights turned off'; }
 elif [ -n "$chase_positions" ]; then
  result=$("$D/ring-segments" chase "$2" "$3" "$chase_positions") || { put joystick_light_enabled '0,0' >/dev/null;fail 'Segment write failed; lights turned off'; }
 else
  result=$("$D/ring-segments" "$2" "$3") || { put joystick_light_enabled '0,0' >/dev/null;fail 'Segment write failed; lights turned off'; }
 fi
 echo "$result"
 ;;
light-stock-colors)
 [ "$lighting" = rings ] && [ "$#" -eq 2 ] || fail 'Odin 3 stock color required'
 if [ "$2" != null ]; then
  printf '%s\n' "$2" | awk '$0 !~ /^#[0-9A-Fa-f]+,#[0-9A-Fa-f]+$/ || length($0)!=15 || index($0,",")!=8 {exit 1}' || fail 'Invalid stock ring colors'
 fi
 if [ "$(get joystick_led_light_picker_color)" = '#000000,#000000' ]; then
  if [ "$2" = null ]; then
   settings --user 0 delete system joystick_led_light_picker_color >/dev/null 2>&1 && [ "$(get joystick_led_light_picker_color)" = null ] || fail 'Cannot restore default stock colors'
  else put joystick_led_light_picker_color "$2" || fail 'Cannot restore stock colors';fi
 fi
 # A null/default setting may not trigger an OEM RGB write. Replace the whole
 # driver frame explicitly, including previously disabled channel groups.
 colors=$(get joystick_led_light_picker_color);level=$(get led_light_brightness_percent);mask=$(get joystick_light_enabled)
 [ "$colors" != null ] || colors='#2BE0D8,#2BE0D8'
 [ "$level" != null ] || level=0.5
 [ "$mask" != null ] || mask=0,0
 printf '%s\n' "$colors" | awk '$0 !~ /^#[0-9A-Fa-f]+,#[0-9A-Fa-f]+$/ || length($0)!=15 || index($0,",")!=8 {exit 1}' || fail 'Invalid current stock colors'
 printf '%s\n' "$level" | awk '$0 !~ /^[0-9]+([.][0-9]+)?$/ || $0+0>1 {exit 1}' || fail 'Invalid current stock brightness'
 case "$mask" in 0,0|0,1|1,0|1,1) ;; *) fail 'Invalid current stock enables';; esac
 signature="$(get joystick_led_light_picker_color)|$(get led_light_brightness_percent)|$(get joystick_light_enabled)"
 packed=''
 for hex in "${colors%,*}" "${colors#*,}";do
  hex=${hex#\#};r=${hex%????};g=${hex#??};g=${g%??};b=${hex#????}
  rgb=$(awk -v r="$((0x$r))" -v g="$((0x$g))" -v b="$((0x$b))" -v f="$level" 'BEGIN {printf "%02X%02X%02X",r*f,g*f,b*f}') || fail 'Cannot build stock frame'
  packed="$packed$rgb$rgb$rgb$rgb"
 done
 stage_segments
 sleep 0.3
 [ "$signature" = "$(get joystick_led_light_picker_color)|$(get led_light_brightness_percent)|$(get joystick_light_enabled)" ] || fail 'Stock settings changed during handoff; retry'
 "$D/ring-segments" stock "$packed" "$mask" || fail 'Cannot restore full stock ring frame'
 echo 'OK Stock color retained'
 ;;
light-ring-enable)
 [ "$lighting" = rings ] && [ "$#" -eq 3 ] || fail 'Odin 3 ring settings required'
 case "$3" in 0|1) ;; *) fail 'Invalid enable value';; esac
 mask=$(get joystick_light_enabled)
 case "$mask" in 0,0|0,1|1,0|1,1) ;; null) mask=0,0;; *) fail 'Invalid ring enables';; esac
 case "$2" in
  left) mask="$3,${mask#*,}";;
  right) mask="${mask%,*},$3";;
  both) mask="$3,$3";;
  *) fail 'Unknown stick ring';;
 esac
 save_lighting
 put joystick_light_enabled "$mask" || fail 'Could not change ring enables'
 echo 'OK Ring enables applied'
 ;;
light-ring|light-ring-restore)
 [ "$lighting" = rings ] && [ "$#" -eq 4 ] || fail 'Odin 3 ring settings required'
 if [ "$OP" = light-ring ]; then
  ring=$2;rgb=$3;level=$4
  case "$ring" in 0|1) ;; *) fail 'Unknown stick ring';; esac
  case "$rgb" in *[!0-9a-fA-F]*) fail 'Invalid RGB color';; esac
  [ "${#rgb}" -eq 6 ] && number "$level" && [ "$level" -le 100 ] || fail 'Invalid ring color or brightness'
  colors=$(get joystick_led_light_picker_color)
  mask=$(get joystick_light_enabled)
  brightness=$(get led_light_brightness_percent)
  [ "$colors" != null ] || colors='#000000,#000000'
  [ "$mask" != null ] || mask=0,0
  [ "$brightness" != null ] || brightness=1.00
 else
  colors=$2;brightness=$3;mask=$4
 fi
 if [ "$colors" != null ]; then
  printf '%s\n' "$colors" | awk '$0 !~ /^#[0-9A-Fa-f]+,#[0-9A-Fa-f]+$/ || length($0)!=15 || index($0,",")!=8 {exit 1}' || fail 'Invalid ring colors'
 fi
 if [ "$brightness" != null ]; then
  printf '%s\n' "$brightness" | awk '$0 !~ /^[0-9]+([.][0-9]+)?$/ || $0+0>1 {exit 1}' || fail 'Invalid ring brightness'
 fi
 case "$mask" in null|0,0|0,1|1,0|1,1) ;; *) fail 'Invalid ring enables';; esac
 if [ "$OP" = light-ring ]; then
  # The OEM applies one multiplier to both colors. Bake it into the other
  # ring first so changing this ring does not change its visible brightness.
  if [ "$ring" = 0 ]; then other=${colors#*,};else other=${colors%,*};fi
  scale_rgb() {
   hex=$1; factor=$2
   r=${hex%????};g=${hex#??};g=${g%??};b=${hex#????}
   awk -v r="$((0x$r))" -v g="$((0x$g))" -v b="$((0x$b))" -v f="$factor" 'BEGIN {printf "#%02X%02X%02X",r*f,g*f,b*f}'
  }
  scaled=$(scale_rgb "$rgb" "$(awk -v n="$level" 'BEGIN {print n/100}')") || fail 'Cannot scale ring'
  other=$(scale_rgb "${other#\#}" "$brightness") || fail 'Cannot preserve other ring'
  if [ "$ring" = 0 ]; then colors="$scaled,$other";mask="1,${mask#*,}"
  else colors="$other,$scaled";mask="${mask%,*},1";fi
  brightness=1.00
  save_lighting
 fi
 for pair in "joystick_led_light_picker_color:$colors" "led_light_brightness_percent:$brightness" "joystick_light_enabled:$mask"; do
  key=${pair%%:*};value=${pair#*:}
  [ "$(get "$key")" != "$value" ] || continue
  if [ "$value" = null ]; then
   settings --user 0 delete system "$key" >/dev/null 2>&1 && [ "$(get "$key")" = null ] || fail 'Could not restore ring settings'
  else
   put "$key" "$value" || fail 'Could not apply ring settings'
  fi
 done
 echo 'OK Ring settings applied'
 ;;
light)
 [ "$#" -ge 4 ] && [ "$#" -le 6 ] || fail 'Invalid lighting request'
 left=$2;right=$3;brightness=$4;side=${5:-keep};mask=${6:-1,1}
 case "$mask" in 0,0|0,1|1,0|1,1) ;; *) fail 'Invalid ring enables';; esac
 [ "$#" -ne 6 ] || [ "$lighting" = rings ] || fail 'Ring mask requires Odin 3' 
 case "$side" in keep|on|off) ;; *) fail 'Invalid side-light request';; esac
 [ "$lighting" = shared ] || [ "$side" = keep ] || fail 'Side-light control is supported on Odin 2 firmware 400 only'
 [ "${#left}" = 6 ] && [ "${#right}" = 6 ] || fail 'Use six-digit RGB colors'
 case "$left$right" in *[!0-9a-fA-F]*) fail 'Invalid RGB color';; esac
 number "$brightness" && [ "$brightness" -le 100 ] || fail 'Invalid brightness'
 [ "$lighting" != shared ] || [ "$left" = "$right" ] || fail 'Odin 2 firmware 400 uses one shared stock color for both rings'
 [ -e /sys/class/sn3112l/led/brightness ] && [ -e /sys/class/sn3112r/led/brightness ] || fail 'Expected ring-light interfaces not found'
 save_lighting
 # Only two stock ring settings; no undocumented channel/index writes.
 value=$(awk "BEGIN {printf \"%.2f\", $brightness/100}")
 if [ "$lighting" = shared ]; then
  color=$((0xFF$left-4294967296))
  put led_light_picker_color "$color" && put led_light_brightness_percent "$value" && put right_joystick_light_enabled 1 && put left_joystick_light_enabled 1 || fail 'Lighting settings write failed; restore the snapshot'
  case "$side" in
   on) put right_handle_light_enabled 1 && put left_handle_light_enabled 1 || fail 'Side-light enable failed; restore the snapshot';;
   off) put right_handle_light_enabled 0 && put left_handle_light_enabled 0 || fail 'Side-light disable failed; restore the snapshot';;
  esac
  echo "OK Shared ring color applied through stock settings. Side lights: $side. Enabled side lights share the stick color and brightness. side_left=$(get left_handle_light_enabled) side_right=$(get right_handle_light_enabled)"
 else
  put joystick_led_light_picker_color "#$left,#$right" && put led_light_brightness_percent "$value" && put joystick_light_enabled "$mask" || fail 'Lighting settings write failed; restore the snapshot'
  echo 'OK Left and right ring colors applied through stock settings'
 fi
 ;;
light-zones-fast)
 [ "$lighting" = shared ] && [ "$#" -eq 12 ] && [ "${10}" = keep ] || fail 'Invalid fast Odin2 frame'
 helper=${0%/*}/odin2-zones
 [ -f "$helper" ] && [ ! -L "$helper" ] || fail 'Odin2 frame helper missing'
 mkdir -p "$D" && chmod 700 "$D" || fail 'Cannot protect frame helper'
 [ ! -L "$D/odin2-zones" ] && [ ! -L "$D/odin2-zones.new" ] || fail 'Unsafe frame helper path'
 cp "$helper" "$D/odin2-zones.new" && chmod 700 "$D/odin2-zones.new" && mv "$D/odin2-zones.new" "$D/odin2-zones" || fail 'Cannot stage frame helper'
 side=on;save_lighting
 result=$("$D/odin2-zones" "$2" "$3" "$4" "$5" "$6" "$7" "$8" "$9" "${11}" "${12}") || fail "$result"
 echo groups > "$D/lights/direct"
 active=1;[ "${11}" != 0000 ] || active=0
 echo "$active" > "$D/lights/active-l";echo "$active" > "$D/lights/active-r"
 echo "$result"
 ;;
light-zones-prepare|light-zones-sleep)
 [ "$lighting" = shared ] && [ "$#" -eq 1 ] || fail 'Odin 2 LED lifecycle operation required'
 if [ "$OP" = light-zones-prepare ]; then
  # Snapshot both side flags even when the frame uses an explicit power mask.
  side=on
  save_lighting
  if [ "$(get led_light_picker_color)" != -16777216 ]; then
   put led_light_picker_color -16777216 || fail 'Cannot protect LED wake color'
   sleep 0.25
  fi
 else
  echo 0 > /sys/class/sn3112l/led/enable && echo 0 > /sys/class/sn3112r/led/enable || fail 'Cannot blank LEDs for standby'
 fi
 echo 'OK LED lifecycle ready'
 ;;
light-zones|light-groups)
 [ "$OP" != light-groups ] || [ "$#" -eq 11 ] || [ "$#" -eq 12 ] || fail 'Invalid fast-group request'
 [ "$lighting" = shared ] || fail 'Four-zone lighting requires Odin 2 firmware 400'
 [ "$#" -eq 7 ] || [ "$#" -eq 10 ] || [ "$#" -eq 11 ] || [ "$#" -eq 12 ] || fail 'Invalid four-zone lighting request'
 left=$2;right=$3;handle_left=$4;handle_right=$5;brightness=$6
 rings=on
 mask=
 if [ "$#" -ge 11 ]; then
  case "${11}" in
   on|off) rings=${11};mask=${12:-};;
   *) [ "$OP" = light-zones ] && [ "$#" -eq 11 ] || fail 'Invalid analog-light request';mask=${11};;
  esac
 fi
 case "$mask" in ''|[01][01][01][01]) ;; *) fail 'Invalid LED mask';; esac
 case "$rings" in on|off) ;; *) fail 'Invalid analog-light request';; esac
 if [ "$#" -ge 10 ]; then right_b=$7;handle_left_b=$8;handle_right_b=$9;side=${10};else right_b=$brightness;handle_left_b=$brightness;handle_right_b=$brightness;side=$7;fi
 for color in "$left" "$right" "$handle_left" "$handle_right"; do
  [ "${#color}" = 6 ] || fail 'Use six-digit RGB colors'
  case "$color" in *[!0-9a-fA-F]*) fail 'Invalid RGB color';; esac
 done
 for level in "$brightness" "$right_b" "$handle_left_b" "$handle_right_b"; do number "$level" && [ "$level" -le 100 ] || fail 'Invalid brightness';done
 case "$side" in keep|on|off) ;; *) fail 'Invalid side-light request';; esac
 if [ "$OP" = light-groups ]; then case "$side" in on|off) ;; *) fail 'Fast groups require an explicit side state';; esac;fi
 [ -w /sys/class/sn3112l/led/brightness ] && [ -w /sys/class/sn3112r/led/brightness ] || fail 'Expected writable lighting interfaces not found'
 save_lighting
 touch "$D/lights/direct" || fail 'Cannot retain direct-lighting recovery marker'
 if [ "$OP" = light-groups ] || [ -n "$mask" ]; then
  case "$side" in on|off) ;; *) [ -n "$mask" ] || fail 'Fast groups require an explicit side state';; esac
  [ -w /sys/class/sn3112l/led/enable ] && [ -w /sys/class/sn3112r/led/enable ] || fail 'Expected writable lighting enables not found'
  # Persist the mask the OEM reapplies on wake. A hardware-only mask is lost on
  # standby, leaving Raven's cached switches inconsistent with the real lights.
  ring_enable=0;[ "$rings" = on ] && ring_enable=1
  side_enable=0;[ "$side" = on ] && side_enable=1
  if [ -z "$mask" ]; then mask="$ring_enable$ring_enable$side_enable$side_enable";fi
  left_on=${mask%???};right_on=${mask#?};right_on=${right_on%??}
  handle_left_on=${mask%?};handle_left_on=${handle_left_on#??};handle_right_on=${mask#???}
  changed=0
  for key in left_joystick_light_enabled right_joystick_light_enabled left_handle_light_enabled right_handle_light_enabled; do
   case "$key" in
    left_joystick*) wanted=$left_on;;
    right_joystick*) wanted=$right_on;;
    left_handle*) wanted=$handle_left_on;;
    right_handle*) wanted=$handle_right_on;;
   esac
   if [ "$(get "$key")" != "$wanted" ]; then
    put "$key" "$wanted" || fail 'Group state persistence failed; recovery retained'
    changed=1
   fi
  done
  # Shared-color profiles already match the OEM observer's output. Only truly
  # independent colors need its repaint to settle before our final zone write.
  compatible=1;stock_color=$(get led_light_picker_color);stock_level=$(get led_light_brightness_percent)
  for zone in "$left:$brightness:$left_on" "$right:$right_b:$right_on" "$handle_left:$handle_left_b:$handle_left_on" "$handle_right:$handle_right_b:$handle_right_on"; do
   zone_on=${zone##*:};[ "$zone_on" = 1 ] || continue
   zone_color=${zone%%:*};rest=${zone#*:};zone_level=${rest%%:*}
   [ "$stock_color" = "$((0xFF$zone_color-4294967296))" ] || compatible=0
   awk -v stock="$stock_level" -v percent="$zone_level" 'BEGIN {exit !(stock ~ /^[0-9]+([.][0-9]+)?$/ && stock*100==percent)}' || compatible=0
  done
  if [ "$changed" = 1 ] && [ "$compatible" = 0 ]; then sleep 1;fi
  echo groups > "$D/lights/direct" || fail 'Cannot retain fast-group state'
  active=0
  if [ "$mask" != 0000 ]; then
   active=1
   echo 1 > /sys/class/sn3112l/led/enable && echo 1 > /sys/class/sn3112r/led/enable || fail 'Fast-group enable failed; recovery retained'
  fi
  [ "$left_on" = 1 ] || left=000000
  [ "$right_on" = 1 ] || right=000000
  [ "$handle_left_on" = 1 ] || handle_left=000000
  [ "$handle_right_on" = 1 ] || handle_right=000000
  write_zone /sys/class/sn3112l/led/brightness 1 "$handle_left" "$handle_left_b" && write_zone /sys/class/sn3112l/led/brightness 2 "$left" "$brightness" && write_zone /sys/class/sn3112r/led/brightness 1 "$handle_right" "$handle_right_b" && write_zone /sys/class/sn3112r/led/brightness 2 "$right" "$right_b" || fail 'Fast-group color write failed; recovery retained'
  if [ "$active" = 0 ]; then
   echo 0 > /sys/class/sn3112l/led/enable && echo 0 > /sys/class/sn3112r/led/enable || fail 'Fast-group disable failed; recovery retained'
  fi
  echo "$active" > "$D/lights/active-l";echo "$active" > "$D/lights/active-r"
  echo "OK Direct lighting mask=$mask"
  exit 0
 fi
 : > "$D/lights/direct" || fail 'Cannot retain direct-lighting recovery marker'
 value=$(awk "BEGIN {printf \"%.2f\", $brightness/100}")
 color=$((0xFF$left-4294967296))
 ring_enable=0;[ "$rings" = on ] && ring_enable=1
 put led_light_picker_color "$color" && put led_light_brightness_percent "$value" && put right_joystick_light_enabled "$ring_enable" && put left_joystick_light_enabled "$ring_enable" || fail 'Lighting enable failed; original settings retained for Restore'
 case "$side" in
  on) put right_handle_light_enabled 1 && put left_handle_light_enabled 1 || fail 'Side-light enable failed; original settings retained for Restore';;
  off) put right_handle_light_enabled 0 && put left_handle_light_enabled 0 || fail 'Side-light disable failed; original settings retained for Restore';;
 esac
 # Allow the OEM setting observers to finish before setting independent colors.
 sleep 1
 [ "$rings" = on ] || { left=000000;right=000000; }
 [ "$(get left_handle_light_enabled)" = 1 ] || handle_left=000000
 [ "$(get right_handle_light_enabled)" = 1 ] || handle_right=000000
 write_zone /sys/class/sn3112l/led/brightness 1 "$handle_left" "$handle_left_b" && write_zone /sys/class/sn3112l/led/brightness 2 "$left" "$brightness" && write_zone /sys/class/sn3112r/led/brightness 1 "$handle_right" "$handle_right_b" && write_zone /sys/class/sn3112r/led/brightness 2 "$right" "$right_b" || fail 'A color write failed; original settings retained. Use Restore lighting to recover'
 echo 1 > "$D/lights/active-l";echo 1 > "$D/lights/active-r"
 echo "OK Four-zone lighting on. side_left=$(get left_handle_light_enabled) side_right=$(get right_handle_light_enabled)"
 ;;
light-one)
 [ "$lighting" = shared ] || fail 'Individual Save requires Odin 2 firmware 400'
 [ "$#" -eq 4 ] || { [ "$#" -eq 5 ] && [ "$5" = system ]; } || fail 'Invalid single-light request'
 target=$2;color=$3;brightness=$4;side=keep
 case "$target" in 0) controller=l;group=2;; 1) controller=r;group=2;; 2) controller=l;group=1;; 3) controller=r;group=1;; *) fail 'Invalid light target';; esac
 [ "${#color}" = 6 ] || fail 'Use six-digit RGB colors'
 case "$color" in *[!0-9a-fA-F]*) fail 'Invalid RGB color';; esac
 number "$brightness" && [ "$brightness" -le 100 ] || fail 'Invalid brightness'
 node=/sys/class/sn3112$controller/led
 [ -w "$node/brightness" ] && [ -w "$node/enable" ] || fail 'Expected writable lighting interfaces not found'
 save_lighting
 touch "$D/lights/direct" || fail 'Cannot retain direct-lighting recovery marker'
 if [ "$#" -eq 5 ]; then
  # An OEM settings change supersedes the direct journal. Its native handler
  # enables both controllers from the left ring/side settings.
  system_active=0
  if [ "$(get left_joystick_light_enabled)" = 1 ] || [ "$(get left_handle_light_enabled)" = 1 ]; then system_active=1;fi
  echo "$system_active" > "$D/lights/active-l";echo "$system_active" > "$D/lights/active-r"
  echo groups > "$D/lights/direct" || fail 'Cannot retain controller state'
 fi
 active=0
 if [ "$(get left_joystick_light_enabled)" = 1 ] || [ "$(get left_handle_light_enabled)" = 1 ] || [ "$(cat "$D/lights/active-$controller" 2>/dev/null)" = 1 ]; then active=1;fi
 if [ "$(cat "$D/lights/direct" 2>/dev/null)" = groups ]; then active=$(cat "$D/lights/active-$controller" 2>/dev/null);[ "$active" = 1 ] || active=0;fi
 if [ "$active" = 0 ]; then
  # Re-enabling an off controller must not revive its other old color.
  echo 1 > "$node/enable" || fail 'Selected-light enable failed; original settings retained'
  other=$((3-group))
  write_zone "$node/brightness" "$other" 000000 || fail 'Cannot keep the other light off; original settings retained'
 fi
 write_zone "$node/brightness" "$group" "$color" || fail 'Selected-light write failed; original settings retained for Restore'
 echo 1 > "$D/lights/active-$controller" || fail 'Cannot retain selected-light state'
 echo 'OK Selected light color applied'
 ;;
light-off)
 [ "$#" -eq 1 ] || fail 'Invalid lighting-off request'
 side=off
 save_lighting
 if [ "$lighting" = shared ]; then
  put right_handle_light_enabled 0 && put left_handle_light_enabled 0 && put right_joystick_light_enabled 0 && put left_joystick_light_enabled 0 || fail 'Lighting disable failed; original settings retained for Restore'
 else
  put joystick_light_enabled '0,0' || fail 'Lighting disable failed; original settings retained for Restore'
 fi
 if [ "$lighting" = shared ] && [ -f "$D/lights/direct" ]; then
  echo 0 > /sys/class/sn3112l/led/enable && echo 0 > /sys/class/sn3112r/led/enable || fail 'Controller disable failed; original settings retained'
  echo 0 > "$D/lights/active-l";echo 0 > "$D/lights/active-r"
 fi
 echo "OK Lighting off. Your selected colors and brightness are kept. side_left=$(get left_handle_light_enabled) side_right=$(get right_handle_light_enabled)"
 ;;
restore-light)
 if [ -d "$B" ]; then restore_backup_lights;echo "OK Lighting restored from setup backup. side_left=$(get left_handle_light_enabled) side_right=$(get right_handle_light_enabled)";exit 0;fi
 [ -d "$D/lights" ] || { echo "OK No lighting snapshot to restore side_left=$(get left_handle_light_enabled) side_right=$(get right_handle_light_enabled)";exit 0; }
 if [ "$(cat "$D/lights/format" 2>/dev/null)" = shared ]; then
  if [ -f "$D/lights/direct" ]; then
   if [ ! -d "$D/lights/handles" ]; then side=on;save_lighting;fi
   echo 0 > /sys/class/sn3112l/led/enable && echo 0 > /sys/class/sn3112r/led/enable || fail 'Controller reset failed; snapshot retained'
   # Force a stock observer transition even if the original shared color and
   # enable settings already equal the settings beneath our direct colors.
   put right_handle_light_enabled 0 && put left_handle_light_enabled 0 && put right_joystick_light_enabled 0 && put left_joystick_light_enabled 0 || fail 'Lighting reset failed; snapshot retained'
  fi
  if [ -d "$D/lights/handles" ]; then
   restore_key "$D/lights/handles/right" right_handle_light_enabled && restore_key "$D/lights/handles/left" left_handle_light_enabled || fail 'Side-light restore failed; snapshot retained'
  fi
  restore_key "$D/lights/colors" led_light_picker_color && restore_key "$D/lights/brightness" led_light_brightness_percent && restore_key "$D/lights/right" right_joystick_light_enabled && restore_key "$D/lights/left" left_joystick_light_enabled || fail 'Lighting restore failed; snapshot retained'
 else
  restore_key "$D/lights/colors" joystick_led_light_picker_color && restore_key "$D/lights/brightness" led_light_brightness_percent && restore_key "$D/lights/enabled" joystick_light_enabled || fail 'Lighting restore failed; snapshot retained'
 fi
 clear_light_journal
 echo "OK Original lighting restored side_left=$(get left_handle_light_enabled) side_right=$(get right_handle_light_enabled)"
 ;;
*) fail 'Unknown operation';;
esac



