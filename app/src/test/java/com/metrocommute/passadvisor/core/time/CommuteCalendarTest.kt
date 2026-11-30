package com.metrocommute.passadvisor.core.time

import com.metrocommute.passadvisor.TestHolidayData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class CommuteCalendarTest {
    private val calendar = CommuteCalendar(
        workdays = setOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
        ),
        holidayTable = TestHolidayData.table2027(),
    )

    @Test
    fun `春节假期不上班`() {
        assertFalse(calendar.isCommuteDay(LocalDate.of(2027, 2, 5)))
        assertFalse(calendar.isCommuteDay(LocalDate.of(2027, 2, 8)))
        assertFalse(calendar.isCommuteDay(LocalDate.of(2027, 2, 13)))
    }

    @Test
    fun `调休上班日算通勤日`() {
        assertTrue(calendar.isCommuteDay(LocalDate.of(2027, 1, 31)))
        assertTrue(calendar.isCommuteDay(LocalDate.of(2027, 2, 14)))
        assertTrue(calendar.isCommuteDay(LocalDate.of(2027, 5, 8)))
        assertTrue(calendar.isCommuteDay(LocalDate.of(2027, 10, 9)))
    }

    @Test
    fun `普通周末不上班`() {
        assertFalse(calendar.isCommuteDay(LocalDate.of(2027, 1, 30)))
        assertFalse(calendar.isCommuteDay(LocalDate.of(2027, 2, 6)))
    }

    @Test
    fun `手动休息优先于调休上班`() {
        val day = LocalDate.of(2027, 2, 14)
        val custom = CommuteCalendar(
            workdays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
            holidayTable = TestHolidayData.table2027(),
            extraRestDays = setOf(day),
            extraWorkDays = setOf(day),
        )
        assertFalse(custom.isCommuteDay(day))
    }

    @Test
    fun `节假日名称`() {
        assertEquals("春节", calendar.holidayName(LocalDate.of(2027, 2, 6)))
    }
}