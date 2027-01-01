# Play Data safety form

Answers for App content > Data safety. They describe the app **with** AdMob and **with** Firebase (`google-services.json` present). Sources were read on 1 January 2027:

- Google Mobile Ads Next-Gen: https://developers.google.com/admob/android/next-gen/privacy/play-data-disclosure
- Google Analytics: https://support.google.com/analytics/answer/11582702
- Firebase, including Crashlytics, Installations and Sessions: https://firebase.google.com/docs/android/play-data-disclosure

Google's pages list what the SDKs do but leave the choice of form answers to the developer. The choices below are our reading of them.

## Overview questions

| Question | Answer |
| --- | --- |
| Does your app collect or share any of the required user data types? | **Yes** |
| Is all of the user data collected by your app encrypted in transit? | **Yes** |
| Which methods of account creation does your app support? | **My app does not allow users to create an account** |
| Do you provide a way for users to request that their data is deleted? | **No** (there is no account; say Yes only if you will answer deletion requests by e-mail) |

## Data types

| Category | Type | Collected | Shared | Processed ephemerally | Required or optional | Purposes, collected | Purposes, shared | Comes from |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Location | Approximate location | Yes | Yes | No | Required | Advertising or marketing; Analytics; Fraud prevention, security and compliance | Advertising or marketing; Analytics; Fraud prevention, security and compliance | AdMob and Analytics estimate it from the IP address |
| App activity | App interactions | Yes | Yes | No | Required | Advertising or marketing; Analytics; Fraud prevention, security and compliance | Advertising or marketing; Analytics; Fraud prevention, security and compliance | AdMob (launches, taps, video views), Analytics events |
| App info and performance | Crash logs | Yes | No | No | Optional | Analytics | not shared | Crashlytics |
| App info and performance | Diagnostics | Yes | Yes | No | Required | Advertising or marketing; Analytics; Fraud prevention, security and compliance | Advertising or marketing; Analytics; Fraud prevention, security and compliance | AdMob (launch time, hang rate, energy use), Crashlytics device details |
| Device or other IDs | Device or other IDs | Yes | Yes | No | Required | Advertising or marketing; Analytics; Fraud prevention, security and compliance | Advertising or marketing; Analytics; Fraud prevention, security and compliance | AdMob (advertising ID, app set ID), Analytics app-instance ID, Crashlytics installation ID |

Answer **No** for everything else: name, e-mail, user IDs, address, phone, payment and purchase data, health, messages, photos, audio, files, calendar, contacts, search history, installed apps, web history.

## Who collects what

| SDK | What | When |
| --- | --- | --- |
| AdMob (Google Mobile Ads Next-Gen 1.7.0) | IP address, interactions, diagnostics, advertising ID, app set ID and other IDs | Only after `canRequestAds()` is true |
| UMP 4.0.0 | Shows the consent form and stores the answer on the device. Google publishes no separate list for it, so the AdMob row covers it | Every launch asks for consent information |
| Google Analytics for Firebase | App-instance ID, advertising ID, masked IP address, sessions and screens, the events below | Off by default. On only with consent |
| Crashlytics, with Installations and Sessions | Stack trace, app state, device model, installation ID, when the app was in front | Off by default. On only with consent |

Events of the app: `first_core_action`, `core_action_done` (size, level, daily or library), `session_core_count` (number), `ad_impression` and `ad_blocked_by_policy` (format, placement, reason), `review_prompt_shown`. No free text, no location, nothing personal.

Puzzles and settings stay on the device. Under Play's definition that is not collection. Android's own backup is run by the user's Google account.

## Permissions in the merged manifest

Read from the release APK that CI built:

`INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `FOREGROUND_SERVICE`, `com.google.android.gms.permission.AD_ID`, `ACCESS_ADSERVICES_AD_ID`, `ACCESS_ADSERVICES_ATTRIBUTION`, `com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE`, and an internal permission of the app itself.

The app needs only the first two. The rest comes from the ads and Firebase SDKs. None of them asks the user for anything. The app removes `READ_BASIC_PHONE_STATE`, which the ads SDK would add.

**Advertising ID declaration** (App content > Advertising ID): Yes. Purposes: Advertising or marketing; Analytics; Fraud prevention, security and compliance.

## When you publish without Firebase

Remove "Crash logs" and the purpose "Analytics" that comes from Firebase only. The AdMob answers stay.
