# Testing

| Layer | Where | What | Runs |
| --- | --- | --- | --- |
| 1. Unit | `core/engine/src/test` | Arrow geometry, collision, escape, undo, restart, scoring, hints, solver, verifier | every push |
| 2. Puzzle | `LevelIntegrityTest`, `GeneratorStressTest`, `scripts/validate_levels.py` | Loads, validates, solves and replays **all 1,000** shipped levels; manifest consistency; progression; reproducibility from seed; generator stress on 8–12 boards, min/max lengths, dense/sparse, unsolvable rejection, timeouts, a year of daily puzzles | every push |
| 3. UI | `app/src/test` (Robolectric + Compose) | Every screen, navigation, popups, gameplay, Room/DataStore persistence, backup/restore, AdMob test matrix with the fake provider | every push |
| 4. Device E2E | `app/src/androidTest` | Full user journey (install → onboarding → level 1 → victory → Room → next level → close/reopen → rewarded hint → continue), offline gameplay, every screen | PRs and pushes to `main`/`develop`, emulator API 26 and 35 |

## Run locally
```bash
python3 scripts/validate_levels.py           # independent level check
./gradlew :core:engine:test                  # engine + all-level gate
./gradlew :app:testDebugUnitTest             # app logic + Compose UI on JVM
./gradlew :app:lintDebug
./gradlew :app:connectedDebugAndroidTest     # needs an emulator or device
```

Screenshots in `docs/screenshots` are rendered by `ScreenshotCapture`:
`./gradlew :app:testDebugUnitTest --tests '*ScreenshotCapture*' -Pscreenshots`

## AdMob test matrix (`AdLogicTest`, `ScreenTests`)
| Case | Expected | Covered by |
| --- | --- | --- |
| Banner loaded | shown on home, campaign, level select, shop | `home_allButtonsWork` |
| Banner no-fill | hidden | `banner_noFillIsHidden` |
| Rewarded completed | exactly one reward | `rewardedCompletedGrantsOneReward` |
| Rewarded skipped | no reward | `skippedRewardGivesNothing`, `hint_skippedAdGivesNothing` |
| Duplicate callback | one reward | `duplicateCallbackGrantsOnlyOnce`, `hint_rewardedAdGrantsExactlyOneHint` |
| Load failed / offline | Screen 15, continue playing | `adError_*`, `offlineGameplay` |
| Interstitial failed | next level still opens | `interstitialFailureStillContinues` |

Automated tests never touch live ad inventory. Validate real AdMob units with a manual smoke test on a registered test device before each release (see the release checklist).
