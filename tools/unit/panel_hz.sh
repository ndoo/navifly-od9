#!/usr/bin/env bash
# Measures the panel refresh rate: frames counted by the display's per-frame interrupt, timed on the unit.
#
# usage: panel_hz.sh <unit-ip> [seconds]     (seconds defaults to 120)
set -euo pipefail
IP="${1:?usage: panel_hz.sh <unit-ip> [seconds]}"
S="${2:-120}"
A=(adb -s "${IP}:5555")
adb connect "${IP}:5555" >/dev/null
"${A[@]}" shell "grep disp-color /proc/interrupts; cut -d' ' -f1 /proc/uptime; sleep $S;
  grep disp-color /proc/interrupts; cut -d' ' -f1 /proc/uptime" | tr -d '\r' |
  awk 'NR % 2 == 1 { n = 0; for (i = 2; i <= NF && $i ~ /^[0-9]+$/; i++) n += $i; c[NR] = n }
       NR % 2 == 0 { t[NR] = $1 }
       END { f = c[3] - c[1]; d = t[4] - t[2]; printf "%d frames in %.2f s = %.3f Hz\n", f, d, f / d }'
