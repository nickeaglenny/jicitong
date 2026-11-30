package com.metrocommute.passadvisor

import com.metrocommute.passadvisor.core.model.HolidayPeriod
import com.metrocommute.passadvisor.core.model.HolidayTable
import java.time.LocalDate

object TestHolidayData {
    fun table2027(): HolidayTable = HolidayTable(
        version = "2027.1",
        generatedAt = LocalDate.of(2026, 11, 5),
        sourceName = "国务院办公厅关于2027年部分节假日安排的通知",
        sourceUrl = "https://www.gov.cn/zhengce/content/202611/content_7085101.htm",
        coverageStart = LocalDate.of(2026, 12, 1),
        coverageEnd = LocalDate.of(2027, 12, 31),
        periods = listOf(
            HolidayPeriod("元旦", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 3)),
            HolidayPeriod("春节", LocalDate.of(2027, 2, 5), LocalDate.of(2027, 2, 13)),
            HolidayPeriod("清明节", LocalDate.of(2027, 4, 3), LocalDate.of(2027, 4, 5)),
            HolidayPeriod("劳动节", LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 5)),
            HolidayPeriod("端午节", LocalDate.of(2027, 6, 9), LocalDate.of(2027, 6, 9)),
            HolidayPeriod("中秋节", LocalDate.of(2027, 9, 15), LocalDate.of(2027, 9, 15)),
            HolidayPeriod("国庆节", LocalDate.of(2027, 10, 1), LocalDate.of(2027, 10, 7)),
        ),
        makeupWorkdays = setOf(
            LocalDate.of(2027, 1, 31),
            LocalDate.of(2027, 2, 14),
            LocalDate.of(2027, 5, 8),
            LocalDate.of(2027, 9, 26),
            LocalDate.of(2027, 10, 9),
        ),
        notes = "test fixture",
    )
}