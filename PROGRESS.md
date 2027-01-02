# PROGRESS

Spec: `MASTER_PROMPT.md`. Conventions and commands: `MEMORY.md`.
Work started 1 January 2027. Work branch: `claude/number-fill-in-jycab8`.

## Phase checklist

- [x] **Phase 0, plan and empty project**
  - [x] Architecture, data model, screens and risks written down
  - [x] Versions checked against official sources
  - [x] `gradlew help` and `gradlew assembleDebug` succeed
- [x] **Phase 1, engine**: patterns, fill, solver, grading, generator, 4,800 puzzles, report
- [x] **Phase 2, core flow**: home, library, play, result, autosave with every move
- [x] **Phase 3, remaining features**: daily puzzle, calendar, streak, statistics, settings, practice puzzle, printing, nine languages
- [x] **Phase 4, ads and consent**: AdMob Next-Gen, UMP, `AdPolicy`, analytics, review prompt
- [x] **Phase 5, hardening**: see "Test results"
- [x] **Phase 6, release pack**: see `/release`

## Version table (checked 1 January 2027)

| Tool | Version | Official source |
| --- | --- | --- |
| Android Studio (target) | Rabbit 3, 2026.2.3, supports AGP 7.1 to 9.5 | https://developer.android.com/studio/releases |
| Android Gradle Plugin | 9.5.3 | https://developer.android.com/build/releases/agp-9-5-0-release-notes |
| Gradle | 9.6.0 (minimum and default for AGP 9.5) | same page |
| compileSdk / targetSdk / minSdk | 37.1 / 36 / 26 (AGP 9.5 supports up to API 37; Compose 1.13.1 requires at least 37.1) | same page |
| Kotlin, Compose compiler plugin, serialization plugin | 2.4.21 | https://developer.android.com/build/kotlin-support , https://kotlinlang.org/docs/releases.html |
| KSP | 2.3.16 | https://github.com/google/ksp/releases/tag/2.3.16 |
| Dagger Hilt | 2.61 | https://github.com/google/dagger/releases |
| androidx.hilt | 1.4.0 | https://developer.android.com/jetpack/androidx/releases/hilt |
| Compose BOM | 2026.12.00 | https://developer.android.com/develop/ui/compose/bom/bom-mapping |
| Activity | 1.13.1 | https://developer.android.com/jetpack/androidx/releases/activity |
| Navigation Compose | 2.10.2 | https://developer.android.com/jetpack/androidx/releases/navigation |
| Lifecycle | 2.11.1 | https://developer.android.com/jetpack/androidx/releases/lifecycle |
| Core / SplashScreen | 1.20.0 / 1.2.0 | https://developer.android.com/jetpack/androidx/versions |
| Room | 2.8.5 | https://developer.android.com/jetpack/androidx/releases/room |
| DataStore | 1.3.0 | https://developer.android.com/jetpack/androidx/releases/datastore |
| Coroutines / serialization | 1.11.0 / 1.13.0 | https://repo.maven.apache.org/maven2/org/jetbrains/kotlinx/ |
| Google Mobile Ads (Next-Gen) SDK | 1.7.0 | https://developers.google.com/admob/android/next-gen/rel-notes |
| UMP SDK | 4.0.0 | https://developers.google.com/admob/android/next-gen/privacy |
| Firebase BoM | 35.3.0 | https://firebase.google.com/support/release-notes/android (version read from Google Maven) |
| Google Services / Crashlytics plugins | 4.6.0 / 3.0.8 | Google Maven metadata |
| Play In-App Review | 2.0.2 | https://developer.android.com/guide/playcore/in-app-review/kotlin-java |
| Robolectric / Roborazzi | 4.18.1 / 1.85.0 | Maven Central metadata |
| Benchmark, ProfileInstaller, UI Automator | 1.5.0, 1.4.1, 2.4.1 | https://developer.android.com/jetpack/androidx/versions |

Every version above is a stable release. Google Maven and Maven Central metadata were read by a CI job on the same day.

## Decisions

