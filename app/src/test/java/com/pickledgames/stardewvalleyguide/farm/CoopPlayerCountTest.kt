package com.pickledgames.stardewvalleyguide.farm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ASV-404: iOS `CoopPlayerCount` (`CoopPlayers.swift` at `034ccf35`), the player-count rules. */
class CoopPlayerCountTest {

    @Test
    fun theGameLimitIsEight() {
        assertEquals(8, CoopPlayerCount.GAME_LIMIT)
    }

    @Test
    fun showsStepper_onlyForAFarmWithOnePlayer() {
        assertTrue(CoopPlayerCount.showsStepper(players = 1))
        assertTrue(CoopPlayerCount.showsStepper(players = 0))
        assertFalse(CoopPlayerCount.showsStepper(players = 2))
        assertFalse(CoopPlayerCount.showsStepper(players = 9))
    }

    @Test
    fun playerCount_aboveOneIsTheRostersSizeClampedToTheGameLimit() {
        assertEquals(2, CoopPlayerCount.playerCount(players = 2, current = 4))
        assertEquals(5, CoopPlayerCount.playerCount(players = 5, before = 4, current = 1))
        assertEquals(8, CoopPlayerCount.playerCount(players = 8, current = 1))
        assertEquals("an import past the limit reads 8", 8, CoopPlayerCount.playerCount(players = 12, current = 1))
    }

    @Test
    fun playerCount_aRemoveBackToOnePlayerIsOne() {
        assertEquals(1, CoopPlayerCount.playerCount(players = 1, before = 2, current = 2))
        assertEquals(1, CoopPlayerCount.playerCount(players = 1, before = 8, current = 8))
    }

    @Test
    fun playerCount_aSinglePlayerFarmKeepsItsStepperValue() {
        assertEquals(4, CoopPlayerCount.playerCount(players = 1, current = 4))
        assertEquals(4, CoopPlayerCount.playerCount(players = 1, before = 1, current = 4))
        assertEquals(3, CoopPlayerCount.playerCount(players = 1, before = null, current = 3))
    }

    @Test
    fun canAdd_belowTheGameLimitOnly() {
        assertTrue(CoopPlayerCount.canAdd(players = 1))
        assertTrue(CoopPlayerCount.canAdd(players = 7))
        assertFalse(CoopPlayerCount.canAdd(players = 8))
        assertFalse(CoopPlayerCount.canAdd(players = 9))
    }
}
