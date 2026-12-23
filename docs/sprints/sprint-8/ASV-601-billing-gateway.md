# ASV-601: Put billing behind a seam, count both SKUs, and never take Pro away

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ads-iap | ASV-600 (`pro/ProEntitlement.kt`: the flag this writes) |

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

- [ ] `PurchaseEntitlementTest` ports the iOS cases: verified grant; a revoked purchase does not grant; unverified, unknown product, pending and cancelled do not grant; restore outcomes (owned → Restored, none or unknown product → NothingToRestore, error → RestoreFailed, cancel is not a failure, owned wins over error); `aFlagWrittenByThePreProBuildReadsAsProWithNoMigration`; grant once; approval of a pending purchase grants through the update listener; buy and restore flip a live `ProEntitlement`; the price is the store's string or nothing. Trial cases (`testAnActiveTrialAloneIsAdFreeButNotPro`) are not applicable (no trial is ported, see ASV-606). Each omitted case is listed with its reason in Close-out.
- [ ] `PurchasesManagerTest`: `bothSkusCountAsPro`, `noQueryResultEverClearsPro` (OK and empty, failed, offline, another account), `aPendingPurchaseNeverGrants`, `anUnacknowledgedPurchaseGrantsAndIsAcknowledgedAgain`. Fails if a paying user loses Pro.
- [ ] `./gradlew compileReleaseKotlin` passes and `grep -r FakeBillingGateway app/src/main app/src/release` finds nothing.
- [ ] Validate command green (`.claude/sprint-config.json`).

## Decisions taken by agents

| Decision | Why |
|---|---|
| Pro is never revoked, so a refunded buyer keeps it. | D1 and D7: iOS only grants. Taking Pro from a paying player because Play answered for another account or from a stale cache is the worse error. BACKLOG 17.3 closes as "matches iOS". |
| Refactor the one manager instead of adding a second billing client. | Two writers of `is_pro` would disagree. |

## Close-out

(Implementer fills: commands run with their result lines, tests added, screenshots, anything left.)
