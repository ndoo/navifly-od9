#!/usr/bin/env bash
# Build ivi-services with the pre-volume limit raised from 6 to 24 and the master, call and ring
# volume ranges changed from 0-40 to 0-50 (ivi-services.diff), and its odex/vdex, for dsp.plan.
# See docs/modifications/dsp/internals.md.
#
# usage: ivi-services.sh <system.img> <platform.x509.pem> <platform.key.pem>
#   system.img      the stock V1.1.80R6 system image; the app and the framework are read from it
#   platform.*      the AOSP platform test key and certificate that signed the stock app
# Needs: debugfs, java, patch, curl, sha256sum, openssl, python3, and root with qemu-arm for
# tools/ota/dex2oat_host.sh, which compiles the odex. Writes into ./stage/.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
[ $# -eq 3 ] || { sed -n 6p "$0" | cut -c3- >&2; exit 2; }
IMG=$1 CERT=$2 KEY=$3
W="$HERE/work"; S="$HERE/stage"; app=ivi-services

die() { echo "ABORT: $*" >&2; exit 1; }

rm -rf "$W"; mkdir -p "$W/fw" "$W/oat/arm" "$S"
for j in smali:9544299578b16f771d8aa8eaefe0d3718ca03478c16f3c356f2fcf1366bfb116 \
         baksmali:d3116248cce4f82ec5a31eb7f95ee75daff42ddf6eed0ab573973dc53fbad2e5; do
  name=${j%%:*} sha=${j##*:}
  jar="$HERE/$name-2.5.2.jar"
  [ -f "$jar" ] || curl -fsSL -o "$jar" "https://bitbucket.org/JesusFreke/smali/downloads/$name-2.5.2.jar"
  echo "$sha  $jar" | sha256sum -c --quiet || die "$jar checksum"
done

debugfs -R "rdump /framework/arm $W/fw" "$IMG" 2>/dev/null
for f in $app.apk oat/arm/$app.odex oat/arm/$app.vdex; do
  debugfs -R "dump /priv-app/$app/$f $W/$f" "$IMG" 2>/dev/null
done
(cd "$W" && sha256sum -c --quiet) <<SUMS || die "$app in the system image is not the stock V1.1.80R6 copy"
e622491e5265d602faf68e223b0829f29f9394a8bddeaa7dbfce6ecf063ffceb  $app.apk
4c0bd9fc9faa948d6d8b505045d6f75c0a9e53729e9fe8f916429e4039094dd9  oat/arm/$app.odex
a0de9b2a60c81b1075ecdc2f57e6b7243a8eaf2eddbf1a1913c9b35568feff66  oat/arm/$app.vdex
SUMS

# the dex inside the vdex is quickened; baksmali resolves it against the framework
java -jar "$HERE/baksmali-2.5.2.jar" x -a 27 -d "$W/fw/arm" -b "$W/fw/arm/boot.oat" \
  "$W/oat/arm/$app.odex" -o "$W/smali"
(cd "$W/smali" && patch -p1 --quiet < "$HERE/$app.diff")
java -jar "$HERE/smali-2.5.2.jar" a -j 1 -a 27 "$W/smali" -o "$W/classes.dex"
echo "f2a62aada36ccb0aec89046b7c2c00686d5a3c2eff48139c3385d6b99e2b1af7  $W/classes.dex" |
  sha256sum -c --quiet || echo "warning: classes.dex differs from the tested build" >&2

python3 -I "$HERE/../../tools/ota/sign_apk.py" "$W/$app.apk" "$W/signed.apk" "$CERT" "$KEY" "classes.dex=$W/classes.dex"
# the service loads libJanCarIVI.so from inside the APK, which needs it stored on a page boundary
python3 -I "$HERE/../../tools/ota/zipalign.py" "$W/signed.apk" "$S/$app.apk"
python3 -I "$HERE/../../tools/ota/apkinfo.py" "$S/$app.apk" | grep -q cert_v1_sha256=c8a2e9bc ||
  die "the signing certificate is not the one of the stock $app"

# Compile with the stock odex's dex2oat flags (dex2oat-cmdline in its oat header)
bash "$HERE/../../tools/ota/dex2oat_host.sh" "$IMG" "$S/$app.apk" /system/priv-app/$app/$app.apk "$S/$app.odex" quicken \
  "--class-loader-context=&" --runtime-arg -Xnorelocate
rm -rf "$W"
sha256sum "$S"/$app.*
