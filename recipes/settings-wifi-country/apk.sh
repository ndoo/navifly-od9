#!/usr/bin/env bash
# Build the patched MtkSettings and ivi-settings apps with their odex/vdex for apk.plan.
#
# usage: apk.sh <system.img> <platform.x509.pem> <platform.key.pem>
#   system.img      the stock V1.1.80R6 system image; the apps and the framework are read from it
#   platform.*      the AOSP platform test key and certificate that signed the stock apps
# SETTINGS_EXTRA, if set, lists more feature dirs (space-separated); an <app>/ subdirectory with a
# patch.diff and a smali/ tree is applied after this recipe's own (recipes/hotspot-concurrent/).
# Needs: debugfs, java, patch, zip, curl, sha256sum, openssl, python3, and root with qemu-arm for
# tools/ota/dex2oat_host.sh, which compiles the odex files. Writes into ./stage/.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
IMG=$1 CERT=$2 KEY=$3
W="$HERE/work"; S="$HERE/stage"

die() { echo "ABORT: $*" >&2; exit 1; }

rm -rf "$W"; mkdir -p "$W/fw/oat" "$S"
for j in smali:9544299578b16f771d8aa8eaefe0d3718ca03478c16f3c356f2fcf1366bfb116 \
         baksmali:d3116248cce4f82ec5a31eb7f95ee75daff42ddf6eed0ab573973dc53fbad2e5; do
  name=${j%%:*} sha=${j##*:}
  jar="$HERE/$name-2.5.2.jar"
  [ -f "$jar" ] || curl -fsSL -o "$jar" "https://bitbucket.org/JesusFreke/smali/downloads/$name-2.5.2.jar"
  echo "$sha  $jar" | sha256sum -c --quiet || die "$jar checksum"
done

debugfs -R "rdump /framework/arm $W/fw" "$IMG" 2>/dev/null
debugfs -R "rdump /framework/oat/arm $W/fw/oat" "$IMG" 2>/dev/null

# build <app> <apk sha256> <odex sha256> <vdex sha256> <classes.dex sha256 of the tested build>
build() {
  local app=$1 a=$W/$1
  mkdir -p "$a/oat/arm"
  for f in $app.apk oat/arm/$app.odex oat/arm/$app.vdex; do
    debugfs -R "dump /priv-app/$app/$f $a/$f" "$IMG" 2>/dev/null
  done
  (cd "$a" && sha256sum -c --quiet) <<SUMS || die "$app in the system image is not the stock V1.1.80R6 copy"
$2  $app.apk
$3  oat/arm/$app.odex
$4  oat/arm/$app.vdex
SUMS

  # the dex inside the vdex is quickened; baksmali resolves it against the framework
  java -jar "$HERE/baksmali-2.5.2.jar" x -a 27 -d "$W/fw/arm" -d "$W/fw/oat/arm" -b "$W/fw/arm/boot.oat" \
    "$a/oat/arm/$app.odex" -o "$a/smali"
  local d e extra=
  for e in ${SETTINGS_EXTRA:-}; do [ -d "$e/$app" ] && extra="$extra $e/$app"; done
  for d in "$HERE/$app" $extra; do
    (cd "$a/smali" && patch -p1 --quiet < "$d/patch.diff") || die "$d/patch.diff does not apply"
    cp -r "$d/smali/." "$a/smali/"
  done
  java -jar "$HERE/smali-2.5.2.jar" a -j 1 -a 27 "$a/smali" -o "$a/classes.dex"
  # the tested-build hash covers this recipe alone
  [ -n "$extra" ] || echo "$5  $a/classes.dex" | sha256sum -c --quiet ||
    echo "warning: $app classes.dex differs from the tested build" >&2

  python3 -I "$HERE/../../tools/ota/sign_apk.py" "$a/$app.apk" "$a/signed.apk" "$CERT" "$KEY" "classes.dex=$a/classes.dex"
  # ivi-settings loads its libraries from inside the APK, which needs them stored on a page boundary
  python3 -I "$HERE/../../tools/ota/zipalign.py" "$a/signed.apk" "$S/$app.apk"
  python3 -I "$HERE/../../tools/ota/apkinfo.py" "$S/$app.apk" | grep -q cert_v1_sha256=c8a2e9bc ||
    die "the signing certificate is not the one of the stock $app"

  # Compile with the stock odex's dex2oat flags (dex2oat-cmdline in its oat header)
  bash "$HERE/../../tools/ota/dex2oat_host.sh" "$IMG" "$S/$app.apk" /system/priv-app/$app/$app.apk "$S/$app.odex" quicken \
    "--class-loader-context=&" --runtime-arg -Xnorelocate
}

build MtkSettings \
  af9fab7d69c85c4b82339f0b5d928a3338f2200cfbb4e630e44537095775379f \
  a83219f5a4b999f347a1df75ff16c92ecc9a56fa45d24302a715a5e3e5c9e13d \
  77ee74a1a2d10772c1e3a034951ff168020bdcf0af0f3ea896e8682081413a99 \
  36539c3a78f8f7a5799a13f331af4ff00256f893ce37cfa70cfb21915df31f45
build ivi-settings \
  35c339f4f6e4bf6ef2fb83b8be6bd2b92f013d22360c03660e8c3ee3675c5fb7 \
  f59c535bf26a5888dde83b2c76f3c78aceb1bc79999ec8b6b2b96e9da38ecfbd \
  c2311683905bb1eff865e3079dcc5f3aee3ccf9e54341924657f7d280b7a98f0 \
  91cee84ef6f245de8d737a27402f33fbbfb48dc57c4fe1cfb8ff46388359e63c
rm -rf "$W"
sha256sum "$S"/*
