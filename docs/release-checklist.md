# Release checklist

## One-time setup (owner)
- [ ] AdMob: create the app and 3 ad units (banner, interstitial, rewarded). Put the ids in GitHub **Variables**: `ADMOB_APP_ID`, `ADMOB_BANNER_ID`, `ADMOB_INTERSTITIAL_ID`, `ADMOB_REWARDED_ID`.
- [ ] AdMob: add your phone as a test device; set up the GDPR and US-state privacy messages under *Privacy & messaging* (the app already shows them through UMP).
- [ ] AdMob: publish `app-ads.txt` on the developer website listed in Play Console.
- [ ] Upload keystore: `keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000`, then `base64 -w0 upload.jks` into secret `ANDROID_KEYSTORE_BASE64`; add `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. Keep a private backup of the keystore.
- [ ] GitHub → Settings → Environments → `production`: required reviewer, move the signing secrets there.
- [ ] Host `docs/privacy-policy.md` (GitHub Pages or any site) and set Variable `PRIVACY_POLICY_URL`.
- [ ] Play Console: create the app with package `com.arrowescape.game` (or set `APPLICATION_ID`), enable Play App Signing.
- [ ] Play Console: store listing (text in `docs/play-store-listing.md`, graphics in `docs/play-store/`, screenshots in `docs/screenshots/`), content rating, target audience (13+), *Contains ads = Yes*, Data safety (see listing doc), Ads ID declaration = Yes.
- [ ] Optional: service account with release permissions → secret `PLAY_SERVICE_ACCOUNT_JSON` to auto-upload drafts to the internal track.
- [ ] Protect `main`: require PRs and the "Build, lint and test" and E2E checks.

## Every release
- [ ] CI green on `main` (engine, all 1,000 levels, Robolectric UI, lint, release AAB).
- [ ] E2E green on API 26 and 35.
- [ ] Bump `APP_VERSION_NAME`/`APP_VERSION_CODE` Variables (or let the workflow use the tag and run number).
- [ ] Tag `vX.Y.Z` and push; approve the `production` environment run.
- [ ] Download `arrow-escape-production-aab` (AAB + `mapping.txt`).
- [ ] Smoke test with real ad units on a registered test device: banner, interstitial after level 6+, rewarded hint and rewarded coins, consent form, offline play.
- [ ] Upload to the internal track, then closed testing (new personal developer accounts need 12 testers for 14 days before production), then production.

## Release gates (automated)
Gradle build · Kotlin compile · lint · unit tests · 1,000+ levels load · structurally valid · solved · replayed · UI screen tests · gameplay E2E · offline E2E · Room persistence · AdMob mock rewards · signing validated (build fails without keys or with test ad ids) · signed AAB produced.
