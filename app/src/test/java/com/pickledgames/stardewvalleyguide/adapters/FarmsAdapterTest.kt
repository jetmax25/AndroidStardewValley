package com.pickledgames.stardewvalleyguide.adapters

import android.app.Activity
import android.app.Application
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.pickledgames.stardewvalleyguide.R
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.models.Farm
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-106: a tap on an Edit Farms row must act on the farm shown in that row, even after a delete above it
 * moved the row up without rebinding it (`notifyItemRemoved` does not rebind the rows below).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmsAdapterTest {

    private data class Click(val farm: Farm, val position: Int)

    private val farms = mutableListOf(
            Farm("A", FarmType.Standard, id = 1),
            Farm("B", FarmType.Standard, id = 2),
            Farm("C", FarmType.Standard, id = 3),
            Farm("D", FarmType.Standard, id = 4)
    )
    private val clicks = mutableListOf<Click>()

    private val recyclerView: RecyclerView = run {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.setTheme(R.style.AppTheme)
        RecyclerView(activity).apply {
            layoutManager = LinearLayoutManager(activity)
            adapter = FarmsAdapter(farms) { farm, position -> clicks += Click(farm, position) }
            activity.setContentView(this, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 2000))
        }
    }

    private fun layout() {
        recyclerView.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY))
        recyclerView.layout(0, 0, 1080, 2000)
    }

    /** Taps the row now showing [position], the way a player would after the list settles. */
    private fun tapRow(position: Int): Click {
        layout()
        val holder = recyclerView.findViewHolderForAdapterPosition(position)!!
        holder.itemView.performClick()
        return clicks.last()
    }

    /** The Edit Farms fragment's delete path: remove from the backing list, then `notifyItemRemoved`. */
    private fun deleteRow(position: Int) {
        farms.removeAt(position)
        recyclerView.adapter!!.notifyItemRemoved(position)
    }

    @Test
    fun aTapBeforeAnyDeleteActsOnThatRow() {
        val click = tapRow(2)
        assertEquals(Click(farms[2], 2), click)
        assertEquals(3L, click.farm.id)
    }

    @Test
    fun aTapAfterADeleteAboveActsOnTheFarmNowInThatRow() {
        layout()
        deleteRow(0)

        // Row 1 now shows C. Before the fix the listener still held position 2, so a delete or rename hit D.
        val click = tapRow(1)
        assertEquals("C", click.farm.name)
        assertEquals(1, click.position)
        assertEquals(3L, farms[click.position].id)
    }

    @Test
    fun aTapOnTheLastRowAfterADeleteStaysInRange() {
        layout()
        deleteRow(0)

        val click = tapRow(2)
        assertEquals(2, click.position)
        assertEquals(4L, farms[click.position].id)
    }
}
