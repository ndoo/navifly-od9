#!/usr/bin/env bash
# Patches Play services' phenotype.db on a unit against the settings loop in docs/modifications/play-services-loop.md,
# or puts a saved copy back. The saved copy holds the unit's Google account names; keep it private.
#
# usage: gms_phenotype.sh <unit-ip> patch   [backup-dir]   (backup-dir defaults to ./phenotype-backup)
#        gms_phenotype.sh <unit-ip> restore [backup-dir]
set -euo pipefail
USAGE="usage: gms_phenotype.sh <unit-ip> patch|restore [backup-dir]"
IP="${1:?$USAGE}"
MODE="${2:?$USAGE}"
BK="${3:-phenotype-backup}"
HERE="$(cd "$(dirname "$0")" && pwd)"
A=(adb -s "${IP}:5555")
D=/data/data/com.google.android.gms/databases
T=/data/local/tmp/od9-phenotype

case "$MODE" in
  patch) [ ! -e "$BK/phenotype.db" ] || { echo "$BK/phenotype.db exists; move it or pass another backup-dir" >&2; exit 1; } ;;
  restore) [ -f "$BK/phenotype.db" ] || { echo "no $BK/phenotype.db" >&2; exit 1; } ;;
  *) echo "$USAGE" >&2; exit 2 ;;
esac

adb connect "${IP}:5555" >/dev/null
WORK="$(mktemp -d)"
cleanup() {
  "${A[@]}" shell su 0 rm -rf "$T" >/dev/null 2>&1 || true
  "${A[@]}" shell su 0 pm enable com.google.android.gms >/dev/null 2>&1 || true
  rm -rf "$WORK"
}
trap cleanup EXIT

OWNER="$("${A[@]}" shell su 0 stat -c %U:%G "$D/phenotype.db" | tr -d '\r')"
"${A[@]}" shell su 0 pm disable com.google.android.gms >/dev/null

if [ "$MODE" = patch ]; then
  "${A[@]}" shell su 0 sh -c "'mkdir -p $T && cp $D/phenotype.db* $T/ && chmod 644 $T/*'"
  for f in phenotype.db phenotype.db-wal phenotype.db-shm; do
    "${A[@]}" pull "$T/$f" "$WORK/" >/dev/null 2>&1 || true
  done
  mkdir -p "$BK"
  cp "$WORK"/phenotype.db* "$BK/"
  python3 -I "$HERE/phenotype_columns.py" "$WORK/phenotype.db"
  SRC="$WORK/phenotype.db"
else
  SRC="$BK/phenotype.db"
  [ ! -f "$BK/phenotype.db-wal" ] || { cp "$BK"/phenotype.db* "$WORK/"; SRC="$WORK/phenotype.db"; \
    python3 -I -c 'import sqlite3, sys; sqlite3.connect(sys.argv[1]).execute("PRAGMA wal_checkpoint(TRUNCATE)")' "$SRC"; }
fi

"${A[@]}" shell su 0 mkdir -p "$T"
"${A[@]}" push "$SRC" "$T/new.db" >/dev/null
"${A[@]}" shell su 0 sh -c "'rm -f $D/phenotype.db-wal $D/phenotype.db-shm && cat $T/new.db > $D/phenotype.db \
  && chown $OWNER $D/phenotype.db && chmod 660 $D/phenotype.db && restorecon $D/phenotype.db >/dev/null'"
echo "$MODE done; Play services enabled again"
