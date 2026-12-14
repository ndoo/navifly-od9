#!/usr/bin/env bash
# Build a signed block OTA for JCAC10003 (AC8227L) head units that writes a system image
# of your choosing plus your unit's own BOOTIMG and LOGO from a dump. See docs/guides/repacking.md.
#
# usage: build_hybrid.sh <system.img> <dump-dir> <stock-ota-dir> <keys-dir> <recovery-res-keys> <out-dir>
#   system.img        ext4 ANDROID image to ship (edited in a copy, never in place)
#   dump-dir          your dump: BOOTIMG.img, LOGO.img and SHA256SUMS
#   stock-ota-dir     unpacked stock update.img (META-INF/, scatter.txt, ...)
#   keys-dir          testkey.x509.pem + testkey.pk8 (+ testkey.key.pem for the openssl fallback)
#   recovery-res-keys res/keys from the recovery ramdisk the package will be installed with
#
# Env: KERNEL_MUST_HAVE  string the BOOTIMG kernel must contain (default jd9261t, the touch IC)
#      MARKER_TEXT       contents of /system/etc/od9-repack.txt; empty = no marker
#      LABEL             suffix for post-display-id (default od9hybrid)
#      EDIT_PLAN         optional sysedit.py plan applied to the system image
#      SIGNAPK_JAR       signapk.jar to sign with (default /usr/share/signapk/signapk.jar;
#                        sign_ota.py is used when it is absent)
set -euo pipefail

SYSTEM_IMG=$1 DUMP=$2 STOCK=$3 KEYS=$4 RES_KEYS=$5 OUT=$6
TOOLS=$(cd "$(dirname "$0")" && pwd)
PART_BLOCKS=393216
BYNAME=/dev/block/platform/soc/11230000.mmc/by-name
LABEL=${LABEL:-od9hybrid}

die() { echo "ABORT: $*" >&2; exit 1; }

# Stock make_ext4fs images always trip "Padding at end of inode bitmap"; anything else fails.
fsck_ok() {
  local out
  out=$(e2fsck -fn "$1" 2>&1 || true)
  ! grep -vE '^(e2fsck |Pass [1-5]:|Padding at end of inode bitmap is not set\. Fix\? no|$|.*: \*+ WARNING: Filesystem still has errors \*+|.*/[0-9]+ files .* blocks$)' <<<"$out" | grep -q .
}

KERNEL_MUST_HAVE=${KERNEL_MUST_HAVE:-jd9261t}
python3 -I "$TOOLS/kernel_has.py" "$DUMP/BOOTIMG.img" "$KERNEL_MUST_HAVE" ||
  die "BOOTIMG.img kernel lacks '$KERNEL_MUST_HAVE'; touch would be dead"
(cd "$DUMP" && grep -E ' (BOOTIMG|LOGO)\.img$' SHA256SUMS | sha256sum -c --quiet) ||
  die "dump BOOTIMG/LOGO do not match SHA256SUMS"

mkdir -p "$OUT/pkg/META-INF/com/google/android" "$OUT/pkg/META-INF/com/android"
cp --reflink=auto "$SYSTEM_IMG" "$OUT/system.img"
[ "$(stat -c %s "$OUT/system.img")" -le $((PART_BLOCKS * 4096)) ] || die "system image larger than partition"
truncate -s $((PART_BLOCKS * 4096)) "$OUT/system.img"
fsck_ok "$OUT/system.img" || die "base system image is not clean"

if [ -n "${MARKER_TEXT:-}" ]; then
  printf '%s\n' "$MARKER_TEXT" > "$OUT/od9-repack.txt"
  printf 'u:object_r:system_file:s0\0' > "$OUT/selinux.ctx"
  old=
  grep -q '^Inode:' <<<"$(debugfs -R "stat /etc/od9-repack.txt" "$OUT/system.img" 2>/dev/null)" &&
    old="rm /etc/od9-repack.txt"
  debugfs -w -f - "$OUT/system.img" >/dev/null <<EOF
