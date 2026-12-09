#!/usr/bin/env sh
# Small Gradle bootstrapper. Downloads the pinned Gradle distribution on first use.
set -eu
VERSION="9.2.1"
BASE="${GRADLE_USER_HOME:-$HOME/.gradle}/wrapper/dists/gradle-${VERSION}-bin/spawneraudit"
GRADLE="$BASE/gradle-${VERSION}/bin/gradle"
if [ ! -x "$GRADLE" ]; then
  mkdir -p "$BASE"
  ZIP="$BASE/gradle-${VERSION}-bin.zip"
  if [ ! -f "$ZIP" ]; then
    if command -v curl >/dev/null 2>&1; then curl -fL "https://services.gradle.org/distributions/gradle-${VERSION}-bin.zip" -o "$ZIP"
    else wget "https://services.gradle.org/distributions/gradle-${VERSION}-bin.zip" -O "$ZIP"; fi
  fi
  unzip -q -o "$ZIP" -d "$BASE"
fi
exec "$GRADLE" "$@"
