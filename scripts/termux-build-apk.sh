#!/usr/bin/env bash
set -euo pipefail

# ZORVEX Android Debug APK builder for Termux (Android aarch64 / x86_64)
# Usage from project root in Termux:
#   bash scripts/termux-build-apk.sh

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SDK_DIR="$HOME/android-sdk"
CMDLINE_ZIP="$HOME/cmdline-tools.zip"
CMDLINE_URL="https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"

echo "[ZORVEX] 1/5 Checking Termux build dependencies..."
if command -v pkg >/dev/null 2>&1; then
  pkg update -y
  pkg install -y openjdk-17 wget unzip git
fi

if [ -z "${JAVA_HOME:-}" ]; then
  if [ -d "/data/data/com.termux/files/usr/lib/jvm/java-17-openjdk" ]; then
    export JAVA_HOME="/data/data/com.termux/files/usr/lib/jvm/java-17-openjdk"
  elif [ -d "/data/data/com.termux/files/usr/opt/openjdk" ]; then
    export JAVA_HOME="/data/data/com.termux/files/usr/opt/openjdk"
  fi
fi

echo "[ZORVEX] 2/5 Configuring Android SDK at $SDK_DIR..."
mkdir -p "$SDK_DIR/cmdline-tools"
if [ ! -x "$SDK_DIR/cmdline-tools/latest/bin/sdkmanager" ]; then
  wget -q --show-progress "$CMDLINE_URL" -O "$CMDLINE_ZIP"
  unzip -q -o "$CMDLINE_ZIP" -d "$SDK_DIR/cmdline-tools"
  rm -rf "$SDK_DIR/cmdline-tools/latest"
  mv "$SDK_DIR/cmdline-tools/cmdline-tools" "$SDK_DIR/cmdline-tools/latest"
  rm -f "$CMDLINE_ZIP"
fi

export ANDROID_HOME="$SDK_DIR"
export ANDROID_SDK_ROOT="$SDK_DIR"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

echo "[ZORVEX] 3/5 Installing Android 36 SDK & Build Tools..."
yes | sdkmanager --licenses >/dev/null 2>&1 || true
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0"

echo "[ZORVEX] 4/5 Building ZORVEX Debug APK..."
cd "$PROJECT_DIR"
printf "sdk.dir=%s\n" "$ANDROID_HOME" > local.properties
chmod +x ./gradlew
export GRADLE_OPTS="-Xmx2048m -Dorg.gradle.daemon=false -Dorg.gradle.jvmargs=-Xmx2048m"
./gradlew :app:assembleDebug --no-daemon --stacktrace

APK_PATH="$(find app/build/outputs/apk/debug -maxdepth 2 -name '*.apk' | head -n 1)"
if [ -z "$APK_PATH" ]; then
  echo "[ZORVEX] ERROR: Debug APK output not found!"
  exit 1
fi

echo "[ZORVEX] 5/5 Exporting APK..."
if [ -d "$HOME/storage/downloads" ]; then
  cp "$APK_PATH" "$HOME/storage/downloads/ZORVEX-debug.apk"
  echo "[ZORVEX] SUCCESS! APK copied to: $HOME/storage/downloads/ZORVEX-debug.apk"
else
  cp "$APK_PATH" "$HOME/ZORVEX-debug.apk"
  echo "[ZORVEX] SUCCESS! APK copied to: $HOME/ZORVEX-debug.apk (run 'termux-setup-storage' to export to Downloads)"
fi
