# Build image for UP Keyboard (Jenkins: Build Android/up_keyboard).
# Same recipe as up_welcome_app's image, for SDK platform 36, plus the NDK for the native code
# (dictionary and Whisper voice input). Keep the versions in sync with app/build.gradle.kts.
FROM amazoncorretto:17.0.20

WORKDIR /project

# Install Build Essentials
RUN yum -y update \
    && yum -y group install 'Development Tools' \
    && yum -y install --allowerasing coreutils

# Set Environment Variables
# BUILD_TOOLS_VERSION is what Android Gradle Plugin 9.1.1 builds with; installing it here keeps
# Gradle from downloading it on every build. It also provides zipalign and apksigner on the PATH
# for the shared builder. NDK_VERSION is ndkVersion in app/build.gradle.kts.
ENV SDK_URL="https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip" \
    ANDROID_HOME="/usr/local/android-sdk" \
    ANDROID_VERSION=36 \
    BUILD_TOOLS_VERSION=36.0.0 \
    NDK_VERSION=28.0.13004108

# Download Android SDK
RUN mkdir -p "$ANDROID_HOME/cmdline-tools" .android \
    && cd "$ANDROID_HOME/cmdline-tools" \
    && curl -o sdk.zip $SDK_URL \
    && unzip sdk.zip \
    && rm sdk.zip \
    && mkdir "$ANDROID_HOME/licenses" || true \
    && echo "24333f8a63b6825ea9c5514f83c2829b004d1fee" > "$ANDROID_HOME/licenses/android-sdk-license"

RUN mv $ANDROID_HOME/cmdline-tools/cmdline-tools $ANDROID_HOME/cmdline-tools/latest \
    && yes | $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager --licenses

# Install Android Build Tool, Libraries and NDK
RUN $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager --update
RUN $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager "build-tools;${BUILD_TOOLS_VERSION}" "platforms;android-${ANDROID_VERSION}" "platform-tools" "ndk;${NDK_VERSION}"

RUN mkdir /home/.sonar && chmod 777 /home/.sonar
ENV SONAR_USER_HOME=/home/.sonar

# Copy zipalign to bin directory
RUN cp /usr/local/android-sdk/build-tools/${BUILD_TOOLS_VERSION}/zipalign /bin/ \
    && cp /usr/local/android-sdk/build-tools/${BUILD_TOOLS_VERSION}/lib64/* /lib64/ \
    && chmod 777 /bin/zipalign

# Adjust permissions for Android SDK
RUN chown -R root:root $ANDROID_HOME && chmod -R 777 $ANDROID_HOME

# Set the PATH to include build-tools for apksigner
ENV PATH="$PATH:$ANDROID_HOME/build-tools/${BUILD_TOOLS_VERSION}"

# Create user and group
RUN groupadd -g 1000 unplugged && adduser -g unplugged -u 1000 unplugged

CMD ["/bin/bash"]
