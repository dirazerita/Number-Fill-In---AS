# MASTER PROMPT 01: Number Fill-In Puzzles

> Cara pakai (untuk Rynz): buat folder kosong baru, simpan file ini sebagai `MASTER_PROMPT.md` di dalamnya, buka folder itu di VS Code, lalu kirim ke Claude: "Read MASTER_PROMPT.md fully and execute it from Phase 0. Keep PROGRESS.md updated." Jika sesi terputus, kirim: "Read MASTER_PROMPT.md and PROGRESS.md, then continue from the next unchecked item."

## 1. Your role and mission

You are a senior Android engineer, product designer and QA lead working alone on this repository. Build **Number Fill-In Puzzles**, a production-ready, ad-supported Android app for puzzle-book fans, mainly adults aged 45+, in the United States, Canada, the United Kingdom, Australia, Germany, France and the Netherlands. Finish with a signed-release-ready App Bundle, a full automated test suite and store listing text. I am the product owner. I am an experienced Kotlin and Compose developer, so do not explain basics.

**One-sentence product:** Unlimited, always-solvable number crosswords in large print, where every listed number fits exactly one place in the grid.

| Item | Value |
| --- | --- |
| Play Store title (max 30 chars) | `Number Fill-In: Kriss Kross` |
| Application ID | `com.jodmdia.numberfillin` |
| Category | Puzzle (Game) |
| Launch languages | en-US, en-GB, de, fr, nl, es, it, pt-BR, ja |
| Audience | 18+ adults and general audience. Not directed at children. |
| Monetization | AdMob only in v1.0. No login, no backend, no subscription. |
| Source code | Must open, sync, build and run in the latest stable Android Studio without any manual fix (section 6) |

## 2. Market gap to win

- The leading dedicated app has 100K+ installs and a 4.5 rating, but its last update is from October 2024 and it offers only about 250 fixed puzzles.
- Its reviews report a wrong starting clue that made a puzzle unsolvable, two-digit numbers that were marked as used by mistake, and finished puzzles that could not be removed.
- A new rival that ranks first for the search term has only 50+ installs, and its description is about words instead of numbers.

**Win by:** a proven unique solution for every puzzle, endless supply, large print, a great tablet layout, and a calm look without tricks.

## 3. Features for v1.0

1. **Puzzle library:** 9x9, 11x11, 13x13, 15x15 and 17x17 grids, in Easy, Medium, Hard and Expert. Ship at least 4,000 pre-generated puzzles in a compact binary asset. Generate more on the device in the background when the player gets close to the end of a pack.
2. **Daily puzzle:** the same puzzle for everyone, seeded from the local calendar date, with a calendar of past days and a gentle streak that one missed day per week does not break.
3. **Play screen:** grid plus number list grouped by length. Select a slot to highlight matching numbers, or select a number to highlight the slots where it can still fit. Place by tap or drag. Also allow digit-by-digit entry with a keypad.
4. **Helpers:** automatic crossing-out of used numbers, conflict marking (can be turned off), undo and redo without limit, pencil mode, zoom and pan, and "Check my grid".
5. **Hints:** three free hints per puzzle. A hint explains the logic ("only this number has a 7 in third place") before it reveals anything.
6. **Comfort:** large-print mode, left-handed mode, high contrast, sound and vibration off by default, screen stays on while playing (option).
7. **Progress:** automatic save on every move, resume list, best times, totals, and delete or reset for any puzzle.
8. **Print:** print one puzzle or a page of four with the system print dialog, with solutions on a separate page.

## 4. Engine specification

**Grid.** Create crossword-style patterns with 180-degree rotational symmetry. All white cells must be connected. Slots have a length of 2 to 9. Every white cell should belong to both an across and a down slot where the size allows it. Reject patterns with too many two-digit slots (max 15% of all slots).

**Fill.** Assign digits at random with these rules: no number starts with 0, no number appears twice in the puzzle, and the digit distribution is roughly even.

