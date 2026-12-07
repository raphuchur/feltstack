package com.example

import com.example.domain.engine.GameEngine
import com.example.domain.engine.SidePotCalculator
import com.example.domain.model.FreeActionType
import com.example.domain.model.GameMode
import com.example.domain.model.PlayerState
import com.example.domain.model.PlayerStatus
import com.example.domain.model.PokerActionType
import com.example.domain.model.TableConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {

    @Test
    fun sidePotCalculator_handlesMultiWayAllInWithFoldedDeadMoney() {
        val players = listOf(
            PlayerState(id = "p1", name = "Short", seatIndex = 0, stack = 0, totalHandContribution = 100, status = PlayerStatus.ALL_IN),
            PlayerState(id = "p2", name = "Folded", seatIndex = 1, stack = 850, totalHandContribution = 150, status = PlayerStatus.FOLDED),
            PlayerState(id = "p3", name = "Mid", seatIndex = 2, stack = 0, totalHandContribution = 300, status = PlayerStatus.ALL_IN),
            PlayerState(id = "p4", name = "Deep", seatIndex = 3, stack = 200, totalHandContribution = 500, status = PlayerStatus.ACTIVE)
        )

        val pots = SidePotCalculator.calculate(players)
        assertEquals(3, pots.size)

        // Hauptpot: 100 from all 4 players = 400 (eligible: p1, p3, p4)
        assertEquals("Hauptpot", pots[0].name)
        assertEquals(400L, pots[0].amount)
        assertEquals(listOf("p1", "p3", "p4"), pots[0].eligiblePlayerIds)

        // Side-Pot 1: 50 from p2 (dead money) + 200 from p3 + 200 from p4 = 450 (eligible: p3, p4)
        assertEquals("Side-Pot 1", pots[1].name)
        assertEquals(450L, pots[1].amount)
        assertEquals(listOf("p3", "p4"), pots[1].eligiblePlayerIds)

        // Side-Pot 2: 200 uncalled/deep slice from p4 = 200 (eligible: p4)
        assertEquals("Side-Pot 2", pots[2].name)
        assertEquals(200L, pots[2].amount)
        assertEquals(listOf("p4"), pots[2].eligiblePlayerIds)
    }

    @Test
    fun splitPayout_givesOddChipClockwiseLeftOfDealer() {
        val players = listOf(
            PlayerState(id = "p0", name = "Dealer", seatIndex = 0, stack = 1000),
            PlayerState(id = "p1", name = "SB", seatIndex = 1, stack = 1000),
            PlayerState(id = "p2", name = "BB", seatIndex = 2, stack = 1000)
        )
        val payout = SidePotCalculator.calculateSplitPayout(
            potAmount = 101L,
            winnerIds = listOf("p0", "p2"),
            players = players,
            dealerSeatIndex = 0
        )
        // Seat 2 is clockwise left of Dealer (seat 0) before seat 0 wraps around
        assertEquals(51L, payout["p2"])
        assertEquals(50L, payout["p0"])
    }

    @Test
    fun pokerHandFlow_postsBlindsAdvancesRoundAndAwardsPot() {
        val config = TableConfig(
            tableName = "Test",
            defaultMode = GameMode.POKER_ENGINE,
            startStack = 1000L,
            smallBlind = 25L,
            bigBlind = 50L,
            ante = 0L
        )
        var state = GameEngine.createInitialState(config = config)
        state = GameEngine.addPlayer(state, id = "a", name = "Alex")
        state = GameEngine.addPlayer(state, id = "b", name = "Mia")
        state = GameEngine.addPlayer(state, id = "c", name = "Jonas")

        state = GameEngine.startNewHand(state)
        assertTrue(state.isHandActive)
        assertEquals(1, state.handNumber)
        assertEquals(0, state.dealerSeatIndex) // Alex = Dealer, Mia = SB (25), Jonas = BB (50)
        assertEquals(75L, state.totalPotAmount)
        assertEquals(0, state.activeSeatIndex) // Alex acts first pre-flop

        // Alex calls 50, Mia completes 25, Jonas checks -> should advance to Flop (roundIndex 1)
        state = GameEngine.applyPokerAction(state, "a", PokerActionType.CALL)
        state = GameEngine.applyPokerAction(state, "b", PokerActionType.CALL)
        state = GameEngine.applyPokerAction(state, "c", PokerActionType.CHECK)

        assertEquals(1, state.roundIndex)
        assertEquals("Flop", state.currentRoundName)
        assertEquals(150L, state.totalPotAmount)

        // Award main pot to Mia
        val potId = state.pots.first().id
        state = GameEngine.awardPot(state, potId, listOf("b"))
        assertFalse(state.isHandActive)
        assertEquals(0L, state.totalPotAmount)
        assertEquals(1100L, state.players.first { it.id == "b" }.stack)
    }

    @Test
    fun rebuyWorkflow_creditsStackOnlyAfterHostApproval() {
        var state = GameEngine.createInitialState(config = TableConfig(startStack = 500L))
        state = GameEngine.addPlayer(state, id = "p1", name = "Alex")

        state = GameEngine.requestRebuy(state, "p1", 500L)
        assertEquals(1, state.openRebuyCount)
        assertEquals(500L, state.players.first().stack) // unchanged until approved

        val reqId = state.openRebuys.first().id
        state = GameEngine.resolveRebuy(state, reqId, approve = true)
        assertEquals(0, state.openRebuyCount)
        assertEquals(1000L, state.players.first().stack)
        assertEquals(1000L, state.players.first().totalBuyIn)
    }

    @Test
    fun freeTrackerAndLiveModeSwitch_preserveAllChips() {
        var state = GameEngine.createInitialState(
            config = TableConfig(defaultMode = GameMode.FREE_TRACKER, startStack = 1000L)
        )
        state = GameEngine.addPlayer(state, id = "p1", name = "Alex")
        state = GameEngine.addPlayer(state, id = "p2", name = "Mia")

        state = GameEngine.applyFreeAction(state, "p1", FreeActionType.PUSH_TO_POT, 200L)
        state = GameEngine.applyFreeAction(state, "p1", FreeActionType.TRANSFER_TO_PLAYER, 100L, targetPlayerId = "p2")
        state = GameEngine.applyFreeAction(state, "p2", FreeActionType.PULL_FROM_POT, 50L)

        assertEquals(700L, state.players.first { it.id == "p1" }.stack)
        assertEquals(1150L, state.players.first { it.id == "p2" }.stack)
        assertEquals(150L, state.freePotAmount)

        // Switch live to Poker Engine -> pot carried cleanly without chip loss
        state = GameEngine.switchGameMode(state, GameMode.POKER_ENGINE)
        assertEquals(GameMode.POKER_ENGINE, state.activeMode)
        assertEquals(150L, state.totalPotAmount)

        // Switch back to Free Tracker
        state = GameEngine.switchGameMode(state, GameMode.FREE_TRACKER)
        assertEquals(GameMode.FREE_TRACKER, state.activeMode)
        assertEquals(150L, state.freePotAmount)
    }
}
