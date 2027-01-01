# MASTER PROMPT 03: Drum Tuner

> Cara pakai (untuk Rynz): buat folder kosong baru, simpan file ini sebagai `MASTER_PROMPT.md` di dalamnya, buka folder itu di VS Code, lalu kirim ke Claude: "Read MASTER_PROMPT.md fully and execute it from Phase 0. Keep PROGRESS.md updated." Jika sesi terputus, kirim: "Read MASTER_PROMPT.md and PROGRESS.md, then continue from the next unchecked item."

## 1. Your role and mission

You are a senior Android engineer, product designer and QA lead working alone on this repository. Build **Drum Tuner**, a production-ready, ad-supported Android app for drummers in the United States, the United Kingdom, Germany, Canada, Australia, France and Japan. Finish with a signed-release-ready App Bundle, a full automated test suite and store listing text. I am the product owner. I am an experienced Kotlin and Compose developer, so do not explain basics.

**One-sentence product:** Hit the drum, see its pitch in Hz and note, and even out every lug. The tuner is free without login or time limit.

| Item | Value |
| --- | --- |
| Play Store title (max 30 chars) | `Drum Tuner: Lug & Pitch Tuning` |
| Application ID | `com.jodmdia.drumtuner` |
| Category | Music & Audio |
| Launch languages | en-US, de, fr, es, pt-BR, it, ja |
| Audience | 18+ adults and general audience. Not directed at children. |
| Monetization | AdMob only in v1.0. No login, no backend, no subscription. |
| Source code | Must open, sync, build and run in the latest stable Android Studio without any manual fix (section 6) |

## 2. Market gap to win

- The best-known drum tuner has 1M+ installs but only a 3.3 rating. It needs a login, and the tuner itself stops after a 7-day trial.
- Two other known tuners are rated 3.3 and 2.7.
- A new free, ad-supported tuner reached 10K+ installs and a 4.8 rating quickly. This proves the demand and shows the quality bar. We must be clearly better at detection and guidance, not only free.

**Win by:** reliable readings in noisy rooms, a visible reason when a hit is rejected, a guided star-pattern routine, kit planning by ear, and hands-free use.

## 3. Features for v1.0

1. **Tuner:** hit the drum and see the pitch in Hz, the nearest note, cents, and a confidence level. The last five hits stay visible. Hold the best reading.
2. **Lug mode:** choose 4, 5, 6, 8, 10 or 12 lugs. A top view of the drum guides the user from lug to lug in a star pattern. After each hit, show "tighten", "loosen" or "good", and move on automatically.
3. **Evenness score:** show the spread between the lugs in cents, before and after.
4. **Kit planner:** enter drum sizes, choose an interval (major third, perfect fourth and others) or a feel (low, medium, high), and get target pitches for each batter and resonant head. Play each target tone.
5. **Saved kits:** save drums, heads and target values. Compare a drum with its saved tuning and show what has drifted.
6. **Hands-free:** large display, voice prompts with text-to-speech, and automatic capture, so that the user can keep the drum key in the hand.
7. **Learn:** short original lessons on seating a head, finger tension, star pattern, batter and resonant relation, and muffling.
8. **Practice tool:** a simple, accurate metronome, so that the app is opened daily.

## 4. Engine specification

**Input.** `AudioRecord`, mono, 48 kHz, 16-bit or float. Prefer `UNPROCESSED` when the device supports it, else `VOICE_RECOGNITION`. Turn off automatic gain control and noise suppression when available.

**Onset.** Detect hits with an energy rise over an adaptive noise floor. Ignore the first 20 to 30 ms (stick attack), then analyse 300 to 600 ms of the decay. Reject clipped, too quiet or overlapping hits, and tell the user why.

**Pitch.** Apply a Hann window, a zero-padded FFT of 32,768 points, and parabolic interpolation on the log magnitude. Search inside a range that depends on the drum size (for example 50 to 250 Hz for toms and 100 to 450 Hz for snares, adjustable). A drumhead is not harmonic: in an ideal membrane the (1,1) mode is about 1.59 times the fundamental (0,1), and real drums differ because of air loading. So do not use a guitar-style pitch detector. Track several peaks, estimate their decay, and choose the fundamental for centre hits and the strongest mode near the edge for lug hits. Keep the chosen mode the same for all lugs in one session and show a warning if it jumps.

