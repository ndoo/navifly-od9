#!/usr/bin/env bash
# Compile an APK to odex and vdex on the computer, with the dex2oat of a system image run under
# qemu-arm, so a package needs no unit to compile on.
#
# usage: dex2oat_host.sh <system.img> <apk> <dex-location> <odex> <compiler-filter> [dex2oat option...]
#   system.img       the system image whose framework the odex is built against; it must be the
#                    one the package ships
#   apk              the APK to compile, exactly as the package carries it
#   dex-location     where the package puts the APK, e.g. /system/priv-app/Dsp/Dsp.apk
#   odex             output path; the vdex is written next to it with the extension .vdex
#   compiler-filter  quicken (what the stock apps use), speed, ...
#   option           more dex2oat options, the ones the stock odex of the same kind records and that
#                    differ between apps, e.g. "--class-loader-context=&" --runtime-arg -Xnorelocate
# Run as root in the od9-tools container: dex2oat opens its files under /system, which this
# script links to the extracted framework for the time it runs. The container needs a
# seccomp profile that allows personality(0xffffffff), which `--privileged` gives.
# Needs: debugfs, qemu-arm (qemu-user), python3.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
[ $# -ge 5 ] || { sed -n 5p "$0" | cut -c3- >&2; exit 2; }
IMG=$1 APK=$2 LOC=$3 ODEX=$4 FILTER=$5
shift 5

die() { echo "ABORT: $*" >&2; exit 1; }

[ "$(id -u)" = 0 ] || die "run as root"
command -v qemu-arm >/dev/null || die "qemu-arm is not installed"
[ -e /system ] && die "/system exists on this machine"
[ -f "$APK" ] || die "$APK is missing"

W=$(mktemp -d)
LOGD=
cleanup() { [ -n "$LOGD" ] && kill "$LOGD" 2>/dev/null; rm -f /system; rm -rf "$W"; }
trap cleanup EXIT

SYS=$W/system
mkdir -p "$SYS/bin"
for f in bin/dex2oat bin/linker; do
  debugfs -R "dump /$f $SYS/$f" "$IMG" 2>/dev/null
  [ -s "$SYS/$f" ] || die "no /$f in $IMG"
  chmod 755 "$SYS/$f"
done
for d in lib framework; do debugfs -R "rdump /$d $SYS" "$IMG" >/dev/null 2>&1; done
[ -f "$SYS/framework/arm/boot.art" ] || die "no boot image in $IMG"
ln -s "$SYS" /system
# dex2oat checks for a data directory even when it relocates nothing
mkdir -p "$W/data/dalvik-cache/arm"
export ANDROID_DATA=$W/data ANDROID_ROOT=/system

python3 -I "$HERE/fake_logd.py" "$W/log" &
LOGD=$!
for _ in $(seq 20); do [ -S /dev/socket/logdw ] && break; sleep 0.1; done

rm -f "$ODEX" "${ODEX%.odex}.vdex"
# the flags of the stock odex files (dex2oat-cmdline in their oat header)
set +e
qemu-arm /system/bin/dex2oat --runtime-arg -Xms64m --runtime-arg -Xmx512m \
  --boot-image=/system/framework/boot.art --dex-file="$APK" \
  --dex-location="$LOC" --oat-file="$ODEX" \
  --android-root=/system --instruction-set=arm --instruction-set-variant=cortex-a7 \
  --instruction-set-features=default --compile-pic --no-generate-debug-info \
  --generate-build-id --abort-on-hard-verifier-error --no-inline-from=core-oj.jar \
  --compiler-filter="$FILTER" "$@" >/dev/null 2>&1
rc=$?
set -e
sleep 0.5
# the container has no ashmem, trace or logd; dex2oat falls back for each of them
if grep -E '^[WEF] dex2oat' "$W/log" | grep -v -e ' took ' -e 'ashmem_create_region' -e 'Sentinel fault page'; then
  die "dex2oat reported warnings (above)"
fi
[ $rc = 0 ] || { cat "$W/log" >&2; die "dex2oat failed with $rc"; }
[ -s "$ODEX" ] && [ -s "${ODEX%.odex}.vdex" ] || die "dex2oat wrote no odex and vdex"
sha256sum "$ODEX" "${ODEX%.odex}.vdex"