**Uniqueness solver.** Model it as a constraint problem. Variables are slots and the domain of each is the set of unused numbers of the same length. Use arc consistency on crossings, minimum-remaining-values ordering and backtracking. Stop after two solutions are found. Keep a puzzle only if exactly one solution exists. If there is more than one, add one starter number and test again, with a maximum of two starters.

**Difficulty.** Solve with human-style steps in this order: single number of a length, single position for a number, crossing-digit elimination, and look-ahead of one. Grade by the hardest step needed and by the number of steps. An Easy puzzle must never need look-ahead.

**Offline generator.** Add a JVM command-line task `:tools:generatePuzzles --count --size --level --seed` that writes the asset and a report. Use deterministic seeds so that results can be repeated.

## 5. Screens and design direction

Home (Continue card, Daily card, library by size and level), Play, Result, Calendar, Statistics, Settings, How to play (interactive 5x5 tutorial).

**Look:** a well-printed puzzle book. Warm paper background, one deep ink colour, one accent, a highly legible typeface with tabular digits, thin rules and generous margins. No cartoon style, no confetti. On tablets and in landscape, show the grid and the number list side by side.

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

**Platform behaviour.** Edge-to-edge with correct insets, predictive back, rotation and process-death safe, phones, tablets and foldables, light and dark theme. Every native library must support 16 KB memory pages. No work on the main thread. Cold start under 1.5 s on a mid-range device. Keep the download under 25 MB.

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
| Play screen, below the number list | Adaptive banner | Never next to the keypad |
| Result screen, after "Next puzzle" | Interstitial | Only if the finished puzzle took at least 2 minutes |
| Hint dialog, after the free hints are used | Rewarded | 3 more hints for this puzzle |
| Library list, after every 12 rows | Native | One visible at a time |
| Return to the app | App open | See the limits below |

**Hard limits, enforced in one `AdPolicy` class with unit tests:**
- No interstitial on app launch, on app exit, on the Back button, or while the user is in the middle of a task.
- At most one interstitial in any 4 minutes, and never fewer than two meaningful user actions apart. Never two full-screen ads in a row, of any format.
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
1. `store-listing-<locale>.md` for each launch language: title (max 30), short description (max 80), full description (max 4000). Write for people first and use these search phrases naturally, without repetition: number fill in, number fill-ins, kriss kross numbers, number crossword, fill it in puzzles, large print number puzzles, number puzzles for adults.
2. `screenshots-plan.md`: 8 phone screens and 4 tablet screens, each with its caption and the app state to capture.
3. `PRIVACY_POLICY.md` and `DATA_SAFETY.md`: exact answers for the Play Data safety form, including what AdMob, UMP, Analytics and Crashlytics collect.
4. `CONTENT_RATING.md`: suggested answers for the rating questionnaire, and the "Contains ads" declaration.
5. `RELEASE_CHECKLIST.md`: signing, release ad IDs, app-ads.txt, closed test, staged rollout at 10%, 50% and 100%, and the numbers to watch.

## 10. Acceptance criteria

The app is done only when every line is true and `PROGRESS.md` shows the evidence:

- A test loads **every** shipped puzzle and proves that it has exactly one solution. Zero exceptions are allowed.
- 1,000 puzzles generated from random seeds on the JVM pass the same uniqueness test.
- Generating one 13x13 Medium puzzle takes under 2 seconds on a mid-range device.
- No Easy puzzle needs look-ahead. The level report shows a clear separation between the four levels.
- Killing the app during play loses no move.
- The Play screen passes screenshot tests at 200% font scale on a 360 dp wide phone and on a 10-inch tablet.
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

- Word fill-ins, online leaderboards, accounts, multiplayer, coins, lives, energy systems.
Keep a short `ROADMAP.md` for ideas that come up. Do not build them now.

Start with Phase 0 now.
