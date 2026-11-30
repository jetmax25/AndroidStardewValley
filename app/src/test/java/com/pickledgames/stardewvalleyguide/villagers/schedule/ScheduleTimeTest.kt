package com.pickledgames.stardewvalleyguide.villagers.schedule

import org.junit.Assert.assertEquals
import org.junit.Test

/** ASV-163: iOS `ScheduleTimeTests` at `034ccf35`: game time as "h:mm a" (gate G3), never `%02d:00` or fractional days. */
class ScheduleTimeTest {

    /** iOS `testAfternoonAndMidnight`: 1330 is "1:30 PM" and 2400 is "12:00 AM". */
    @Test
    fun afternoonAndMidnight() {
        assertEquals("1:30 PM", ScheduleTime.display(1330))
        assertEquals("12:00 AM", ScheduleTime.display(2400))
    }

    /** iOS `testTheRestOfTheDay`. */
    @Test
    fun theRestOfTheDay() {
        assertEquals("6:00 AM", ScheduleTime.display(600))
        assertEquals("9:05 AM", ScheduleTime.display(905))
        assertEquals("12:00 PM", ScheduleTime.display(1200))
        assertEquals("11:50 PM", ScheduleTime.display(2350))
        assertEquals("1:30 AM", ScheduleTime.display(2530))
        assertEquals("2:00 AM", ScheduleTime.display(2600))
    }
}