1. **Kotlin 2.4.21, not 2.5.0.** Google's AGP/R8/Kotlin table ends at Kotlin 2.4, and KSP 2.3.16 and Hilt 2.61 are built on Kotlin 2.3. 2.4.21 is the newest line that the official table confirms.
2. **GMA Next-Gen SDK.** Google calls it the preferred Android SDK since July 2026 and deprecates the 25.x SDK on 30 June 2027. https://developers.google.com/ads/blog/posts/2026/07/announcing-google-mobile-ads-next-gen
3. **targetSdk 36, compileSdk 37.1.** 36 is the level the automated device and Robolectric tests run on. 37.1 is the lowest level that Compose 1.13.1 accepts.
4. **Proof of builds.** The container used for writing the code cannot reach Google Maven or download the Android SDK. Pure JVM code is tested there. Everything that needs the Android SDK is built and tested by GitHub Actions in this repository (`.github/workflows`).
5. **Starters.** A starter number is added only when a puzzle has more than one solution, never more than two. About 1 in 80 shipped puzzles has one.
5a. **Levels.** Easy: digits that already stand in the grid are always enough. Medium: the player compares at most 6 open numbers of crossing slots at once. Hard: at most 12. Expert: more than 12, or a look-ahead of one. The ranges do not overlap. In practice dense number grids almost never need a look-ahead: 1 of the 1,200 Expert puzzles does.
6. **Deterministic random numbers.** The engine has its own SplitMix64 generator, so the daily puzzle is the same on every device and in every Kotlin version. A test pins the output.

7. **Font size on tight spots.** Headings get smaller rather than split a word, day numbers in the calendar grow to 140% at most because seven have to fit side by side, and the tool labels disappear when they do not fit (the icons keep their spoken names).
8. **Writes in order.** Every change of a grid goes through one queue. A test with quick moves found that parallel writes could overtake each other.
9. **Streak.** One missed day in any seven does not break it.
10. **Firebase without a key.** Without `app/google-services.json` the app uses a no-op for statistics. With it, collection stays off until consent allows it.

## Architecture

```
:app         screens, view models, navigation, DI, printing, review prompt, analytics
:core:ui     theme, type, shared components, grid drawing
:core:ads    AdPolicy, AdsManager (real and no-op), consent, banner and native views
:core:data   Room, DataStore, repositories, puzzle pack asset
:core:engine pure Kotlin: patterns, fill, solver, grading, generator, codec, play state, hints, streak
:tools       JVM command line: generatePuzzles
:device      tests that drive an installed app: end to end, start-up time, baseline profile
```

Dependencies point one way: app -> ads, data, ui -> engine.

## Data model

- `Puzzle` (engine): size, level, black/white pattern, solution digits, starter slots, grade.
- `PuzzleId` (engine): `13-M-41` for pack puzzles, `D-2027-01-01` for daily puzzles. The id is enough to rebuild the puzzle.
- Room `progress`: puzzle id, state (in progress, solved), digits, pencil flags, undo cursor, elapsed time, hints used and granted, hidden flag, best time, dates.
- Room `moves`: puzzle id, sequence number, encoded cell changes. One row per move, written in the same transaction as `progress`.
- Room `solves`: one row per finished puzzle for statistics and streak.
- DataStore: settings, ad history for `AdPolicy`, review prompt history.

## Screens

Home, Library (size and level), Play, Result, Calendar, Statistics, Settings, How to play.

## Risks

| Risk | Answer |
| --- | --- |
| A puzzle with two solutions ships | Solver stops at two solutions; a test checks every shipped puzzle |
| Daily puzzle differs between app versions | Own random generator, pinned by a golden test |
| Toolchain mismatch in Android Studio | Only versions inside the official table; fresh clone test in CI |
| 200% font scale on a 360 dp phone | Grid is drawn to fit, number list scrolls; screenshot tests |
| Ads interrupt older players | One `AdPolicy` class decides, unit tested, every block is logged |

## Test results

