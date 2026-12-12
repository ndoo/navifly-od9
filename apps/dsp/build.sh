#!/bin/sh
# Builds out/libod9dsp.so and out/dsp-unsigned.apk, and signs out/dsp.apk when
# SIGN_KEY (PKCS#8 .pk8) and SIGN_CERT (.x509.pem) name the platform key pair.
# Needs ANDROID_PLATFORM_JAR, ANDROID_BUILD_TOOLS and ANDROID_NDK (see Dockerfile).
set -eu

cd "$(dirname "$0")"
: "${ANDROID_PLATFORM_JAR:?}" "${ANDROID_BUILD_TOOLS:?}" "${ANDROID_NDK:?}"
OUT=out
rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/gen" "$OUT/dex"

CC="$ANDROID_NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/armv7a-linux-androideabi27-clang"
"$CC" -shared -fPIC -O2 -Wall -Wextra -Werror -fvisibility=hidden \
    -Wl,-soname,libod9dsp.so -o "$OUT/libod9dsp.so" jni/od9dsp.c

"$ANDROID_BUILD_TOOLS/aapt2" compile --dir res -o "$OUT/res.zip"
"$ANDROID_BUILD_TOOLS/aapt2" link -o "$OUT/base.apk" -I "$ANDROID_PLATFORM_JAR" \
    --manifest AndroidManifest.xml -A assets --java "$OUT/gen" \
    --min-sdk-version 27 --target-sdk-version 27 "$OUT/res.zip"

find src "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
javac -nowarn -source 8 -target 8 -Xlint:-options -bootclasspath "$ANDROID_PLATFORM_JAR:$ANDROID_BUILD_TOOLS/core-lambda-stubs.jar" \
    -d "$OUT/classes" @"$OUT/sources.txt"
find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
"$ANDROID_BUILD_TOOLS/d8" --release --min-api 27 --lib "$ANDROID_PLATFORM_JAR" \
    --output "$OUT/dex" @"$OUT/classes.txt"

cp "$OUT/base.apk" "$OUT/unaligned.apk"
(cd "$OUT/dex" && zip -q -j ../unaligned.apk classes.dex)
"$ANDROID_BUILD_TOOLS/zipalign" -f 4 "$OUT/unaligned.apk" "$OUT/dsp-unsigned.apk"

if [ -n "${SIGN_KEY:-}" ] && [ -n "${SIGN_CERT:-}" ]; then
    "$ANDROID_BUILD_TOOLS/apksigner" sign --key "$SIGN_KEY" --cert "$SIGN_CERT" \
        --v1-signing-enabled true --v2-signing-enabled true \
        --out "$OUT/dsp.apk" "$OUT/dsp-unsigned.apk"
fi
ls -l "$OUT"/*.apk "$OUT/libod9dsp.so"
