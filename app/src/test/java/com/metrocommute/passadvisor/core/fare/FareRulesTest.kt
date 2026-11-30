package com.metrocommute.passadvisor.core.fare

import org.junit.Assert.assertEquals
import org.junit.Test

class FareRulesTest {
    @Test
    fun `满90元后后续票价9折`() {
        val rules = FareRules(600)
        val firstFifteen = rules.applyRides(0, 15)
        assertEquals(9_000, firstFifteen.costCents)
        assertEquals(9_000, firstFifteen.spentAfterCents)

        val next = rules.applyRides(9_000, 1)
        assertEquals(540, next.costCents)
        assertEquals(9_000, next.spentAfterCents)
    }

    @Test
    fun `跨过90元的那一程仍按原价`() {
        val rules = FareRules(600)
        val charge = rules.applyRides(8_400, 2)
        assertEquals(1_140, charge.costCents)
        assertEquals(9_000, charge.spentAfterCents)
    }

    @Test
    fun `低票价也按9折计算`() {
        val rules = FareRules(300)
        assertEquals(270, rules.rideCost(9_000))
        assertEquals(300, rules.rideCost(8_999))
    }
}