#!/bin/bash
# Build the app and copy it to Applications, so it opens with a double-click.
# Run it again after changing the code to update the installed app.
set -euo pipefail
cd "$(dirname "$0")/.."

./scripts/build.sh

APP="desktopApp/build/compose/binaries/main/app/LiveSubtitle.app"
FOLDER="/Applications"
[ -w "$FOLDER" ] || FOLDER="$HOME/Applications"
mkdir -p "$FOLDER"
TARGET="$FOLDER/LiveSubtitle.app"

# Only replace an app that is ours.
if [ -e "$TARGET" ]; then
  ID=$(/usr/libexec/PlistBuddy -c "Print :CFBundleIdentifier" "$TARGET/Contents/Info.plist" 2>/dev/null || echo unknown)
  if [ "$ID" != "com.jerry.livesubtitle" ]; then
    echo "$TARGET is a different app ($ID); not replacing it." >&2
    exit 1
  fi
  rm -rf "$TARGET"
fi

ditto "$APP" "$TARGET"
codesign --verify --strict "$TARGET"

echo "Installed: $TARGET"
open "$TARGET"