**Stability.** Use the median of the last hits. Confidence combines signal-to-noise ratio, peak prominence and agreement between hits. Do not show a number below the minimum confidence.

**Targets.** The kit planner works in equal temperament with A4 = 440 Hz (adjustable from 430 to 450). Mark all suggested ranges as starting points, not rules.

## 5. Screens and design direction

Tuner, Lugs, Kit, Learn, Metronome (bottom navigation), plus Saved kits, Settings.

**Look:** stage gear at night. Near-black background, a single warm light colour, huge numerals that are readable from 1.5 m, and a realistic but original top view of a drum with lugs as light points. Short motion on each hit, in time with the sound. Also offer a clean light theme.

## 6. Android Studio compatibility (mandatory)

I will open this source code in the **latest stable Android Studio** on Windows and continue the work there. The project must open, finish Gradle sync, build and run with the green Run button, without any manual fix. This rule has priority over every other technical choice.

**Check versions first.** On 1 January 2027 the latest stable release was Android Studio Rabbit 3 (2026.2.3), which supports Android Gradle Plugin (AGP) 7.1 to 9.5. Before you create the project, read the current table at https://developer.android.com/studio/releases and the release notes of the AGP version you choose. If a newer stable Android Studio exists, use its table instead.

- Use the newest **stable** AGP that the latest stable Android Studio supports. Never use an alpha, beta or RC of AGP, Gradle, Kotlin, KSP, Compose or any library, and never an AGP above the supported range. For example, AGP 9.6 is too new for Rabbit 3.
- Use the Gradle version that the AGP release notes require, and a `compileSdk` that this AGP version supports.
- Choose Kotlin, the Compose compiler plugin, KSP, Hilt and Room versions that are confirmed to work together and with this AGP. With AGP 9 or newer, use its built-in Kotlin support and do not apply the old `org.jetbrains.kotlin.android` plugin. Use KSP, not kapt.
- Write the chosen versions into `PROGRESS.md` as a table: tool, version, official source link, date checked.

**Project structure.**
- A standard Gradle project in the repository root: `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, and the complete Gradle wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` and `gradle-wrapper.properties`). All wrapper files are committed.
- Only `google()`, `mavenCentral()` and `gradlePluginPortal()` as repositories. No local JAR or AAR files from unknown sources.
- The build runs on the JDK that is bundled with Android Studio. Set the Java and Kotlin target to 17. Do not require a separate JDK installation.
- No absolute paths, no operating-system-specific scripts in the build, and no file names that Windows does not allow. Keep paths short. Use UTF-8 and a `.gitattributes` file.
- `local.properties`, `.idea`, `.gradle`, `build`, keystores and `google-services.json` stay out of version control. Add a correct `.gitignore`.

**A fresh clone must work.**
- Gradle sync and the debug build must succeed when `local.properties` contains only `sdk.dir`. Missing release ad IDs, a missing keystore or a missing `google-services.json` must never break sync or a debug build. Check them only when a release task runs, and then show a clear message.
- Apply the Google Services and Crashlytics plugins only when `google-services.json` exists. Without it, analytics uses a no-op implementation.
- The `app` run configuration appears automatically. Every main screen and component has a working `@Preview` with sample state that does not need Hilt, network or ads.
- Configuration cache works, and the sync shows no errors and no deprecation warnings caused by our own build files.

**Hand-over file.** Create `OPEN_IN_ANDROID_STUDIO.md` in simple Indonesian: the required Android Studio version, the SDK packages to install, how to open the folder, how to run the app, where the release ad IDs and the keystore go, how to build the signed App Bundle, and solutions for the five most likely sync errors.

## 7. Engineering rules (apply to every phase)

**Stack.** All versions follow section 6. Kotlin, Jetpack Compose, Material 3, single Activity, Navigation Compose, Hilt, Room, DataStore, Coroutines and Flow, kotlinx.serialization. Gradle Kotlin DSL with a version catalog. `minSdk 26`, `compileSdk` and `targetSdk` 36 or newer, within what the chosen AGP supports. Before you pin any dependency, look up its current stable version in the official documentation or Maven metadata. Never guess a version number from memory.

**Modules.** `:app` (UI, DI, navigation), `:core:engine` (pure Kotlin/JVM, no Android imports, holds all domain logic and maths), `:core:data` (Room, DataStore, repositories), `:core:ads` (everything AdMob), `:core:ui` (theme and shared components). The engine must be testable with plain JUnit.

