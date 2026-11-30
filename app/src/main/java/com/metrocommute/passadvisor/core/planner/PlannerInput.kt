package com.metrocommute.passadvisor.core.planner

import com.metrocommute.passadvisor.core.model.PassPackage
import java.time.DayOfWeek
import java.time.LocalDate

data class PlannerInput(
    val planDate: LocalDate,
    val fareCents: Int,
    val ridesPerCommuteDay: Int = 2,
    val workdays: Set<DayOfWeek> = setOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY,
    ),
    val extraRestDays: Set<LocalDate> = emptySet(),
    val extraWorkDays: Set<LocalDate> = emptySet(),
    val monthlySpentOverrideCents: Int? = null,
    val fixedPackage: PassPackage? = null,
    val convenienceCostCents: Int = 500,
    val horizonDays: Int = 180,
    val searchDays: Int = 90,
    // 官方：激活当日 + 之后 30 个自然日，共 31 个自然日（激活日也有效）。
    val validityDays: Int = 31,
    val tieToleranceCents: Int = 100,
    val fareEffectiveDate: LocalDate = LocalDate.of(2026, 12, 1),
) {
    init {
        require(fareCents in 100..5_000) { "单程票价应在 1—50 元之间" }
        require(ridesPerCommuteDay in 1..4) { "每个通勤日乘次应在 1—4 次之间" }
        require(workdays.isNotEmpty()) { "至少选择一个通勤日" }
        require(convenienceCostCents >= 0) { "购票麻烦成本不能为负" }
        require(horizonDays in 60..366) { "测算视界应在 60—366 天之间" }
        require(searchDays in 0..180) { "搜索范围应在 0—180 天之间" }
        require(validityDays in 1..31) { "计次票有效期应在 1—31 天之间" }
        require(tieToleranceCents >= 0)
        monthlySpentOverrideCents?.let { require(it in 0..100_000) }
    }

    val effectivePlanDate: LocalDate
        get() = if (planDate.isBefore(fareEffectiveDate)) fareEffectiveDate else planDate

    val packages: List<PassPackage>
        get() = fixedPackage?.let { listOf(it) } ?: PassPackage.entries
}