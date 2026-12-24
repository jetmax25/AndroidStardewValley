# ASV-601: Put billing behind a seam, count both SKUs, and never take Pro away

| Status | Layer | Depends on |
|--------|-------|------------|
| done (#386) | ads-iap | ASV-600 (`pro/ProEntitlement.kt`: the flag this writes) |

**Parity row:** `docs/parity/MATRIX.md` → Paywall + Pro benefits, grandfathering
**iOS reference (at `034ccf35`):** `StardewValleyGuide/StardewValleyGuide/PurchaseManager.swift`; tests `StardewValleyGuide/StardewValleyGuideTests/PurchaseEntitlementTests.swift`.

Paths: `…/` = `app/src/main/java/com/pickledgames/stardewvalleyguide/`; `test/…/` = `app/src/test/java/com/pickledgames/stardewvalleyguide/`.

## Scope

Refactor `…/managers/PurchasesManager.kt` (the old screens keep using it: keep `isPro`, `isProSubject`, `initializedSubject`, `purchaseProVersion(activity)`, `restorePurchases()`, `toggleProState()`, the analytics events and the `billing_not_enabled` toast).

- `…/pro/BillingGateway.kt`: the only surface that touches Play (connect, query owned one-time purchases with response code, query product details, launch the flow, acknowledge, purchase updates). `…/pro/PlayBillingGateway.kt` implements it with billing 9.1.0 (`enablePendingPurchases` for one-time products, reconnect up to 3, as now).
- Fake product for debug builds: `app/src/debug/java/…/pro/BillingGatewayFactory.kt` returns `FakeBillingGateway` (price "$0.00 (test)", buy succeeds at once, owned purchases kept in a debug-only preference); `app/src/release/java/…/pro/BillingGatewayFactory.kt` returns the Play one. This replaces the dead `android.test.purchased` SKU. Tests inject their own fake.
- `…/pro/ProPurchases.kt`, implemented by `PurchasesManager`:
  `val price: StateFlow<String?>`; `val busy: StateFlow<Boolean>` (a purchase or restore in flight); `val events: SharedFlow<PurchaseEvent>` (`Purchased`, `Pending`, `Cancelled`, `Failed(message)`, `Restored`, `NothingToRestore`, `RestoreFailed(message)`); `fun buy(activity)`, `fun restore()`, `suspend fun refresh(): Boolean` (false when Play could not be asked).
- Expose `purchasesManager()` on `…/dagger/AppComponent.kt`.

Rules:
1. Owned = a `PURCHASED` purchase of `pro` **or** `pro_update`. Buying offers `pro_update` only (as now).
2. Price = Play's `formattedPrice` for `pro_update`; unknown → null. Never a literal in release code.
3. **Only ever grants, never revokes**, as iOS (`PurchaseManager.swift:138`): no query result, whether empty, failed or offline, sets `is_pro` false. The only code that clears it is the debug toggle (`toggleProState()`), and the fake gateway follows the toggle.
4. `PENDING` never grants and emits `Pending`; it is never acknowledged. When it later becomes `PURCHASED` (update or query) it grants.
5. A `PURCHASED` unacknowledged purchase grants at once and is acknowledged with retries; a failed acknowledge is retried at every later query (Play refunds after 3 days otherwise). It never counts as "none".
6. User cancel emits `Cancelled` only. `ITEM_ALREADY_OWNED` queries and grants. Restore: owned wins over errors.

**Files:** edited `…/managers/PurchasesManager.kt`, `…/dagger/AppComponent.kt`, `…/dagger/AppModule.kt` (provider arguments only); new `…/pro/{BillingGateway,PlayBillingGateway,ProPurchases}.kt`, `app/src/{debug,release}/java/com/pickledgames/stardewvalleyguide/pro/BillingGatewayFactory.kt`, `app/src/debug/java/…/pro/FakeBillingGateway.kt`, `test/…/pro/{PurchasesManagerTest,PurchaseEntitlementTest}.kt`. `test/…/managers/AdsManagerProTest.kt` stays green unchanged (give the new constructor argument a default). About 500 lines.

## Out of scope

- The paywall screen (ASV-602). Ads (ASV-605, 606, 608). Changing the price or SKUs (D7). A server check of receipts.

## Acceptance criteria

- [x] `PurchaseEntitlementTest` ports the iOS cases: verified grant; a revoked purchase does not grant; unverified, unknown product, pending and cancelled do not grant; restore outcomes (owned → Restored, none or unknown product → NothingToRestore, error → RestoreFailed, cancel is not a failure, owned wins over error); `aFlagWrittenByThePreProBuildReadsAsProWithNoMigration`; grant once; approval of a pending purchase grants through the update listener; buy and restore flip a live `ProEntitlement`; the price is the store's string or nothing. Trial cases (`testAnActiveTrialAloneIsAdFreeButNotPro`) are not applicable (no trial is ported, see ASV-606). Each omitted case is listed with its reason in Close-out.
- [x] `PurchasesManagerTest`: `bothSkusCountAsPro`, `noQueryResultEverClearsPro` (OK and empty, failed, offline, another account), `aPendingPurchaseNeverGrants`, `anUnacknowledgedPurchaseGrantsAndIsAcknowledgedAgain`. Fails if a paying user loses Pro.
- [x] `./gradlew compileReleaseKotlin` passes and `grep -r FakeBillingGateway app/src/main app/src/release` finds nothing.
- [x] Validate command green (`.claude/sprint-config.json`): CI run 51397990086 passed on `6b031339`, the head merged as #386 (ticked at the sprint close).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Pro is never revoked, so a refunded buyer keeps it. | D1 and D7: iOS only grants. Taking Pro from a paying player because Play answered for another account or from a stale cache is the worse error. BACKLOG 17.3 closes as "matches iOS". |
| Refactor the one manager instead of adding a second billing client. | Two writers of `is_pro` would disagree. |
| A background query (launch, `refresh()`) never emits `Pending`; `buy`, `restore` and purchase updates do. | The Pro page calls `refresh()` when shown; an alert on every visit would be noise (iOS's launch check posts nothing). |
| Buy is guarded only until Play answers the launch request (not while the sheet is open), and `refresh()` clears a sheet Play never reported. | A dropped sheet must not leave Buy dead until the process dies; the old screen's button could always be tapped again. |
| A failed acknowledgement is tried 3 times (1 s, 2 s apart) on any non-OK code, then again at the next query. | A repeat is harmless; an unacknowledged purchase is refunded after 3 days. |
| A price query that fails keeps the last price Play gave; an OK query with no product clears it. | The string is still Play's own. |
| File added to scope: `pro/ProEntitlement.kt` (`read()` is `@Synchronized`), with its test in `test/…/pro/ProEntitlementTest.kt`. | Carry from the ASV-600 review: a grant during the first read could be overwritten by the stale value. |
| Play's connection waiting is `pro/PlayConnection.kt` (new, with `test/…/pro/PlayConnectionTest.kt`), confined to the main thread and bounded at 10 s. | Billing 9 reports setup on a library pool thread, so unconfined waiters could be lost; a setup Play never reports must end in "unavailable", not a stuck button. |
| Only `onBillingSetupFinished` and `onBillingServiceDisconnected` are moved to the main thread. Query, price, acknowledge and purchase-update callbacks are left where Play calls them. | They keep no gateway state: a continuation resumes on its caller's dispatcher and the listener launches on the manager's. |
| After Play accepts a launch, a second `buy` is ignored for 1 s. | It covers the gap before the sheet hides the button; the limit is bounded, so it cannot leave Buy dead. A refused launch can be retried at once. |
| For ASV-602: `busy` after a sheet Play never reports recovers only at `refresh()`, so the page calls it on resume. | Nothing else says the sheet is gone. |
| For ASV-602: `Failed.message` and `RestoreFailed.message` are Play's debug text and are never shown to players. | It is written for developers. |
| File removed outside the list: `managers/BillingResponse.kt`. | Its only user was the old acknowledge loop. |

## Close-out

Commands (JDK 21, SSD SDK, `--no-daemon`):

- `testDebugUnitTest --tests '*.pro.*' --tests '*AdsManagerProTest' compileReleaseKotlin assembleDebug lintDebug` → `BUILD SUCCESSFUL in 9m 30s`.
- `grep -r FakeBillingGateway app/src/main app/src/release` → no match (exit 1).
- The four Python checks: see the PR.
- The full validate command was not run locally (the Mac is loaded); CI runs it, so that box stays unticked.

Tests added: `PurchasesManagerTest` (22), `PurchaseEntitlementTest` (13), `PlayConnectionTest` (5), one in `ProEntitlementTest`. `AdsManagerProTest` is unchanged and passes.

Each new test was seen to fail with the code broken on purpose, then restored:

- Round 1: only `pro_update` counted; `PENDING` counted as bought; only an acknowledged purchase granted and an empty result cleared Pro; `@Synchronized` removed. 13 failures.
- Round 2: price set on any reply; grant written every time; no in-flight guard on acknowledge; restore outcomes reordered; updates applied only when not OK; cancel reported as failure; Buy guarded by `busy`; wrong SKU offered; launch errors dropped; old-screen Buy not checking the connection; unspecified state counted as bought. 19 failures.
- Review round 1 (same commands, `BUILD SUCCESSFUL in 14m 14s`): connection state unconfined, no timeout, no ready check, no single-start guard, five reconnects; `refresh()` off the manager's dispatcher; a 1 ms tap guard applied to refused launches too; sheet and already-owned purchases treated as acknowledged; old-screen restore inverted. 13 failures, covering every test added in this round.

iOS cases not ported: unverified purchase (Play returns no verification result, and a server check is out of scope); `isUserCancellation` (Play has one cancel code, covered by the cancel tests); the Ad-Free/Pro rule agreement (Android has one rule); both trial cases (no trial, ASV-606); the AppShell entitlement wiring (ASV-600's tests); the paywall page flip (ASV-602). StoreKit session cases map to the scripted-gateway tests.

Not covered by a test: `PlayBillingGateway`'s calls into the library (they need Google Play). It is checked on the signed test-track build (sprint README, owner steps).