**Platform behaviour.** Edge-to-edge with correct insets, predictive back, rotation and process-death safe, phones, tablets and foldables, light and dark theme. Every native library must support 16 KB memory pages. No work on the main thread. Cold start under 1.5 s on a mid-range device. Keep the download under 15 MB.

**Accessibility.** TalkBack labels on every control, touch targets of at least 48 dp, font scale up to 200% without clipping, contrast of at least 4.5:1, never colour alone to carry meaning.

**Localization.** All strings in resources from the first commit. Use natural, native-sounding translations for the launch languages, with the correct terms used by players or hobbyists in that country. Format numbers, dates and units by locale.

**Honesty rules for you.**
- Never ship placeholder screens, fake data, fake reviews, TODO buttons or features that do nothing.
- Never claim accuracy that the tests do not show. Show uncertainty to the user when a result is an estimate.
- If a fact, rule, file format or API is uncertain, check the official source. If you cannot verify it, write it in `PROGRESS.md` under "Needs owner check" and choose the safest option.
- Report test results exactly as they are, including failures.

**Play policy rules.**
- Ask for a permission only at the moment the feature needs it, with a short reason first. The app must stay useful when it is denied.
- No background location, no broad storage access, no contacts, no accessibility service, no overlay, no exact alarm.
- Use the system photo picker and the share sheet.
- No brand names, logos or team names in the title, icon or screenshots. Use only original artwork drawn in code or vector, and fonts with an open licence. Record each licence in `LICENSES.md`.
- The app must offer clearly different value from the apps listed in section 2, and from my other apps: its own visual identity, layout and features. Do not reuse a generic template look.

## 8. AdMob implementation

**SDK and consent.** Use the currently recommended Google Mobile Ads SDK for Android. Use the User Messaging Platform (UMP) SDK. Request consent info on every launch, show the form when required, and do not request any ad until `canRequestAds()` is true. Add a "Privacy options" entry in Settings when UMP requires it. Keep all ads code behind an `AdsManager` interface with a no-op implementation for tests and previews.

**IDs.** Debug builds use only Google's sample IDs:

| Format | Sample ID |
| --- | --- |
| App ID | `ca-app-pub-3940256099942544~3347511713` |
| Adaptive banner | `ca-app-pub-3940256099942544/9214589741` |
| Interstitial | `ca-app-pub-3940256099942544/1033173712` |
| Rewarded | `ca-app-pub-3940256099942544/5224354917` |
| Native | `ca-app-pub-3940256099942544/2247696110` |
| App open | `ca-app-pub-3940256099942544/9257395921` |

Release IDs come from `local.properties` or environment variables. Make only the release tasks fail, with a clear message, if any release ID is missing or still a sample ID. Sync and debug builds must still work.

**Placements for this app:**

| Placement | Format | Rule |
| --- | --- | --- |
| Tuner and Lugs screens, bottom | Adaptive banner | No sound or video ads during listening |
| After a full lug round is saved | Interstitial | Never while the microphone is active |
| More than 3 saved kits | Rewarded | Unlocks 5 more slots permanently |
| Learn list | Native | One visible at a time |
| Return to the app | App open | Never when Tuner or Lugs was the last screen in use |

**Hard limits, enforced in one `AdPolicy` class with unit tests:**
- No interstitial on app launch, on app exit, on the Back button, or while the user is in the middle of a task.
- At most one interstitial in any 5 minutes, and never fewer than two meaningful user actions apart. Never two full-screen ads in a row, of any format.
- No full-screen ad in the first session until the user has completed the core task once.
- App open ads only when the user returns after at least 30 minutes away, never on the first three launches, never over a running task, and never when one is more than 4 hours old.
- Preload full-screen ads. If one is not ready, continue at once and never make the user wait.
- Banners sit in a reserved area with fixed height so that content never jumps, with at least 16 dp between the ad and any control. Hide the banner when the keyboard is open.
- Native ads carry a visible "Ad" label and never look like app content.
- Rewarded ads are always optional, say exactly what the user gets, and give it only in the reward callback.

**Analytics.** Firebase Analytics and Crashlytics, started only after consent allows it. Log `first_core_action`, `core_action_done`, `session_core_count`, `ad_impression` with format and placement, `ad_blocked_by_policy`, and `review_prompt_shown`. No personal data, no free text, no location in events.

