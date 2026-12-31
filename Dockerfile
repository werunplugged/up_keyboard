# Build image for UP Keyboard (Jenkins: Build Android/up_keyboard).
# Same recipe as up_welcome_app's image, for Java 21 and SDK platform 36, plus the NDK for the native
# code (dictionary and Whisper voice input). Keep the versions in sync with app/build.gradle.kts.
# This repository is public: no passwords, tokens or internal addresses here. None are needed, it only
# downloads the public Android SDK and NDK.

# Java 21.0.13. The digest pins the exact image, a tag can be replaced.
FROM amazoncorretto:21.0.13@sha256:fc1249635192ffe79bd3ed02a7c8c66898c7008c56aa787d1aaca007e7dd3172

WORKDIR /project

# Build essentials, and Git LFS for the voice model (see checkVoiceModel in app/build.gradle.kts)
RUN yum -y group install 'Development Tools' \
    && yum -y install --allowerasing coreutils git-lfs \
    && git lfs install --system

# BUILD_TOOLS_VERSION is what Android Gradle Plugin 9.1.1 builds with; installing it here keeps
# Gradle from downloading it on every build. It also provides zipalign and apksigner on the PATH
# for the shared builder. NDK_VERSION is ndkVersion in app/build.gradle.kts.
# SDK_SHA1 is the checksum Google publishes for this file in
# https://dl.google.com/android/repository/repository2-3.xml
ENV SDK_URL="https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip" \
    SDK_SHA1=5fdcc763663eefb86a5b8879697aa6088b041e70 \
    ANDROID_HOME="/usr/local/android-sdk" \
    ANDROID_VERSION=36 \
    BUILD_TOOLS_VERSION=36.0.0 \
    NDK_VERSION=28.0.13004108

# Android command-line tools. Stops if the download fails or is not the expected file.
RUN mkdir -p "$ANDROID_HOME/cmdline-tools" \
    && cd "$ANDROID_HOME/cmdline-tools" \
    && curl -fsSL -o sdk.zip "$SDK_URL" \
    && echo "$SDK_SHA1  sdk.zip" | sha1sum -c - \
    && unzip -q sdk.zip \
    && rm sdk.zip \
    && mv cmdline-tools latest

# Android platform, build tools and NDK (sdkmanager checks these downloads itself)
RUN yes | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses > /dev/null \
    && "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" "build-tools;${BUILD_TOOLS_VERSION}" "platforms;android-${ANDROID_VERSION}" "platform-tools" "ndk;${NDK_VERSION}"

RUN mkdir /home/.sonar && chmod 777 /home/.sonar
ENV SONAR_USER_HOME=/home/.sonar

# zipalign for the shared builder
RUN cp "$ANDROID_HOME/build-tools/${BUILD_TOOLS_VERSION}/zipalign" /bin/ \
    && cp "$ANDROID_HOME/build-tools/${BUILD_TOOLS_VERSION}/lib64/"* /lib64/ \
    && chmod 755 /bin/zipalign

# apksigner for the shared builder
ENV PATH="$PATH:$ANDROID_HOME/build-tools/${BUILD_TOOLS_VERSION}"

# The build user. It owns the SDK, everyone else can only read it.
RUN groupadd -g 1000 unplugged && adduser -g unplugged -u 1000 unplugged \
    && chown -R unplugged:unplugged "$ANDROID_HOME" && chmod -R a+rX "$ANDROID_HOME"

CMD ["/bin/bash"]
