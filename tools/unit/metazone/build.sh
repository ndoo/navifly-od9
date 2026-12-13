#!/bin/sh
# Builds out/metazone.dex. Needs ANDROID_PLATFORM_JAR and ANDROID_BUILD_TOOLS (see apps/dsp/Dockerfile).
set -eu

cd "$(dirname "$0")"
: "${ANDROID_PLATFORM_JAR:?}" "${ANDROID_BUILD_TOOLS:?}"
rm -rf out
mkdir -p out/classes
find src stub -name '*.java' > out/sources.txt
javac -nowarn -source 8 -target 8 -Xlint:-options -bootclasspath "$ANDROID_PLATFORM_JAR" \
    -d out/classes @out/sources.txt
rm -rf out/classes/com
find out/classes -name '*.class' > out/classes.txt
"$ANDROID_BUILD_TOOLS/d8" --release --min-api 27 --lib "$ANDROID_PLATFORM_JAR" \
    --output out @out/classes.txt
mv out/classes.dex out/metazone.dex
ls -l out/metazone.dex
