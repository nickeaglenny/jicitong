package com.metrocommute.passadvisor.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private val WEEKDAYS_CN = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

fun LocalDate.weekdayCn(): String = WEEKDAYS_CN[dayOfWeek.value - 1]

/** 例如：2026年12月1日 周二 */
fun LocalDate.formatFullCn(includeWeekday: Boolean = true): String {
    val base = "${year}年${monthValue}月${dayOfMonth}日"
    return if (includeWeekday) "$base ${weekdayCn()}" else base
}

/** 例如：12月1日 */
fun LocalDate.formatMonthDayCn(): String = "${monthValue}月${dayOfMonth}日"

/** 例如：12月1日 周二 */
fun LocalDate.formatMonthDayWeekCn(): String = "${formatMonthDayCn()} ${weekdayCn()}"

/** 例如：2026年12月1日 */
fun LocalDate.formatDateCn(): String = "${year}年${monthValue}月${dayOfMonth}日"

/** 区间文案：同月“2月5日—13日”，跨月“2月5日—3月1日”，跨年带年份。 */
fun formatDateRangeCn(start: LocalDate, endInclusive: LocalDate): String {
    if (start == endInclusive) return start.formatMonthDayCn()
    val sameYear = start.year == endInclusive.year
    val sameMonth = sameYear && start.month == endInclusive.month
    return when {
        sameMonth -> "${start.monthValue}月${start.dayOfMonth}日—${endInclusive.dayOfMonth}日"
        sameYear -> "${start.monthValue}月${start.dayOfMonth}日—${endInclusive.monthValue}月${endInclusive.dayOfMonth}日"
        else -> "${start.year}年${start.monthValue}月${start.dayOfMonth}日—${endInclusive.year}年${endInclusive.monthValue}月${endInclusive.dayOfMonth}日"
    }
}

/** Material3 DatePicker 使用 UTC 零点毫秒。 */
fun LocalDate.toUtcMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

fun utcMillisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()