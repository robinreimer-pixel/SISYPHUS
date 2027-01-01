# SISYPHUS 2.3 — Training Lab

Native Android local training analysis hub. Same application ID as v0.1, compatible with the original local save and backup (additional hub fields). Requires the original private signing certificate for in-place upgrades.

## Data flow
- Export your own GPS activities as GPX/TCX from Strava. Import multiple files or share them to SISYPHUS. GPS import uses elapsed time, not Strava moving time.
- Export FitNotes Android Workout data as CSV. Import it or place it in a dedicated sync folder. Imported FitNotes rows replace the previous FitNotes rows for dates in a complete export. Identical sets in the same file are preserved. Files with invalid rows are rejected rather than replacing partial history.
- Select a local folder through Android Storage Access Framework. SISYPHUS reads the folder on startup or on demand; GPS imports use timestamp IDs for duplicate detection, and the most recently modified CSV is used. Use a dedicated folder with only workout exports, not body metrics. Health Connect read-only sync on demand for Strava and Garmin Connect running sessions (last 29 days, distance and optional heart rate). Deduplicates overlapping timed GPS/Health Connect activities. No direct cloud API or automatic FitNotes export.
- All analysis is local. No internet permission, no secrets or training history in the repository. Health Connect access is explicit and revocable. GPX raw positions are not stored; original files stay in the selected folder. Export a JSON backup before upgrading.

## Analysis
Calendar week plan, rolling 7/28-day running volume, 12-week overview, multiple-run days, manual tempo/route classification, comparable commute pace and HR, GPX elapsed-time split and HR drift estimates, FitNotes exercise progress, long-run ladder and optional nutrition test log. Data coverage is displayed; no medical readiness prediction or automatic training plan change. HR/pace drift is a field proxy, not laboratory-measured durability. GPX must be a running activity; TCX sport is checked, GPX sport is not guaranteed by the format. Confirm the type of exported files before importing.

## Build
SDK 36, JDK 17, Gradle 8.11.1, AGP 8.9.1. Run bash tests/run.sh. GitHub Actions uses the private SISYPHUS_SIGNING_BUNDLE secret and validates the original certificate. Keep the key outside the repo.

## Navigation
Three fixed bottom tabs: Overview, Running and Strength. One sync button at the top of Overview. Combined weekly and rolling totals, latest sessions and weekly trend are visible without switching screens. Settings and optional logs are secondary; Ultra is accessible from Running.

## Screenshot import
Select or share a single screenshot. Bundled ML Kit Latin OCR runs locally, then a heuristic parser suggests date, running distance/time/average heart rate or strength exercise/weight/reps. Review and correct before saving. Images and raw OCR text are not persisted. No GPS stream or measured splits can be recovered from a summary image. Similar runs require explicit merge or separate-save choice; strength imports merge missing set multiplicities by date by default. FitNotes full CSV exports remain authoritative. No cloud AI.
