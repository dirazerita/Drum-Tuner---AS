# Drum Tuner: progress

Working log for `MASTER_PROMPT.md`. Newest facts replace older ones. Evidence comes from commands that really ran.

## Checklist

- [x] **Phase 0, plan and empty project**
- [x] **Phase 1, engine and engine tests**
- [x] **Phase 2, core flow** (Tuner, Lugs, Kit, Saved kits, Metronome, persistence)
- [x] **Phase 3, remaining features** (history, settings, sharing, onboarding, hands-free, Learn, 7 languages)
- [x] **Phase 4, ads and consent**
- [x] **Phase 5, hardening**
- [x] **Phase 6, release pack**

## Versions

Checked on 2027-01-01. Latest stable Android Studio: **Rabbit 3, 2026.2.3 Patch 1**, which supports AGP 7.1 to 9.5.

| Tool | Version | Official source | Checked |
| --- | --- | --- | --- |
| Android Studio | Rabbit 3, 2026.2.3 Patch 1 | https://developer.android.com/studio/releases | 2027-01-01 |
| Android Gradle Plugin | 9.5.3 | https://developer.android.com/build/releases/agp-9-5-0-release-notes | 2027-01-01 |
| Gradle | 9.6.0 (minimum and default for AGP 9.5) | same page, checksum from https://services.gradle.org/distributions/ | 2027-01-01 |
| compileSdk | 37.2 (Compose 1.13 needs 37.1 or newer; AGP 9.4 or newer supports 37.2) | https://developer.android.com/studio/releases | 2027-01-01 |
| targetSdk / minSdk | 36 / 26 | `MASTER_PROMPT.md`, section 7 | 2027-01-01 |
| Kotlin | 2.4.21 (AGP 9.5 lists R8 support up to Kotlin 2.4, so 2.5.0 was not used) | https://developer.android.com/build/kotlin-support and https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/maven-metadata.xml | 2027-01-01 |
| KSP | 2.3.16 | https://repo1.maven.org/maven2/com/google/devtools/ksp/ | 2027-01-01 |
| Hilt | 2.61 | https://repo1.maven.org/maven2/com/google/dagger/hilt-android/maven-metadata.xml | 2027-01-01 |
| Compose BOM | 2026.12.00 (UI 1.13.1, Material 3 1.5.0) | https://developer.android.com/develop/ui/compose/bom/bom-mapping | 2027-01-01 |
| Activity, Core, Lifecycle, Navigation | 1.13.1, 1.20.0, 2.11.1, 2.10.2 | https://developer.android.com/jetpack/androidx/versions and Google Maven metadata | 2027-01-01 |
| Room, DataStore | 2.8.5, 1.3.0 | https://developer.android.com/jetpack/androidx/versions | 2027-01-01 |
| Coroutines, Serialization | 1.11.0, 1.13.0 | https://repo1.maven.org/maven2/org/jetbrains/kotlinx/ | 2027-01-01 |
| GMA Next-Gen SDK | 1.7.0 | https://developers.google.com/admob/android/next-gen/quick-start | 2027-01-01 |
| UMP SDK | 4.0.0 | Google Maven metadata, `com.google.android.ump:user-messaging-platform` | 2027-01-01 |
| Firebase BoM | 35.3.0 | https://firebase.google.com/docs/android/setup | 2027-01-01 |
| google-services, Crashlytics plugins | 4.6.0, 3.0.8 | https://firebase.google.com/docs/android/setup | 2027-01-01 |
| Play In-App Review | 2.0.2 | https://developer.android.com/guide/playcore/in-app-review/kotlin-java | 2027-01-01 |

No alpha, beta or RC version is used. Google Maven metadata was read from a GitHub Actions run, because this workspace cannot reach dl.google.com.

## Architecture

| Module | Holds |
| --- | --- |
| `:core:engine` | Pure Kotlin/JVM. FFT, hit detection, mode choice, lug session, kit planner, drift, click track, target tones |
| `:core:data` | Room (kits, drums, lug rounds), DataStore (settings, working state), repositories |
| `:core:ads` | GMA Next-Gen, UMP, `AdPolicy`, analytics and the review rule |
| `:core:ui` | Theme, fonts, icons, the drum drawing, shared controls |
| `:app` | Screens, view models, navigation, DI, microphone, audio output, speech |
| `:devicetest` | Tests that drive the installed app on a device or emulator, the cold start measurement and the baseline profile generator. Not part of the app |

**How a hit becomes a reading.** `AndroidMicSource` reads 10 ms blocks of 48 kHz mono float audio. `HitDetector` finds the onset over an adaptive floor and waits for 25 ms of attack plus 500 ms (centre) or 550 ms (edge) of decay. `HitAnalyzer` checks clipping, level and a second stick attack, takes a Hann-windowed 32,768 point FFT, subtracts what was already sounding before the hit, and lists the modes. Centre hits use the lowest well-supported mode, lug hits use `ModeTracker`, which compares the whole pattern of modes with the last lug. `ReadingStabilizer` gives the median of the last five hits.

