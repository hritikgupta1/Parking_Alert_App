#!/bin/sh
set -eu
VERSION=8.9
BASE="${GRADLE_USER_HOME:-$HOME/.gradle}/parking-alert-gradle-$VERSION"
EXE="$BASE/gradle-$VERSION/bin/gradle"
if [ ! -x "$EXE" ]; then
  echo "Gradle $VERSION is not installed. Download it from https://gradle.org/releases/ or use Android Studio Gradle sync."
  exit 1
fi
exec "$EXE" "$@"
