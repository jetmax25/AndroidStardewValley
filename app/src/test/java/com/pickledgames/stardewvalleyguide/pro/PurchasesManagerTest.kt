package com.pickledgames.stardewvalleyguide.pro

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ads.AdSdk
import com.pickledgames.stardewvalleyguide.ads.NoAdSdk
import com.pickledgames.stardewvalleyguide.managers.PurchasesManager
import com.pickledgames.stardewvalleyguide.review.NoReviewRequester
import com.pickledgames.stardewvalleyguide.review.ReviewRequester
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import java.util.concurrent.Executors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

/** A scripted Play. Nothing here reaches Google. */
class ScriptedGateway : BillingGateway {
    var connects = true
    var owned = BillingGateway.PurchasesReply(BillingResponseCode.OK)
    var priceReply = BillingGateway.PriceReply(BillingResponseCode.OK, "4,99 €")
    var launchReply = BillingGateway.Reply(BillingResponseCode.OK)
    var acknowledgeCode = BillingResponseCode.OK
    var queryGate: CompletableDeferred<Unit>? = null
    var launchGate: CompletableDeferred<Unit>? = null
    val queryThreads = mutableListOf<String>()
    val launched = mutableListOf<String>()
    val acknowledged = mutableListOf<String>()
    private lateinit var listener: BillingGateway.Listener

    override var isReady = false

    override fun setListener(listener: BillingGateway.Listener) {
        this.listener = listener
    }

    override suspend fun connect(): Boolean {
        if (!connects) return false
        if (!isReady) {
            isReady = true
            listener.onConnected()
        }
        return true
    }

    override suspend fun queryPurchases(): BillingGateway.PurchasesReply {
        queryGate?.await()
        queryThreads += Thread.currentThread().name
        return owned
    }

    override suspend fun queryPrice(productId: String) = priceReply

    override suspend fun launch(activity: Activity, productId: String): BillingGateway.Reply {
        launched += productId
        launchGate?.await()
        return launchReply
    }

    override suspend fun acknowledge(token: String): Int {
        acknowledged += token
        return acknowledgeCode
    }

    fun update(code: Int, vararg purchases: BillingGateway.OwnedPurchase, message: String? = null) =
        listener.onPurchasesUpdated(BillingGateway.PurchasesReply(code, purchases.toList(), message))
}

fun purchase(
    product: String = "pro_update",
    state: BillingGateway.State = BillingGateway.State.PURCHASED,
    acknowledged: Boolean = true,
) = BillingGateway.OwnedPurchase(listOf(product), state, "token-$product", acknowledged)

fun owned(vararg purchases: BillingGateway.OwnedPurchase) =
    BillingGateway.PurchasesReply(BillingResponseCode.OK, purchases.toList())

/** A manager over [ScriptedGateway] and a private preference file, on the test's scheduler. */
@OptIn(ExperimentalCoroutinesApi::class)
class ManagerHarness(private val test: TestScope, val gateway: ScriptedGateway = ScriptedGateway()) {
    private val app: Application = ApplicationProvider.getApplicationContext()
    val preferences: SharedPreferences = app.getSharedPreferences("purchases_test", Context.MODE_PRIVATE)
    val logged = mutableListOf<String>()
    val events = mutableListOf<PurchaseEvent>()
    val activity: Activity = Robolectric.buildActivity(Activity::class.java).get()

    fun manager(): PurchasesManager {
        val scope = CoroutineScope(test.backgroundScope.coroutineContext + UnconfinedTestDispatcher(test.testScheduler))
        val manager = PurchasesManager(
            app as StardewApp,
            { error("No analytics here") },
            preferences,
            gateway,
            scope,
            { logged += it },
        )
        scope.launch { manager.events.collect { events += it } }
        return manager
    }
}

