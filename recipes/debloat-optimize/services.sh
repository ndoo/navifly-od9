#!/usr/bin/env bash
# Build the patched services.jar and its odex/vdex for services.plan; stage.sh calls it.
# See docs/modifications/debloat-optimize.md.
#
# usage: services.sh <system.img>
#   system.img  the stock V1.1.80R6 system image; framework files are read from it
# Needs: debugfs, java, patch, zip, curl, sha256sum, and root with qemu-arm for
# tools/ota/dex2oat_host.sh, which compiles the odex. Writes into ./stage/.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
IMG=$1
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

# Compile with the stock build's dex2oat flags (from the stock odex's dex2oat-cmdline)
bash "$HERE/../../tools/ota/dex2oat_host.sh" "$IMG" "$S/services.jar" /system/framework/services.jar "$S/services.odex" speed \
  "--class-loader-context=PCL[]" --runtime-arg -Xnorelocate --generate-mini-debug-info
rm -rf "$W"
sha256sum "$S"/services.*