**Data model.** `kits` 1:n `drums` (type, size, lugs, heads, targets, saved pitch, last checked pitch). `lug_rounds` (drum, head, values before and after, spread) is the history. Settings live in DataStore. The open lug session lives in saved state, so it survives rotation and process death.

**Screens.** Tuner, Lugs, Kit, Learn, Metronome in the bottom bar (rail on wide screens). Saved kits, kit detail, Settings, lug history, lesson and onboarding on top of them.

## Decisions

- Two lug passes: the first maps every lug and moves on after each hit; the second visits only the lugs that are off and stays until each one is good. Then the head is mapped again, because one rod moves its neighbours. This gives the score before and after.
- Overlapping hits are found by a new stick attack above 900 Hz and not by level, because two close modes beat and swell.
- Edge pitch for both heads uses a two-spring model with a ratio of 1.75 for equal heads. It is a starting point, and the app says so.

## Risks

- Phone microphones lose level below about 60 to 80 Hz, so large kicks and floor toms may be rejected as unclear.
- All accuracy figures below come from generated sound. Only the real-drum sheet can show accuracy on real drums.

## Test results

Engine, run locally with Gradle on 2027-01-01 (36 tests, 0 failures):

| Check | Result |
| --- | --- |
| 500 hits, 50 to 450 Hz, 20 dB, white / pink noise | median error 0.007 / 0.007 Hz, 100% / 100% read, 0% false |
| 500 hits, 10 dB, white / pink | median error 0.007 / 0.013 Hz, 100% / 99.8% read, 0% false |
| 500 hits, 5 dB, white / pink | 0% / 0% false, 33.4% / 80.8% read, the rest rejected |
| 200 harder hits with pitch glide and split modes | median error 2.2 cents, 95th percentile 3.5 cents |
| 60 s of noise alone, white and pink | no reading |
| Two close modes, 40 rounds, 293 lug hits | 0 on the wrong mode, 0 missed. The loudest peak alone would have been wrong 129 times |
| Hit to reading | median 560 ms, maximum 590 ms, including processing on the test machine |
| Metronome, 60 to 240 BPM, disturbed thread | worst jitter 0.010 ms in the rendered audio |

"False" means an accepted reading more than 1% and more than 1.5 Hz away from the truth.

App and modules, in GitHub Actions on 2027-01-01 (Ubuntu, `.github/workflows/android.yml`):

| Check | Result |
| --- | --- |
| `gradlew test lint assembleDebug` | passes. 122 tests, 0 failures: engine 36, data 5, ads 21, UI colours 2, app 58. Lint: 0 errors, 11 warnings, 1 hint (newer Kotlin, Gradle and target versions exist on purpose, plural hints for numbers that are never 1) |
| `gradlew assembleRelease bundleRelease` with made-up ad IDs and a throwaway key | passes. APK 4.6 MB, AAB 10.8 MB, largest download for one device 4.3 MB |
| Release without the owner's values | stops and lists the seven missing names |
| Google sample ad ID in the release APK or AAB | none found, in plain or UTF-16 text |
| 16 KB pages | `zipalign -P 16` passes, every 64-bit library has 0x4000 segments |
| Fresh clone, no cache, `local.properties` with only `sdk.dir`, `gradlew clean assembleDebug` | passes on Ubuntu and on Windows |
| Screenshots | 42 golden images: phone, landscape, tablet, light, 200% font in German, and six languages |
| Accessibility | every control on 18 screens has a label and a 48 dp target; text reaches 4.5:1 in both themes |
| Languages | 7 complete, same placeholders, no English left except words that are the same in both languages |

On an emulator (Android 16, x86_64, software graphics), with the R8 build and Google's sample ads:

| Check | Result |
| --- | --- |
| The microphone | the system reports one recording while Tuner or Lugs is visible, and none behind the home screen, on another tab, or with the display off |
| Permission denied | the reason stays visible, nothing records, planner, lessons and metronome work |
| Permission allowed | listening starts at once |
| Flight mode, no network | tuner, lugs, planner, saving and opening a kit, lessons and metronome work |
| Rotation | the lug round continues at the same lug, and listening goes on |
| Process death | the lug round continues at the same lug in a new process |
| Ads | the sample banner loads in its reserved place. Interstitial, rewarded, native and app open ads were not watched on screen |
| Cold start, 8 starts per run, 4 runs | median per run 0.95 to 1.32 s with the baseline profile, 0.90 to 1.37 s without; the slowest single start took 2.1 s. The machine varies more than the profile changes, so no gain is claimed |