/** ASV-601: real money depends on these. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = PurchasesManagerTest.NoAdsSdkApp::class, sdk = [35])
class PurchasesManagerTest {

    private val preferences: SharedPreferences = ApplicationProvider.getApplicationContext<Application>()
        .getSharedPreferences("purchases_test", Context.MODE_PRIVATE)

    @Before
    fun setUp() {
        preferences.edit().clear().commit()
    }

    @Test
    fun bothSkusCountAsPro() = runTest {
        for (sku in listOf("pro", "pro_update")) {
            preferences.edit().clear().commit()
            val harness = ManagerHarness(this)
            harness.gateway.owned = owned(purchase(sku))
            val manager = harness.manager()
            assertTrue(sku, manager.isPro)
            assertTrue(sku, preferences.getBoolean("is_pro", false))
        }
    }

    @Test
    fun noQueryResultEverClearsPro() = runTest {
        val replies = mapOf(
            "OK and empty" to owned(),
            "failed" to BillingGateway.PurchasesReply(BillingResponseCode.ERROR),
            "offline" to BillingGateway.PurchasesReply(BillingResponseCode.SERVICE_UNAVAILABLE),
            // Play answers for whichever account is signed in: here, one that owns something else.
            "another account" to owned(purchase("something_else")),
            "pending only" to owned(purchase(state = BillingGateway.State.PENDING)),
            "unspecified state" to owned(purchase(state = BillingGateway.State.OTHER)),
        )
        for ((name, reply) in replies) {
            preferences.edit().putBoolean("is_pro", true).commit()
            val harness = ManagerHarness(this)
            harness.gateway.owned = reply
            val manager = harness.manager()
            manager.refresh()
            manager.restore()
            harness.gateway.update(reply.responseCode)
            manager.buy(harness.activity)
            harness.gateway.update(BillingResponseCode.ERROR)
            assertTrue(name, manager.isPro)
            assertTrue(name, preferences.getBoolean("is_pro", false))
        }
    }

    @Test
    fun aPlayThatCannotBeAskedNeverClearsPro() = runTest {
        preferences.edit().putBoolean("is_pro", true).commit()
        val harness = ManagerHarness(this)
        harness.gateway.connects = false
        val manager = harness.manager()
        assertFalse(manager.refresh())
        manager.restore()
        assertEquals(listOf<PurchaseEvent>(PurchaseEvent.RestoreFailed(null)), harness.events)
        assertFalse(manager.busy.value)
        assertTrue(manager.isPro)
    }

    @Test
    fun aPendingPurchaseNeverGrants() = runTest {
        val harness = ManagerHarness(this)
        val pending = purchase(state = BillingGateway.State.PENDING, acknowledged = false)
        harness.gateway.owned = owned(pending)
        val manager = harness.manager()
        manager.refresh()
        assertTrue("a background query says nothing", harness.events.isEmpty())
        manager.buy(harness.activity)
        harness.gateway.update(BillingResponseCode.OK, pending)
        manager.restore()
        assertFalse(manager.isPro)
        assertFalse(manager.busy.value)
        assertEquals(listOf(PurchaseEvent.Pending, PurchaseEvent.Pending), harness.events)
        assertTrue(harness.gateway.acknowledged.isEmpty())
    }

    @Test
    fun aPendingPurchaseThatCompletesIsGrantedByALaterQuery() = runTest {
        val harness = ManagerHarness(this)
        harness.gateway.owned = owned(purchase(state = BillingGateway.State.PENDING))
        val manager = harness.manager()
        assertFalse(manager.isPro)
        harness.gateway.owned = owned(purchase())
        assertTrue(manager.refresh())
        assertTrue(manager.isPro)
    }

    @Test
    fun anUnacknowledgedPurchaseGrantsAndIsAcknowledgedAgain() = runTest {
        val harness = ManagerHarness(this)
        harness.gateway.owned = owned(purchase(acknowledged = false))
        harness.gateway.acknowledgeCode = BillingResponseCode.SERVICE_UNAVAILABLE
        val manager = harness.manager()
        assertTrue("granted before Play accepts the acknowledgement", manager.isPro)
        advanceTimeBy(10_000)
        assertEquals(3, harness.gateway.acknowledged.size)
        assertTrue(manager.isPro)

        harness.gateway.acknowledgeCode = BillingResponseCode.OK
        manager.refresh()
        assertEquals(List(4) { "token-pro_update" }, harness.gateway.acknowledged)
    }

    @Test
    fun aQueryDuringAnAcknowledgementStartsNoSecondOne() = runTest {
        val harness = ManagerHarness(this)
        harness.gateway.owned = owned(purchase(acknowledged = false))
        harness.gateway.acknowledgeCode = BillingResponseCode.ERROR
        val manager = harness.manager()
        manager.refresh()
        assertEquals(1, harness.gateway.acknowledged.size)
    }

    @Test
    fun buyOffersProUpdateOnlyAndStaysBusyUntilPlayAnswers() = runTest {
        val harness = ManagerHarness(this)
        val manager = harness.manager()
        harness.gateway.launchGate = CompletableDeferred()
        manager.buy(harness.activity)
        manager.buy(harness.activity)
        manager.restore()
        assertEquals("a double tap opens one sheet", listOf("pro_update"), harness.gateway.launched)
        harness.gateway.launchGate!!.complete(Unit)
        assertTrue(manager.busy.value)
        harness.gateway.update(BillingResponseCode.OK, purchase())
        assertFalse(manager.busy.value)
        assertEquals(listOf<PurchaseEvent>(PurchaseEvent.Purchased), harness.events)
        assertEquals(listOf("Purchase Clicked", "Purchase Succeeded"), harness.logged)
    }

    @Test
    fun aSheetPlayNeverReportsDoesNotLockPurchaseForGood() = runTest {
        val harness = ManagerHarness(this)
        val manager = harness.manager()
        manager.buy(harness.activity)
        advanceTimeBy(1_001)
        manager.buy(harness.activity)
        assertEquals(2, harness.gateway.launched.size)
        manager.refresh()
        assertFalse(manager.busy.value)
    }

    @Test
    fun aSecondTapBeforeTheSheetCoversTheScreenOpensNoSecondSheet() = runTest {
        val harness = ManagerHarness(this)
        val manager = harness.manager()
        manager.buy(harness.activity)
        advanceTimeBy(999)
        manager.buy(harness.activity)
        assertEquals(1, harness.gateway.launched.size)
        advanceTimeBy(2)
        manager.buy(harness.activity)
        assertEquals(2, harness.gateway.launched.size)
    }

    @Test
    fun aSheetThatDidNotOpenCanBeTriedAtOnce() = runTest {
        val harness = ManagerHarness(this)
        harness.gateway.launchReply = BillingGateway.Reply(BillingResponseCode.ERROR)
        val manager = harness.manager()
        manager.buy(harness.activity)
        manager.buy(harness.activity)
        assertEquals(2, harness.gateway.launched.size)
    }

    @Test
    fun aPurchaseFromTheSheetIsAcknowledged() = runTest {
        val harness = ManagerHarness(this)
        val manager = harness.manager()
        manager.buy(harness.activity)
        harness.gateway.update(BillingResponseCode.OK, purchase(acknowledged = false))
        assertEquals(listOf("token-pro_update"), harness.gateway.acknowledged)
        assertTrue(manager.isPro)
    }

    @Test
    fun anAlreadyOwnedUnacknowledgedPurchaseIsAcknowledged() = runTest {
        val harness = ManagerHarness(this)
        val manager = harness.manager()
        harness.gateway.launchReply = BillingGateway.Reply(BillingResponseCode.ITEM_ALREADY_OWNED)
        harness.gateway.owned = owned(purchase("pro", acknowledged = false))
        manager.buy(harness.activity)
        assertEquals(listOf("token-pro"), harness.gateway.acknowledged)
        assertTrue(manager.isPro)
    }

    @Test
    fun theOldScreensRestoreGrantsAndLogs() = runTest {
        val harness = ManagerHarness(this)
        val manager = harness.manager()
        harness.gateway.owned = owned(purchase("pro"))
        manager.restorePurchases()
        assertTrue(manager.isPro)
        assertEquals(listOf<PurchaseEvent>(PurchaseEvent.Restored), harness.events)
        assertEquals(listOf("Restore Clicked", "Restore Succeeded"), harness.logged)
    }

    @Test
    fun theOldScreensRestoreSaysBillingIsUnavailable() = runTest {
        val harness = ManagerHarness(this)
        harness.gateway.connects = false
        harness.gateway.owned = owned(purchase("pro"))
        val manager = harness.manager()
        manager.restorePurchases()
        assertTrue(ShadowToast.getTextOfLatestToast().startsWith("Sorry, billing"))
        assertTrue(harness.events.isEmpty())
        assertFalse(manager.isPro)
    }

    @Test
    fun refreshFromAnotherDispatcherRunsOnTheManagersOwn() {
        val main = Executors.newSingleThreadExecutor { Thread(it, "billing-main") }.asCoroutineDispatcher()
        main.use {
            val gateway = ScriptedGateway()
            val app = ApplicationProvider.getApplicationContext<StardewApp>()
            val manager = PurchasesManager(
                app, { error("No analytics here") }, preferences, gateway, CoroutineScope(main), {},
            )
            // Runs after the queued init query, not merely after the dispatcher takes a task.
            runBlocking(main) { yield() }
            gateway.queryThreads.clear()
            runBlocking(Dispatchers.Default) { manager.refresh() }
            assertEquals(1, gateway.queryThreads.size)
            assertTrue(gateway.queryThreads.single(), gateway.queryThreads.single().startsWith("billing-main"))
        }
    }

    @Test
    fun aCancelSaysCancelledOnly() = runTest {
        val harness = ManagerHarness(this)
        val manager = harness.manager()
        manager.buy(harness.activity)
        harness.gateway.update(BillingResponseCode.USER_CANCELED)
        assertEquals(listOf<PurchaseEvent>(PurchaseEvent.Cancelled), harness.events)
        assertEquals(listOf("Purchase Clicked", "Purchase Canceled"), harness.logged)
        assertFalse(manager.busy.value)
    }

    /** The page's resume can run before Play's result broadcast (ASV-602). */
    @Test
    fun anErrorThatLandsAfterARefreshIsStillTold() = runTest {
        val harness = ManagerHarness(this)
        val manager = harness.manager()
        manager.buy(harness.activity)
        manager.refresh()
        assertFalse(manager.busy.value)
        harness.gateway.update(BillingResponseCode.ERROR, message = "declined")
        harness.gateway.update(BillingResponseCode.ERROR, message = "declined")
        assertEquals(listOf<PurchaseEvent>(PurchaseEvent.Failed("declined")), harness.events)
    }

    @Test
    fun aSheetThatDoesNotOpenFailsOnce() = runTest {
        val harness = ManagerHarness(this)
        harness.gateway.launchReply = BillingGateway.Reply(BillingResponseCode.ITEM_UNAVAILABLE, "no product")
        val manager = harness.manager()
        manager.buy(harness.activity)
        harness.gateway.update(BillingResponseCode.ITEM_UNAVAILABLE)
        assertEquals(listOf<PurchaseEvent>(PurchaseEvent.Failed("no product")), harness.events)
        assertFalse(manager.busy.value)
    }

    @Test
    fun anAlreadyOwnedProductIsQueriedAndGranted() = runTest {
        val harness = ManagerHarness(this)
        val manager = harness.manager()
        harness.gateway.launchReply = BillingGateway.Reply(BillingResponseCode.ITEM_ALREADY_OWNED)
        harness.gateway.owned = owned(purchase("pro"))
        harness.gateway.queryGate = CompletableDeferred()
        manager.buy(harness.activity)
        harness.gateway.update(BillingResponseCode.ITEM_ALREADY_OWNED)
        assertFalse("not before the query answers", manager.isPro)
        harness.gateway.queryGate!!.complete(Unit)
        assertTrue(manager.isPro)
        assertEquals(listOf<PurchaseEvent>(PurchaseEvent.Purchased), harness.events)
        assertFalse(manager.busy.value)
    }

    @Test
    fun theOldScreenSaysBillingIsUnavailableAndTriesAgain() = runTest {
        val harness = ManagerHarness(this)
        harness.gateway.connects = false
        val manager = harness.manager()
        harness.gateway.connects = true
        harness.gateway.isReady = false
        manager.purchaseProVersion(harness.activity)
        assertTrue(ShadowToast.getTextOfLatestToast().startsWith("Sorry, billing"))
        assertTrue(harness.gateway.launched.isEmpty())
        assertTrue("reconnected for the next tap", harness.gateway.isReady)
        manager.purchaseProVersion(harness.activity)
        assertEquals(listOf("pro_update"), harness.gateway.launched)
    }

    @Test
    fun theDebugToggleIsTheOnlyThingThatClearsPro() = runTest {
        preferences.edit().putBoolean("is_pro", true).commit()
        val harness = ManagerHarness(this)
        val manager = harness.manager()
        manager.toggleProState()
        assertFalse(manager.isPro)
        assertFalse(preferences.getBoolean("is_pro", true))
    }

    @Test
    fun thePriceIsTheStoresOrNothing() = runTest {
        val harness = ManagerHarness(this)
        harness.gateway.priceReply = BillingGateway.PriceReply(BillingResponseCode.ERROR)
        val manager = harness.manager()
        assertNull(manager.price.value)
        harness.gateway.priceReply = BillingGateway.PriceReply(BillingResponseCode.OK, "4,99 €")
        manager.refresh()
        assertEquals("4,99 €", manager.price.value)
        harness.gateway.priceReply = BillingGateway.PriceReply(BillingResponseCode.ERROR)
        manager.refresh()
        assertEquals("a later failure keeps the store's last string", "4,99 €", manager.price.value)
        harness.gateway.priceReply = BillingGateway.PriceReply(BillingResponseCode.OK)
        manager.refresh()
        assertNull(manager.price.value)
    }

    /** The real app without starting the Mobile Ads SDK. */
    class NoAdsSdkApp : StardewApp() {
        override fun reviewRequester(): ReviewRequester = NoReviewRequester

        override fun initializeAds() = Unit

        override fun adSdk(): AdSdk = NoAdSdk
    }
}
