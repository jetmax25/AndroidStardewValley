# ASV-715: Translate the form and the switch

| Status | Layer | Depends on |
|--------|-------|------------|
| done (not merged) | ui | ASV-714 |

**Parity row:** `docs/parity/MATRIX.md` → More (feedback, privacy, sound, about/credits)
**iOS reference:** `sprint/12-feedback-and-usage` in the iOS repo, tickets SVG-574 (read only; not on iOS `master` yet)

## Scope

- `app/src/main/assets/i18n/android/feedback.json`: es, pt-BR, de, fr, zh-Hans and ja, copied from the iPhone app's catalog where the English is the same, `needs_review` as there.

## Out of scope

- A native speaker's review.

## Acceptance criteria

- [x] `L10nCatalogTest` and `L10nSourceTest` pass; no feedback text is English in another language.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Android's own overlay file, not the generated iOS catalogs | Those are generated from iOS `master`, which does not have these strings yet |

## Close-out

`L10nCatalogTest`, `L10nSourceTest`, `ProgressL10nTest.theFeedbackForm`, `ShellL10nSweepTest`. Wording is the iPhone app's, marked `needs_review`: no native speaker has read it.
