package com.metrocommute.passadvisor.ui

import com.metrocommute.passadvisor.core.model.HolidayTable
import com.metrocommute.passadvisor.core.planner.PlanResult
import com.metrocommute.passadvisor.data.settings.AppSettings
enum class HolidayUpdateStatus {
    Idle,
    Loading,
    Success,
    Error,
}

data class PlannerUiState(
    val loading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val holidayTable: HolidayTable? = null,
    val result: PlanResult? = null,
    val holidayUpdateStatus: HolidayUpdateStatus = HolidayUpdateStatus.Idle,
    val holidayUpdateMessage: String? = null,
    val consentRequired: Boolean = false,
    val error: String? = null,
)
