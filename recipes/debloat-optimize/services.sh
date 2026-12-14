#!/usr/bin/env bash
# Build the patched services.jar and its odex/vdex for services.plan; stage.sh calls it.
# See docs/modifications/debloat-optimize.md.
#
# usage: services.sh <system.img> <unit-ip>
#   system.img  the stock V1.1.80R6 system image; framework files are read from it
#   unit-ip     a unit already running V1.1.80R6, with Wi-Fi ADB and `su 0`; its dex2oat
#               compiles the odex
# Needs: debugfs, java, patch, zip, curl, adb, sha256sum. Writes into ./stage/.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
IMG=$1 IP=$2
A=(adb -s "${IP}:5555")
W="$HERE/work"; S="$HERE/stage"

die() { echo "ABORT: $*" >&2; exit 1; }

rm -rf "$W"; mkdir -p "$W/fw" "$S"
for j in smali:9544299578b16f771d8aa8eaefe0d3718ca03478c16f3c356f2fcf1366bfb116 \
         baksmali:d3116248cce4f82ec5a31eb7f95ee75daff42ddf6eed0ab573973dc53fbad2e5; do
  name=${j%%:*} sha=${j##*:}
  jar="$HERE/$name-2.5.2.jar"
  [ -f "$jar" ] || curl -fsSL -o "$jar" "https://bitbucket.org/JesusFreke/smali/downloads/$name-2.5.2.jar"
  echo "$sha  $jar" | sha256sum -c --quiet || die "$jar checksum"
done

debugfs -R "rdump /framework/arm $W/fw" "$IMG" 2>/dev/null
for f in oat/arm/services.odex oat/arm/services.vdex services.jar; do
  debugfs -R "dump /framework/$f $W/fw/$(basename $f)" "$IMG" 2>/dev/null
done
(cd "$W/fw" && sha256sum -c --quiet) <<SUMS || die "system image is not stock V1.1.80R6 framework"
6087f5bbef1bc22a0facd184905980ed9f5fa064dc926a83a17fce74de2d6c82  services.odex
abf2042b5f1f06ddc387607603367a2d457e20996430bf88577e9a21bfbb6edf  services.vdex
807c992df1b571ab988bd5df6e6673501509b3778461208d61a8f210ad122c92  services.jar
SUMS

# baksmali resolves the quickened instructions that make the dex inside the vdex unusable
java -jar "$HERE/baksmali-2.5.2.jar" x -a 27 -d "$W/fw/arm" -b "$W/fw/arm/boot.oat" \
  "$W/fw/services.odex" -o "$W/smali"
(cd "$W/smali" && patch -p1 --quiet < "$HERE/services.diff")
java -jar "$HERE/smali-2.5.2.jar" a -j 1 -a 27 "$W/smali" -o "$W/classes.dex"
echo "8715aa12128799ffb249cd39e17fe4358786112d1dec729123dd7e7a79ce2b1f  $W/classes.dex" |
  sha256sum -c --quiet || echo "warning: classes.dex differs from the tested build" >&2

cp "$W/fw/services.jar" "$S/services.jar"
(cd "$W" && zip -q -X "$S/services.jar" classes.dex)

# Compile on the unit with the stock build's dex2oat flags (from the stock odex's dex2oat-cmdline)
adb connect "${IP}:5555" >/dev/null
# dex2oat links the odex against the unit's boot image, so it must be the one in system.img
[ "$("${A[@]}" shell "sha256sum /system/framework/arm/boot.art" | cut -d' ' -f1)" = \
  "$(sha256sum "$W/fw/arm/boot.art" | cut -d' ' -f1)" ] || die "the unit is not running this system image's framework"
"${A[@]}" push "$S/services.jar" /data/local/tmp/services.jar >/dev/null
"${A[@]}" shell "logcat -c; su 0 sh -c 'cd /data/local/tmp && rm -f services.odex services.vdex && \
  dex2oat --runtime-arg -Xms64m --runtime-arg -Xmx512m --class-loader-context=PCL[] \
  --boot-image=/system/framework/boot.art --dex-file=services.jar \
  --dex-location=/system/framework/services.jar --oat-file=services.odex \
  --android-root=/system --instruction-set=arm --instruction-set-variant=cortex-a7 \
  --instruction-set-features=default --compile-pic --no-generate-debug-info \
  --generate-build-id --abort-on-hard-verifier-error --no-inline-from=core-oj.jar \
  --compiler-filter=speed --generate-mini-debug-info && chmod 644 services.odex services.vdex && echo DEX2OAT_OK'" |
  grep -q DEX2OAT_OK || die "dex2oat failed on the unit"
# verifier problems go to logcat, not stdout
if "${A[@]}" shell "logcat -d -s dex2oat" | grep -E " [WEF] dex2oat" | grep -v -e " took " -e "sentinel fault page"; then
  die "dex2oat reported warnings (above)"
fi
for f in services.odex services.vdex; do
  "${A[@]}" pull "/data/local/tmp/$f" "$S/$f" >/dev/null
  [ "$("${A[@]}" shell "sha256sum /data/local/tmp/$f" | cut -d' ' -f1)" = "$(sha256sum "$S/$f" | cut -d' ' -f1)" ] ||
    die "$f pull is truncated"
done
"${A[@]}" shell "su 0 rm /data/local/tmp/services.jar /data/local/tmp/services.odex /data/local/tmp/services.vdex"
rm -rf "$W"
sha256sum "$S"/services.*
