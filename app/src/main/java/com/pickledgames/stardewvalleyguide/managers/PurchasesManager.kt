package com.pickledgames.stardewvalleyguide.managers

import android.app.Activity
import android.content.SharedPreferences
import android.util.Log
import android.widget.Toast
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.pickledgames.stardewvalleyguide.R
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.pro.BillingGateway
import com.pickledgames.stardewvalleyguide.pro.BillingGatewayFactory
import com.pickledgames.stardewvalleyguide.pro.ProPurchases
import com.pickledgames.stardewvalleyguide.pro.PurchaseEvent
import dagger.Lazy
import io.reactivex.subjects.BehaviorSubject
import io.reactivex.subjects.PublishSubject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.ContinuationInterceptor

/**
 * Owns the stored Pro flag and is its only writer. Pro is **only ever granted**: no query result, whether empty,
 * failed or offline, clears it (iOS `PurchaseManager.swift:138`, `034ccf35`); only the debug toggle does.
 * All state is touched on [scope]'s dispatcher, the main thread in the app; call it from there, except [refresh],
 * which moves there itself.
 */
class PurchasesManager(
        private val stardewApp: StardewApp,
        analyticsManager: Lazy<AnalyticsManager>,
        private val sharedPreferences: SharedPreferences,
        private val gateway: BillingGateway = BillingGatewayFactory.create(stardewApp),
        private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
        private val logEvent: (String) -> Unit = { analyticsManager.get().logEvent(it) }
) : ProPurchases, BillingGateway.Listener {

    var isPro: Boolean = getProState()
        private set(value) {
            field = value
            saveProState(value)
            isProSubject.onNext(value)
        }
    // Used to tell SplashActivity when to transition
    var initializedSubject: PublishSubject<Any> = PublishSubject.create()
    /** Silent until Google Play confirms the purchase (or the debug toggle is used). */
    var isProSubject: BehaviorSubject<Boolean> = BehaviorSubject.create()

    private val priceState = MutableStateFlow<String?>(null)
    override val price: StateFlow<String?> = priceState.asStateFlow()
    private val busyState = MutableStateFlow(false)
    override val busy: StateFlow<Boolean> = busyState.asStateFlow()
    private val eventFlow = MutableSharedFlow<PurchaseEvent>(extraBufferCapacity = 8)
    override val events: SharedFlow<PurchaseEvent> = eventFlow.asSharedFlow()

    private var purchasing = false
        set(value) {
            field = value
            busyState.value = value || restoring
        }
    private var restoring = false
        set(value) {
            field = value
            busyState.value = value || purchasing
        }
    /** From [buy] until Play has answered the request to open its sheet: the double-tap guard. */
    private var launching = false
    /**
     * A [buy] whose outcome is still to be told. [refresh] leaves it, so an error Play reports after the page's resume
     * is still shown. It never guards [buy], so it cannot leave Buy stuck.
     */
    private var awaitingResult = false
    /** Briefly after Play accepts the launch, until its sheet covers the Buy button. */
    private var openingSheet = false
    private var resolvingOwned = false
    private val acknowledging = mutableSetOf<String>()

    private enum class Ownership { OWNED, PENDING, NONE }

    init {
        gateway.setListener(this)
        scope.launch {
            if (!gateway.connect()) initializedSubject.onComplete()
        }
    }

    /** The old Purchases screen's button. */
    fun purchaseProVersion(activity: Activity) {
        if (gateway.isReady) buy(activity) else reconnectAndSayUnavailable()
    }

    /** The old Purchases screen's link. */
    fun restorePurchases() {
        if (gateway.isReady) restore() else reconnectAndSayUnavailable()
    }

    fun toggleProState() {
        isPro = !isPro
        gateway.onDebugToggle(isPro)
    }

    override fun buy(activity: Activity) {
        // Not guarded by an open sheet: Play can drop one without reporting it, and Buy must still work then.
        if (launching || openingSheet || restoring) return
        launching = true
        purchasing = true
        awaitingResult = true
        scope.launch {
            if (!gateway.connect()) {
                launching = false
                finishPurchase(PurchaseEvent.Failed(null))
                return@launch
            }
            logEvent("Purchase Clicked")
            val launched = gateway.launch(activity, NEW_PRO_SKU)
            launching = false
            if (launched.responseCode == BillingResponseCode.OK) {
                openingSheet = true
                delay(SHEET_OPEN_MS)
                openingSheet = false
            } else if (awaitingResult) {
                // Play may also have reported this error to onPurchasesUpdated already.
                onPurchaseError(launched.responseCode, launched.message)
            }
        }
    }

    override fun restore() {
        if (launching || restoring) return
        restoring = true
        scope.launch {
            if (!gateway.connect()) {
                restoring = false
                eventFlow.tryEmit(PurchaseEvent.RestoreFailed(null))
                return@launch
            }
            logEvent("Restore Clicked")
            val reply = gateway.queryPurchases()
            val ownership = apply(reply.purchases)
            restoring = false
            logEvent(if (ownership == Ownership.OWNED) "Restore Succeeded" else "Restore Failed")
            val event = when {
                ownership == Ownership.OWNED -> PurchaseEvent.Restored
                ownership == Ownership.PENDING -> PurchaseEvent.Pending
                reply.responseCode == BillingResponseCode.OK -> PurchaseEvent.NothingToRestore
                reply.responseCode == BillingResponseCode.USER_CANCELED -> null
                else -> PurchaseEvent.RestoreFailed(reply.message)
            }
            event?.let { eventFlow.tryEmit(it) }
        }
    }

    override suspend fun refresh(): Boolean = withContext(scope.coroutineContext[ContinuationInterceptor]!!) {
        // A screen asks this when it is shown, so no sheet is over it: forget one Play never reported.
        if (!launching) purchasing = false
        queryStore()
    }

    private suspend fun queryStore(): Boolean {
        if (!gateway.connect()) return false
        val reply = gateway.queryPurchases()
        apply(reply.purchases)
        val priceReply = gateway.queryPrice(NEW_PRO_SKU)
        if (priceReply.responseCode == BillingResponseCode.OK) priceState.value = priceReply.price
        return reply.responseCode == BillingResponseCode.OK
    }

    override fun onConnected() {
        scope.launch {
            queryStore()
            initializedSubject.onComplete()
        }
    }

    override fun onPurchasesUpdated(update: BillingGateway.PurchasesReply) {
        scope.launch {
            val ownership =
                if (update.responseCode == BillingResponseCode.OK) apply(update.purchases) else Ownership.NONE
            logEvent(if (ownership == Ownership.OWNED) "Purchase Succeeded" else "Purchase Canceled")
            when {
                ownership == Ownership.OWNED -> finishPurchase(PurchaseEvent.Purchased)
                ownership == Ownership.PENDING -> finishPurchase(PurchaseEvent.Pending)
                update.responseCode == BillingResponseCode.OK -> {
                    if (awaitingResult) finishPurchase(PurchaseEvent.Failed(update.message))
                }
                else -> if (awaitingResult) onPurchaseError(update.responseCode, update.message)
            }
        }
    }

    private suspend fun onPurchaseError(responseCode: Int, message: String?) {
        // Play can report one error twice (the launch result and an update); the query below takes a while.
        if (resolvingOwned) return
        when (responseCode) {
            BillingResponseCode.USER_CANCELED -> finishPurchase(PurchaseEvent.Cancelled)
            BillingResponseCode.ITEM_ALREADY_OWNED -> {
                resolvingOwned = true
                val ownership = apply(gateway.queryPurchases().purchases)
                resolvingOwned = false
                finishPurchase(
                    when (ownership) {
                        Ownership.OWNED -> PurchaseEvent.Purchased
                        Ownership.PENDING -> PurchaseEvent.Pending
                        Ownership.NONE -> PurchaseEvent.Failed(message)
                    }
                )
            }
            else -> finishPurchase(PurchaseEvent.Failed(message))
        }
    }

    private fun finishPurchase(event: PurchaseEvent) {
        purchasing = false
        awaitingResult = false
        eventFlow.tryEmit(event)
    }

    /** Grants for any completed purchase of either SKU and acknowledges it. Never takes Pro away. */
    private fun apply(purchases: List<BillingGateway.OwnedPurchase>): Ownership {
        val ours = purchases.filter { purchase -> purchase.products.any { it == PRO_SKU || it == NEW_PRO_SKU } }
        val completed = ours.filter { it.state == BillingGateway.State.PURCHASED }
        if (completed.isNotEmpty()) grant()
        completed.filterNot { it.acknowledged }.forEach { acknowledge(it.token) }
        return when {
            completed.isNotEmpty() -> Ownership.OWNED
            ours.any { it.state == BillingGateway.State.PENDING } -> Ownership.PENDING
            else -> Ownership.NONE
        }
    }

    private fun grant() {
        if (!isPro) {
            isPro = true
        } else if (isProSubject.value != true) {
            // Already saved: tell the old screens that Play confirmed it.
            isProSubject.onNext(true)
        }
    }

    /** Play refunds an unacknowledged purchase after 3 days; what fails here is tried again at the next query. */
    private fun acknowledge(token: String) {
        if (!acknowledging.add(token)) return
        scope.launch {
            try {
                for (attempt in 1..MAX_RETRY_ATTEMPT) {
                    val code = gateway.acknowledge(token)
                    if (code == BillingResponseCode.OK) return@launch
                    Log.w(TAG, "Failed to acknowledge (attempt $attempt), code $code")
                    if (attempt < MAX_RETRY_ATTEMPT) delay(RETRY_DELAY_MS shl (attempt - 1))
                }
            } finally {
                acknowledging.remove(token)
            }
        }
    }

    private fun reconnectAndSayUnavailable() {
        scope.launch { gateway.connect() }
        Toast.makeText(stardewApp, R.string.billing_not_enabled, Toast.LENGTH_LONG).show()
    }

    private fun getProState() =
        sharedPreferences.getBoolean(PREF_KEY_PRO, false)


    private fun saveProState(isProEnabled: Boolean) {
        sharedPreferences.edit().putBoolean(PREF_KEY_PRO, isProEnabled).apply()
    }

    companion object {
        const val TAG = "PurchasesManager"
        private const val PREF_KEY_PRO = "is_pro"
        /** The first Pro product, no longer sold; its buyers keep Pro. */
        const val PRO_SKU = "pro"
        const val NEW_PRO_SKU = "pro_update"
        private const val MAX_RETRY_ATTEMPT = 3
        private const val RETRY_DELAY_MS = 1_000L
        private const val SHEET_OPEN_MS = 1_000L
    }
}
