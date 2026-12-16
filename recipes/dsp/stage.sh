#!/usr/bin/env bash
# Stage the files dsp.plan adds, for build_hybrid.sh (EDIT_PLAN=recipes/dsp/dsp.plan).
#
# usage: stage.sh <system.img>
#   system.img   the system image the package is built from; its /etc/audio_effects.conf,
#                /etc/qb_list.xml, /etc/ivi-config.ini and /etc/ivi-customer.ini are read
#                and edited
# Needs apps/dsp/out/dsp.apk (platform-signed) and apps/dsp/out/libod9dsp.so from
# apps/dsp/build.sh, and root with qemu-arm for tools/ota/dex2oat_host.sh, which compiles the
# app's odex and vdex. Writes ./stage/ next to this script.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
[ $# -eq 1 ] || { sed -n 4p "$0" | cut -c3- >&2; exit 2; }
IMG=$1
OUT=$HERE/../../apps/dsp/out

for f in dsp.apk libod9dsp.so; do
  [ -f "$OUT/$f" ] || { echo "ABORT: $OUT/$f is missing; run apps/dsp/build.sh" >&2; exit 1; }
done
rm -rf "$HERE/stage"
mkdir -p "$HERE/stage"
cp "$OUT/dsp.apk" "$OUT/libod9dsp.so" "$HERE/stage/"
bash "$HERE/../../tools/ota/dex2oat_host.sh" "$IMG" "$HERE/stage/dsp.apk" /system/priv-app/Dsp/Dsp.apk "$HERE/stage/Dsp.odex" speed \
  "--class-loader-context=&" --runtime-arg -Xnorelocate
debugfs -R "cat /etc/audio_effects.conf" "$IMG" > "$HERE/stage/audio_effects.conf.orig" 2>/dev/null
[ -s "$HERE/stage/audio_effects.conf.orig" ] || { echo "ABORT: no /etc/audio_effects.conf in $IMG" >&2; exit 1; }
python3 -I "$HERE/effects_conf.py" "$HERE/stage/audio_effects.conf.orig" "$HERE/stage/audio_effects.conf"
rm "$HERE/stage/audio_effects.conf.orig"
debugfs -R "cat /etc/qb_list.xml" "$IMG" > "$HERE/stage/qb_list.xml.orig" 2>/dev/null
[ -s "$HERE/stage/qb_list.xml.orig" ] || { echo "ABORT: no /etc/qb_list.xml in $IMG" >&2; exit 1; }
python3 -I "$HERE/qb_list.py" "$HERE/stage/qb_list.xml.orig" "$HERE/stage/qb_list.xml"
rm "$HERE/stage/qb_list.xml.orig"
for kind in config customer; do
  debugfs -R "cat /etc/ivi-$kind.ini" "$IMG" > "$HERE/stage/ivi-$kind.ini.orig" 2>/dev/null
  [ -s "$HERE/stage/ivi-$kind.ini.orig" ] || { echo "ABORT: no /etc/ivi-$kind.ini in $IMG" >&2; exit 1; }
  python3 -I "$HERE/volume_conf.py" "$kind" "$HERE/stage/ivi-$kind.ini.orig" "$HERE/stage/ivi-$kind.ini"
  rm "$HERE/stage/ivi-$kind.ini.orig"
done
ls -l "$HERE/stage"
