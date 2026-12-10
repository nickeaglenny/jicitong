package com.metrocommute.passadvisor.core.planner

import com.metrocommute.passadvisor.TestHolidayData
import com.metrocommute.passadvisor.core.model.PassPackage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlannerEngineTest {
    private val engine = PlannerEngine()
    private val table = TestHolidayData.table2027()

    private fun input(
        planDate: LocalDate,
        fareCents: Int = 600,
        fixedPackage: PassPackage? = null,
    ) = PlannerInput(
        planDate = planDate,
        fareCents = fareCents,
        fixedPackage = fixedPackage,
        horizonDays = 180,
        searchDays = 90,
        convenienceCostCents = 500,
    )

    @Test
    fun `12月1日按计划买45次`() {
        val result = engine.plan(input(LocalDate.of(2026, 12, 1)), table)
        val purchase = assertNotNullAndGet(result.firstPurchase)
        assertEquals(PassPackage.RIDES_45, purchase.packageOption)
        assertEquals(LocalDate.of(2026, 12, 1), purchase.activationDate)
        assertEquals(LocalDate.of(2026, 12, 31), purchase.windowEnd)
        assertEquals(45, purchase.ridesUsed)
        assertEquals(0, purchase.ridesWasted)
        assertTrue(result.savingsCents > 0)
    }


    @Test
    fun `12月1的续购日应与1月1首购日一致`() {
        val dec1 = engine.plan(input(LocalDate.of(2026, 12, 1)), table)
        val jan1 = engine.plan(input(LocalDate.of(2027, 1, 1)), table)
        val first = assertNotNullAndGet(dec1.firstPurchase)
        val next = first.nextPurchase ?: error("missing next purchase")
        val jan1First = assertNotNullAndGet(jan1.firstPurchase)
        assertEquals(jan1First.activationDate, next.date)
        assertEquals(jan1First.packageOption, next.packageOption)
    }

    @Test
    fun `9元票价时45次票更划算`() {
        val result = engine.plan(input(LocalDate.of(2026, 12, 1), fareCents = 900), table)
        val purchase = assertNotNullAndGet(result.firstPurchase)
        assertEquals(PassPackage.RIDES_45, purchase.packageOption)
        assertEquals(LocalDate.of(2026, 12, 1), purchase.activationDate)
        assertEquals(45, purchase.ridesUsed)
        assertTrue(purchase.windowSavingsCents > 10_000)
        assertTrue(result.savingsCents > 50_000)
    }

    @Test
    fun `35次单票窗口节省不应高于45次`() {
        val result = engine.plan(input(LocalDate.of(2026, 12, 1)), table)
        val p35 = result.packageOptions.first { it.packageOption == PassPackage.RIDES_35 }
        val p45 = result.packageOptions.first { it.packageOption == PassPackage.RIDES_45 }
        assertTrue(p45.windowSavingsCents >= p35.windowSavingsCents)
    }

    @Test
    fun `春节前先买35次避免浪费`() {
        val result = engine.plan(input(LocalDate.of(2027, 1, 20)), table)
        val purchase = assertNotNullAndGet(result.firstPurchase)
        assertEquals(PassPackage.RIDES_35, purchase.packageOption)
        assertEquals(LocalDate.of(2027, 1, 20), purchase.activationDate)
        assertEquals(0, purchase.ridesWasted)
    }

    @Test
    fun `2月1日应等到春节后`() {
        val result = engine.plan(input(LocalDate.of(2027, 2, 1)), table)
        val purchase = assertNotNullAndGet(result.firstPurchase)
        assertEquals(PassPackage.RIDES_45, purchase.packageOption)
        assertEquals(LocalDate.of(2027, 2, 14), purchase.activationDate)
    }

    @Test
    fun `只买45次时春节前也会买`() {
        val result = engine.plan(
            input(LocalDate.of(2027, 1, 20), fixedPackage = PassPackage.RIDES_45),
            table,
        )
        val purchase = assertNotNullAndGet(result.firstPurchase)
        assertEquals(PassPackage.RIDES_45, purchase.packageOption)
        assertEquals(LocalDate.of(2027, 1, 20), purchase.activationDate)
        assertEquals(38, purchase.ridesUsed)
        assertEquals(7, purchase.ridesWasted)
        assertTrue(purchase.windowSavingsCents > 0)
    }

    @Test
    fun `推荐的票在票期内本身更省`() {
        val result = engine.plan(input(LocalDate.of(2027, 1, 20)), table)
        val purchase = assertNotNullAndGet(result.firstPurchase)
        assertTrue(purchase.windowSavingsCents > 0)
    }

    @Test
    fun `早于新票价执行日时自动顺延`() {
        val result = engine.plan(input(LocalDate.of(2026, 11, 1)), table)
        assertEquals(LocalDate.of(2026, 12, 1), result.startDate)
        assertTrue(result.planDateAdjusted)
    }

    @Test
    fun `3元票价不买计次票` () {
        val result = engine.plan(input(LocalDate.of(2026, 12, 1), fareCents = 300), table)
        assertNull(result.firstPurchase)
        assertEquals(0, result.savingsCents)
    }

    @Test
    fun `5元票价默认不买计次票`() {
        val result = engine.plan(input(LocalDate.of(2026, 12, 1), fareCents = 500), table)
        assertNull(result.firstPurchase)
    }

    @Test
    fun `本月累计按常规通勤估算`() {
        val result = engine.plan(input(LocalDate.of(2027, 1, 20)), table)
        assertEquals(13_860, result.initialSpentCents)
        assertTrue(result.initialSpentEstimated)
    }

    @Test
    fun `方案分段金额等于最优总成本`() {
        val result = engine.plan(input(LocalDate.of(2027, 1, 20)), table)
        val sum = result.segments.sumOf { segment ->
            when (segment) {
                is PlanSegment.Regular -> segment.costCents
                is PlanSegment.Pass -> segment.priceCents + segment.regularCostCents
            }
        }
        assertEquals(result.optimalCents, sum)
    }

    @Test
    fun `按计划日分析不等于空`() {
        val result = engine.plan(input(LocalDate.of(2027, 2, 1)), table)
        assertNotNull(result.requestedAnalysis)
        assertTrue(result.requestedAnalysis!!.deltaVsOptimalCents > 0)
    }

    private fun assertNotNullAndGet(value: PurchaseRecommendation?): PurchaseRecommendation {
        assertNotNull(value)
        return value!!
    }
}
