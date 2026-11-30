package com.metrocommute.passadvisor.core.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 一段法定节假日（含首尾）。 */
data class HolidayPeriod(
    val name: String,
    val start: LocalDate,
    val endInclusive: LocalDate,
) {
    init {
        require(!endInclusive.isBefore(start)) { "节假日结束日不能早于开始日" }
    }

    val days: Int
        get() = ChronoUnit.DAYS.between(start, endInclusive).toInt() + 1

    operator fun contains(date: LocalDate): Boolean =
        !date.isBefore(start) && !date.isAfter(endInclusive)
}

/** 内置的国务院放假安排。日期为自然日，调休上班日单独列出。 */
data class HolidayTable(
    val version: String,
    val generatedAt: LocalDate,
    val sourceName: String,
    val sourceUrl: String,
    val coverageStart: LocalDate,
    val coverageEnd: LocalDate,
    val periods: List<HolidayPeriod>,
    val makeupWorkdays: Set<LocalDate>,
    val notes: String,
) {
    private val holidayByDate: Map<LocalDate, String> by lazy {
        buildMap {
            periods.forEach { period ->
                var date = period.start
                while (!date.isAfter(period.endInclusive)) {
                    put(date, period.name)
                    date = date.plusDays(1)
                }
            }
        }
    }

    fun holidayName(date: LocalDate): String? = holidayByDate[date]

    fun isHoliday(date: LocalDate): Boolean = holidayByDate.containsKey(date)

    fun isMakeupWorkday(date: LocalDate): Boolean = date in makeupWorkdays

    fun covers(date: LocalDate): Boolean =
        !date.isBefore(coverageStart) && !date.isAfter(coverageEnd)

    /** 返回 [from, from+days) 内与给定日期区间相交的节假日，按开始日排序。 */
    fun upcoming(from: LocalDate, days: Int): List<HolidayPeriod> {
        val end = from.plusDays(days.toLong())
        return periods
            .filter { !it.endInclusive.isBefore(from) && it.start.isBefore(end) }
            .sortedBy { it.start }
    }
}