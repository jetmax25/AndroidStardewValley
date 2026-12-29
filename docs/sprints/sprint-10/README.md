# Sprint 10: feedback and feature use

**Status: built and tested locally; the inbox rules are live, the rest of the live setup (ASV-717) waits for The Developer.** Status lives in each ticket.

## Goal

A player can send a problem, an idea or a question from inside the app. Each one brings what is needed to understand it: the message, that session's feature use and the player's farm data. The same system as the iPhone app's sprint 12.

## Decided by The Developer (28 December 2026)

- An in-app form replaces the feedback emails. The email address is optional.
- Feature tracking is on by default with an off switch. It leaves the device only with feedback, and is left out when it is off.
- Only Firebase and GitHub. Ask before anything costs money.
- The app's target age is 13 and over.
- Each of these needs its own yes: merging or pushing, any change in a live Firebase project, creating access keys, publishing a page, changing Play Console, submitting a version. Until then everything runs against a local emulator.

## Two iPhone faults this sprint must not repeat

| Fault | Guard here |
|---|---|
| A busy database (409 `ABORTED`) was read as "already sent", and the message was lost | Only `ALREADY_EXISTS` counts as sent (ASV-713) |
| Firebase reported screen names by itself | No Firebase Analytics in the app, checked on the built APK (ASV-713) |

## Where the iPhone design does not fit Android

| iPhone | Android |
|---|---|
| Its own ruleset, with a required `iosVersion` | One database has one ruleset, so it must accept both apps (ASV-710). Deploying it replaces the iPhone app's rules |
| App Attest | Play Integrity, which vouches only for copies installed from Google Play (ASV-713, ASV-717) |
| Firebase already in the app | No Firebase in the app before this sprint; only App Check is added |
| One reference per form | A new reference when the text changed (ASV-713) |

## Tickets

| Ticket | Title | Layer | Depends on |
|---|---|---|---|
| [ASV-710](ASV-710-feedback-inbox-rules.md) | Accept Android feedback in the inbox rules | infra | — |
| [ASV-711](ASV-711-farm-data-export.md) | Export all farms | data | — |
| [ASV-712](ASV-712-usage-log.md) | Note feature use, with an off switch | logic | — |
| [ASV-713](ASV-713-feedback-sender.md) | Send feedback, guarded by App Check | infra | 710, 711, 712 |
| [ASV-714](ASV-714-feedback-form.md) | Replace the emails with a form | ui | 713 |
| [ASV-715](ASV-715-feedback-translations.md) | Translate the form and the switch | ui | 714 |
| [ASV-716](ASV-716-privacy-pages.md) | Draft policy, support, FAQ, Data safety | docs | 714 |
| [ASV-717](ASV-717-feedback-live-setup.md) | Set up the live inbox and release | infra | all, and The Developer's yes |

## Exit demo

On an Android emulator, with the Firestore emulator on the Mac: send a report from an item page and read it back with the inbox reader; send one with tracking off; send one offline, reconnect and retry; rotate with text typed.
