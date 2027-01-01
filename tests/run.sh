#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
javac -d "$out" app/src/main/java/se/sisyphus/rpg/{Engine,GpsImport,FitNotesImport,RunAnalysis,TrainingMetrics,SyncIdentity,ScreenshotParser}.java tests/{EngineTest,HubTest,ScreenshotTest}.java
java -cp "$out" EngineTest
java -cp "$out" HubTest

java -cp "$out" ScreenshotTest
