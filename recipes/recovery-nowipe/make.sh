#!/usr/bin/env bash
# Patch the stock V1.1.80R6 recovery so that a failed install reboots after 5 s and a
# successful install keeps /data and /cache. See docs/guides/repacking.md.
#
# usage: make.sh <stock recovery.img> <out.img>
# Run as root (e.g. in the tools/Dockerfile container) so cpio keeps ramdisk ownership.
# Needs: unpack_bootimg, mkbootimg, cpio, gzip, xxd, sha256sum.
set -euo pipefail
IN=$1 OUT=$2
STOCK_SHA=44c83cb756e9d2628be54b185c9e2a74e90fffc69f4ff750f365a29fc8c3d2c3

die() { echo "ABORT: $*" >&2; exit 1; }
[ "$(id -u)" = 0 ] || die "run as root so the ramdisk keeps its owners"
echo "$STOCK_SHA  $IN" | sha256sum -c --quiet || die "$IN is not the V1.1.80R6 recovery.img"

W=$(mktemp -d); trap 'rm -rf "$W"' EXIT
unpack_bootimg --boot_img "$IN" --out "$W/img" > "$W/info.txt"
mkdir "$W/rd"
(cd "$W/rd" && gzip -dc "$W/img/ramdisk" | cpio -idm --quiet)

# offset:old:new in sbin/recovery
#   0x7ad8 bne -> nop        failed install: reboot instead of pause()
#   0x73e6 ldr.w -> b 0xf422 successful install: skip the /data + /cache erase
patch() {
  local off=$1 old=$2 new=$3 cur
  cur=$(xxd -p -s "$off" -l $((${#old} / 2)) "$W/rd/sbin/recovery")
  [ "$cur" = "$old" ] || die "sbin/recovery at $off is $cur, expected $old"
  printf '%s' "$new" | xxd -r -p | dd of="$W/rd/sbin/recovery" bs=1 seek=$((off)) conv=notrunc status=none
}
patch 0x7ad8 3ad1 00bf
patch 0x73e6 5ff8 1ce0

# fixed timestamps and inode numbers make the output byte-reproducible
find "$W/rd" -exec touch -h -d "@$(stat -c %Y "$W/rd/init")" {} +
(cd "$W/rd" && find . -mindepth 1 | LC_ALL=C sort | cpio -o -H newc --reproducible --quiet | gzip -9n) > "$W/ramdisk.gz"

field() { sed -n "s/^$1: *//p" "$W/info.txt"; }
mkbootimg --kernel "$W/img/kernel" --ramdisk "$W/ramdisk.gz" \
  --base 0 --kernel_offset "$(field 'kernel load address')" \
  --ramdisk_offset "$(field 'ramdisk load address')" \
  --tags_offset "$(field 'kernel tags load address')" \
  --pagesize "$(field 'page size')" --header_version 0 \
  --os_version "$(field 'os version')" --os_patch_level "$(field 'os patch level')" \
  --cmdline "$(field 'command line args')" -o "$OUT"
sha256sum "$OUT"
