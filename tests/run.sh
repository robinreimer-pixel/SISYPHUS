#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
javac -d "$out" app/src/main/java/se/sisyphus/rpg/{Engine,GpsImport,FitNotesImport,RunAnalysis,TrainingMetrics,SyncIdentity,ScreenshotParser,PerformanceTrends,Climb,LegacyRecords,Capacity}.java tests/{EngineTest,HubTest,ScreenshotTest,PerformanceTest,ClimbTest,LegacyTest,CapacityTest}.java
java -cp "$out" EngineTest
java -cp "$out" HubTest

java -cp "$out" ScreenshotTest

java -cp "$out" PerformanceTest

java -cp "$out" ClimbTest

java -cp "$out" LegacyTest

java -cp "$out" CapacityTest
