# SISYPHUS — native Android v0.1

The Body Is the Dungeon. Local Android training RPG prototype.

## Build
Use Android SDK Platform 35, JDK 17, Gradle 8.9 and Android Gradle Plugin 8.7.3. Run bash tests/run.sh and gradle :app:assembleDebug. GitHub Actions provides a debug APK artifact when the build succeeds.

## Features
Local JSON save and backup, physiology-inspired game stats (not medical measurements), lifetime XP and a changing current level, sarcastic distance and pace achievements, reduced XP for manual runs, GPX/TCX import, strength/nutrition/weight logs, equipment history, and quests.

GPX/TCX import is manual and uses elapsed time. Imported files are not proof of authenticity. No internet permission. Automatic Strava and Health Connect integration is not implemented. This is a prototype, not a medical model or a production-tested app. Illustrations are compact WebP variants of the original project graphics.

Debug builds from separate runners can have different signing keys; export your local backup before uninstalling or replacing an incompatible build.
