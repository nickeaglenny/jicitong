package com.metrocommute.passadvisor.core.fare

import kotlin.math.min

/**
 * 上海地铁常规票计费规则（2026-12-01 起）：
 * 同一支付渠道、同一自然月累计满 90 元后，后续票价 9 折。
 * 计次票购买金额与乘次均不计入满额累计。
 */
class FareRules(val fareCents: Int) {
    init {
        require(fareCents in 100..5_000) { "单程票价应在 1—50 元之间" }
    }

    val discountedFareCents: Int = fareCents * DISCOUNT_NUMERATOR / DISCOUNT_DENOMINATOR

    fun rideCost(spentBeforeCents: Int): Int =
        if (spentBeforeCents >= THRESHOLD_CENTS) discountedFareCents else fareCents

    fun applyRide(spentBeforeCents: Int): RideCharge {
        val cost = rideCost(spentBeforeCents)
        return RideCharge(
            costCents = cost,
            spentAfterCents = min(THRESHOLD_CENTS, spentBeforeCents + cost),
        )
    }

    fun applyRides(spentBeforeCents: Int, rideCount: Int): DayCharge {
        require(rideCount >= 0)
        var spent = spentBeforeCents
        var cost = 0
        repeat(rideCount) {
            val charge = applyRide(spent)
            cost += charge.costCents
            spent = charge.spentAfterCents
        }
        return DayCharge(costCents = cost, spentAfterCents = spent, rides = rideCount)
    }

    /** DP 只需要知道是否达到 90 元，超过部分对后续折扣没有影响。 */
    fun spentState(actualSpentCents: Int): Int = min(THRESHOLD_CENTS, actualSpentCents)

    companion object {
        const val THRESHOLD_CENTS = 9_000
        const val DISCOUNT_NUMERATOR = 9
        const val DISCOUNT_DENOMINATOR = 10
    }
}

data class RideCharge(val costCents: Int, val spentAfterCents: Int)

data class DayCharge(val costCents: Int, val spentAfterCents: Int, val rides: Int)