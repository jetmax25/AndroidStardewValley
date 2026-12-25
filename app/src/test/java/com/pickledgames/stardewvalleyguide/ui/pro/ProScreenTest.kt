package com.pickledgames.stardewvalleyguide.ui.pro

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.pickledgames.stardewvalleyguide.l10n.L10n
import com.pickledgames.stardewvalleyguide.l10n.L10nReset
import com.pickledgames.stardewvalleyguide.l10n.L10nTestAssets
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.managers.PurchasesManager
import com.pickledgames.stardewvalleyguide.pro.BillingGateway
import com.pickledgames.stardewvalleyguide.pro.ProAlert
import com.pickledgames.stardewvalleyguide.pro.ProBenefit
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import com.pickledgames.stardewvalleyguide.pro.ProModel
import com.pickledgames.stardewvalleyguide.pro.ProPurchases
import com.pickledgames.stardewvalleyguide.pro.ProStrings
import com.pickledgames.stardewvalleyguide.pro.PurchaseEvent
import com.pickledgames.stardewvalleyguide.pro.PurchasesManagerTest
import com.pickledgames.stardewvalleyguide.pro.ScriptedGateway
import com.pickledgames.stardewvalleyguide.pro.owned
import com.pickledgames.stardewvalleyguide.pro.purchase
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import java.io.File
import java.time.Duration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A store a test drives by hand. */
class FakeProPurchases(initialPrice: String? = "4,99 €") : ProPurchases {
    override val price = MutableStateFlow(initialPrice)
    override val busy = MutableStateFlow(false)
    override val events = MutableSharedFlow<PurchaseEvent>(extraBufferCapacity = 8)
    var refreshes = 0

    override fun buy(activity: Activity) = Unit

    override fun restore() = Unit

    override suspend fun refresh(): Boolean {
        refreshes++
        return true
    }
}

