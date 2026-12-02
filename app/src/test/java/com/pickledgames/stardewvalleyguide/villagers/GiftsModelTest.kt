package com.pickledgames.stardewvalleyguide.villagers

import android.app.Application
import android.os.Looper
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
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
    fun loadCalledOnTheMainThreadMapsOffIt() = runBlocking {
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
    fun theDefaultLoadKeepsItsModel() = runBlocking {
        val guideData = GuideDataTestFiles.guideData()
        val model = GiftsModel.load(guideData)
        assertSame(model, GiftsModel.load(guideData))
        assertTrue(model.gifts("Abigail").isNotEmpty())
    }

    @Test
    fun aSecondVisitReusesTheModel() = runBlocking {
        val guideData = GuideDataTestFiles.guideData()
        val builds = AtomicInteger()
        val build: suspend (GuideData) -> GiftsModel = { builds.incrementAndGet(); GiftsModel.build(it) }
        val first = GiftsModel.load(guideData, Dispatchers.Default, build)
        val second = GiftsModel.load(guideData, Dispatchers.Default, build)
        assertSame(first, second)
        assertEquals(1, builds.get())
    }

    @Test
    fun anotherGuideDataGetsItsOwnModel() = runBlocking {
        assertNotSame(GiftsModel.load(GuideDataTestFiles.guideData()), GiftsModel.load(GuideDataTestFiles.guideData()))
    }

    /**
     * The load lock: two first visits that start together build the model once and share it. Without the lock both
     * miss the cache before either has built (each waits on the one mapping thread), so both build.
     */
    @Test
    fun twoFirstVisitsAtOnceBuildTheModelOnce() {
        val mapping = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        try {
            runBlocking {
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
}
