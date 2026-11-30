package com.metrocommute.passadvisor.data.calendar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

data class CalendarScanResult(
    val holidayDates: Map<LocalDate, String>,
    val workdayDates: Set<LocalDate>,
    val eventsScanned: Int,
    val calendarsScanned: Int,
)

/**
 * 只读扫描本机日历中的全天事件，识别“法定节假日”和“调休上班”。
 * 不写入、不上传，只读取标题和日期。
 */
class CalendarHolidayReader(private val context: Context) {

    fun hasPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CALENDAR,
    ) == PackageManager.PERMISSION_GRANTED

    suspend fun scan(from: LocalDate = LocalDate.now(), months: Long = 18): CalendarScanResult =
        withContext(Dispatchers.IO) {
            if (!hasPermission()) {
                throw SecurityException("未授予日历读取权限")
            }
            val to = from.plusMonths(months)
            val startMillis = from.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            val endMillis = to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

            var calendarsScanned = 0
            runCatching {
                context.contentResolver.query(
                    CalendarContract.Calendars.CONTENT_URI,
                    arrayOf(CalendarContract.Calendars._ID),
                    "${CalendarContract.Calendars.VISIBLE}=1",
                    null,
                    null,
                )?.use { cursor -> calendarsScanned = cursor.count }
            }

            val holidays = linkedMapOf<LocalDate, String>()
            val workdays = linkedSetOf<LocalDate>()
            var eventsScanned = 0

            val projection = arrayOf(
                CalendarContract.Events.TITLE,
                CalendarContract.Events.DTSTART,
                CalendarContract.Events.DTEND,
            )
            val selection = "${CalendarContract.Events.ALL_DAY}=1 AND " +
                "${CalendarContract.Events.DTSTART}>=? AND ${CalendarContract.Events.DTSTART}<?"
            val selectionArgs = arrayOf(startMillis.toString(), endMillis.toString())

            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${CalendarContract.Events.DTSTART} ASC",
            )?.use { cursor ->
                val titleIndex = cursor.getColumnIndexOrThrow(CalendarContract.Events.TITLE)
                val startIndex = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTSTART)
                val endIndex = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTEND)
                while (cursor.moveToNext()) {
                    eventsScanned += 1
                    val title = cursor.getString(titleIndex)?.trim().orEmpty()
                    if (title.isEmpty()) continue
                    val startMillisValue = cursor.getLong(startIndex)
                    val endMillisValue = if (cursor.isNull(endIndex)) {
                        startMillisValue + 86_400_000L
                    } else {
                        cursor.getLong(endIndex)
                    }
                    val startDate = millisToUtcDate(startMillisValue)
                    val endDate = millisToUtcDate(endMillisValue)
                    val lastDate = if (endDate.isAfter(startDate)) endDate.minusDays(1) else startDate

                    when {
                        isWorkdayTitle(title) -> {
                            var date = startDate
                            while (!date.isAfter(lastDate)) {
                                workdays += date
                                date = date.plusDays(1)
                            }
                        }
                        isHolidayTitle(title) -> {
                            var date = startDate
                            while (!date.isAfter(lastDate)) {
                                holidays.putIfAbsent(date, title)
                                date = date.plusDays(1)
                            }
                        }
                    }
                }
            }

            CalendarScanResult(
                holidayDates = holidays,
                workdayDates = workdays,
                eventsScanned = eventsScanned,
                calendarsScanned = calendarsScanned,
            )
        }

    private fun millisToUtcDate(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

    private fun isWorkdayTitle(title: String): Boolean =
        WORK_KEYWORDS.any { title.contains(it) }

    private fun isHolidayTitle(title: String): Boolean =
        HOLIDAY_KEYWORDS.any { title.contains(it) }

    companion object {
        private val WORK_KEYWORDS = listOf("调休上班", "补班", "上班", "工作日")
        private val HOLIDAY_KEYWORDS = listOf(
            "元旦", "春节", "除夕", "清明", "劳动节", "五一", "端午",
            "中秋", "国庆", "放假", "节假日", "公休", "Holiday",
        )
    }
}