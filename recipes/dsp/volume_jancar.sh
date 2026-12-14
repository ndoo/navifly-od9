#!/usr/bin/env bash
# Convert a unit's own volume settings to the 0-50 scale of the patched ivi-services, each file
# that is not converted yet, and reboot it: into recovery when /cache/recovery/command is
# written (the install of the package, docs/guides/repacking.md), otherwise normally (after a factory
# config import restored stock files).
# See docs/modifications/dsp/internals.md.
#
# usage: volume_jancar.sh [--restore] <unit-ip> <backup-dir>
#   unit-ip      a unit with Wi-Fi ADB and `su 0`
#   backup-dir   new or empty: receives the unit's files before conversion. With --restore, a
#                directory from an earlier run: its files go back, for the stock service
# Needs: adb, python3, sha256sum.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
RESTORE=0
[ "${1:-}" = --restore ] && { RESTORE=1; shift; }
[ $# -eq 2 ] || { sed -n 8p "$0" | cut -c3- >&2; exit 2; }
IP=$1 B=$2
A=(adb -s "${IP}:5555")
T=/data/local/tmp/od9-volume
# name on the host, path on the unit
FILES=("ivi-config.ini:/jancar/config/ivi-config.ini"
       "ivi-customer.ini:/jancar/config/ivi-customer.ini"
       "Audio.xml:/data/user_de/0/com.jancar.services/shared_prefs/Audio.xml")

die() { echo "ABORT: $*" >&2; exit 1; }

# the classes.dex of the service that ivi-services.sh builds
DEX=$(grep -oE '^echo "[0-9a-f]{64}  ' "$HERE/ivi-services.sh" | cut -c7-70)
[ ${#DEX} = 64 ] || die "no classes.dex hash in ivi-services.sh"
KEYS='^(BD37534VolumeCurve|DefaultVolumeMaster|MaxSafeVolume|MinSafeVolume|DefaultVolumeBluetooth)='

W=$(mktemp -d); trap 'rm -rf "$W"' EXIT
adb connect "${IP}:5555" >/dev/null
append=$("${A[@]}" shell "su 0 sh -c 'cat /jancar/config/config_append/* 2>/dev/null'" || true)
grep -qE "$KEYS" <<< "$append" &&
  die "a file in /jancar/config/config_append sets a volume key and would override the conversion"

if [ $RESTORE = 1 ]; then
  [ -d "$B/orig" ] || die "no $B/orig"
  src="$B/orig"
else
  [ ! -e "$B" ] || [ -z "$(ls -A "$B")" ] || die "$B is not empty"
  mkdir -p "$B/orig" "$B/new"
  for f in "${FILES[@]}"; do
    name=${f%%:*} path=${f#*:}
    if "${A[@]}" shell "su 0 sh -c 'test -f $path'"; then
      "${A[@]}" shell "su 0 cat $path" > "$B/orig/$name"
      [ -s "$B/orig/$name" ] || die "could not read $path"
    fi
  done
  [ -f "$B/orig/ivi-config.ini" ] && [ -f "$B/orig/ivi-customer.ini" ] ||
    die "the unit has no /jancar/config copies; the package's /etc copies apply"
  if grep -q '^BD37534VolumeCurve=63(0),49(1),' "$B/orig/ivi-config.ini"; then
    echo "the config files already have the 0-50 curve"
  else
    python3 -I "$HERE/volume_conf.py" config "$B/orig/ivi-config.ini" "$B/new/ivi-config.ini"
    python3 -I "$HERE/volume_conf.py" customer "$B/orig/ivi-customer.ini" "$B/new/ivi-customer.ini"
  fi
  # a service with the 0-50 range already saves on that scale
  "${A[@]}" pull /system/priv-app/ivi-services/ivi-services.apk "$W/svc.apk" >/dev/null
  dex=$(python3 -I -c 'import hashlib, sys, zipfile
z = zipfile.ZipFile(sys.argv[1])
print(hashlib.sha256(z.read("classes.dex")).hexdigest() if "classes.dex" in z.namelist() else "none")' "$W/svc.apk")
  if [ -f "$B/orig/Audio.xml" ] && [ "$dex" != "$DEX" ]; then
    python3 -I "$HERE/volume_conf.py" prefs "$B/orig/Audio.xml" "$B/new/Audio.xml"
  fi
  [ -n "$(ls -A "$B/new")" ] || die "nothing to convert"
  src="$B/new"
fi

"${A[@]}" shell "rm -rf $T; mkdir $T"
: > "$W/write.sh"
for f in "${FILES[@]}"; do
  name=${f%%:*} path=${f#*:}
  [ -f "$src/$name" ] || continue
  "${A[@]}" push "$src/$name" "$T/$name" >/dev/null
  sum=$(sha256sum "$src/$name" | cut -d' ' -f1)
  # cat keeps the owner, group and mode of the file it writes into
  # shellcheck disable=SC2016 # expands on the unit
  printf 'cat %s > %s\n[ "$(sha256sum %s | cut -d" " -f1)" = %s ]\n' "$T/$name" "$path" "$path" "$sum" >> "$W/write.sh"
done
# The service keeps Audio.xml in memory and rewrites it on a change, so it is paused while the
# files are written. It runs again before the reboot: on a car the unit's MCU reset a unit
# rebooted with the service paused.
cat > "$W/apply.sh" <<SH
p=\$(pidof com.jancar.services)
kill -STOP \$p
if (set -e; . $T/write.sh); then rm -rf $T; sync; echo written; fi
kill -CONT \$p
SH
"${A[@]}" push "$W/write.sh" "$T/write.sh" >/dev/null
"${A[@]}" push "$W/apply.sh" "$T/apply.sh" >/dev/null
out=$("${A[@]}" shell "su 0 sh $T/apply.sh")
[[ $out == *written* ]] || die "writing the files failed; the unit is not rebooted"
if "${A[@]}" shell "su 0 sh -c 'test -s /cache/recovery/command'"; then
  "${A[@]}" reboot recovery; echo "rebooting into recovery"
else
  "${A[@]}" reboot; echo "rebooting"
fi
echo "the unit's files before this run are in $B/orig"
