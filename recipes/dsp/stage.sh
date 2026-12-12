#!/usr/bin/env bash
# Stage the files dsp.plan adds, for build_hybrid.sh (EDIT_PLAN=recipes/dsp/dsp.plan).
#
# usage: stage.sh <system.img>
#   system.img   the system image the package is built from; its /etc/audio_effects.conf
#                is read and extended
# Needs apps/dsp/out/dsp.apk (platform-signed) and apps/dsp/out/libod9dsp.so from
# apps/dsp/build.sh. Writes ./stage/ next to this script.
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
debugfs -R "cat /etc/audio_effects.conf" "$IMG" > "$HERE/stage/audio_effects.conf.orig" 2>/dev/null
[ -s "$HERE/stage/audio_effects.conf.orig" ] || { echo "ABORT: no /etc/audio_effects.conf in $IMG" >&2; exit 1; }
python3 -I "$HERE/effects_conf.py" "$HERE/stage/audio_effects.conf.orig" "$HERE/stage/audio_effects.conf"
rm "$HERE/stage/audio_effects.conf.orig"
ls -l "$HERE/stage"
