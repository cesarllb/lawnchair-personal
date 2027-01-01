#!/usr/bin/env bash
# Run DrawerScene with a deterministic frame clock, without Android or wallpaper access.
set -euo pipefail
if [[ -n ${JAVA_HOME:-} ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
cd "$(dirname "$0")"
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
bash drawer/fixtures.sh "$work/src"
javac --release 8 -Xlint:-options -sourcepath "$work/src" -d "$work/classes" \
    ../drawer/java/app/lawnchair/personal/DrawerScene.java drawer/CheckDrawer.java
java -ea -cp "$work/classes" app.lawnchair.personal.CheckDrawer
