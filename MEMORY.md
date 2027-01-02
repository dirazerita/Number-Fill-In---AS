# MEMORY

What a new session needs. Status, decisions and evidence are in `PROGRESS.md`, the spec is `MASTER_PROMPT.md`.

## Modules

```
:app         screens, view models, navigation, Hilt, printing, review prompt, analytics
:core:ui     theme, fonts, icons, shared components, grid drawing
:core:ads    AdPolicy (all limits), AdsManager (Google and no-op), consent, banner and native views
:core:data   Room, DataStore, repositories, assets/puzzles.bin
:core:engine pure Kotlin: patterns, fill, solver, grading, generator, codec, board, undo, hints, streak
:tools       JVM: generatePuzzles
:device      tests that drive an installed app: end to end, start-up time, baseline profile
```

## Commands

```
gradlew assembleDebug
gradlew test lint assembleDebug
gradlew :tools:generatePuzzles --count 240 --seed 2027
gradlew :app:testDebugUnitTest -Pscreenshots=verify
gradlew :app:testDebugUnitTest --tests *ScreenshotTest* -Pscreenshots=record
gradlew assembleRelease bundleRelease        (needs the owner's values, see OPEN_IN_ANDROID_STUDIO.md)
```

`scripts/start-emulator.sh` and `scripts/device-tests.sh` are for Linux CI machines only. The build does not use them.

## CI (GitHub Actions)

- `ci.yml`: fresh clone with only `sdk.dir`, `clean assembleDebug`, configuration cache, lint, all unit, Compose and screenshot tests.
- `release-check.yml`: refuses a release without values, builds one with a throwaway key and made-up ad IDs, looks inside it, and runs the `:device` tests on an emulator.
- `pictures.yml`: a commit message with `[record]` records the reference pictures again and commits them. Look at them before you trust them. They are drawn on Linux, so `-Pscreenshots=verify` can report small differences on Windows. A plain `gradlew test` does not compare pictures.
- `publish-test-apk.yml`: a commit message with `[publish]` tests and publishes the test APK as a GitHub pre-release. Raise `TAG` and `FILE` there and in `check-published-apk.yml`, the `versionNameSuffix` of `benchmark`, and add `release/notes-<tag>.md` first.
- `check-published-apk.yml`: downloads the published APK and uses it on three emulators. Alone with `[check-release]`.

## Conventions

- Commit after each green step. Update `PROGRESS.md` and this file.
- Game rules and maths live in `:core:engine` only. It has no Android imports.
- **Never change what the generator returns for a seed.** Daily puzzles and stored progress of generated puzzles are rebuilt from it. `GeneratorTest` pins the output. A new generator needs a new id prefix.
- A move is one Room transaction. Writes go through `GameRepository.write`, which keeps them in order.
- Strings live in resources in all nine languages (en, en-GB, de, fr, nl, es, it, pt-BR, ja). `TranslationTest` fails on missing or English text, `LayoutTest` on cut-off text at 200% font, split words and small targets.
- From font scale 1.5 on, things that stand side by side move below each other (`LARGE_TEXT`).
- Every full-screen ad asks `AdPolicy` first. New limits go there, with a test.
- Every screen has a stateless composable with sample state. Previews and tests use the same samples.
- Versions live only in `gradle/libs.versions.toml`. Stable releases only, AGP inside the range of the current stable Android Studio.
- AGP 9 has built-in Kotlin. Do not apply `org.jetbrains.kotlin.android`. Use KSP, not kapt.
- Nothing of the owner's (ad IDs, keystore, `google-services.json`, policy address) is in the repository. It is public.
