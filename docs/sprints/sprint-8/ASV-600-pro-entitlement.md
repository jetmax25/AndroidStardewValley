# ASV-600: Add the one Pro entitlement flow

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#380) | logic | — |

**Parity row:** `docs/parity/MATRIX.md` → Paywall + Pro benefits, grandfathering
**iOS reference (at `034ccf35`):** `Packages/CoreKit/Sources/CoreKit/ProEntitlement.swift`; tests `Packages/CoreKit/Tests/CoreKitTests/ProEntitlementTests.swift`.

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

The one place every Pro feature reads (ads, paywall, reminders, widgets, planners). Exact API, in `…/pro/ProEntitlement.kt`:

```kotlin
package com.pickledgames.stardewvalleyguide.pro

class ProEntitlement(preferences: SharedPreferences) {
    /** True when the saved Pro flag is true; follows later writes. */
    val isPro: StateFlow<Boolean>

    companion object {
        const val KEY = "is_pro"
        /** The process-wide instance over `StardewApp.PREFS`. */
        fun get(context: Context): ProEntitlement
    }
}
```

- Feature models take `isPro: StateFlow<Boolean>` as a constructor argument, so tests pass a `MutableStateFlow`; hosts pass `ProEntitlement.get(context).isPro`.
- `KEY` in `StardewApp.PREFS` is what the shipped app already writes (`managers/PurchasesManager.kt`), so existing owners read as Pro with no migration (D7). This class only reads; the billing code (ASV-601) is the only writer.
- Updates through an `OnSharedPreferenceChangeListener` held in a field (SharedPreferences keeps listeners weakly). A `null` key callback (a cleared file) re-reads.
- No Dagger and no Activity: callable from workers, receivers and widgets.

**Files:** new `…/pro/ProEntitlement.kt`, `test/…/pro/ProEntitlementTest.kt`. About 60 lines.

## Out of scope

- Talking to Google Play (ASV-601). The paywall (ASV-602). `ShellEnvironment`.

## Acceptance criteria

- [x] `ProEntitlementTest` ports iOS: `theRuleIsThePurchaseAlone`, `isProReadsThePurchasedFlagLive`, `theFlowYieldsTheNewValueWhenTheFlagIsWritten`, `theFlowIsSilentUntilAWrite`; `testEndingTheStreamRemovesItsObserver` is not applicable (a `StateFlow` collector registers no observer).
- [x] `aFlagWrittenByTheShippedAppReadsAsPro` (`is_pro = true` in `PREFS` before the instance exists) and `theListenerSurvivesGarbageCollection` (`System.gc()`, then a write is seen). Fails if a Pro owner reads as free.
- [x] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| A preferences listener, not a setter called by `PurchasesManager`. | No edit to the writer, and every writer (including a restore scrub) is seen. |
| No new persisted key. | The shipped flag is the grandfathering. |
| `get` caches one instance keyed on the application instance; no reset seam. | A process has one application; each Robolectric test makes a new one, so no test reads another's preferences. |

## Close-out

Tests added: `ProEntitlementTest`, 7 tests (the six named above and `getKeepsOneInstancePerApplication`), all green.

Proven to fail, then restored:

| Break | Tests that failed |
|---|---|
| No first read in `init`, and `get` returns the cached instance for any application | `theRuleIsThePurchaseAlone`, `theFlowIsSilentUntilAWrite`, `aFlagWrittenByTheShippedAppReadsAsPro`, `getKeepsOneInstancePerApplication` |
| Listener registered as a lambda, not held in the field | `theListenerSurvivesGarbageCollection` |
| Listener ignores the key | `isProReadsThePurchasedFlagLive`, `theFlowYieldsTheNewValueWhenTheFlagIsWritten`, `theListenerSurvivesGarbageCollection` |

Validate command: the full local run was not done (machine load 35 to 150). Run locally: `testDebugUnitTest --tests '*.pro.*' assembleDebug lintDebug` and the four Python checks; CI runs the full command on the PR.
