# Arrow Escape

An offline arrow puzzle game for Android. Tap an arrow and it slides the way it points; it escapes only if its path to the edge is clear. Clear the board in the right order.

* Kotlin · Jetpack Compose · Compose Canvas board
* 1,000 verified levels (8×8 → 12×12) + an on-device daily challenge
* Room (progress, coins, stats) · DataStore (settings)
* Google AdMob with UMP consent, rewarded hints, banner and capped interstitials
* GitHub Actions: CI, emulator E2E, signed release AAB for Google Play
* English and हिन्दी

| Home | Gameplay | Hint | Complete | Campaign | Daily |
| --- | --- | --- | --- | --- | --- |
| ![](docs/screenshots/03-home.png) | ![](docs/screenshots/06-gameplay.png) | ![](docs/screenshots/08b-hint-highlight.png) | ![](docs/screenshots/09-level-completed.png) | ![](docs/screenshots/04-campaign.png) | ![](docs/screenshots/11-daily-challenge.png) |

All 15 screens: [`docs/screenshots`](docs/screenshots). Dialog screenshots are rendered on the JVM, so dialogs appear at the top instead of centred.

## Architecture
See [`docs/architecture.md`](docs/architecture.md). In short: `:core:engine` is a pure-Kotlin module with the rules, DFS solver, verifier, generator and level format; `:app` is the Android app.

## Build
Requirements: Android Studio (latest stable), JDK 21, Android SDK 36.

```bash
git clone https://github.com/tester947/Arrow-game.git
cd Arrow-game
./gradlew :app:assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:installDebug           # on a connected device
```
Debug builds use Google's **test** ad units automatically. No keys are needed.

## Configuration (GitHub Variables and Secrets)
Settings → Secrets and variables → Actions. Locally, pass the same names as `-PNAME=value` or environment variables.

| Variable | Default | Purpose |
| --- | --- | --- |
| `APP_NAME` | Arrow Escape | Launcher name |
| `APPLICATION_ID` | com.arrowescape.game | Package name (cannot change after the first Play upload) |
| `APP_VERSION_NAME` / `APP_VERSION_CODE` | tag / run number in release | Version |
| `MIN_SDK` / `TARGET_SDK` | 24 / 36 | SDK levels |
| `ADMOB_APP_ID`, `ADMOB_BANNER_ID`, `ADMOB_INTERSTITIAL_ID`, `ADMOB_REWARDED_ID` | Google test ids | Real ids for release |
| `ENABLE_ADS` | true | Turn ads off completely |
| `ENABLE_TEST_ADS` | true (false in the release workflow) | Use Google test ids |
| `ENABLE_ANALYTICS` | false | Reserved, no analytics SDK is included |
| `LEVEL_COUNT` | 1000 | Minimum levels the app and CI expect |
| `GENERATOR_VERSION` | 1 | Puzzle generator version |
| `PRIVACY_POLICY_URL` | empty | Hosted privacy policy (required by Play) |

| Secret | Purpose |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | `base64 -w0 upload.jks` |
| `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` | Upload key |
| `PLAY_SERVICE_ACCOUNT_JSON` | Optional: auto-upload drafts to the internal track |

Never commit keystores, passwords, `local.properties` or service-account JSON; `.gitignore` blocks them.

## AdMob
* Development: nothing to do; test units are built in.
* Production: create the app and banner, interstitial and rewarded units in AdMob, put the ids in the Variables above, configure *Privacy & messaging* (GDPR + US states), and publish `app-ads.txt`.
* Placements: banner on home, campaign, level select and shop (never over the board); rewarded ads only when the player asks (free hint, +30 coins); interstitial only between levels, not before level 6, at most every 3 clears and 2 minutes.
* Gameplay never waits for ads or the network. If an ad is unavailable the player sees Screen 15 with *Retry* or *Continue without ad*.

## Levels
```bash
python3 scripts/generate_levels.py --count 1000   # regenerate with the Kotlin engine, then validate
python3 scripts/validate_levels.py                # independent Python validation of every level
python3 scripts/create_level_manifest.py          # rebuild manifest.json after hand edits
```
Levels live in `app/src/main/assets/levels/<difficulty>/level_NNNN.json` with `manifest.json`. Rules and generator: [`docs/game-rules.md`](docs/game-rules.md).

## Tests
```bash
./gradlew :core:engine:test             # engine + solves and replays all 1,000 levels
./gradlew :app:testDebugUnitTest        # persistence, ads matrix, Compose UI for every screen (Robolectric)
./gradlew :app:lintDebug
./gradlew :app:connectedDebugAndroidTest   # emulator/device E2E
```
Details: [`docs/testing.md`](docs/testing.md).

## Release to Google Play
1. Do the one-time setup in [`docs/release-checklist.md`](docs/release-checklist.md).
2. Tag: `git tag v1.0.0 && git push origin v1.0.0`.
3. Approve the `production` environment run. The workflow runs every gate, signs, verifies and uploads `arrow-escape-production-aab` (AAB + R8 mapping), and optionally a draft to the internal track.
4. Upload in Play Console (listing text and data-safety answers: [`docs/play-store-listing.md`](docs/play-store-listing.md)).

## Branches
`main` (production) ← PR ← `develop` ← `feature/*`, `bugfix/*`; `release/*` for release prep. Protect `main` with required reviews and the CI + E2E checks.

## Troubleshooting
* **Build says compileSdk 37.1 is required** – you upgraded an AndroidX library past what SDK 36 supports; keep the versions in `gradle/libs.versions.toml` or install SDK 37.1 and set `COMPILE_SDK`.
* **Release build fails with "missing: KEYSTORE_PATH…"** – expected without signing secrets; `REQUIRE_SIGNING` is only set by the release workflow.
* **"Production release must set ENABLE_TEST_ADS=false"** – set real AdMob ids in Variables.
* **No ads on a real phone in debug** – debug always uses test units; test ads can take a minute to fill on first launch.
* **Level validation fails after editing JSON** – run `scripts/create_level_manifest.py` and `scripts/validate_levels.py` and fix the reported level.

Blueprint deviations and the reasons for them: [`docs/blueprint.md`](docs/blueprint.md).
