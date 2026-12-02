package com.pickledgames.stardewvalleyguide.villagers

import android.app.Application
import android.os.Looper
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * ASV-347: [GiftsModel.load] maps the gift tastes off its caller's thread (the villager page calls it from
 * `produceState`, on the main thread) and keeps the model per [GuideData], so the next visit reuses it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class GiftsModelTest {

    private val mainThread: Thread = Looper.getMainLooper().thread

    @Test
    fun loadCalledOnTheMainThreadMapsOffIt() = timed {
        assertSame("the test calls load on the main looper's thread", mainThread, Thread.currentThread())
        val mappedOn = Collections.synchronizedList(mutableListOf<Thread>())
        val model = GiftsModel.load(GuideDataTestFiles.guideData(), Dispatchers.Default) { data ->
            mappedOn += Thread.currentThread()
            GiftsModel.build(data)
        }
        assertEquals(1, mappedOn.size)
        assertNotEquals("the mapping ran on the main thread", mainThread, mappedOn.single())
        assertTrue(model.uniqueItems.isNotEmpty())
    }

    @Test
    fun theDefaultLoadKeepsItsModel() = timed {
        val guideData = GuideDataTestFiles.guideData()
        val model = GiftsModel.load(guideData)
        assertSame(model, GiftsModel.load(guideData))
        assertTrue(model.gifts("Abigail").isNotEmpty())
    }

    @Test
    fun aSecondVisitReusesTheModel() = timed {
        val guideData = GuideDataTestFiles.guideData()
        val builds = AtomicInteger()
        val build: suspend (GuideData) -> GiftsModel = { builds.incrementAndGet(); GiftsModel.build(it) }
        val first = GiftsModel.load(guideData, Dispatchers.Default, build)
        val second = GiftsModel.load(guideData, Dispatchers.Default, build)
        assertSame(first, second)
        assertEquals(1, builds.get())
    }

    @Test
    fun anotherGuideDataGetsItsOwnModel() = timed {
        assertNotSame(GiftsModel.load(GuideDataTestFiles.guideData()), GiftsModel.load(GuideDataTestFiles.guideData()))
    }

    /**
     * Two first visits that start together build the model once and share it: the load is kept before it builds.
     * Keeping only the finished model let both miss the cache (each waiting on the one mapping thread), so both built.
     */
    @Test
    fun twoFirstVisitsAtOnceBuildTheModelOnce() {
        val mapping = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        try {
            timed {
                val guideData = GuideDataTestFiles.guideData()
                val builds = AtomicInteger()
                val build: suspend (GuideData) -> GiftsModel = { builds.incrementAndGet(); GiftsModel.build(it) }
                val models = List(2) { async { GiftsModel.load(guideData, mapping, build) } }.awaitAll()
                assertSame(models[0], models[1])
                assertEquals(1, builds.get())
            }
        } finally {
            mapping.close()
        }
    }

    /**
     * The `synchronized(loaded)` lock: first visits from [THREADS] threads at once, released together, build once.
     * Without the lock two threads read the empty map together and both start a build.
     */
    @Test
    fun firstVisitsFromManyThreadsAtOnceBuildTheModelOnce() {
        val pool = Executors.newFixedThreadPool(THREADS)
        try {
            repeat(ROUNDS) { round ->
                val guideData = GuideDataTestFiles.guideData()
                val builds = AtomicInteger()
                val build: suspend (GuideData) -> GiftsModel = { builds.incrementAndGet(); GiftsModel.build(it) }
                val gate = CyclicBarrier(THREADS)
                val models = (1..THREADS).map {
                    pool.submit<GiftsModel> {
                        gate.await()
                        runBlocking { GiftsModel.load(guideData, Dispatchers.Default, build) }
                    }
                }.map { it.get(30, TimeUnit.SECONDS) }
                assertEquals("round $round: one model", 1, models.toSet().size)
                assertEquals("round $round: one build", 1, builds.get())
            }
        } finally {
            pool.shutdownNow()
        }
    }

    /**
     * A page that leaves mid-load, its dispatcher never running again (a disposed screen's main looper), does not hold
     * up the next page: the build runs in the loader's scope and nothing waits on the caller. A lock held across the
     * caller's own dispatcher stayed held for good, and every later load hung (CI run 46974050106).
     */
    @Test
    fun aCallerThatNeverResumesDoesNotBlockTheNextLoad() = timed {
        val guideData = GuideDataTestFiles.guideData()
        val stalled = Job()
        CoroutineScope(stalled + NeverRuns).launch(start = CoroutineStart.UNDISPATCHED) { GiftsModel.load(guideData) }
        stalled.cancel()
        val model = withContext(Dispatchers.Default) { GiftsModel.load(guideData) }
        assertTrue(model.uniqueItems.isNotEmpty())
    }

    /** A build that failed is not kept: the next visit builds again and gets the model. */
    @Test
    fun aFailedBuildIsStartedAgainOnTheNextVisit() = timed {
        val guideData = GuideDataTestFiles.guideData()
        val failure = runCatching {
            GiftsModel.load(guideData, Dispatchers.Default) { throw IllegalStateException("tables unreadable") }
        }.exceptionOrNull()
        assertEquals("tables unreadable", failure?.message)
        val builds = AtomicInteger()
        val model = GiftsModel.load(guideData, Dispatchers.Default) { builds.incrementAndGet(); GiftsModel.build(it) }
        assertEquals(1, builds.get())
        assertSame(model, GiftsModel.load(guideData))
    }

    /** A test body with a deadline, so a load that never returns fails the test instead of hanging the run. */
    private fun timed(block: suspend CoroutineScope.() -> Unit) = runBlocking { withTimeout(60_000, block) }

    /** A dispatcher that drops every task: a coroutine resumed on it never runs again. */
    private object NeverRuns : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) = Unit
    }

    private companion object {
        const val THREADS = 8
        const val ROUNDS = 10
    }
}
