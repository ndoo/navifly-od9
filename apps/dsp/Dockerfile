# Build environment for apps/dsp: JDK, Android SDK platform 27, build-tools and NDK.
#   docker build -t od9-dsp-build apps/dsp/
#   docker run --rm -v "$PWD":/work -w /work/apps/dsp od9-dsp-build ./build.sh
#   docker run --rm -v "$PWD":/work -w /work/apps/dsp od9-dsp-build test/run.sh
# Building the image downloads the Android SDK and accepts its licences.
FROM --platform=linux/amd64 eclipse-temurin:17-jdk-jammy

ARG CMDLINE_TOOLS=11076708
ARG BUILD_TOOLS=34.0.0
ARG NDK=26.3.11579264

ENV ANDROID_HOME=/opt/android-sdk
RUN apt-get update && apt-get install -y --no-install-recommends curl unzip python3 \
    && rm -rf /var/lib/apt/lists/* \
    && mkdir -p "$ANDROID_HOME/cmdline-tools" \
    && curl -fsSL -o /tmp/clt.zip \
        "https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS}_latest.zip" \
    && unzip -q /tmp/clt.zip -d "$ANDROID_HOME/cmdline-tools" \
    && mv "$ANDROID_HOME/cmdline-tools/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest" \
    && rm /tmp/clt.zip \
    && yes | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses >/dev/null \
    && "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" \
        "platforms;android-27" "build-tools;${BUILD_TOOLS}" "ndk;${NDK}" >/dev/null

ENV ANDROID_PLATFORM_JAR=$ANDROID_HOME/platforms/android-27/android.jar \
    ANDROID_BUILD_TOOLS=$ANDROID_HOME/build-tools/$BUILD_TOOLS \
    ANDROID_NDK=$ANDROID_HOME/ndk/$NDK
RUN apt-get update && apt-get install -y --no-install-recommends zip gcc libc6-dev \
    && rm -rf /var/lib/apt/lists/*
