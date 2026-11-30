# ASV-108: Keep the backdrop visible while it re-blurs

| Status | Layer | Depends on |
|--------|-------|------------|
| in-review | ui | ASV-128 |

**Parity row:** `docs/parity/MATRIX.md` → Compose + design system (follow-up from the PR #64 review, comment 7266915415)

## Scope

`ui/design/StardewBackground.kt` only (plus its test):
- Keep showing the last blurred image while a new size or appearance is being blurred, instead of falling back to plain `surfaceScreen`; during an animated resize (keyboard, pane divider) do not start a new blur every frame — debounce to the settled size and cancel superseded work for real (check `isActive` inside the blur loop).
- Coalesce identical concurrent requests (two screens asking for the same size/appearance compute it once).
- Trim the blur cache on `onTrimMemory` / low memory (register a `ComponentCallbacks2` from the cache, not from `StardewApp`).
- `prewarm(context, sizePx, dark)` API so `ShellActivity` can start the blur early (ASV-131/134 call it; this ticket only adds and tests it).
- KDoc: where to apply it (behind the whole screen including under the system bars; never after `verticalScroll`).

## Out of scope

- `ComponentCatalog.kt`, `ComponentScreenshotTest.kt`, `ANDROID.md` (S3 tickets hold them); goldens must stay byte-identical.

## Acceptance criteria

- [x] Test: changing size keeps drawing the previous blurred image until the new one is ready (pixel check), then swaps.
- [x] Test: 20 rapid size changes start at most 2 blur computations; two concurrent identical requests compute once.
- [x] Test: a trim-memory callback empties the cache.
- [x] Existing `component_backdrop_*` goldens unchanged; validate command green; CI green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| Resize settle delay is 150 ms (`StardewBackdropBlur.RESIZE_SETTLE_MS`), and it applies only when a blur in the same appearance is already on screen. The first blur and an appearance switch start at once. | An IME or divider animation sends a new size every frame (16 ms), so 150 ms coalesces it into one blur at the end. A theme switch is a single change, so a delay would only add lag. |
| Every `onTrimMemory` level clears the blur cache, and so does `onLowMemory`. | The cache holds at most 4 × 688 KB. A backdrop already on screen keeps its own reference (the composition's state), so clearing never makes the screen fall back to the plain colour. It only costs a recompute after the next resize. |
| A shared composite counts its waiters and is cancelled only when the last one leaves. The blur calls `Job.ensureActive()` once per line of each box pass and once before the tint pass. | Coalescing and real cancellation together: one screen that goes away cannot cancel a composite another screen still waits for. |
| Test hooks are `internal`: `StardewBackdropBlur.computations` (a started-composite counter, reset by `clear()`) and `computeGate` (a suspend hook at the start of a composite, null in the app). | The pixel test needs a blur held "not ready". The counter is the only way to count the computations that were started. |
| `prewarm(context, sizePx: IntSize, dark)` returns its `Job` and uses the display density from `context.resources`. | The `Job` lets the test join it. The window metrics come in pixels, as the ticket says. |
| The KDoc names "the Compose shell's activity" rather than `ShellActivity`. | `ShellHubsTest.releaseBuild_cannotReachShellActivity` fails if any file in `src/main` names that class (D11). |

## Close-out

- `ui/design/StardewBackground.kt`: `rememberBackdropArt` keeps the last finished backdrop (keyed by art id only) and returns it until the blur for the new key is ready. It waits `RESIZE_SETTLE_MS` before a same-appearance re-blur, and cancels the superseded effect. `StardewBackdropBlur` now coalesces in-flight work per key with waiter counting, runs in its own `SupervisorJob` scope on `Dispatchers.Default`, and lets the box blur stop on cancellation. It also adds `clear()`, `watchMemory(context)` (a `ComponentCallbacks2` on the application, registered once per application from the cache) and `prewarm(context, sizePx, dark)`. KDoc says where to apply the backdrop: on the full-screen root, before insets padding, never after `verticalScroll`. The blur maths did not change.
- Tests (`StardewBackgroundTest`, 11/11):
  - `resize_keepsThePreviousBlurUntilTheNewOneIsReady_thenSwaps` holds the second blur at a gate after a 200→260 dp resize. Fewer than 50 % of the captured pixels are `surfaceScreen` while it waits. After release the pixels change and are still the backdrop. The pre-ticket code drew only `surfaceScreen` in that window.
  - `rapidResizes_startAtMostTwoBlurs`: 20 resizes 32 ms apart start 1 blur. With the settle delay set to 0 the same test reports "20 resizes started 20 blurs".
  - `identicalConcurrentRequests_computeOnce`
  - `trimMemory_emptiesTheCache` uses `Application.onTrimMemory(TRIM_MEMORY_UI_HIDDEN)`.
  - `prewarm_cachesTheBlurForTheWindow`
  - `blur_stopsWhenItsJobIsCancelled`
- Goldens: `component_backdrop_light.png` md5 `7d74d5e1…` and `component_backdrop_dark.png` md5 `d93fc01e…` are unchanged, and `verifyRoborazziDebug` passes.
- Validate command: exit 0. `BUILD SUCCESSFUL in 1m 55s`, "guidedata check ok: 79 files match MANIFEST.json", "v4 id map and seed databases up to date".
- Not wired in this ticket: the call to `prewarm` from the shell activity belongs to ASV-131/134.
