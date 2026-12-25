package com.pickledgames.stardewvalleyguide.pro

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.android.billingclient.api.BillingClient.BillingResponseCode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The iOS cases of `PurchaseEntitlementTests.swift` (`034ccf35`) that apply to Play. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = PurchasesManagerTest.NoAdsSdkApp::class, sdk = [35])
class PurchaseEntitlementTest {

    private val preferences: SharedPreferences = ApplicationProvider.getApplicationContext<Application>()
        .getSharedPreferences("purchases_test", Context.MODE_PRIVATE)

    @Before
    fun setUp() {
        preferences.edit().clear().commit()
    }

    @Test
    fun aVerifiedPurchaseGrants() = runTest {
        val harness = ManagerHarness(this)
        val manager = harness.manager()
        manager.buy(harness.activity)
        harness.gateway.update(BillingResponseCode.OK, purchase())
        assertTrue(manager.isPro)
    }

    /** Play drops a refunded purchase from the query, or reports it in no completed state. */
    @Test
    fun aRevokedPurchaseDoesNotGrant() = runTest {
        val harness = ManagerHarness(this)
        harness.gateway.owned = owned(purchase(state = BillingGateway.State.OTHER))
        assertFalse(harness.manager().isPro)
    }

    @Test
    fun unknownPendingCancelledAndFailedDoNotGrant() = runTest {
        val cases = listOf(
            Triple(BillingResponseCode.OK, purchase("com.other.product"), PurchaseEvent.Failed(null)),
            Triple(BillingResponseCode.OK, purchase(state = BillingGateway.State.PENDING), PurchaseEvent.Pending),
            Triple(BillingResponseCode.USER_CANCELED, null, PurchaseEvent.Cancelled),
            Triple(BillingResponseCode.ERROR, null, PurchaseEvent.Failed(null)),
        )
        for ((code, bought, event) in cases) {
            val harness = ManagerHarness(this)
            val manager = harness.manager()
            manager.buy(harness.activity)
            harness.gateway.update(code, *listOfNotNull(bought).toTypedArray())
            assertFalse("$code $bought", manager.isPro)
            assertEquals(listOf(event), harness.events)
        }
    }

    private fun TestScope.restore(reply: BillingGateway.PurchasesReply): List<PurchaseEvent> {
        preferences.edit().clear().commit()
        val harness = ManagerHarness(this)
        val manager = harness.manager()
        harness.gateway.owned = reply
        manager.restore()
        assertFalse(manager.busy.value)
        return harness.events
    }

    @Test
    fun restoreWithAnOwnedProductIsRestored() = runTest {
        assertEquals(listOf(PurchaseEvent.Restored), restore(owned(purchase("pro"))))
        assertTrue(preferences.getBoolean("is_pro", false))
    }

    @Test
    fun restoreWithNoneOrAnUnknownProductIsNothingToRestore() = runTest {
        assertEquals(listOf(PurchaseEvent.NothingToRestore), restore(owned()))
        assertEquals(listOf(PurchaseEvent.NothingToRestore), restore(owned(purchase("com.other.product"))))
        assertFalse(preferences.getBoolean("is_pro", false))
    }

    @Test
    fun aRestoreErrorIsRestoreFailedNotNothingToRestore() = runTest {
        val reply = BillingGateway.PurchasesReply(BillingResponseCode.SERVICE_UNAVAILABLE, message = "offline")
        assertEquals(listOf(PurchaseEvent.RestoreFailed("offline")), restore(reply))
    }

    @Test
    fun cancellingARestoreIsNotAFailure() = runTest {
        assertEquals(emptyList<PurchaseEvent>(), restore(BillingGateway.PurchasesReply(BillingResponseCode.USER_CANCELED)))
    }

    @Test
    fun anOwnedProductWinsOverAnError() = runTest {
        val reply = BillingGateway.PurchasesReply(BillingResponseCode.ERROR, listOf(purchase()))
        assertEquals(listOf(PurchaseEvent.Restored), restore(reply))
    }

    @Test
    fun aFlagWrittenByThePreProBuildReadsAsProWithNoMigration() = runTest {
        preferences.edit().putBoolean("is_pro", true).commit()
        assertTrue(ManagerHarness(this).manager().isPro)
        assertTrue(ProEntitlement(preferences).isPro.value)
    }

    /** A second write of the same value notifies nobody, so the writes themselves are counted. */
    @Test
    fun theSamePurchaseIsGrantedOnce() = runTest {
        val harness = ManagerHarness(this)
        var writes = 0
        val counting = object : SharedPreferences by preferences {
            override fun edit(): SharedPreferences.Editor {
                val editor = preferences.edit()
                return object : SharedPreferences.Editor by editor {
                    override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
                        writes++
                        editor.putBoolean(key, value)
                        return this
                    }
                }
            }
        }
        harness.gateway.owned = owned(purchase())
        val manager = harness.manager(counting)
        manager.refresh()
        harness.gateway.update(BillingResponseCode.OK, purchase())
        assertEquals(1, writes)
        assertTrue(preferences.getBoolean("is_pro", false))
    }

    @Test
    fun approvalOfAPendingPurchaseGrantsThroughTheUpdateListener() = runTest {
        val harness = ManagerHarness(this)
        val manager = harness.manager()
        manager.buy(harness.activity)
        harness.gateway.update(BillingResponseCode.OK, purchase(state = BillingGateway.State.PENDING))
        assertFalse(manager.isPro)
        harness.gateway.update(BillingResponseCode.OK, purchase())
        assertTrue(manager.isPro)
        assertEquals(listOf(PurchaseEvent.Pending, PurchaseEvent.Purchased), harness.events)
    }

    @Test
    fun buyingFlipsALiveProEntitlement() = runTest {
        val entitlement = ProEntitlement(preferences)
        val harness = ManagerHarness(this)
        val manager = harness.manager()
        manager.buy(harness.activity)
        assertFalse(entitlement.isPro.value)
        harness.gateway.update(BillingResponseCode.OK, purchase())
        assertTrue(entitlement.isPro.value)
    }

    @Test
    fun restoringFlipsALiveProEntitlement() = runTest {
        val entitlement = ProEntitlement(preferences)
        val harness = ManagerHarness(this)
        val manager = harness.manager()
        harness.gateway.owned = owned(purchase("pro"))
        assertFalse(entitlement.isPro.value)
        manager.restore()
        assertTrue(entitlement.isPro.value)
    }
}