All six behaviour tests pass in the last run. In the runs before it, some failed because the test script tapped or read the screen too early. One of these taps closed the dialog for the kit name and lost the text, so a tap beside that dialog no longer closes it.

The emulator has no sound input, so these tests cover the microphone as the system sees it, not the reading of a drum. Cold start on an emulator is only a hint for a mid-range phone.

Real faults that the tests found and that are fixed: the glow of the drum was cut off at the top, tab names were cut at 200% font size, the tempo slider was 44 dp high, the lug numbers were too pale in the light theme, a bright line ran through the hoop on the emulator's graphics, and the microphone button was half hidden behind the banner.

## Releases on GitHub

**v1.0.0-beta.1**, 2 January 2027, pre-release: https://github.com/dirazerita/Drum-Tuner---AS/releases/tag/v1.0.0-beta.1

| Fact | Value |
| --- | --- |
| Files | `DrumTuner-1.0.0-beta.1.apk`, 4,637,267 bytes, and `SHA256SUMS.txt`, 93 bytes |
| SHA-256 of the APK | `01cfff9f8aeec39658929bf311dd7a2fced2bc697ad7ff10461ca5ecf75e6280` |
| Built from | commit 677c5f1, the R8 build with Google's sample ads |
| Signed with | a debug key that existed only in that run. Nobody has it, so every later version needs this one uninstalled first, and its kits are lost |
| Tested before publishing | six device tests on Android 16; installed, opened and all five tabs visited on Android 8.0, which is the oldest supported version |
| Tested after publishing | the download is byte for byte the tested APK; it was installed, opened and all tabs visited on Android 16 |
| Not tested | real phones, real drums, speech, consent message, real ads |

Two attempts before it stopped at a fault in the test scripts and published nothing. In a separate test run of the same commit, the flight mode test failed once, because the keyboard opened late and the script's tap missed the Save button. The dialog stayed open with the name in it, as intended. The script now tries again.

## Test sheet for real drums

Nobody has measured a real drum with the app yet. Please use three drums, for example a 14" snare, a 12" tom and a 16" floor tom. Lay the drum on a soft stool so that only one head rings, snares off. Hit the middle eight times and write down the app and the reference tuner for the same hit.

| Drum and size | Hit | App, Hz | Reference, Hz | Difference, Hz | App said "unsure" or rejected it? |
| --- | --- | --- | --- | --- | --- |
| 1: | 1 | | | | |
| 1: | 2 | | | | |
| 1: | 3 | | | | |
| 1: | 4 | | | | |
| 1: | 5 | | | | |
| 1: | 6 | | | | |
| 1: | 7 | | | | |
| 1: | 8 | | | | |
| 2: | 1 | | | | |
| 2: | 2 | | | | |
| 2: | 3 | | | | |
| 2: | 4 | | | | |
| 2: | 5 | | | | |
| 2: | 6 | | | | |
| 2: | 7 | | | | |
| 2: | 8 | | | | |
| 3: | 1 | | | | |
| 3: | 2 | | | | |
| 3: | 3 | | | | |
| 3: | 4 | | | | |
| 3: | 5 | | | | |
| 3: | 6 | | | | |
| 3: | 7 | | | | |
| 3: | 8 | | | | |

Phone model: ______ Reference tuner: ______ Distance from the head: ______

Good result: the median difference per drum is below 1 Hz, and no hit is wrong by more than 2 Hz without a warning.

## Needs owner check

**To confirm by hand**

- [ ] **Android Studio:** open the folder in Android Studio, wait for the sync, press Run. Nobody has done this yet. The same build works from the command line, in a fresh clone on Linux and on Windows.
- [ ] The test sheet above, with real drums and a real phone.
- [ ] Voice prompts on a real phone in each language. The emulator test does not cover speech.
- [ ] Consent message, real ads, the rewarded slots and the app open ad. They need your AdMob account.

**Only you can supply**

- Six AdMob values, the upload keystore and its three values, `google-services.json`, and a public address for the privacy policy. `OPEN_IN_ANDROID_STUDIO.md` says where each one goes.
- A published consent message in AdMob under Privacy and messaging.
- A native speaker's look at de, fr, es, pt-BR, it and ja.

**Could not be settled from the official sources**

- Google's data page for the Next-Gen ads SDK says it covers "version 25.6.0", a number of the older SDK. `release/DATA_SAFETY.md` follows that page.
- Google's data page for UMP describes the ads SDK and not UMP.
- The highest ad rating is set to G, because Play expects ads to fit the content rating of the app. A rating of PG or T would allow more ads; that is your decision.
- From 15 February 2027 Play checks memory use and, for apps with more than 10 MB of DEX code, R8 optimisation (https://support.google.com/googleplay/android-developer/answer/18852573). This app is far below the size and uses R8.
