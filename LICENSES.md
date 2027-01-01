# Licenses

Everything that ships in the app. The app shows the font license and this list under Settings > Licenses.

## Made for this project

Puzzles, icon, interface drawings and sounds were made for this project. The puzzles come from the generator in `:core:engine`. The three sounds were computed (sine waves with a short fade), not recorded.

## Fonts

| Font | License | Source |
| --- | --- | --- |
| Atkinson Hyperlegible Next | SIL Open Font License 1.1 | https://github.com/googlefonts/atkinson-hyperlegible-next |
| Source Serif 4 | SIL Open Font License 1.1 | https://github.com/adobe-fonts/source-serif |

Both are bundled unchanged. The full license text is in `app/src/main/res/raw/licences.txt`.

## Libraries in the app

| Library | License |
| --- | --- |
| AndroidX (Activity, Compose, Core, DataStore, Hilt extensions, Lifecycle, Navigation, ProfileInstaller, Room, SplashScreen) | Apache License 2.0 |
| Kotlin standard library, kotlinx.coroutines, kotlinx.serialization | Apache License 2.0 |
| Dagger Hilt | Apache License 2.0 |
| Firebase Analytics and Crashlytics | Apache License 2.0 for the published source; parts under the Android Software Development Kit License |
| Google Mobile Ads (Next-Gen) SDK, User Messaging Platform SDK | Android Software Development Kit License |
| Play In-App Review | Play Core Software Development Kit Terms of Service |

## Only used for building and testing

Gradle, Android Gradle Plugin, KSP, Robolectric (MIT), Roborazzi (Apache 2.0), JUnit 4 (Eclipse Public License 1.0), AndroidX Test, Benchmark and UI Automator (Apache 2.0). They are not part of the app.
