# MEMORY

What a new session needs. Status and decisions are in `PROGRESS.md`, the spec is `MASTER_PROMPT.md`.

## Commands

```
gradlew help
gradlew assembleDebug
gradlew test lint assembleDebug
```

## Conventions

- Work on the branch named in `PROGRESS.md`. Commit after each green step.
- All game rules and maths live in `:core:engine`, which has no Android imports.
- All strings live in resources, in every launch language.
- Versions live only in `gradle/libs.versions.toml`. Stable releases only, AGP inside the range of the current stable Android Studio.
- AGP 9 has built-in Kotlin. Do not apply `org.jetbrains.kotlin.android`. Use KSP, not kapt.
- CI is `.github/workflows/ci.yml`. It writes a `local.properties` with only `sdk.dir`.
