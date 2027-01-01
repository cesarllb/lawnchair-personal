#!/usr/bin/env bash
# Run the fork's production Enter handler with a deterministic clock and view tree.
set -euo pipefail
if [[ -n ${JAVA_HOME:-} ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
cd "$(dirname "$0")"
src=../../../src/com/android/launcher3
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
bash search/fixtures.sh "$work/src"
javac --release 21 -sourcepath "$work/src" -d "$work/classes" \
    "$src/search/SearchAlgorithm.java" "$src/search/SearchCallback.java" \
    "$src/allapps/search/AllAppsSearchBarController.java" search/CheckSearch.java
java -ea -cp "$work/classes" CheckSearch
