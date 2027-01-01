# SISYPHUS 3.0 — Training Lab

Native Android local training analysis hub. Same application ID as v0.1, compatible with the original local save and backup (additional hub fields). Requires the original private signing certificate for in-place upgrades.

## Data flow
- Export your own GPS activities as GPX/TCX from Strava. Import multiple files or share them to SISYPHUS. GPS import uses elapsed time, not Strava moving time.
- Export FitNotes Android Workout data as CSV. Import it or place it in a dedicated sync folder. Imported FitNotes rows replace the previous FitNotes rows for dates in a complete export. Identical sets in the same file are preserved. Files with invalid rows are rejected rather than replacing partial history.
- Select a local folder through Android Storage Access Framework. SISYPHUS reads the folder on startup or on demand; GPS imports use timestamp IDs for duplicate detection, and the most recently modified CSV is used. Use a dedicated folder with only workout exports, not body metrics. Health Connect read-only sync on demand for Strava and Garmin Connect running sessions (last 29 days, distance and optional heart rate). Deduplicates overlapping timed GPS/Health Connect activities. No direct cloud API or automatic FitNotes export.
- All analysis is local. Network access is used only for the personal Strava integration; no secrets or training history in the repository. Health Connect access is explicit and revocable. GPX raw positions are not stored; original files stay in the selected folder. Export a JSON backup before upgrading.

## Analysis
Calendar week plan, rolling 7/28-day running volume, 12-week overview, multiple-run days, manual tempo/route classification, comparable commute pace and HR, GPX elapsed-time split and HR drift estimates, FitNotes exercise progress, long-run ladder and optional nutrition test log. Data coverage is displayed; no medical readiness prediction or automatic training plan change. HR/pace drift is a field proxy, not laboratory-measured durability. GPX must be a running activity; TCX sport is checked, GPX sport is not guaranteed by the format. Confirm the type of exported files before importing.

## Build
SDK 36, JDK 17, Gradle 8.11.1, AGP 8.9.1. Run bash tests/run.sh. GitHub Actions uses the private SISYPHUS_SIGNING_BUNDLE secret and validates the original certificate. Keep the key outside the repo.

## Navigation
Three fixed bottom tabs: Overview, Running and Strength. One sync button at the top of Overview. Combined weekly and rolling totals, latest sessions and weekly trend are visible without switching screens. Settings and optional logs are secondary; Ultra is accessible from Running.

## Screenshot import
Select or share a single screenshot. Bundled ML Kit Latin OCR runs locally, then a heuristic parser suggests date, running distance/time/average heart rate or strength exercise/weight/reps. Review and correct before saving. Images and raw OCR text are not persisted. No GPS stream or measured splits can be recovered from a summary image. Similar runs require explicit merge or separate-save choice; strength imports merge missing set multiplicities by date by default. FitNotes full CSV exports remain authoritative. No cloud AI.

## Personal Strava API and native strength log
Create a personal API application at https://www.strava.com/settings/api (callback domain localhost). Enter Client ID and Client Secret only in SISYPHUS on your own device. The authorization flow uses a local loopback redirect with random state. Tokens and secret are encrypted using Android Keystore and excluded from exported backups. Read-only activity access; sync fetches up to 365 days, with up to eight long-run streams per sync. No cloud backend or embedded secret. Strava subscription may be required to create an API app. Live authorization must be verified on device. Existing Health Connect and file imports are legacy options. Native strength logger pre-fills last workout, supports adding/removing sets and exercises, editing past dates and exercise history. Initial template is editable, not automatically logged.

## 3.1 dashboard
Pinned sync and workout actions, compact recent sessions, 12-week running and strength-volume charts. Aerobic trend uses weekly median pace of sensor-recorded 4.4/5.7 km runs at 125–135 bpm, prioritizing explicitly marked commuting routes and labeling unclassified distance-only matches. Strength chart compares highest weight and best set reps at latest maximum weight for a selected exercise. Missing data remains missing; charts are observations, not physiological diagnoses.

## 3.2 — The climb never ends
Editable strength goals, each equally weighted; per-set capped weight fraction times capped reps fraction, averaged across target set count. Current estimate uses last training date and heuristic retention after 14 days; historical best unaffected. Ultra preparation index (not predicted yards) uses 25/25/20/15/10/5 weights for volume, long run, aerobic pace, durability, simulation and tested nutrition. Thresholds and weights are explicitly heuristic, informed by PMID 21642857, DOI 10.1113/EP092120 and DOI 10.1186/s12970-019-0312-9; detraining references PMID 23347054 and systematic review DOI 10.3390/muscles1010001. Actual recorded race progress is separate. Unknown factors get no credit, coverage shown. Historic goal records persisted locally. Tap graph for details. All data remains local except existing Strava sync.

## 3.2.1 — The Legacy completed
Personal record overview and recent dated record highlights, with period filters and best reps at every recorded weight. Five-kilometre records use conservative whole GPS runs or contiguous full kilometre splits with near-complete elapsed coverage; no pace extrapolation or claim of exact rolling best effort. 28-day aerobic comparisons require at least three eligible moving-time observations in both periods, in the same route/distance group and 125–135 bpm. The Backyard study (DOI 10.1002/ejsc.12190) is linked in the model explanation; the index remains heuristic, not a validated yard forecast.

## 3.3 — Instrument dashboard
Six capacity metrics, historical 28-day comparison under current goals, anchored improvement popups, long-press detail, compact weekly work, hidden analysis and records. Missing measurements are unknown. Aerobic pace uses sensor runs at 125–135 bpm with moving time across distances; editable provisional goals 6 min/km, 25 min/5 km, 50 min/10 km, 3 strength days/week. Speed uses documented 5 km evidence or complete 10.00–10.05 km elapsed runs. Weakest link excludes composite ultra index and unknown metrics. Examples are not added to training plans. Aerobic interval example based on Helgerud et al. 2007, PMID 17414804; strength progression ACSM 2009, PMID 19204579; ultra and detraining references above. Scores are heuristic and not physiological measurements. New two-peak mountain icon.

## 3.3.1 — Capacity calibration
Durability uses documented duration / 1440 minutes times drift quality, age factor after 28 days, and 70/30 combination of two best observations (one observation provisional). No 24-hour extrapolation. Aerobic fallback searches 28/84/180/365 days in HR, distance, ascent/km and route bins; terrain is a proxy, weather unavailable. 10 km uses complete elapsed GPS splits. Endurance 40/40/20 volume/longest/weekly continuity; readiness weights 25/25/20/15/10/5 durability/endurance/simulation/nutrition/aerobic/strength. Known-only weighted average requires >=50% coverage; priority is weighted shortfall, not causal diagnosis. All numerical rules are heuristics, not validated physiology. Existing goals preserved.
