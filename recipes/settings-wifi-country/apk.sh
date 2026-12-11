#!/usr/bin/env bash
# Build the patched MtkSettings and ivi-settings apps with their odex/vdex for apk.plan.
#
# usage: apk.sh <system.img> <unit-ip> <platform.x509.pem> <platform.key.pem>
#   system.img      the stock V1.1.80R6 system image; the apps and the framework are read from it
#   unit-ip         a unit already running V1.1.80R6, with Wi-Fi ADB and `su 0`; its dex2oat
#                   compiles the odex files
#   platform.*      the AOSP platform test key and certificate that signed the stock apps
# Needs: debugfs, java, patch, zip, curl, adb, sha256sum, openssl, python3. Writes into ./stage/.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
IMG=$1 IP=$2 CERT=$3 KEY=$4
A=(adb -s "${IP}:5555")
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

adb connect "${IP}:5555" >/dev/null
# dex2oat links the odex against the unit's boot image, so it must be the one in system.img
[ "$("${A[@]}" shell "sha256sum /system/framework/arm/boot.art" | cut -d' ' -f1)" = \
  "$(sha256sum "$W/fw/arm/boot.art" | cut -d' ' -f1)" ] || die "the unit is not running this system image's framework"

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
  (cd "$a/smali" && patch -p1 --quiet < "$HERE/$app/patch.diff")
  cp -r "$HERE/$app/smali/." "$a/smali/"
  java -jar "$HERE/smali-2.5.2.jar" a -j 1 -a 27 "$a/smali" -o "$a/classes.dex"
  echo "$5  $a/classes.dex" | sha256sum -c --quiet || echo "warning: $app classes.dex differs from the tested build" >&2

  python3 -I "$HERE/../../tools/ota/sign_apk.py" "$a/$app.apk" "$a/signed.apk" "$CERT" "$KEY" "classes.dex=$a/classes.dex"
  # ivi-settings loads its libraries from inside the APK, which needs them stored on a page boundary
  python3 -I "$HERE/../../tools/ota/zipalign.py" "$a/signed.apk" "$S/$app.apk"
  python3 -I "$HERE/../../tools/ota/apkinfo.py" "$S/$app.apk" | grep -q cert_v1_sha256=c8a2e9bc ||
    die "the signing certificate is not the one of the stock $app"

  # Compile on the unit with the stock odex's dex2oat flags (dex2oat-cmdline in its oat header)
  cat > "$a/d2o.sh" <<SH
cd /data/local/tmp
rm -f $app.odex $app.vdex
dex2oat --runtime-arg -Xms64m --runtime-arg -Xmx512m "--class-loader-context=&" \\
  --boot-image=/system/framework/boot.art --dex-file=/data/local/tmp/$app.apk \\
  --dex-location=/system/priv-app/$app/$app.apk --oat-file=$app.odex \\
  --android-root=/system --instruction-set=arm --instruction-set-variant=cortex-a7 \\
  --instruction-set-features=default --runtime-arg -Xnorelocate --compile-pic --no-generate-debug-info \\
  --generate-build-id --abort-on-hard-verifier-error --no-inline-from=core-oj.jar \\
  --compiler-filter=quicken
echo dex2oat rc=\$?
chmod 644 $app.odex $app.vdex
SH
  "${A[@]}" push "$S/$app.apk" "/data/local/tmp/$app.apk" >/dev/null
  "${A[@]}" push "$a/d2o.sh" /data/local/tmp/d2o.sh >/dev/null
  "${A[@]}" shell "logcat -c; su 0 sh /data/local/tmp/d2o.sh" | grep -q "dex2oat rc=0" || die "dex2oat failed on the unit for $app"
  # verifier problems go to logcat, not stdout
  if "${A[@]}" shell "logcat -d -s dex2oat" | grep -E " [WEF] dex2oat" | grep -v -e " took " -e "sentinel fault page"; then
    die "dex2oat reported warnings for $app (above)"
  fi
  for f in $app.odex $app.vdex; do
    "${A[@]}" pull "/data/local/tmp/$f" "$S/$f" >/dev/null
    [ "$("${A[@]}" shell "sha256sum /data/local/tmp/$f" | cut -d' ' -f1)" = "$(sha256sum "$S/$f" | cut -d' ' -f1)" ] ||
      die "$f pull is truncated"
  done
  "${A[@]}" shell "su 0 rm /data/local/tmp/$app.apk /data/local/tmp/$app.odex /data/local/tmp/$app.vdex /data/local/tmp/d2o.sh"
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
