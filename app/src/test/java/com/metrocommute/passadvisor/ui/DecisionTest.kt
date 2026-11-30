package com.metrocommute.passadvisor.ui

import com.metrocommute.passadvisor.TestHolidayData
import com.metrocommute.passadvisor.core.planner.PlannerEngine
import com.metrocommute.passadvisor.core.planner.PlannerInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DecisionTest {
    private val engine = PlannerEngine()
    private val table = TestHolidayData.table2027()

    private fun plan(date: LocalDate, fareCents: Int = 600) = engine.plan(
        PlannerInput(
            planDate = date,
            fareCents = fareCents,
            horizonDays = 180,
            searchDays = 90,
            convenienceCostCents = 500,
        ),
        table,
    )

    @Test
    fun `12月1日应该买45次`() {
        val decision = plan(LocalDate.of(2026, 12, 1)).todayDecision()
        assertTrue(decision is TodayDecision.Buy)
        assertEquals(45, (decision as TodayDecision.Buy).purchase.packageOption.rides)
    }

    @Test
    fun `2月1日应该先用交通卡`() {
        val decision = plan(LocalDate.of(2027, 2, 1)).todayDecision()
        assertTrue(decision is TodayDecision.UseCard)
        assertEquals(LocalDate.of(2027, 2, 14), (decision as TodayDecision.UseCard).nextPurchase.activationDate)
    }

    @Test
    fun `周六返回休息日决策`() {
        val decision = plan(LocalDate.of(2026, 12, 5)).todayDecision()
        assertTrue(decision is TodayDecision.RestDay)
    }

    @Test
    fun `3元票价返回不买决策`() {
        val decision = plan(LocalDate.of(2026, 12, 1), fareCents = 300).todayDecision()
        assertTrue(decision is TodayDecision.NoPass)
    }
}