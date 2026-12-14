#!/usr/bin/env bash
# Read-only inventory of a JCAC10003 head unit over Wi-Fi ADB. See docs/guides/dumping.md.
# The output includes the unit's serial number and network details; review it before sharing.
#
# usage: collect.sh <unit-ip> [out-dir]     (out-dir defaults to ./unit-capture)
set -euo pipefail
IP="${1:?usage: collect.sh <unit-ip> [out-dir]}"
out="${2:-unit-capture}"
A=(adb -s "${IP}:5555")
adb connect "${IP}:5555"
mkdir -p "$out"
"${A[@]}" shell getprop                    > "$out/getprop.txt"
"${A[@]}" shell uname -a                   > "$out/uname.txt"
for f in cpuinfo meminfo cmdline partitions mounts version; do
  "${A[@]}" shell cat "/proc/$f"           > "$out/proc-$f.txt"
done
"${A[@]}" shell su 0 ls -l /dev/block/platform/soc/11230000.mmc/by-name > "$out/byname.txt"
"${A[@]}" shell pm list packages -f        > "$out/packages.txt"
"${A[@]}" shell dumpsys display            > "$out/dumpsys-display.txt"
"${A[@]}" shell dumpsys audio              > "$out/dumpsys-audio.txt"
"${A[@]}" shell dumpsys bluetooth_manager  > "$out/dumpsys-bt.txt"
"${A[@]}" shell su 0 cat /proc/jadard_touch/debug > "$out/touch.txt" 2>/dev/null || true
"${A[@]}" shell cat /jancar/config/ivi-customer.ini > "$out/ivi-customer.ini" 2>/dev/null || true
"${A[@]}" shell getprop | grep -i mcu       > "$out/mcu-props.txt" || true
echo "done -> $out"
