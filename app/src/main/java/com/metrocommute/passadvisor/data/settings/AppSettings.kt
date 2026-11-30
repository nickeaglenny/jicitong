package com.metrocommute.passadvisor.data.settings

import java.time.DayOfWeek
import java.time.LocalDate

data class AppSettings(
    val consentGranted: Boolean = false,
    val planDate: LocalDate = defaultPlanDate(),
    val fareYuan: Int = 6,
    val ridesPerCommuteDay: Int = 2,
    val workdays: Set<DayOfWeek> = DEFAULT_WORKDAYS,
    val monthlySpentOverrideYuan: Int? = null,
    val fixedPackageRides: Int? = null,
    val convenienceYuan: Int = 5,
    val calendarSyncEnabled: Boolean = false,
    val extraRestDays: Set<LocalDate> = emptySet(),
    val extraWorkDays: Set<LocalDate> = emptySet(),
) {
    companion object {
        val DEFAULT_WORKDAYS: Set<DayOfWeek> = setOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
        )

        fun defaultPlanDate(): LocalDate = maxOf(LocalDate.now(), LocalDate.of(2026, 12, 1))
    }
}