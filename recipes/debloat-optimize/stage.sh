#!/usr/bin/env bash
# Stage every file the debloat-optimize package adds, and write build.plan for
# build_hybrid.sh (EDIT_PLAN).
#
# usage: stage.sh [--gms <unit-ip>] [--no-boot] <system.img> <GoogleWebView.apk>
#   system.img         the stock V1.1.80R6 system image
#   GoogleWebView.apk  com.google.android.webview 138.0.7204.181, armeabi-v7a, Android 8.0+
#                      (versionCode 720418100), e.g. from APKMirror
#   --gms <unit-ip>    also copy the updated Play services and Play Store from the unit's
#                      /data/app (gms.plan); the unit needs Wi-Fi ADB on port 5555 and root
#                      through `su 0`
#   --no-boot          leave out the boot-time services.jar patch (services.plan)
# Needs root with qemu-arm for tools/ota/dex2oat_host.sh, unless --no-boot.
# Writes ./stage/ and ./build.plan next to this script.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
GMS=0 BOOT=1 IP=
while [ $# -gt 0 ]; do
  case $1 in
    --gms) GMS=1; IP=${2:?--gms needs the unit address}; shift ;;
    --no-boot) BOOT=0 ;;
    -*) echo "unknown option $1" >&2; exit 2 ;;
    *) break ;;
  esac
  shift
done
[ $# -eq 2 ] || { sed -n 5p "$0" | cut -c3- >&2; exit 2; }
IMG=$1 WEBVIEW=$2
WEBVIEW_SHA=a7de80d7b69d4b38436c6e6cc09479a2e71008083e96b9b620a9abbd9bc13d33
WEBVIEW_CERT_SHA=6faf3c41
A=(adb -s "${IP:-none}:5555")

die() { echo "ABORT: $*" >&2; exit 1; }

echo "$WEBVIEW_SHA  $WEBVIEW" | sha256sum -c --quiet ||
  echo "warning: $WEBVIEW is not the tested build; checking its signer instead" >&2
if command -v apksigner >/dev/null; then
  apksigner verify --print-certs "$WEBVIEW" | grep -qi "SHA-256 digest: $WEBVIEW_CERT_SHA" ||
    die "$WEBVIEW is not signed with Google's WebView key"
else
  python3 -I "$HERE/../../tools/ota/apkinfo.py" "$WEBVIEW" | grep -qi "$WEBVIEW_CERT_SHA" ||
    die "$WEBVIEW is not signed with Google's WebView key"
fi

rm -rf "$HERE/stage"
mkdir -p "$HERE/stage/GoogleWebView"
cp "$WEBVIEW" "$HERE/stage/GoogleWebView/GoogleWebView.apk"
cp "$HERE/apps.plan" "$HERE/build.plan"
if [ $GMS = 1 ]; then
  adb connect "${IP}:5555" >/dev/null
  for pkg in com.google.android.gms:PrebuiltGmsCore com.android.vending:Phonesky; do
    name=${pkg%%:*} dir=${pkg##*:}
    src=$("${A[@]}" shell "su 0 sh -c 'ls -d /data/app/${name}-*'" | tr -d '\r')
    [ -n "$src" ] || die "$name has no update in /data/app"
    # tar on the unit, then pull and compare hashes: streamed adb transfers can truncate silently
    "${A[@]}" shell "su 0 sh -c 'cd $src && tar cf /data/local/tmp/$dir.tar --exclude=oat . && chmod 644 /data/local/tmp/$dir.tar'"
    "${A[@]}" pull "/data/local/tmp/$dir.tar" "$HERE/stage/$dir.tar" >/dev/null
    remote=$("${A[@]}" shell "su 0 sha256sum /data/local/tmp/$dir.tar" | cut -d' ' -f1)
    "${A[@]}" shell "su 0 rm /data/local/tmp/$dir.tar"
    [ "$remote" = "$(sha256sum "$HERE/stage/$dir.tar" | cut -d' ' -f1)" ] || die "$dir.tar pull is truncated"
    mkdir "$HERE/stage/$dir"
    tar xf "$HERE/stage/$dir.tar" -C "$HERE/stage/$dir" --no-same-owner
    rm "$HERE/stage/$dir.tar"
  done
  cat "$HERE/gms.plan" >> "$HERE/build.plan"
fi

if [ $BOOT = 1 ]; then
  "$HERE/services.sh" "$IMG"
  cat "$HERE/services.plan" >> "$HERE/build.plan"
fi
echo "staged in $HERE/stage; EDIT_PLAN=$HERE/build.plan"
