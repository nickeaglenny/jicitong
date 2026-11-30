package com.metrocommute.passadvisor.core.planner

import com.metrocommute.passadvisor.core.model.PassPackage
import java.time.LocalDate

/** 一次测算的完整结果。金额单位均为分。 */
data class PlanResult(
    val startDate: LocalDate,
    val horizonEnd: LocalDate,
    val planDateAdjusted: Boolean,
    val startDateIsCommuteDay: Boolean,
    val startDateHolidayName: String?,
    val startDateIsMakeupWorkday: Boolean,
    val initialSpentCents: Int,
    val initialSpentEstimated: Boolean,
    val baselineCents: Int,
    val optimalCents: Int,
    val savingsCents: Int,
    val firstPurchase: PurchaseRecommendation?,
    val requestedAnalysis: RequestedAnalysis?,
    val packageOptions: List<PackageOption>,
    val segments: List<PlanSegment>,
    val warnings: List<PlanWarning>,
    val holidayTableVersion: String?,
    val holidayTableSource: String?,
    val coveredThrough: LocalDate?,
)

/** 推荐的下一次购票（首次或后续）。 */
data class PurchaseRecommendation(
    val activationDate: LocalDate,
    val activationIsMakeupWorkday: Boolean,
    val packageOption: PassPackage,
    val priceCents: Int,
    val validityDays: Int,
    val windowEnd: LocalDate,
    val ridesUsed: Int,
    val ridesWasted: Int,
    val regularRidesInWindow: Int,
    val regularCostInWindowCents: Int,
    val windowSavingsCents: Int,
    val purchaseWindowStart: LocalDate,
    val purchaseWindowEnd: LocalDate,
    val nextPurchase: NextPurchase?,
)

data class NextPurchase(
    val date: LocalDate,
    val packageOption: PassPackage,
    val priceCents: Int,
)

/** 按用户填写的计划日（或其后最近的上班日）激活时的情况。 */
data class RequestedAnalysis(
    val requestedDate: LocalDate,
    val packageOption: PassPackage,
    val windowEnd: LocalDate,
    val ridesUsed: Int,
    val ridesWasted: Int,
    val regularRidesInWindow: Int,
    val regularCostInWindowCents: Int,
    val windowSavingsCents: Int,
    val actualCostCents: Int,
    val savingsVsBaselineCents: Int,
    val deltaVsOptimalCents: Int,
)

/** 四档套餐各自的“最佳激活日”概览。 */
data class PackageOption(
    val packageOption: PassPackage,
    val bestDate: LocalDate?,
    val windowSavingsCents: Int,
    val ridesUsed: Int,
    val ridesWasted: Int,
    val isRecommended: Boolean,
)

sealed interface PlanSegment {
    val start: LocalDate
    val end: LocalDate

    data class Regular(
        override val start: LocalDate,
        override val end: LocalDate,
        val rides: Int,
        val costCents: Int,
    ) : PlanSegment

    data class Pass(
        override val start: LocalDate,
        override val end: LocalDate,
        val packageOption: PassPackage,
        val priceCents: Int,
        val ridesUsed: Int,
        val ridesWasted: Int,
        val regularCostCents: Int,
    ) : PlanSegment
}

enum class PlanWarningCode {
    PLAN_DATE_ADJUSTED,
    PLAN_DATE_NOT_COMMUTE,
    DATA_COVERAGE_PARTIAL,
    DATA_UNAVAILABLE,
    INITIAL_SPENT_ESTIMATED,
    FIXED_PACKAGE_NOT_BENEFICIAL,
    LOW_FARE,
}

data class PlanWarning(val code: PlanWarningCode, val message: String)
