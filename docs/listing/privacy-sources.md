# Privacy policy draft: sources and open questions

For `privacy.md`. **Draft: nothing is published.** The text describes the version with in-app feedback, so it must not go live before that version does.

## Source for each claim

| Claim | Source |
|---|---|
| App and developer names | Public Play listing; `strings.xml` for "SV Guide" |
| No accounts, analytics or crash service | No such code; release library list, checked on the built APK by `tools/check_release_apk.py` |
| Farms, progress, notes and player names | `Farm.kt`, `TrackerProgressEntry.kt`, `PlayerRecord.kt`, `notes/` |
| Settings and app records | `AppSettings.kt`, `ListDisplayOptions.kt`, `ReminderPreferences.kt`, `LaunchCounter.kt`, `ReviewPromptPolicy.kt` |
| Save import | `SaveImportPickers.kt`, `SaveImportApplier.kt`, `SaveImportRecord.kt` |
| Guide Search | `RetrievalEngine.kt` ("No model and no network"), `AssistantViewModel.kt` |
| Reminders and widgets | `ReminderScheduler.kt`, `WidgetSnapshotStore.kt` |
| Ad types; Pro stops ads | `AdSdk.kt`, `AdHost.kt`, `InterstitialAds.kt` |
| Ad data, purposes and encryption | [Google's ads data disclosure](https://developers.google.com/admob/android/privacy/play-data-disclosure) |
| No location permission | Merged release manifest |
| Consent and Privacy Options | `AdHost.kt`, `UmpPrivacyOptions.kt`; [Google's consent guide](https://developers.google.com/admob/android/privacy/gdpr) |
| Advertising ID controls | [Play help](https://support.google.com/googleplay/android-developer/answer/6048248) |
| Purchase data | `PlayBillingGateway.kt`, `PurchasesManager.kt`; [purchase fields](https://developer.android.com/reference/com/android/billingclient/api/Purchase) |
| Order records | [Play Billing overview](https://developer.android.com/google/play/billing) |
| Billing logs | [Billing release notes](https://developer.android.com/google/play/billing/release-notes), version 6.0.0; read through a summary |
| Reviews | `PlayReviewRequester.kt`; [review guide](https://developer.android.com/guide/playcore/in-app-review) |
| What is backed up | `data_extraction_rules.xml`, `backup_rules.xml` |
| Backup access, encryption and controls | [Auto Backup guide](https://developer.android.com/identity/data/autobackup), [Android help](https://support.google.com/android/answer/2819582) |
| Use, retention and deletion of feedback and emails; reading with Claude; storage in the United States | The iPhone app's policy draft; commitments for The Developer to confirm |
| Feature tracking: what, when, default, off switch | `UsageLog.kt`, `AppSettings.kt`, `MoreRoutes.kt`; `UsageLogTest`, `DeepLinkAlertRestoreTest` |
| Feedback contents | `FirestoreFeedbackSender.kt`, `FarmDataExport.kt`, `FeedbackForm.kt` |
| The app cannot read the inbox | `firebase/firestore.rules` and its tests; live since 28 December 2026 (ASV-717) |
| App Check runs only at Send | `AppCheckProof.kt`; `FirebaseInitProvider` is removed from the manifest |
| Play Integrity and App Check data | [Play Integrity data safety](https://developer.android.com/google/play/integrity/terms#data-safety), [Firebase privacy](https://firebase.google.com/support/privacy), [Firebase Play disclosure](https://firebase.google.com/docs/android/play-data-disclosure) |
| Age 13 and over | The Developer's decision, 28 December 2026 |
| Farm deletion | `FarmDao.kt` |
| Google retention | [Google's retention page](https://policies.google.com/technologies/retention) |
| Website links | `MoreModel.kt` |
| "Do not sell"; posting changes | Commitments for The Developer to confirm; code cannot prove them |

## Open questions for The Developer

1. **Emails:** how long are they kept, and are they deleted on request?
2. **Crash reports:** are the crash reports Google Play collects in Play Console used?
3. **Animal Companion:** does that app still use the live policy page? If so this policy needs its own address, and the app's link must change with it.
4. **Firestore location:** the draft says "in the United States", as the iPhone app's does. Confirm it once the live database exists.

## Before publishing

- Google's ads disclosure covers version 25.6.0 of its library; the app uses 25.5.0.
- Google's pages do not say what its consent tool sends, so the draft says only that the app contacts it.
- The check covered code and documents, not live traffic, and is not legal advice. Region-specific rights (EU, California) are not covered.
