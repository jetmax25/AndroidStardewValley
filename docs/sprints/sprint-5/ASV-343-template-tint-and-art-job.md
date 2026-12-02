# ASV-343: Tint template art as iOS does in light mode, and tidy the art cache's job

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-342 (`StardewArt.kt`, `StardewArtCacheTest.kt`) |

**Backlog:** `docs/sprints/BACKLOG.md` 10.1.1, 10.2.3 (deleted from the backlog by the sprint-5 plan).
**Parity row:** — (shared art; D3 look)
**iOS reference (at `034ccf35`):** the 11 template imagesets (`"template-rendering-intent": "template"`, listed in `StardewArt.kt:73-91`) draw in the view's tint colour: black on light cards (the Gift icon on the gifts list, #145), white on dark; `Packages/CoreUI/Sources/CoreUI/Foundation` colour roles (grep `tint`).

## Scope

- 10.1.1: `ui/design/StardewArt.kt` (`TEMPLATE_IMAGES`, `:72-91`, and `StardewArtImage`'s tint): template images take the iOS tint for the current colour scheme (dark in light mode, white in dark mode) from a `StardewColors` role, not white always. Re-record every golden that changes (named in the PR; expect gifts, villager detail and the hubs).
- 10.2.3: the job body releases the pending count in its own `finally` (today `isIdle` is briefly false after a load); pass `applicationContext` to the job (`:177`); strengthen `StardewArtCacheTest`'s decode-sharing test (the flaky lines 119/125 and `StardewComponentsTest.kt:295`).

## Out of scope

- The check-and-insert race (ASV-342).

## Acceptance criteria

- [ ] `StardewArtTest`: in light mode `Gift_Icon` draws with the light-scheme tint, in dark mode white; a non-template image is not tinted.
- [ ] `StardewArtCacheTest`: `isIdle` is true right after `load` returns (fails on the old code); the job holds no Activity context (the job's context is the application's).
- [ ] Re-recorded goldens listed; validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/design/StardewArt.kt` (and `StardewColors.kt` if a role is added), tests, goldens. About 200 lines.