$old
write $OUT/od9-repack.txt /etc/od9-repack.txt
set_inode_field /etc/od9-repack.txt mode 0100644
set_inode_field /etc/od9-repack.txt uid 0
set_inode_field /etc/od9-repack.txt gid 0
ea_set -f $OUT/selinux.ctx /etc/od9-repack.txt security.selinux
EOF
  debugfs -R "cat /etc/od9-repack.txt" "$OUT/system.img" 2>/dev/null | cmp - "$OUT/od9-repack.txt" ||
    die "marker not written"
  fsck_ok "$OUT/system.img" || die "system image not clean after edit"
fi

if [ -n "${EDIT_PLAN:-}" ]; then
  python3 -I "$TOOLS/sysedit.py" "$OUT/system.img" "$EDIT_PLAN"
  fsck_ok "$OUT/system.img" || die "system image not clean after edit plan"
fi

python3 -I "$TOOLS/img2sdat.py" "$OUT/system.img" "$OUT/pkg/system" --partition-blocks $PART_BLOCKS
brotli -f -q 6 -o "$OUT/pkg/system.new.dat.br" "$OUT/pkg/system.new.dat"
rm "$OUT/pkg/system.new.dat"
python3 -I "$TOOLS/apply_sdat.py" "$OUT/pkg/system.transfer.list" "$OUT/pkg/system.new.dat.br" \
  "$OUT/system.img" --partition-blocks $PART_BLOCKS

# The Jancar recovery aborts with "Invalid OTA package, missing scatter" without these.
cp "$STOCK/scatter.txt" "$STOCK/type.txt" "$STOCK/product_version.txt" "$STOCK/file_contexts.bin" "$OUT/pkg/"
cp "$DUMP/BOOTIMG.img" "$OUT/pkg/boot.img"
cp "$DUMP/LOGO.img" "$OUT/pkg/logo.bin"
cp "$STOCK/META-INF/com/google/android/update-binary" "$OUT/pkg/META-INF/com/google/android/"
cp "$STOCK/META-INF/com/android/otacert" "$OUT/pkg/META-INF/com/android/"
sed "s/^post-display-id=.*/&-$LABEL/" "$STOCK/META-INF/com/android/metadata" \
  > "$OUT/pkg/META-INF/com/android/metadata"
cat > "$OUT/pkg/META-INF/com/google/android/updater-script" <<EOF
getprop("ro.product.device") == "8227L_demo" || abort("E3004: This package is for \"8227L_demo\" devices; this is a \"" + getprop("ro.product.device") + "\".");
ui_print("JCAC10003 hybrid package ($LABEL)");
show_progress(0.900000, 0);
ui_print("Patching system image unconditionally...");
block_image_update("$BYNAME/ANDROID", package_extract_file("system.transfer.list"), "system.new.dat.br", "system.patch.dat") ||
  abort("E1001: Failed to update system image.");
ui_print("Writing own kernel (BOOTIMG)...");
package_extract_file("boot.img", "$BYNAME/BOOTIMG");
ui_print("Writing own splash (LOGO)...");
package_extract_file("logo.bin", "$BYNAME/LOGO");
set_progress(1.000000);
EOF

rm -f "$OUT/unsigned.zip"
(cd "$OUT/pkg" && zip -q -X -D -r ../unsigned.zip META-INF scatter.txt type.txt product_version.txt file_contexts.bin system.transfer.list system.patch.dat boot.img logo.bin &&
  zip -q -X -D -0 ../unsigned.zip system.new.dat.br)
SIGNAPK_JAR=${SIGNAPK_JAR:-/usr/share/signapk/signapk.jar}
if [ -f "$SIGNAPK_JAR" ]; then
  java -jar "$SIGNAPK_JAR" -w "$KEYS/testkey.x509.pem" "$KEYS/testkey.pk8" "$OUT/unsigned.zip" "$OUT/update.zip"
else
  python3 -I "$TOOLS/sign_ota.py" "$OUT/unsigned.zip" "$KEYS/testkey.x509.pem" "$KEYS/testkey.key.pem" "$OUT/update.zip"
fi
python3 -I "$TOOLS/verify_ota.py" "$OUT/update.zip" "$RES_KEYS"
unzip -tq "$OUT/update.zip"
rm "$OUT/unsigned.zip"
(cd "$OUT" && sha256sum update.zip system.img pkg/boot.img pkg/logo.bin > SHA256SUMS)
echo "built $OUT/update.zip"
