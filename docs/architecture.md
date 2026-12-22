# Architecture

```
┌─────────────────────────── app (Android) ───────────────────────────┐
│ MainActivity ─ Compose NavHost (15 screens)                         │
│   ui/screens/*  ui/game/GameRoute → GameViewModel → GameSession     │
│   ui/components/GameBoard (Compose Canvas + accessible tap targets)  │
│                                                                     │
│ AppContainer (manual DI, overridden in tests)                       │
│   ProgressRepository ── Room (progress, wallet, stats, daily,       │
│                               themes, reward ledger)                │
│   SettingsRepository ── DataStore (sound, vibration, theme, …)      │
│   LevelRepository ───── assets/levels (1,000 verified JSON levels)  │
│                         + on-device daily generator                 │
│   AdService ─────────── AdMobAdService | FakeAdService | NoAds      │
│   SoundManager, ReminderScheduler (WorkManager), BackupManager      │
└──────────────────────────────┬──────────────────────────────────────┘
                               │ depends on
┌──────────────────── core/engine (pure Kotlin/JVM) ──────────────────┐
│ Model (Arrow, Puzzle) · Rules (BoardState) · GameSession · Scoring  │
│ PuzzleSolver · PuzzleVerifier · PuzzleGenerator · Campaign          │
│ LevelCatalogue (JSON) · tools/GenerateLevels (catalogue builder)    │
└─────────────────────────────────────────────────────────────────────┘
```

## Key decisions
* **One pure-Kotlin engine module.** Rules, solver, verifier, generator and the catalogue format live in `:core:engine`. The app, the catalogue generator and the tests all use the same rules, and engine tests run in seconds without Android.
* **Offline first.** Levels ship in the APK. Daily puzzles are generated on the device and solved before they are shown. The network is only used by ads.
* **Rewards are transactional.** Coins and hints change only inside Room transactions together with the record that justifies them. Rewarded ads carry a unique token stored in a ledger table, so a duplicate SDK callback cannot pay twice.
* **Ads are behind an interface.** `AdService` hides AdMob. Tests use `FakeAdService` to script fill, no-fill, offline, skipped and duplicate callbacks. `ENABLE_ADS=false` swaps in `NoAdsService`.
* **Consent before ads.** `AdMobAdService` runs Google's User Messaging Platform before initialising the SDK, and Settings shows "Ad privacy choices" when a region requires it.
* **Configuration outside the code.** `app/build.gradle.kts` reads every environment-specific value from Gradle properties or environment variables (GitHub Variables and Secrets). Defaults are Google's test ad units.

## Screens
| # | Screen | File |
| --- | --- | --- |
| 1 | Splash | `ui/screens/SplashScreen.kt` (+ system splash) |
| 2 | Welcome & onboarding | `OnboardingScreen.kt` |
| 3 | Home | `HomeScreen.kt` |
| 4 | Campaign map | `CampaignScreens.kt` (`CampaignScreen`) |
| 5 | Level selection | `CampaignScreens.kt` (`LevelSelectScreen`) |
| 6 | Gameplay | `ui/game/GameScreen.kt` |
| 7 | Pause | `GameScreen.kt` (`PauseDialog`) |
| 8 | Hint | `GameScreen.kt` (`HintDialog` + highlight) |
| 9 | Level completed | `GameScreen.kt` (`CompletedOverlay`) |
| 10 | Level failed | `GameScreen.kt` (`FailedOverlay`) |
| 11 | Daily challenge | `DailyScreen.kt` |
| 12 | Rewards & shop | `ShopScreen.kt` |
| 13 | Profile | `ProfileScreen.kt` |
| 14 | Settings (+ privacy policy) | `SettingsScreen.kt`, `PrivacyPolicyScreen.kt` |
| 15 | Connectivity / ad error | `AdErrorScreen.kt` |
