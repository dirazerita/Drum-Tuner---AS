# Notes for the next session

Read `MASTER_PROMPT.md`, then `PROGRESS.md`, then this file.

## Commands

- `./gradlew :core:engine:test` runs the engine tests (pure JVM, about one minute)
- `./gradlew assembleDebug`, `./gradlew test lint assembleDebug`
- Android builds run in `.github/workflows/android.yml` on every push

## Conventions

- Versions only in `gradle/libs.versions.toml`, each one looked up at its official source. No alpha, beta or RC.
- AGP 9 compiles Kotlin itself: never add `org.jetbrains.kotlin.android`. KSP, not kapt.
- All domain logic and maths go to `:core:engine`, without Android imports.
- Every user-visible text is a string resource in 7 languages: `values`, `-de`, `-fr`, `-es`, `-pt-rBR`, `-it`, `-ja`.
- Lug numbers are 0-based in code and 1-based on screen. Lug 0 is at the top, the rest follow clockwise.
- Colour never carries meaning alone. There is one light colour; shape and words say the rest.
