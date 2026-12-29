# ASV-715: Translate the form and the switch

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-714 |

**Parity row:** `docs/parity/MATRIX.md` → More (feedback, privacy, sound, about/credits)
**iOS reference:** `sprint/12-feedback-and-usage` in the iOS repo, tickets SVG-574 (read only; not on iOS `master` yet)

## Scope

- `app/src/main/assets/i18n/android/feedback.json`: es, pt-BR, de, fr, zh-Hans and ja, copied from the iPhone app's catalog where the English is the same, `needs_review` as there.

## Out of scope

- A native speaker's review.

## Acceptance criteria

- [ ] `L10nCatalogTest` and `L10nSourceTest` pass; no feedback text is English in another language.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Android's own overlay file, not the generated iOS catalogs | Those are generated from iOS `master`, which does not have these strings yet |

## Close-out

(open)
