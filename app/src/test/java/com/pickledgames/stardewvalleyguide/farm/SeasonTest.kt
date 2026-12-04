package com.pickledgames.stardewvalleyguide.farm

import org.junit.Assert.assertEquals
import org.junit.Test

/** ASV-441 (BACKLOG 11.1.8): the season name has one home, [Season.displayName]. */
class SeasonTest {

    /** iOS `GDSeason.displayName` (`rawValue.capitalized`). */
    @Test
    fun everySeasonReadsItsDisplayName() {
        assertEquals(
            mapOf(
                Season.SPRING to "Spring",
                Season.SUMMER to "Summer",
                Season.FALL to "Fall",
                Season.WINTER to "Winter",
            ),
            Season.entries.associateWith { it.displayName },
        )
    }
}
