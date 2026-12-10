#!/usr/bin/env bash
# Apply a sysedit.py edit plan to an ext4 system image by loop-mounting it (needs root).
# Same plan format and result as sysedit.py: new dirs 0755, files 0644, owner 0:0, label
# u:object_r:system_file:s0. On an SELinux-enforcing host the label write is refused; use
# sysedit.py there, or run this in the tools/Dockerfile container with --privileged.
#
# usage: plan_mount.sh <system.img> <plan>
set -euo pipefail
IMG=$1 PLAN=$2
BASE=$(cd "$(dirname "$PLAN")" && pwd)
CTX=u:object_r:system_file:s0

die() { echo "ABORT: $*" >&2; exit 1; }
[ "$(id -u)" = 0 ] || die "needs root for the loop mount"

M=$(mktemp -d)
mount -o loop,rw "$IMG" "$M"
trap 'umount "$M"; rmdir "$M"' EXIT

label() { chown -h 0:0 "$1"; chmod "$2" "$1"; setfattr -h -n security.selinux -v "$CTX" "$1"; }

n=0
while read -r op a b; do
  n=$((n + 1))
  case "$op" in
    ""|\#*) continue ;;
    rm)    [ -e "$M$a" ] || die "line $n: $a not in image"; rm -rf "$M$a" ;;
    mkdir) mkdir "$M$a"; label "$M$a" 0755 ;;
    put)   cp "$BASE/$a" "$M$b"; label "$M$b" 0644 ;;
    tree)  mkdir "$M$b"; label "$M$b" 0755
           cp -r "$BASE/$a/." "$M$b/"
           find "$M$b" -mindepth 1 -type d | while read -r d; do label "$d" 0755; done
           find "$M$b" -mindepth 1 -type f | while read -r f; do label "$f" 0644; done ;;
    *)     die "line $n: cannot parse: $op $a $b" ;;
  esac
done < "$PLAN"
sync
echo "plan_mount: applied $PLAN"
