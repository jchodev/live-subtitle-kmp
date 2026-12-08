#!/bin/bash
# Build LiveSubtitle.app (with the Swift helpers inside) and sign it ad hoc.
set -euo pipefail
cd "$(dirname "$0")/.."

# gradlew needs some Java to start; fall back to the one inside Android Studio.
if [ -z "${JAVA_HOME:-}" ] && ! /usr/libexec/java_home >/dev/null 2>&1; then
  export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
fi

pkill -x LiveSubtitle 2>/dev/null || true

./gradlew :desktopApp:createDistributable

APP="desktopApp/build/compose/binaries/main/app/LiveSubtitle.app"
PLIST="$APP/Contents/Info.plist"

swiftc -O -target arm64-apple-macos26.0 native/audio-helper/main.swift -o "$APP/Contents/MacOS/audio-helper"
swiftc -O -target arm64-apple-macos26.0 native/fm-helper/main.swift -o "$APP/Contents/MacOS/fm-helper"

/usr/libexec/PlistBuddy -c "Delete :NSAudioCaptureUsageDescription" "$PLIST" 2>/dev/null || true
/usr/libexec/PlistBuddy -c "Add :NSAudioCaptureUsageDescription string LiveSubtitle listens to the sound your Mac is playing to make subtitles." "$PLIST"

/usr/libexec/PlistBuddy -c "Delete :NSSpeechRecognitionUsageDescription" "$PLIST" 2>/dev/null || true
/usr/libexec/PlistBuddy -c "Add :NSSpeechRecognitionUsageDescription string LiveSubtitle turns the sound into text on this Mac." "$PLIST"

# Older macOS then says so itself instead of failing halfway.
/usr/libexec/PlistBuddy -c "Delete :LSMinimumSystemVersion" "$PLIST" 2>/dev/null || true
/usr/libexec/PlistBuddy -c "Add :LSMinimumSystemVersion string 26.0" "$PLIST"

codesign --force --sign - "$APP/Contents/MacOS/audio-helper"
codesign --force --sign - "$APP/Contents/MacOS/fm-helper"
codesign --force --sign - --requirements '=designated => identifier "com.jerry.livesubtitle"' "$APP"

echo "Built $APP"
