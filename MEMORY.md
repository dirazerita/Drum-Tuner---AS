# Notes for the next session

Read `MASTER_PROMPT.md`, then `PROGRESS.md`, then this file.

## Commands

- `./gradlew :core:engine:test` runs the engine tests (pure JVM, about one minute)
- `./gradlew test lint assembleDebug` runs everything that needs no device
- `./gradlew :app:testDebugUnitTest -Pscreenshots=record` writes the golden images to `app/src/test/screenshots`; `-Pscreenshots=verify` compares with them. Goldens are made on Linux, and other systems draw text a little differently
- `./gradlew :devicetest:connectedBenchmarkAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.jodmdia.drumtuner.device.BehaviourTest` drives the installed app on a device. Also `StartupTest`, and `ProfileGenerator` with `-Pprofile`. They clear the app's data
- New baseline profile: run `ProfileGenerator`, then copy `*-baseline-prof.txt` from `devicetest/build/outputs/connected_android_test_additional_output` to `app/src/main/baseline-prof.txt`
- `.github/workflows/android.yml` runs on every push: tests, lint, three device parts, a release with a throwaway key, and a fresh clone on Linux and Windows

- New test release on GitHub: add `release/notes/v<versionName>-<suffix>.md` (Indonesian) and push. `release.yml` builds the `benchmark` APK, runs the six device tests on it, opens it on Android 8.0, publishes it as a pre-release, then downloads, compares, installs and opens the published file. Each run signs with its own throwaway debug key, so the older test APK must be uninstalled first

## Map

- `:core:engine` all domain logic and maths, no Android imports
- `:core:data` Room and DataStore. `schemas/` holds the exported database; raise the version and add a migration for every change
- `:core:ads` everything from AdMob, UMP and Firebase. `AdPolicy` is pure and decides; `GoogleAdsManager` only obeys. Previews and tests use `NoAds`
- `:core:ui` theme, icons, `DrumView` (the one drawing that all screens share), controls
- `:app` screens as `XRoute` (view model) plus `XScreen` (plain state, has a preview)

## Conventions

- Versions only in `gradle/libs.versions.toml`, each one looked up at its official source. No alpha, beta or RC.
- AGP 9 compiles Kotlin itself: never add `org.jetbrains.kotlin.android`. KSP, not kapt.
- Every user-visible text is a string resource in 7 languages: `values`, `-de`, `-fr`, `-es`, `-pt-rBR`, `-it`, `-ja`. `TranslationTest` fails when one is missing or still English.
- Lug numbers are 0-based in code and 1-based on screen. Lug 0 is at the top, the rest follow clockwise.
- Colour never carries meaning alone. There is one light colour; shape and words say the rest.
- The microphone is opened only by `ListeningController`, while the screen is visible, the permission is granted and the user has not paused.
- Owner values come from `local.properties` or the environment. Only release tasks check them (`checkReleaseValues`).

## Traps

- Never animate without end in a preview or screenshot: the recorder waits for the screen to rest. `DrumView` stands still under `LocalInspectionMode`, which `PreviewFrame` sets.
- Compose reports `selected` on a button as `checked` to UiAutomator, and as `selected` only on tabs.
- Maven Central answers 429 to shared build machines. `.github/gradle.sh` waits and tries again.
- Close drum modes beat, so a rise in level is not a second hit. `HitDetector` looks for a new stick attack above 900 Hz.
