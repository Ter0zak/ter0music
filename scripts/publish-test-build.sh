#!/usr/bin/env bash
# Publish a signed zer0play release for Obtainium.
# Usage: scripts/publish-test-build.sh "Release notes"
set -euo pipefail

repo="Ter0zak/zer0play-releases"
# SHA-256 of the public APK signing certificate on Android 0.1.14.
previous_cert="ca9348542bc6c90a84bea0c0537b79bbdeab5bdaba3fa107dff37446597daae6"

cd "$(dirname "$0")/.."

if [[ -n "$(git status --porcelain)" ]]; then
  echo "Commit your changes first, so the build matches a commit." >&2
  exit 1
fi

for name in OCTO_ANDROID_KEYSTORE OCTO_ANDROID_KEYSTORE_PASSWORD OCTO_ANDROID_KEY_ALIAS OCTO_ANDROID_KEY_PASSWORD; do
  if [[ -z "${!name:-}" ]]; then
    echo "Set $name for the existing Android release signing configuration." >&2
    exit 1
  fi
done

sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$sdk" ]]; then
  echo "Set ANDROID_HOME to the Android SDK with Build Tools 37.0.0." >&2
  exit 1
fi
tools="$sdk/build-tools/37.0.0"

./gradlew :app:assembleRelease --no-daemon

apk="app/build/outputs/apk/release/app-release.apk"
certs=$("$tools/apksigner" verify --print-certs "$apk" |
  awk '/certificate SHA-256 digest:/ { print $NF }' | sort -u)
if [[ "$certs" != "$previous_cert" ]]; then
  echo "The APK signing certificate does not match Android 0.1.14." >&2
  exit 1
fi

package=$("$tools/aapt" dump badging "$apk")
if [[ ! "$package" =~ ^package:\ name=\'app\.ter0zak\.ter0music\'\ versionCode=\'([0-9]+)\'\ versionName=\'([0-9]+\.[0-9]+\.[0-9]+)\' ]]; then
  echo "Expected a zer0play APK with a release version." >&2
  exit 1
fi
code="${BASH_REMATCH[1]}"
version="${BASH_REMATCH[2]}"
if (( code <= 25 )); then
  echo "The APK version code must exceed Android 0.1.14's version code (25)." >&2
  exit 1
fi

commit=$(git rev-parse --short HEAD)
notes="${1:-Release build from ${commit}.}"
asset="app/build/outputs/apk/release/zer0play-${version}.apk"
cp "$apk" "$asset"

gh release create "android-v$version" "$asset" \
  --repo "$repo" \
  --title "zer0play Android $version" \
  --notes "$notes

Built from $commit."
