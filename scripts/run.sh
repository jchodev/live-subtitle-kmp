#!/bin/bash
# Build the app and open it straight from the build folder (for development).
set -euo pipefail
cd "$(dirname "$0")/.."

./scripts/build.sh
open desktopApp/build/compose/binaries/main/app/LiveSubtitle.app
