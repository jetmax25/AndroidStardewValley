package com.pickledgames.stardewvalleyguide.pro

import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr
import android.app.Activity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The Pro page's words (iOS `PurchasesFeature`'s catalog, `034ccf35`), with Google Play for the App Store and iTunes. */
object ProStrings {
    val TITLE: String get() = tr("Pro")
    val TITLE_ART: String get() = tr("Lifetime Pro Pass")
    val PRO_TITLE: String get() = tr("Stardew Guide Pro")
    val YOU_HAVE_PRO: String get() = tr("You have Pro")
    val PURCHASE: String get() = tr("Purchase")
    val RESTORE: String get() = tr("Restore")
    val GRANDFATHERING: String get() = tr("Already bought Ad-Free? You already have Pro — tap Restore.")
    val FREE_FOOTNOTE: String get() = tr("Free for everyone: Today dashboard, friendship tracker, notes & to-dos, save import and the assistant.")
    val OK: String get() = tr("OK")

    /** The price's TalkBack name. */
    fun price(price: String): String = tr("Price %@", price)
}

/** One of the page's alerts, each with "OK". [title] and [message] are English: draw them with `tr`. */
enum class ProAlert(val title: String, val message: String) {
    Purchased(L("Thank You"), L("You have Pro. Thanks for supporting the guide.")),
    Pending(L("Purchase Pending"), L("Pro turns on as soon as the purchase is approved.")),
    Restored(L("Purchases Restored"), L("Your previous purchase has been restored.")),
    RestoreFailed(L("Restore Failed"), L("Could not reach Google Play. Please try again.")),
    PurchaseFailed(L("Error With Purchase"), L("Check your Google Play account and try again.")),
    NothingToRestore(L("No Purchases To Restore"), L("It appears you have no previous purchases.")),
}

/**
 * The Pro page's state (ASV-602; iOS `PurchasesFeatureViewModel`): what [purchases] says of the price, of a purchase or
 * restore in flight and of its outcome, and [isPro], the entitlement. It listens for outcomes from the moment it is
 * built, in [scope], so one that arrives while the page is not drawn is shown when it is.
 *
 * The message an outcome carries is Play's debug text, written for developers: it is never shown.
 */
class ProModel(
    private val purchases: ProPurchases,
    val isPro: StateFlow<Boolean>,
    private val scope: CoroutineScope,
) {
    val price: StateFlow<String?> = purchases.price
    val busy: StateFlow<Boolean> = purchases.busy

    private val alertState = MutableStateFlow<ProAlert?>(null)
    val alert: StateFlow<ProAlert?> = alertState.asStateFlow()

    init {
        // Undispatched: subscribed before this returns, as the events are not replayed.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            purchases.events.collect { event -> alertFor(event)?.let { alertState.value = it } }
        }
    }

    fun buy(activity: Activity) = purchases.buy(activity)

    fun restore() = purchases.restore()

    /** Asks Play again: the page calls this each time it is shown or resumed. */
    fun refresh() {
        scope.launch { purchases.refresh() }
    }

    fun dismissAlert() {
        alertState.value = null
    }

    /** Null for a cancel, which says nothing. */
    private fun alertFor(event: PurchaseEvent): ProAlert? = when (event) {
        PurchaseEvent.Purchased -> ProAlert.Purchased
        PurchaseEvent.Pending -> ProAlert.Pending
        PurchaseEvent.Cancelled -> null
        is PurchaseEvent.Failed -> ProAlert.PurchaseFailed
        PurchaseEvent.Restored -> ProAlert.Restored
        PurchaseEvent.NothingToRestore -> ProAlert.NothingToRestore
        is PurchaseEvent.RestoreFailed -> ProAlert.RestoreFailed
    }
}