/**
 * ASV-602: the Pro page (iOS `PurchasesFeatureProTests`, `PurchasesFeatureTests`). The result tests run the real
 * [PurchasesManager] over [ScriptedGateway], so "the buttons come back" is what the app does.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = PurchasesManagerTest.NoAdsSdkApp::class, sdk = [35], qualifiers = "w411dp-h1500dp")
class ProScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app: StardewApp = ApplicationProvider.getApplicationContext()
    private val preferences: SharedPreferences = app.getSharedPreferences("pro-screen-test", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store = FakeProPurchases()
    private val isPro = MutableStateFlow(false)

    @get:Rule
    val l10n = L10nReset()

    @After
    fun stop() {
        scope.cancel()
    }

    private fun show(model: ProModel = ProModel(store, isPro, scope)) {
        compose.setContent { StardewTheme(darkTheme = false, language = "en") { ProScreen(model, onPurchase = { model.buy(compose.activity) }) } }
    }

    private fun node(description: String) = compose.onNodeWithContentDescription(description)

    private fun purchaseButton() = node(ProStrings.PURCHASE)

    private fun restoreButton() = node(ProStrings.RESTORE)

    @Test
    fun theBenefitsAreTheShippedOnesInTheOwnersOrder() {
        assertEquals(
            listOf(
                "No ads",
                "Reminders & notifications",
                "All widgets (one is free)",
                "Goal planner",
                "Crop & farm layout planner",
            ),
            ProBenefit.entries.map { it.title },
        )
    }

    @Test
    fun theFreePageDrawsEveryPart() {
        show()
        node(ProStrings.TITLE).assertIsDisplayed()
        node(ProStrings.TITLE_ART).assertIsDisplayed()
        compose.onNodeWithText(ProStrings.PRO_TITLE).assertIsDisplayed()
        ProBenefit.entries.forEach { compose.onNodeWithText(it.title).assertIsDisplayed() }
        node(ProStrings.price("4,99 €")).assertIsDisplayed()
        purchaseButton().assertIsDisplayed().assertIsEnabled()
        restoreButton().assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText(ProStrings.GRANDFATHERING).assertIsDisplayed()
        compose.onNodeWithText(ProStrings.FREE_FOOTNOTE).assertIsDisplayed()
        compose.onNodeWithText(ProStrings.YOU_HAVE_PRO).assertDoesNotExist()
    }

    /** iOS's footnote word for word (ASV-701), the assistant with it, and iOS's translation in each language. */
    @Test
    fun theFootnoteIsIosWordsInEveryLanguage() {
        val english = "Free for everyone: Today dashboard, friendship tracker, notes & to-dos, save import and the assistant."
        assertEquals(english, ProStrings.FREE_FOOTNOTE)
        for (language in L10n.LANGUAGES) {
            L10nTestAssets.use(language)
            val catalog = JSONObject(File("src/main/assets/i18n/ios/$language.json").readText()).getJSONObject("strings")
            assertEquals(language, catalog.getString(english), ProStrings.FREE_FOOTNOTE)
        }
    }

    @Test
    fun aProOwnerIsOfferedNoPurchaseFromTheFirstFrame() {
        isPro.value = true
        compose.mainClock.autoAdvance = false
        show()
        compose.onNodeWithText(ProStrings.YOU_HAVE_PRO).assertExists()
        purchaseButton().assertDoesNotExist()
        node(ProStrings.price("4,99 €")).assertDoesNotExist()
        compose.onNodeWithText(ProStrings.GRANDFATHERING).assertDoesNotExist()
        restoreButton().assertExists()
        compose.onNodeWithText(ProStrings.FREE_FOOTNOTE).assertExists()
    }

    @Test
    fun aProChangeFlipsTheOpenPage() {
        show()
        purchaseButton().assertExists()
        isPro.value = true
        compose.onNodeWithText(ProStrings.YOU_HAVE_PRO).assertIsDisplayed()
        purchaseButton().assertDoesNotExist()
    }

    @Test
    fun thePriceIsTheStoresStringOrNothing() {
        store.price.value = null
        show()
        compose.onNodeWithContentDescription("Price", substring = true).assertDoesNotExist()
        purchaseButton().assertIsDisplayed()
        store.price.value = "¥800"
        node("Price ¥800").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp", fontScale = 2f)
    fun atTwiceTheFontSizeEveryLineIsThereAndThePageScrolls() {
        show()
        val lines = listOf(ProStrings.PRO_TITLE, ProStrings.GRANDFATHERING, ProStrings.FREE_FOOTNOTE) +
            ProBenefit.entries.map { it.title }
        lines.forEach { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
        listOf(ProStrings.price("4,99 €"), ProStrings.PURCHASE, ProStrings.RESTORE)
            .forEach { node(it).performScrollTo().assertIsDisplayed() }
    }

    // The manager's outcomes, each from a button held in flight.

    private val gateway = ScriptedGateway()

    /** A field: its `isPro` flow alone does not keep the preference listener alive (`ProEntitlement.get` caches it). */
    private val entitlement by lazy { ProEntitlement(preferences) }

    private fun showOverTheManager() {
        val manager = PurchasesManager(app, preferences, gateway, scope)
        show(ProModel(manager, entitlement.isPro, scope))
    }

    private fun assertInFlight() {
        restoreButton().assertIsNotEnabled()
    }

    private fun startBuy() {
        gateway.launchGate = CompletableDeferred()
        purchaseButton().performClick()
        assertInFlight()
        purchaseButton().assertIsNotEnabled()
    }

    private fun startRestore() {
        gateway.queryGate = CompletableDeferred()
        restoreButton().performClick()
        assertInFlight()
    }

    private fun assertAlert(alert: ProAlert) {
        compose.onNodeWithText(alert.title).assertIsDisplayed()
        compose.onNodeWithText(alert.message).assertIsDisplayed()
        compose.onNodeWithText(ProStrings.OK).performClick()
        compose.onNodeWithTag(ProScreenMetric.ALERT_TAG).assertDoesNotExist()
    }

    private fun assertButtonsBack() {
        restoreButton().assertIsEnabled()
        purchaseButton().assertIsEnabled()
    }

    @Test
    fun aPurchaseThanksAndFlipsThePage() {
        showOverTheManager()
        startBuy()
        compose.runOnUiThread { gateway.update(BillingResponseCode.OK, purchase()) }
        assertAlert(ProAlert.Purchased)
        compose.onNodeWithText(ProStrings.YOU_HAVE_PRO).assertIsDisplayed()
        purchaseButton().assertDoesNotExist()
        restoreButton().assertIsEnabled()
    }

    @Test
    fun aPendingPurchaseSaysSo() {
        showOverTheManager()
        startBuy()
        compose.runOnUiThread {
            gateway.update(BillingResponseCode.OK, purchase(state = BillingGateway.State.PENDING))
        }
        assertAlert(ProAlert.Pending)
        assertButtonsBack()
    }

    @Test
    fun aCancelledPurchaseIsSilent() {
        showOverTheManager()
        startBuy()
        compose.runOnUiThread { gateway.update(BillingResponseCode.USER_CANCELED) }
        compose.onNodeWithTag(ProScreenMetric.ALERT_TAG).assertDoesNotExist()
        assertButtonsBack()
    }

    @Test
    fun aFailedPurchaseNeverShowsPlaysDebugText() {
        showOverTheManager()
        startBuy()
        compose.runOnUiThread { gateway.update(BillingResponseCode.ERROR, message = DEBUG_TEXT) }
        compose.onNodeWithText(DEBUG_TEXT, substring = true).assertDoesNotExist()
        assertAlert(ProAlert.PurchaseFailed)
        assertButtonsBack()
    }

    @Test
    fun aRestoreOfAPurchaseSaysRestored() {
        showOverTheManager()
        gateway.owned = owned(purchase("pro"))
        startRestore()
        compose.runOnUiThread { gateway.queryGate!!.complete(Unit) }
        assertAlert(ProAlert.Restored)
        restoreButton().assertIsEnabled()
        compose.onNodeWithText(ProStrings.YOU_HAVE_PRO).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aRestoreWithNothingToRestoreSaysSo() {
        showOverTheManager()
        startRestore()
        compose.runOnUiThread { gateway.queryGate!!.complete(Unit) }
        assertAlert(ProAlert.NothingToRestore)
        assertButtonsBack()
    }

    @Test
    fun aFailedRestoreSaysPlayCouldNotBeReachedNeverItsDebugText() {
        showOverTheManager()
        gateway.owned = BillingGateway.PurchasesReply(BillingResponseCode.ERROR, message = DEBUG_TEXT)
        startRestore()
        compose.runOnUiThread { gateway.queryGate!!.complete(Unit) }
        compose.onNodeWithText(DEBUG_TEXT, substring = true).assertDoesNotExist()
        assertAlert(ProAlert.RestoreFailed)
        assertButtonsBack()
    }

    @Test
    fun aCancelledRestoreIsSilent() {
        showOverTheManager()
        gateway.owned = BillingGateway.PurchasesReply(BillingResponseCode.USER_CANCELED)
        startRestore()
        compose.runOnUiThread { gateway.queryGate!!.complete(Unit) }
        compose.onNodeWithTag(ProScreenMetric.ALERT_TAG).assertDoesNotExist()
        assertButtonsBack()
    }

    // The page in the shell.

    private lateinit var nav: NavHostController

    private fun showShell(services: ProServices = ProServices(store, isPro)) {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalProServices provides services) {
                    StardewShell(farmName = null, navController = nav, todayRoot = {})
                }
            }
        }
        compose.waitForIdle()
    }

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun openPro() = compose.runOnUiThread { ShellNavigator(nav).openPro() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    @Test
    fun openProFromAnotherTabLandsOnThePageOnceOverTheExploreHub() {
        showShell()
        tab(ShellTab.Farm).performClick()
        compose.runOnUiThread { ShellNavigator(nav).openComingSoon(ShellTab.Farm, "Locked") }
        openPro()
        assertEquals("tab/Explore/pro", route())
        tab(ShellTab.Explore).assertIsSelected()
        openPro()
        assertEquals("tab/Explore/pro", route())
        back()
        assertEquals("one copy: back reaches the hub", ShellTab.Explore.rootRoute, route())
        tab(ShellTab.Farm).performClick()
        assertEquals("the tab left keeps its screens", "tab/Farm/soon/named/Locked", route())
    }

    @Test
    fun openProPopsWhatExploreHeld() {
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.runOnUiThread { ShellNavigator(nav).openComingSoon(ShellTab.Explore, "Locked") }
        tab(ShellTab.Today).performClick()
        openPro()
        assertEquals("tab/Explore/pro", route())
        back()
        assertEquals(ShellTab.Explore.rootRoute, route())
    }

    @Test
    fun thePageAsksPlayOnEveryResume() {
        showShell()
        openPro()
        compose.waitForIdle()
        assertEquals(1, store.refreshes)
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        assertEquals(2, store.refreshes)
    }

    @Test
    fun aSheetPlayDroppedLeavesBuyUsableAfterResume() {
        val manager = PurchasesManager(app, preferences, gateway, scope)
        showShell(ProServices(manager, entitlement.isPro))
        openPro()
        compose.waitForIdle()
        purchaseButton().performScrollTo().performClick()
        // Past the double-tap guard; Play never says what became of the sheet.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        purchaseButton().assertIsNotEnabled()

        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        purchaseButton().assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals(2, gateway.launched.size)
    }

    @Test
    fun openProOnAPageAlreadyOnTopKeepsItsUnshownAlert() {
        showShell()
        openPro()
        compose.waitForIdle()
        tab(ShellTab.Farm).performClick()
        compose.waitForIdle()
        compose.runOnUiThread { store.events.tryEmit(PurchaseEvent.Restored) }
        openPro()
        compose.onNodeWithText(ProAlert.Restored.title).assertIsDisplayed()
        compose.onNodeWithText(ProStrings.OK).performClick()
        back()
        assertEquals("one copy", ShellTab.Explore.rootRoute, route())
    }

    @Test
    fun anOutcomeThatArrivesOnAnotherTabIsShownOnReturn() {
        showShell()
        openPro()
        compose.waitForIdle()
        tab(ShellTab.Farm).performClick()
        compose.waitForIdle()
        compose.runOnUiThread { store.events.tryEmit(PurchaseEvent.Restored) }
        tab(ShellTab.Explore).performClick()
        compose.onNodeWithText(ProAlert.Restored.title).assertIsDisplayed()
    }

    private companion object {
        const val DEBUG_TEXT = "Error processing request: BillingClient debug"
    }
}
