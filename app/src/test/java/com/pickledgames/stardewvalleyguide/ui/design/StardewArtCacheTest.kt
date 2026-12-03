package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.platform.LocalContext
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-179: [StardewArtCache]'s pending count (behind [StardewArtCache.isIdle]) returns to zero
 * whatever happens to the caller, and a failed decode leaves nothing stuck in flight.
 *
 * "The dispatcher is gone" is a [QueueDispatcher] that is never run again after the cancel: it
 * stands in for a test's main looper, whose queued work is dropped when the test ends.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewArtCacheTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val id: Int by lazy { requireNotNull(SpriteResolver.find(context, StardewArt.CHECK)) }
    private val realDecoder = StardewArtCache.decoder

    /** Holds a decode in [holdDecodes] until it is counted down. */
    private val gate = CountDownLatch(1)

    /** Counted down when a held decode has started. */
    private val decoding = CountDownLatch(1)

    @Before
    fun startIdle() {
        assertTrue("the art cache was busy before the test", awaitIdle())
        StardewArtCache.clear()
    }

    @After
    fun restore() {
        gate.countDown()
        awaitIdle()
        StardewArtCache.decoder = realDecoder
        StardewArtCache.betweenCheckAndInsert = {}
        StardewArtCache.atLoadBodyEnd = {}
        StardewArtCache.clear()
    }

    @Test
    fun aLoadCancelledMidDecodeWithItsDispatcherGoneLeavesTheCacheIdle() {
        holdDecodes()
        val dispatcher = QueueDispatcher()
        val caller = CoroutineScope(dispatcher).launch {
            StardewArtCache.tracked { StardewArtCache.load(context, id) }
        }
        dispatcher.runQueued()
        assertTrue("the decode never started", decoding.await(WAIT_SECONDS, TimeUnit.SECONDS))
        assertFalse(StardewArtCache.isIdle)

        caller.cancel() // The dispatcher never runs again: the caller's `finally` never runs.
        gate.countDown()

        assertTrue("the pending count never returned to 0", awaitIdle())
        assertNotNull("the decode still finished and was cached", StardewArtCache.cached(id))
    }

    @Test
    fun aDisposedCompositionWithItsDispatcherGoneLeavesTheCacheIdle() {
        holdDecodes()
        val dispatcher = QueueDispatcher()
        val recomposer = Recomposer(dispatcher)
        val composition = Composition(UnitApplier(), recomposer)
        composition.setContent {
            CompositionLocalProvider(LocalContext provides context) { rememberStardewBitmap(StardewArt.CHECK) }
        }
        dispatcher.runQueued() // Starts rememberStardewBitmap's effect.
        assertTrue("the decode never started", decoding.await(WAIT_SECONDS, TimeUnit.SECONDS))
        assertFalse(StardewArtCache.isIdle)

        composition.dispose()
        recomposer.cancel() // The dispatcher never runs again.
        gate.countDown()

        assertTrue("the pending count never returned to 0", awaitIdle())
        assertNotNull(StardewArtCache.cached(id))
    }

    @Test
    fun anExceptionInDecodeLeavesNothingInFlightSoARetryLoads() {
        var fail = true
        StardewArtCache.decoder = { resources, drawable, options ->
            if (fail) throw IllegalStateException("decode failed") else realDecoder(resources, drawable, options)
        }

        assertNull("a failed decode is the blank", runBlocking { StardewArtCache.load(context, id) })
        assertTrue(StardewArtCache.isIdle)
        assertNull("a failed decode is not cached", StardewArtCache.cached(id))

        fail = false
        assertNotNull("the retry decodes", runBlocking { StardewArtCache.load(context, id) })
        assertNotNull(StardewArtCache.cached(id))
        assertTrue(StardewArtCache.isIdle)
    }

    /**
     * ASV-343 strengthened: the decode is held until all three loads have missed the cache (each
     * has reached the seam just before its in-flight lookup), so none can pass by finding the
     * finished bitmap in the cache instead of joining the one decode; all three get that one bitmap.
     */
    @Test
    fun loadsOfOneDrawableAtOnceShareOneDecodeAndAllEndIdle() {
        holdDecodes()
        var decodes = 0
        val held = StardewArtCache.decoder
        StardewArtCache.decoder = { resources, drawable, options ->
            synchronized(this) { decodes++ }
            held(resources, drawable, options)
        }
        val missed = CountDownLatch(LOADS)
        StardewArtCache.betweenCheckAndInsert = { missed.countDown() }
        val loads = (1..LOADS).map { CoroutineScope(Dispatchers.IO).async { StardewArtCache.load(context, id) } }
        assertTrue("the first decode never started", decoding.await(WAIT_SECONDS, TimeUnit.SECONDS))
        assertTrue("not every load missed the cache while the decode was held", missed.await(WAIT_SECONDS, TimeUnit.SECONDS))
        assertFalse(StardewArtCache.isIdle)
        gate.countDown()
        val bitmaps = runBlocking { loads.map { it.await() } }

        assertTrue(awaitIdle())
        assertEquals(1, decodes)
        val first = requireNotNull(bitmaps.first()) { "the shared decode failed" }
        bitmaps.forEach { assertSame("every load got the one decode's bitmap", first, it) }
    }

    /**
     * ASV-343: the count is released inside the load's own job, before its result is published, so
     * [StardewArtCache.isIdle] is true the moment `load` returns. Before, the release ran in a
     * completion handler, after the job's result was already visible to a caller that reached
     * `await` in that window (the flaky `isIdle` checks after a load). The window is too narrow to
     * hit on demand, so the job's last step ([StardewArtCache.atLoadBodyEnd]) records the count:
     * it must already be idle there, once for a decode and once for a cache hit.
     */
    @Test
    fun isIdleIsTrueRightAfterALoadReturns() {
        val idleAtBodyEnd = ConcurrentLinkedQueue<Boolean>()
        StardewArtCache.atLoadBodyEnd = { idleAtBodyEnd.add(StardewArtCache.isIdle) }

        assertNotNull(runBlocking { StardewArtCache.load(context, id) })
        assertTrue("busy right after a decoding load returned", StardewArtCache.isIdle)
        assertNotNull(runBlocking { StardewArtCache.load(context, id) })
        assertTrue("busy right after a cached load returned", StardewArtCache.isIdle)

        assertEquals("busy when the load's job ended", listOf(true, true), idleAtBodyEnd.toList())
    }

    /**
     * ASV-343: the load's job holds the application context, never the caller's: the caller's
     * context is asked for it once, on the caller's thread, and is never touched by the job.
     */
    @Test
    fun theLoadsJobUsesTheApplicationContext() {
        val caller = Thread.currentThread()
        val touches = ConcurrentLinkedQueue<String>()
        val callerContext = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context {
                if (Thread.currentThread() !== caller) touches.add("applicationContext on ${Thread.currentThread().name}")
                return super.getApplicationContext()
            }

            override fun getResources(): Resources {
                touches.add("resources on ${Thread.currentThread().name}")
                return super.getResources()
            }
        }
        var decodedWith: Resources? = null
        StardewArtCache.decoder = { resources, drawable, options ->
            decodedWith = resources
            realDecoder(resources, drawable, options)
        }

        assertNotNull(runBlocking { StardewArtCache.load(callerContext, id) })

        assertEquals("the job touched the caller's context", emptyList<String>(), touches.toList())
        assertSame(context.applicationContext.resources, decodedWith)
        assertTrue(awaitIdle())
    }

    /**
     * ASV-342: a decode that finishes between a second load's cache check and its in-flight lookup
     * (it has put its bitmap and left the in-flight map) is not decoded again.
     */
    @Test
    fun aDecodeFinishingBetweenTheCheckAndTheInsertIsNotDecodedAgain() {
        var decodes = 0
        StardewArtCache.decoder = { resources, drawable, options ->
            synchronized(this) { decodes++ }
            realDecoder(resources, drawable, options)
        }
        var first = true
        StardewArtCache.betweenCheckAndInsert = {
            if (first) {
                first = false
                // The second load has missed the cache; a whole first load runs before its lookup.
                assertNotNull(StardewArtCache.load(context, id))
            }
        }

        assertNotNull(runBlocking { StardewArtCache.load(context, id) })

        assertTrue(awaitIdle())
        assertEquals(1, decodes)
    }

    /** Makes the next decodes wait for [gate], after counting down [decoding]. */
    private fun holdDecodes() {
        StardewArtCache.decoder = { resources: Resources, drawable: Int, options: BitmapFactory.Options ->
            decoding.countDown()
            gate.await(WAIT_SECONDS, TimeUnit.SECONDS)
            realDecoder(resources, drawable, options)
        }
    }

    /** Polls [StardewArtCache.isIdle] for up to [WAIT_SECONDS]; the decodes run on the IO pool. */
    private fun awaitIdle(): Boolean {
        val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS)
        while (System.nanoTime() < end) {
            if (StardewArtCache.isIdle) return true
            Thread.sleep(5)
        }
        return StardewArtCache.isIdle
    }

    /** A dispatcher that only queues: work runs when the test calls [runQueued], and never after. */
    private class QueueDispatcher : CoroutineDispatcher() {
        private val queue = ConcurrentLinkedQueue<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            queue.add(block)
        }

        fun runQueued() {
            while (true) (queue.poll() ?: return).run()
        }
    }

    /** rememberStardewBitmap emits no node: an applier with nothing to apply. */
    private class UnitApplier : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit

        override fun insertBottomUp(index: Int, instance: Unit) = Unit

        override fun remove(index: Int, count: Int) = Unit

        override fun move(from: Int, to: Int, count: Int) = Unit

        override fun onClear() = Unit
    }

    private companion object {
        const val WAIT_SECONDS = 5L
        const val LOADS = 3
    }
}
