# Data safety form for Google Play

These answers match version 1.0.0 with the owner's `google-services.json` added. Without that file the app contains no working Analytics or Crashlytics; then leave out every row whose source is only Analytics or Crashlytics.

Sources, all read on 1 January 2027:

- Play's definitions: https://support.google.com/googleplay/android-developer/answer/10787469
- Mobile Ads SDK: https://developers.google.com/admob/android/next-gen/privacy/play-data-disclosure
- Analytics: https://support.google.com/analytics/answer/11582702
- Firebase SDKs: https://firebase.google.com/docs/android/play-data-disclosure

## Overview questions

| Question | Answer |
| --- | --- |
| Does your app collect or share any of the required user data types? | Yes |
| Is all of the user data collected by your app encrypted in transit? | Yes (TLS) |
| Which methods of account creation does your app support? | My app does not allow users to create an account |
| Do you provide a way for users to request that their data is deleted? | No. There are no accounts, and the owner cannot link statistics to a person. Choose Yes only if you are ready to answer such requests by email |

## Data types

| Data type | Collected | Shared | Processed ephemerally | Required or optional | Purposes | Source |
| --- | --- | --- | --- | --- | --- | --- |
| Location, Approximate location | Yes | Yes | No | Required | Advertising or marketing; Analytics; Fraud prevention, security and compliance | Ads (IP address), Analytics (masked IP address) |
| App activity, App interactions | Yes | Yes | No | Required | Advertising or marketing; Analytics; Fraud prevention, security and compliance | Ads, Analytics |
| App info and performance, Crash logs | Yes | Yes | No | Required | Advertising or marketing; Analytics; Fraud prevention, security and compliance | Ads, Crashlytics |
| App info and performance, Diagnostics | Yes | Yes | No | Required | Advertising or marketing; Analytics; Fraud prevention, security and compliance | Ads, Crashlytics |
| Device or other IDs | Yes | Yes | No | Required | Advertising or marketing; Analytics; Fraud prevention, security and compliance | Ads (advertising ID, app set ID), Analytics (app-instance ID), Crashlytics and Firebase (installation ID) |

"Shared" is Yes only because of the ads SDK. Analytics and Crashlytics work as service providers for the owner, which Play does not count as sharing, as long as data sharing with other Google products stays off in the Analytics settings.

"Required" is the careful answer: outside the regions with a consent message, the user cannot turn the collection off in the app.

Answer No for every other type. In particular:

| Data type | Answer | Why |
| --- | --- | --- |
| Audio files, Voice or sound recordings | No | The microphone signal is analysed in memory on the device. It is never stored and never leaves the device. Play says that such data is not "collected" |
| Location, Precise location | No | No location permission. Coarse location collection in the ads SDK is switched off |
| Personal info, Name, Email, User IDs | No | No account |
| Files, photos, contacts, messages, health | No | No such access |
| Other user-generated content | No | Kits and notes stay on the device. Android's own backup goes to the user's Google account |

## What each SDK collects

| SDK | Data | When |
| --- | --- | --- |
| Google Mobile Ads (Next-Gen) 1.7.0 | IP address, app and ad interactions, diagnostics, advertising ID, app set ID | After `canRequestAds()` is true |
| User Messaging Platform 4.0.0 | Contacts Google to learn whether a consent message is needed. The consent choices are stored on the device | At every launch |
| Google Analytics for Firebase | App-instance ID, masked IP address, sessions and lifecycle events, and the six events in `Analytics.kt` | After consent, where consent is required |
| Firebase Crashlytics | Stack traces, app state, device metadata, installation ID | After consent, where consent is required |
| Play In-App Review | Nothing that the app can see | After the third tuned drum, at most once in 90 days |

## Related declarations in App content

| Declaration | Answer |
| --- | --- |
| Ads | Yes, my app contains ads |
| Advertising ID | Yes. Purposes: Advertising or marketing; Analytics; Fraud prevention, security and compliance |
| Privacy policy | The public address of `PRIVACY_POLICY.md` |
| Target audience | 13 to 15, 16 to 17, 18 and over |
| App access | All functionality is available without special access |
| News, COVID-19, government, financial or health features | No |

## Needs owner check

- Google's page for the Next-Gen ads SDK says that it covers "version 25.6.0", which is a number of the older SDK. Read the page again on the day you fill in the form.
- Google has a page for the UMP SDK, but its text describes the ads SDK and not UMP. The UMP row above is based on what the SDK does in this app. The ads rows already cover an IP address sent to Google.
