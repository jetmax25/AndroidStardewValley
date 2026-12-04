# ASV-451: Show the sign header on the old screens again

| Status | Layer | Depends on |
|--------|-------|------------|
| done | ui | ASV-450 (`.claude/sprint-config.json` `layers.ui` wording for old-View tickets) |

**Backlog:** `docs/sprints/BACKLOG.md` 11.1.5 (deleted from the backlog by the sprint-6a plan).
**Parity row:** — (old screens, D11: they ship until the S9 cut-over)

## Scope

- `views/SignTextView.kt` (about lines 19–20): `SignTextViewBinding.bind(LayoutInflater.from(context).inflate(R.layout.sign_text_view, this, false))` inflates the sign with `attachToRoot = false` and never adds it, so the header is empty on the 8 old layouts that use it: `fragment_crop`, `fragment_edit_farms`, `fragment_fish`, `fragment_museum_item`, `fragment_community_center_item`, `information_crop`, `information_fish`, `information_museum_item`. A pre-existing bug since `f366ee26` ("Update dependencies and kotlin", February 2024), before the parity effort.
- Attach the inflated view to the `RelativeLayout` (inflate with `attachToRoot = true`, or `addView` the root, keeping the binding), so the text, size, margin and padding set in `setup(attrs)` show.

## Out of scope

- Any other old-screen change; the new shell (D11: the old screens are fixed, not extended).

**Files:** `…/views/SignTextView.kt`, a new old-screen test `test/…/views/SignTextViewTest.kt` (Robolectric; the ASV-341 test `test/…/activities/OldScreensBelowActionBarTest.kt` is the pattern). About 60 lines.

## Acceptance criteria

- [x] `SignTextViewTest.theSignShowsItsText`: a `SignTextView` built from attributes (or one of the 8 layouts inflated) has one child and its text view shows the `text` attribute and is laid out with a non-zero size; it fails on the old code (no child) (recorded).
- [x] `OldScreensBelowActionBarTest` green and unchanged.
- [x] Validate command green (locally: the two tests and `lintDebug`; the full command on CI, see the PR checks).

## Decisions taken by agents

| Decision | Why |
|---|---|
| (Plan) The check is a Robolectric test of the view, no Roborazzi shot. | An old View screen cannot meet the Compose `ui` layer check; ASV-450 rewords it (BACKLOG 11.10.4). |
| (Implementer) The test inflates `information_fish` (one of the 8 layouts) instead of building a `SignTextView` from a hand-made attribute set. | `Robolectric.buildAttributeSet()` needs the compile-time `android-all` jar for SDK 36, which the offline Robolectric setup (ASV-109) does not ship; it threw `IllegalArgumentException: Path is not a file`. The criterion allows either. |
| (Implementer) The fix uses the generated `SignTextViewBinding.inflate(inflater, this, true)`. | It inflates unattached and then `addView`s the sign root, so `signHeaderContainer` stays the sign's own `RelativeLayout` (`bind(this)` after an attached inflate would make it the `SignTextView` itself). |

## Close-out

- **Fix:** `views/SignTextView.kt` builds its binding with `SignTextViewBinding.inflate(LayoutInflater.from(context), this, true)`, so the sign is added as the view's one child and the text, size, margin and padding from `setup(attrs)` show.
- **Red on the old code:** `SignTextViewTest.theSignShowsItsText` failed with `AssertionError: the sign view holds the inflated sign as its one child expected:<1> but was:<0>`.
- **Green:** `SignTextViewTest` (1/1) and `OldScreensBelowActionBarTest` (3/3, unchanged) pass; `lintDebug` green (4 GB heap).
- No other old-screen file touched (D11).
