package com.metrocommute.passadvisor.ui

import com.metrocommute.passadvisor.core.model.HolidayTable
import com.metrocommute.passadvisor.core.planner.PlanResult
import com.metrocommute.passadvisor.data.settings.AppSettings
import java.time.LocalDate

enum class CalendarStatus {
    Disabled,
    PermissionMissing,
    Synced,
    Denied,
    Error,
}

data class PlannerUiState(
    val loading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val holidayTable: HolidayTable? = null,
    val result: PlanResult? = null,
    val calendarStatus: CalendarStatus = CalendarStatus.Disabled,
    val calendarHolidayDates: Set<LocalDate> = emptySet(),
    val calendarWorkdayDates: Set<LocalDate> = emptySet(),
    val calendarSummary: String? = null,
    val consentRequired: Boolean = false,
    val error: String? = null,
)