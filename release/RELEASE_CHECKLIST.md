# Release checklist

Nothing here has been done yet. Work from top to bottom.

## 1. Accounts and values that only the owner has

- [ ] AdMob: create the app and five ad units: banner, interstitial, rewarded, native, app open.
- [ ] AdMob, banner unit: under ad types, turn video off. Ads beside the open microphone must be silent.
- [ ] AdMob, Blocking controls: highest ad content rating G.
- [ ] AdMob, Privacy and messaging: create and publish the European regulations message and the US states message for this app. Without a published message, the app shows no consent form.
- [ ] Put `ADMOB_APP_ID`, `AD_BANNER`, `AD_INTERSTITIAL`, `AD_REWARDED`, `AD_NATIVE` and `AD_APP_OPEN` into `local.properties`.
- [ ] Firebase: create a project, add `com.jodmdia.drumtuner`, turn on Analytics and Crashlytics, and save `google-services.json` in `app/`. Set event data retention to 2 months, as the privacy policy says. Keep data sharing and Google signals off.
- [ ] Publish `PRIVACY_POLICY.md` at a public address, and put that address into `local.properties` as `PRIVACY_POLICY_URL`.
- [ ] Ask native speakers to read the six translations, both in the app and in the listings.

## 2. Signing

- [ ] Create the upload key in Android Studio: Build, Generate Signed App Bundle, Create new. Keep two copies outside the project folder.
- [ ] Put `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` into `local.properties`.
- [ ] Use Play App Signing for the new app.
- [ ] Run `gradlew bundleRelease`. It stops with a list if a value is missing or still a Google sample ID.
- [ ] Keep `app/build/outputs/mapping/release/mapping.txt` of every released version.

## 3. app-ads.txt

- [ ] Put the developer website into the Play store listing. Its root must serve `app-ads.txt`.
- [ ] Add the line that AdMob shows under Apps, View all apps, app-ads.txt. It looks like this: `google.com, pub-XXXXXXXXXXXXXXXX, DIRECT, f08c47fec0942fa0`.
- [ ] Wait at least 24 hours and check the status in AdMob.

## 4. Test on real devices before the upload

- [ ] Fill in the test sheet with three real drums in `PROGRESS.md`.
- [ ] Install the release build on one older and one new phone. Check consent, banner, rewarded ad and the return to the app.
- [ ] Register your own phone as a test device in AdMob first. Never tap real ads yourself.
- [ ] Listen: no ad makes a sound while the Tuner or Lugs screen is open.
- [ ] Check a Bluetooth speaker and wired headphones with the metronome.

## 5. Play Console

- [ ] Create the app: name from `store-listing-en-US.md`, app, free, category Music & Audio.
- [ ] Fill in the listings, screenshots (`screenshots-plan.md`), a 512 x 512 icon and a 1024 x 500 feature graphic.
- [ ] Fill in App content from `DATA_SAFETY.md` and `CONTENT_RATING.md`.
- [ ] Upload the App Bundle to internal testing and read the pre-launch report.
- [ ] Closed test. Personal accounts created after 13 November 2023 need at least 12 testers who stay opted in for 14 days in a row before production access. Other accounts can skip the minimum, but one week with real drummers is still worth it.

## 6. Staged rollout

| Step | Share | Stay at least | Go on only if |
| --- | --- | --- | --- |
| 1 | 10% | 3 days | Crash rate and ANR rate are below the limits in the next table, no policy message |
| 2 | 50% | 4 days | The same, and the rating is not falling |
| 3 | 100% | | |

If a limit is broken: halt the rollout, fix, raise `versionCode`, and start at 10% again.

## 7. Numbers to watch

| Number | Where | Target or limit |
| --- | --- | --- |
| User-perceived crash rate | Android vitals | Play's bad behaviour limit is 1.09%. Aim below 0.3% |
| User-perceived ANR rate | Android vitals | Play's limit is 0.47%. Aim below 0.1% |
| Memory, 90th percentile | Android vitals | Play checks this from 15 February 2027. The limit starts at 2 GB in the foreground on phones with 4 GB |
| Cold start | Android vitals | Most starts below 1.5 s |
| `first_core_action` / new users | Analytics | Shows whether people get a first reading. Look at this first if ratings are poor |
| `session_core_count` | Analytics | Drums tuned per session |
| `ad_blocked_by_policy` by reason | Analytics | `microphone` should be the most common reason, never zero |
| Ad match rate and show rate | AdMob | A low show rate on interstitials is expected, because the limits are strict |
| Uninstalls after the first day | Play Console | Compare with the peer group in Music & Audio |
| Reviews with "wrong", "accurate" or the word for it | Play Console | Ask for the drum size and phone model, and use them for `ROADMAP.md` |
