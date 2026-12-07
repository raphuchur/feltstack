package com.example.domain.engine

import com.example.domain.model.PlayerState
import com.example.domain.model.PlayerStatus
import com.example.domain.model.PotSegment

/**
 * Pure deterministic calculator for Main Pot, nested Side-Pots, and Split-Pot payouts
 * (including the standard odd-chip remainder rule clockwise left of the dealer button).
 */
object SidePotCalculator {

    fun calculate(players: List<PlayerState>): List<PotSegment> {
        val contributors = players.filter { it.totalHandContribution > 0L }
        if (contributors.isEmpty()) return emptyList()

        val sortedLevels = contributors
            .map { it.totalHandContribution }
            .distinct()
            .sorted()

        data class RawSlice(val amount: Long, val eligibleIds: Set<String>)

        val slices = mutableListOf<RawSlice>()
        var previousLevel = 0L

        for (level in sortedLevels) {
            val delta = level - previousLevel
            if (delta <= 0L) continue

            var sliceAmount = 0L
            for (player in contributors) {
                if (player.totalHandContribution > previousLevel) {
                    val contributedInSlice = minOf(player.totalHandContribution, level) - previousLevel
                    sliceAmount += contributedInSlice
                }
            }

            val eligibleIds = contributors
                .filter {
                    it.totalHandContribution >= level &&
                        it.status != PlayerStatus.FOLDED &&
                        it.status != PlayerStatus.SITTING_OUT
                }
                .map { it.id }
                .toSet()

            if (sliceAmount > 0L) {
                if (slices.isNotEmpty() && (eligibleIds == slices.last().eligibleIds || eligibleIds.isEmpty())) {
                    val last = slices.removeAt(slices.lastIndex)
                    slices.add(last.copy(amount = last.amount + sliceAmount))
                } else if (eligibleIds.isEmpty()) {
                    // Fallback: all contributors folded before payout; allow any non-sitting-out contributor
                    val fallbackEligible = contributors
                        .filter { it.status != PlayerStatus.SITTING_OUT }
                        .map { it.id }
                        .toSet()
                    slices.add(RawSlice(sliceAmount, fallbackEligible))
                } else {
                    slices.add(RawSlice(sliceAmount, eligibleIds))
                }
            }
            previousLevel = level
        }

        // Preserve stable seat ordering for eligiblePlayerIds
        val seatOrder = players.associate { it.id to it.seatIndex }
        return slices.mapIndexed { index, slice ->
            val label = if (index == 0) "Hauptpot" else "Side-Pot $index"
            PotSegment(
                id = if (index == 0) "main_pot" else "side_pot_$index",
                name = label,
                amount = slice.amount,
                eligiblePlayerIds = slice.eligibleIds.sortedBy { seatOrder[it] ?: Int.MAX_VALUE }
            )
        }
    }

    /**
     * Splits [potAmount] equally among [winnerIds]. Any odd remainder chips are awarded
     * 1 chip at a time starting from the first winner clockwise left of [dealerSeatIndex].
     */
    fun calculateSplitPayout(
        potAmount: Long,
        winnerIds: List<String>,
        players: List<PlayerState>,
        dealerSeatIndex: Int
    ): Map<String, Long> {
        val uniqueWinners = winnerIds.distinct()
        if (potAmount <= 0L || uniqueWinners.isEmpty()) return emptyMap()

        val sortedBySeat = players.sortedBy { it.seatIndex }
        val maxSeat = (sortedBySeat.maxOfOrNull { it.seatIndex } ?: 0) + 1
        val clockwiseOrder = uniqueWinners.sortedBy { id ->
            val seat = players.firstOrNull { it.id == id }?.seatIndex ?: 0
            val offset = (seat - dealerSeatIndex + maxSeat) % maxSeat
            if (offset == 0) maxSeat else offset
        }

        val baseShare = potAmount / clockwiseOrder.size
        var remainder = potAmount % clockwiseOrder.size

        val payouts = linkedMapOf<String, Long>()
        for (winnerId in clockwiseOrder) {
            val extra = if (remainder > 0L) {
                remainder -= 1L
                1L
            } else {
                0L
            }
            payouts[winnerId] = baseShare + extra
        }
        return payouts
    }
}