Everything ran on GitHub Actions on 1 and 2 January 2027, on commit `f11402b`. Logs: [ci](https://github.com/dirazerita/Number-Fill-In---AS/actions/runs/53171333855), [release-check](https://github.com/dirazerita/Number-Fill-In---AS/actions/runs/53171333788).

| Check | Result |
| --- | --- |
| `gradlew clean assembleDebug` in a fresh clone, `local.properties` with only `sdk.dir` | passed |
| `gradlew help --warning-mode=all` | no deprecation message; the second run reused the configuration cache |
| `gradlew lint`, all modules | passed, no errors |
| `gradlew test`, engine, 40 tests | passed |
| `gradlew test`, data, 8 tests | passed |
| `gradlew test`, ads, 17 tests | passed |
| `gradlew test`, contrast of all themes | passed, text at least 4.5 to 1 |
| `gradlew test`, app, 60 tests: rules of play, view model, translations, layout, screenshots, print pages | passed, pictures compared with `app/src/test/screenshots` |
| `gradlew assembleRelease` without the owner's values | refused, with a list of what is missing |
| `gradlew assembleRelease bundleRelease` with a throwaway key and made-up ad IDs, R8 on | passed |
| Google's sample publisher number in the release APK and App Bundle | not found |
| 16 KB memory pages | APK aligned, all native libraries use 16 KB segments |
| Size | 4.9 MB APK for all devices, 4.5 MB download. The limit was 25 MB |
| Release APK on an Android 16 emulator, **airplane mode**: every page opens, hint explains before it places, undo and redo, rotation, stopped right after a move | 5 of 5 passed |
| The same five tests with Google's sample ads and a network | 5 of 5 passed |
| Google's sample banner below the number list | shown ("Test Ad") |
| Cold start of the release APK on the emulator | 1.13 s median of 8. The limit is 1.5 s on a mid-range phone |
| Baseline profile | recorded on the emulator, `app/src/main/baseline-prof.txt` |
| Permissions | the app asks for none at run time, so there is none to deny. The printer page opens Android's own print screen |

Not tested by a machine: interstitial, rewarded, native and app open ads on a screen (their rules are unit tested, the code compiles against the SDK), the consent form in Europe (needs your AdMob message), TalkBack by ear, real printers, real phones, tablets and foldables.

On the emulator the tests first failed for reasons of their own (they read the screen while it was still changing). They also showed two real points, both fixed: the grid was only described to TalkBack and not to other accessibility services, and rows on the home page moved while it was loading.

Mistakes that the tests found, all fixed: quick moves could be stored out of order; text was black on the dark page; the release shrinker stopped on a class that Play's review library does not ship; day numbers, level tabs and some words were cut off at 200% font.

## Releases

| Tag | What | File | SHA-256 |
| --- | --- | --- | --- |
| [v1.0.0-test.1](https://github.com/dirazerita/Number-Fill-In---AS/releases/tag/v1.0.0-test.1), 2 January 2027, pre-release | Test APK with Google's sample ads, not for Play. Built from `b35e143`, build type `benchmark`, signed with a throwaway debug key, so the next one needs an uninstall first | `number-fill-in-1.0.0-test.1.apk`, 18,055,998 bytes | `0191e70903bd5be21e86b901bbced521703a2cd479dcc5f8c6e64a38ef452ea5` |

Before publishing, this exact file passed the unit tests and lint of its commit, and on an Android 16 emulator the five end-to-end tests twice (network on, airplane mode) and the sample banner test ([run](https://github.com/dirazerita/Number-Fill-In---AS/actions/runs/53287714376)).

After publishing it was downloaded without signing in. Checksum, package name and version are right. The first install check failed: on that one emulator the test could not see the app for any of its five tests. The log shows no crash of the app, and the cause was not found. The same file then passed on fresh emulators: six of six, 30 of 30 tests ([round 1](https://github.com/dirazerita/Number-Fill-In---AS/actions/runs/53289191467), [round 2](https://github.com/dirazerita/Number-Fill-In---AS/actions/runs/53289860029)).

It is bigger than the Play build (4.9 MB) because it is not shrunk.

## Acceptance criteria

| Criterion | Met | Evidence |
| --- | --- | --- |
| Every shipped puzzle has exactly one solution | yes | `ShippedPuzzlesTest`: 4,800 puzzles loaded, 0 exceptions |
| 1,000 puzzles from random seeds pass the same test | yes | `GeneratorTest` |
| 13 × 13 Medium in under 2 s on a mid-range device | on the test machines | 0.4 ms median and 2.8 ms at worst on the build machine; on the Android 16 emulator 3.5 ms median and 68 ms at worst. A real mid-range phone is on the owner's list |
| No Easy puzzle needs look-ahead, levels are clearly apart | yes | `tools/puzzle-report.md`: numbers to compare at once are 0, 4 to 6, 8 to 12, and 16 or more (or a look-ahead). `ShippedPuzzlesTest` checks the level of every puzzle |
| Killing the app loses no move | yes | `GameRepositoryTest` reopens the database after every single move, `PlayViewModelTest` after quick moves, `EndToEndTest.killedAppKeepsEveryMove` stops the installed release build right after the last tap |
| Play screen at 200% font on a 360 dp phone and a 10-inch tablet | yes | `play_phone_font200`, `play_phone_font200_large_print`, `play_tablet_font200`; `LayoutTest` adds all screens in all languages |
| Fresh clone with only `sdk.dir` passes `clean assembleDebug` | yes | job `debug`, step `assembleDebug` |
| AGP in the range of the latest stable Android Studio, no alpha, beta or RC | yes | version table above: AGP 9.5.3, Studio supports 7.1 to 9.5 |
| Wrapper files committed, `OPEN_IN_ANDROID_STUDIO.md` matches the project | yes | `gradlew`, `gradlew.bat`, `gradle/wrapper/*`; the file |
| Manual Android Studio check is asked for | yes | "Needs owner check", number 1. Android Studio has not been opened |
| `test lint assembleDebug`, and `assembleRelease bundleRelease` with test values | yes | runs above |
| Works in airplane mode, apart from ads | yes | `EndToEndTest` on the release build with airplane mode on |
| `AdPolicy` tests cover every hard limit | yes | `AdPolicyTest`, 15 tests, one or more for each limit |
| No sample ad ID in the release build | yes | search through the unpacked APK and App Bundle |
| All languages complete, no English left over | yes | `TranslationTest` for all nine; native speakers should still read them |

## Needs owner check

Only you can do or decide these. Nothing else is waiting.

**To confirm**

1. **Android Studio.** Open the project folder in Android Studio Rabbit 3, wait for sync, press Run. Nobody has done this yet: the builds here ran on the command line. Please tell me if sync shows an error or a warning.
2. **A real mid-range phone.** Measure the cold start and open a new 13 × 13 puzzle. The numbers above come from a computer and an emulator. Look at all five ad formats there as well: a debug build shows Google's sample ads.
3. **TalkBack on a real device.** Labels, roles and reading order are in the code and partly tested, but no person has listened to them.
4. **Translations.** German, French, Dutch, Spanish, Italian, Brazilian Portuguese and Japanese should be read by native speakers, in the app and in `release/store-listing-*.md`.
5. **The name "Kriss Kross".** It is in the store title. Check that you may use it in every launch country.

**To supply before a release**

6. Six AdMob IDs (app, banner, interstitial, rewarded, native, app open), and a published consent message in AdMob > Privacy & messaging.
7. An upload keystore with its alias and passwords.
8. The publisher name and contact address for `release/PRIVACY_POLICY.md`, and the public address where you put it.
9. `google-services.json` from Firebase, if you want statistics and crash reports.
10. `app-ads.txt` on your developer website.

**To know**

11. This repository is public. It holds no keys, but anyone can read the source. Change it under Settings on GitHub if you do not want that.
12. Release `v1.0.0-test.1` is for trying the app. The Play version still needs numbers 6 to 10.
13. The work is on the branch `claude/number-fill-in-jycab8`. The repository has no `main` branch yet.
14. The first build writes the database schema to `core/data/schemas`. Commit that file, because later database changes need it for their migrations.
