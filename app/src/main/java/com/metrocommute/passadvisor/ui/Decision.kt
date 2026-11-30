package com.metrocommute.passadvisor.ui

import com.metrocommute.passadvisor.core.planner.PlanResult
import com.metrocommute.passadvisor.core.planner.PurchaseRecommendation

/** 首屏只回答一个问题：查询日该做什么。 */
sealed interface TodayDecision {
    data class Buy(val purchase: PurchaseRecommendation) : TodayDecision

    data class UseCard(val nextPurchase: PurchaseRecommendation) : TodayDecision

    data class NoPass(val message: String) : TodayDecision

    data class RestDay(
        val holidayName: String?,
        val nextPurchase: PurchaseRecommendation?,
    ) : TodayDecision
}

fun PlanResult.todayDecision(): TodayDecision {
    if (!startDateIsCommuteDay) {
        return TodayDecision.RestDay(
            holidayName = startDateHolidayName,
            nextPurchase = firstPurchase,
        )
    }
    val purchase = firstPurchase
        ?: return TodayDecision.NoPass("按当前票价和通勤规律，未来一段时间计次票不划算。")
    return if (purchase.activationDate == startDate) {
        TodayDecision.Buy(purchase)
    } else {
        TodayDecision.UseCard(purchase)
    }
}