#!/bin/sh
# Host tests: the Java classes that need no Android runtime, and the effect library's processing.
# Needs a JDK, a C compiler and ANDROID_PLATFORM_JAR (for the org.json class references).
set -eu

cd "$(dirname "$0")/.."
: "${ANDROID_PLATFORM_JAR:?}"
OUT=out/test
rm -rf "$OUT"
mkdir -p "$OUT"
S=src/org/od9/dsp
javac -nowarn -cp "$ANDROID_PLATFORM_JAR" -d "$OUT" test/org/od9/dsp/HostTest.java \
    test/org/od9/dsp/PhaseTest.java \
    "$S/Band.java" "$S/BandFit.java" "$S/Biquad.java" "$S/ChipModel.java" "$S/Fft.java" \
    "$S/Measure.java" "$S/MicCal.java" "$S/PhaseAnalysis.java" "$S/Split.java"
java -cp "$OUT:$ANDROID_PLATFORM_JAR" org.od9.dsp.HostTest
"${CC:-cc}" -O2 -Wall -Wextra -Wno-unused-const-variable -o "$OUT/od9dsp_test" test/od9dsp_test.c -lm -lpthread
"$OUT/od9dsp_test"
