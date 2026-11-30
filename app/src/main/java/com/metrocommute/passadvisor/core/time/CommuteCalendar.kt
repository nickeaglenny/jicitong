package com.metrocommute.passadvisor.core.time

import com.metrocommute.passadvisor.core.model.HolidayPeriod
import com.metrocommute.passadvisor.core.model.HolidayTable
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * 通勤日历。优先级：手动休息 > 手动上班 > 国务院节假日/调休 > 每周固定工作日。
 */
class CommuteCalendar(
    val workdays: Set<DayOfWeek>,
    val holidayTable: HolidayTable?,
    val extraRestDays: Set<LocalDate> = emptySet(),
    val extraWorkDays: Set<LocalDate> = emptySet(),
) {
    init {
        require(workdays.isNotEmpty()) { "至少选择一个通勤日" }
    }

    fun isCommuteDay(date: LocalDate): Boolean {
        if (date in extraRestDays) return false
        if (date in extraWorkDays) return true
        holidayTable?.let { table ->
            if (table.isHoliday(date)) return false
            if (table.isMakeupWorkday(date)) return true
        }
        return date.dayOfWeek in workdays
    }

    fun holidayName(date: LocalDate): String? = holidayTable?.holidayName(date)

    fun isMakeupWorkday(date: LocalDate): Boolean = holidayTable?.isMakeupWorkday(date) == true

    fun hasOfficialCoverage(date: LocalDate): Boolean = holidayTable?.covers(date) == true

    fun upcomingHolidays(from: LocalDate, days: Int): List<HolidayPeriod> =
        holidayTable?.upcoming(from, days).orEmpty()
}