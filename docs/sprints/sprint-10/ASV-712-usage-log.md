# ASV-712: Note which features a session uses, with an off switch

| Status | Layer | Depends on |
|--------|-------|------------|
| done (not merged) | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → More (feedback, privacy, sound, about/credits)
**iOS reference:** `sprint/12-feedback-and-usage` in the iOS repo, tickets SVG-568 (read only; not on iOS `master` yet)

## Scope

- `usage/UsageLog.kt`: counts per feature and the last 500 events (feature, whole seconds since the app started), in memory only.
- Screens by their route pattern with every argument removed, once per visit, in the content column and the detail columns; plus `action.checkOff`, `action.search`, `action.saveImport` and `action.assistant`.
- Setting `usage.trackingEnabled` in the app's preferences, absent means on. Off erases the session's log at once.
- More → Privacy → **Feature tracking** switch. The Privacy section is now always listed.

## Out of scope

- Any analytics service, and anything kept after the app's process ends.

## Acceptance criteria

- [x] No event can hold an item, a villager, search text or anything typed: a test walks every registered route.
- [x] A rotation is not a second visit.
- [x] Off: nothing is recorded, the log is empty, and turning it on starts from nothing.
- [x] The switch survives a restart.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Route patterns as screen names | Android screens are routes, not view controllers; a pattern has no arguments, so it cannot leak what was looked at |
| A session is the app's process | Same as iOS: the log is gone when the process ends |

## Close-out

`UsageLogTest`, `MoreModelTest`, `MoreScreenTest`; `DeepLinkAlertRestoreTest.theUsageLog_namesScreensAndNeverTheirContent` walks every registered route and rotates.
