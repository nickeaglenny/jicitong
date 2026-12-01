package com.metrocommute.passadvisor.data.holiday

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HolidayRemoteParserTest {
    private val json = """
        {
          "year": 2027,
          "papers": ["https://www.gov.cn/zhengce/content/2026-11/01/content_x.htm"],
          "days": [
            {"name":"元旦","date":"2027-01-01","isOffDay":true},
            {"name":"元旦","date":"2027-01-02","isOffDay":true},
            {"name":"元旦","date":"2027-01-03","isOffDay":true},
            {"name":"春节","date":"2027-02-05","isOffDay":true},
            {"name":"春节","date":"2027-02-06","isOffDay":true},
            {"name":"春节","date":"2027-02-14","isOffDay":false}
          ]
        }
    """.trimIndent()

    @Test
    fun `parses consecutive holidays and makeup workday`() {
        val table = HolidayRemoteParser.parse(listOf(json))
        assertEquals(2, table.periods.size)
        assertEquals("元旦", table.periods[0].name)
        assertEquals(LocalDate.of(2027, 1, 1), table.periods[0].start)
        assertEquals(LocalDate.of(2027, 1, 3), table.periods[0].endInclusive)
        assertEquals(3, table.periods[0].days)
        assertEquals(LocalDate.of(2027, 2, 5), table.periods[1].start)
        assertEquals(LocalDate.of(2027, 2, 6), table.periods[1].endInclusive)
        assertTrue(table.isMakeupWorkday(LocalDate.of(2027, 2, 14)))
        assertTrue(table.isHoliday(LocalDate.of(2027, 1, 2)))
        assertEquals(LocalDate.of(2027, 1, 1), table.coverageStart)
        assertEquals(LocalDate.of(2027, 12, 31), table.coverageEnd)
        assertEquals("2027（在线）", table.version)
    }

    @Test
    fun `cache encoding round trips`() {
        val table = HolidayRemoteParser.parse(listOf(json))
        val restored = HolidayJson.parse(HolidayJson.encode(table))
        assertEquals(table.periods, restored.periods)
        assertEquals(table.makeupWorkdays, restored.makeupWorkdays)
        assertEquals(table.sourceName, restored.sourceName)
    }
}
