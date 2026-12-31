#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
javac -d "$out" app/src/main/java/se/sisyphus/rpg/{Engine,GpsImport}.java tests/EngineTest.java
java -cp "$out" EngineTest
