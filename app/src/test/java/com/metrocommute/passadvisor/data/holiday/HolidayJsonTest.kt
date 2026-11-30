package com.metrocommute.passadvisor.data.holiday

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class HolidayJsonTest {
    @Test
    fun `内置节假日JSON可以解析`() {
        val file = listOf(
            File("src/main/assets/holidays_cn.json"),
            File("app/src/main/assets/holidays_cn.json"),
        ).first { it.exists() }
        val table = HolidayJson.parse(file.readText())
        assertEquals("2027.1", table.version)
        assertEquals(7, table.periods.size)
        assertEquals(5, table.makeupWorkdays.size)
        assertTrue(table.isHoliday(LocalDate.of(2027, 2, 5)))
        assertTrue(table.isMakeupWorkday(LocalDate.of(2027, 2, 14)))
    }
}