**Rating prompt.** Use the Play In-App Review API after the third successful core action, at most once in 90 days, and never right after an ad or an error. Do not ask users for a 5-star rating and do not filter unhappy users.

## 9. Work plan

Create `PROGRESS.md` first. It holds a checklist for each phase, decisions, test results and "Needs owner check". Also create `MEMORY.md` with the architecture, commands and conventions that a new session needs. Update both after each step and commit after each green step. At the end of every phase, `gradlew assembleDebug` must succeed, so that I can open the project in Android Studio at any time.

- **Phase 0, plan.** Read this file fully. Write the architecture, data model, screen list and risks into `PROGRESS.md`. Do not wait for my approval. Then create the empty multi-module project that follows section 6 and prove that `gradlew help` and `gradlew assembleDebug` succeed before you write any feature.
- **Phase 1, engine.** Build `:core:engine` and its tests first. Do not start the UI until every engine test in the acceptance section passes.
- **Phase 2, core flow.** Build the main screens end to end with real data and persistence.
- **Phase 3, remaining features.** Add history, settings, sharing, onboarding and localization.
- **Phase 4, ads and consent.** Add AdMob, UMP, `AdPolicy`, analytics and the review prompt.
- **Phase 5, hardening.** Run unit, Compose UI and screenshot tests, lint, R8 release build, baseline profile, accessibility checks, airplane mode, denied permissions, rotation and process death.
- **Phase 6, release pack.** Produce the files below.

Work through all phases without asking me between them. Stop only if you need a file, key or physical device test that only I can give. In that case finish everything else first, then list exactly what you need.

**Release pack in `/release`:**
1. `store-listing-<locale>.md` for each launch language: title (max 30), short description (max 80), full description (max 4000). Write for people first and use these search phrases naturally, without repetition: drum tuner, drum tuning app, tune drums, snare drum tuning, lug tuning, tom tuning, drum pitch.
2. `screenshots-plan.md`: 8 phone screens and 4 tablet screens, each with its caption and the app state to capture.
3. `PRIVACY_POLICY.md` and `DATA_SAFETY.md`: exact answers for the Play Data safety form, including what AdMob, UMP, Analytics and Crashlytics collect.
4. `CONTENT_RATING.md`: suggested answers for the rating questionnaire, and the "Contains ads" declaration.
5. `RELEASE_CHECKLIST.md`: signing, release ad IDs, app-ads.txt, closed test, staged rollout at 10%, 50% and 100%, and the numbers to watch.

## 10. Acceptance criteria

The app is done only when every line is true and `PROGRESS.md` shows the evidence:

- Synthetic test: at least 500 generated hits (sum of decaying inharmonic modes, 50 to 450 Hz, added noise at 20, 10 and 5 dB). The median error is under 0.5 Hz at 20 dB. False readings at 5 dB are under 3%, because unclear hits are rejected.
- A test with two close modes shows that lug mode keeps the same mode over a full round.
- The time from hit to reading is under 700 ms.
- The microphone stops when the screen is hidden. A test proves it. No audio is stored or sent.
- Metronome jitter stays under 2 ms at 60 to 240 BPM in an audio-thread test.
- `PROGRESS.md` contains a test sheet for me: 3 real drums, 8 hits each, compared with a reference tuner.
- A fresh clone in a new folder, with a `local.properties` that contains only `sdk.dir`, passes `gradlew clean assembleDebug` (run this test, do not assume it).
- The AGP version is inside the range supported by the latest stable Android Studio, and no alpha, beta or RC version is used. `PROGRESS.md` shows the version table with links.
- All Gradle wrapper files are committed, and `OPEN_IN_ANDROID_STUDIO.md` exists and matches the real project.
- `PROGRESS.md` asks me to confirm one manual check: open the folder in Android Studio, wait for sync, press Run. Do not claim that you opened Android Studio yourself.
- `gradlew test lint assembleDebug` finishes without errors. `gradlew assembleRelease bundleRelease` also finishes without errors when test release IDs and a temporary keystore are supplied.
- The app works fully in airplane mode, apart from ads.
- `AdPolicy` tests cover every hard limit in section 8.
- No debug or sample ad ID exists in the release build.
- All launch languages are complete, with no English text left in the other languages.

## 11. Out of scope for v1.0

- Login, trial limits, cloud sync, drum sample player, recording.
Keep a short `ROADMAP.md` for ideas that come up. Do not build them now.

Start with Phase 0 now.
