#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
javac -d "$out" ../splat/java/app/lawnchair/personal/{OrbitalCloud,WallpaperField}.java OrbitalCloudTest.java
java -Djava.awt.headless=true -ea -cp "$out" app.lawnchair.personal.OrbitalCloudTest "$@"
