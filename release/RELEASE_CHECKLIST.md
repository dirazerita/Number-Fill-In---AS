# Release checklist

## 1. Before the first build

- [ ] Create the app in Play Console: name, default language en-US, game, free, contains ads.
- [ ] Create the upload key (Android Studio: Build > Generate Signed App Bundle > Create new). Keep two backups outside the project.
- [ ] Turn on Play App Signing. Play keeps the app signing key, you keep the upload key.
- [ ] AdMob: add the app, create one unit each for banner, interstitial, rewarded, native and app open. Leave AdMob's own frequency caps off or looser than the app's.
- [ ] AdMob > Privacy & messaging: publish a message for European regulations (EEA, UK, Switzerland) and, if you want it, one for US states. Without it no consent form shows, and in those countries no ads are served.
- [ ] Put the privacy policy on a public page.
- [ ] Firebase: add the Android app, put `google-services.json` into `app/`. Link Analytics with AdMob. Set the retention period that the privacy policy names.
- [ ] Enter all values in `local.properties`. See `OPEN_IN_ANDROID_STUDIO.md`.

## 2. app-ads.txt

- [ ] Put a file `app-ads.txt` in the root of the website that the Play listing names as developer website.
- [ ] Copy the line from AdMob > Apps > View all apps > app-ads.txt. It looks like `google.com, pub-0000000000000000, DIRECT, f08c47fec0942fa0`, with your own publisher number.
- [ ] After the listing is public, ask AdMob to check for updates. This can take a day.

## 3. Build and check

- [ ] Raise `versionCode`, set `versionName`.
- [ ] `gradlew test lint assembleDebug`
- [ ] `gradlew bundleRelease`
- [ ] Install the release build on a real phone: first start, practice puzzle, one full puzzle, close and reopen, airplane mode, print.
- [ ] Register your phones as test devices in AdMob before you open a build with real ad units. Never tap your own ads.

## 4. Play Console forms

- [ ] Store listing in nine languages: `store-listing-<locale>.md`. Have a native speaker read the translations.
- [ ] Icon 512 × 512, feature graphic 1024 × 500, pictures from `screenshots-plan.md`.
- [ ] Data safety, privacy policy, ads, content rating, target audience, advertising ID.
- [ ] Check that "Kriss Kross" may be used in the title in every launch country. It is a common name for this kind of puzzle, but a trademark search is a decision for the publisher.

## 5. Tests

- [ ] Internal test with your own devices.
- [ ] Closed test. Personal developer accounts created after 13 November 2023 need at least 12 testers who stay in for 14 days in a row before they may ask for production access (https://support.google.com/googleplay/android-developer/answer/14151465). Older accounts do not have to, but two weeks with a few players aged 45 and up are worth it.
- [ ] Read the pre-launch report: crashes, accessibility, security.

## 6. Staged rollout

| Step | Share | Stay at least | Go on when |
| --- | --- | --- | --- |
| 1 | 10% | 3 days | all numbers below are fine |
| 2 | 50% | 4 days | all numbers below are fine |
| 3 | 100% | | |

Halt the rollout when a red value shows up. A halted rollout cannot be undone for people who already have the version, so fix it with a higher `versionCode`.

## 7. Numbers to watch

| Number | Where | Fine | Stop and look |
| --- | --- | --- | --- |
| User-perceived crash rate | Play Console > Android vitals | below 0.5% | 1.09% is Play's limit for bad behaviour |
| User-perceived ANR rate | Android vitals | below 0.2% | 0.47% is Play's limit |
| Cold start | Android vitals | below 2 s for most | slow starts are counted from 5 s |
| First puzzle solved (`first_core_action` / new users) | Analytics | above 50% | below 30% |
| Day 1 and day 7 retention | Analytics | 35% and 15% | 20% and 7% |
| Rating | Play Console | 4.4 and up | below 4.0, or reviews that name ads |
| `ad_blocked_by_policy` against `ad_impression` | Analytics | blocks are normal | no blocks at all means the policy is not used |
| Ad requests without consent in Europe | AdMob > Privacy & messaging | consent shown to all | form rate near 0% |

The first two limits are Google's. The other values are starting points, not measured ones.
