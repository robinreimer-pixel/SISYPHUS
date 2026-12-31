# SISYPHUS — native Android v0.1

The Body Is the Dungeon. Local Android training RPG prototype.

## Build
Use Android SDK Platform 35, JDK 17, Gradle 8.9 and Android Gradle Plugin 8.7.3. Run bash tests/run.sh and gradle :app:assembleDebug. GitHub Actions provides a debug APK artifact when the build succeeds.

## Features
Local JSON save and backup, physiology-inspired game stats (not medical measurements), lifetime XP and a changing current level, sarcastic distance and pace achievements, reduced XP for manual runs, GPX/TCX import, strength/nutrition/weight logs, equipment history, quests, and vector achievement badges.

GPX/TCX import is manual and uses elapsed time. Imported files are not proof of authenticity. No internet permission. Automatic Strava and Health Connect integration is not implemented. This is a prototype, not a medical model or a production-tested app.

## Updating
Keep application ID se.sisyphus.rpg, the signing certificate and a compatible save schema. The build uses the workflow run number as versionCode. For persistent signing, configure the GitHub Actions repository secret SISYPHUS_SIGNING_BUNDLE with a JSON object containing a base64 PKCS12 keystore (key alias sisyphus) and its password, with properties keystore and password. Never commit the secret or keystore. Keep a private offline copy.

With the secret, download SISYPHUS-stable-APK. Without it, SISYPHUS-test-APK uses a disposable debug certificate and is not suitable for updates across builds. Export a backup before uninstalling a test build. Do not mix test and stable installations without exporting your data first.
