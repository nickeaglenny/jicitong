package com.metrocommute.passadvisor.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.metrocommute.passadvisor.core.model.PassPackage
import com.metrocommute.passadvisor.core.planner.PlannerEngine
import com.metrocommute.passadvisor.core.planner.PlannerInput
import com.metrocommute.passadvisor.data.calendar.CalendarHolidayReader
import com.metrocommute.passadvisor.data.holiday.HolidayRepository
import com.metrocommute.passadvisor.data.settings.AppSettings
import com.metrocommute.passadvisor.data.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate

class PlannerViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsRepository = SettingsRepository(application)
    private val holidayRepository = HolidayRepository(application)
    private val calendarReader = CalendarHolidayReader(application)
    private val engine = PlannerEngine()

    private val _state = MutableStateFlow(PlannerUiState())
    val state: StateFlow<PlannerUiState> = _state.asStateFlow()

    private var computeJob: Job? = null

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val settings = settingsRepository.current()
        val table = holidayRepository.load()
        _state.update {
            it.copy(
                loading = false,
                settings = settings,
                holidayTable = table,
                consentRequired = !settings.consentGranted,
            )
        }
        if (settings.calendarSyncEnabled) {
            if (calendarReader.hasPermission()) {
                syncCalendar()
            } else {
                _state.update { it.copy(calendarStatus = CalendarStatus.PermissionMissing) }
                recompute()
            }
        } else {
            recompute()
        }
    }

    fun grantConsent() {
        val updated = _state.value.settings.copy(consentGranted = true)
        _state.update { it.copy(consentRequired = false, settings = updated) }
        viewModelScope.launch { settingsRepository.save(updated) }
        recompute()
    }

    fun setPlanDate(date: LocalDate) = updateSettings { it.copy(planDate = date) }

    fun setFareYuan(yuan: Int) = updateSettings { it.copy(fareYuan = yuan.coerceIn(1, 50)) }

    fun setRidesPerDay(rides: Int) = updateSettings { it.copy(ridesPerCommuteDay = rides.coerceIn(1, 4)) }

    fun toggleWorkday(day: DayOfWeek) {
        val current = _state.value.settings.workdays
        val next = if (day in current) current - day else current + day
        if (next.isNotEmpty()) {
            updateSettings { it.copy(workdays = next) }
        }
    }

    fun setMonthlySpentOverride(yuan: Int?) = updateSettings {
        it.copy(monthlySpentOverrideYuan = yuan?.coerceIn(0, 1_000))
    }

    fun setFixedPackage(packageOption: PassPackage?) = updateSettings {
        it.copy(fixedPackageRides = packageOption?.rides)
    }

    fun setConvenienceYuan(yuan: Int) = updateSettings {
        it.copy(convenienceYuan = yuan.coerceIn(0, 20))
    }

    fun addExtraRestDay(date: LocalDate) = updateSettings {
        it.copy(
            extraRestDays = it.extraRestDays + date,
            extraWorkDays = it.extraWorkDays - date,
        )
    }

    fun addExtraWorkDay(date: LocalDate) = updateSettings {
        it.copy(
            extraWorkDays = it.extraWorkDays + date,
            extraRestDays = it.extraRestDays - date,
        )
    }

    fun removeExtraDay(date: LocalDate) = updateSettings {
        it.copy(
            extraRestDays = it.extraRestDays - date,
            extraWorkDays = it.extraWorkDays - date,
        )
    }

    fun hasCalendarPermission(): Boolean = calendarReader.hasPermission()

    fun syncCalendar() {
        viewModelScope.launch {
            if (!calendarReader.hasPermission()) {
                _state.update { it.copy(calendarStatus = CalendarStatus.PermissionMissing) }
                return@launch
            }
            val settings = _state.value.settings.copy(calendarSyncEnabled = true)
            settingsRepository.save(settings)
            _state.update { it.copy(settings = settings) }
            runCatching { calendarReader.scan() }
                .onSuccess { scan ->
                    _state.update {
                        it.copy(
                            calendarStatus = CalendarStatus.Synced,
                            calendarHolidayDates = scan.holidayDates.keys,
                            calendarWorkdayDates = scan.workdayDates,
                            calendarSummary = "已读取 ${scan.calendarsScanned} 个日历 / ${scan.eventsScanned} 个全天事件\n" +
                                "识别 ${scan.holidayDates.size} 个节假日 / ${scan.workdayDates.size} 个调休上班日",
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            calendarStatus = CalendarStatus.Error,
                            calendarSummary = error.message ?: "读取日历失败",
                        )
                    }
                }
            recompute()
        }
    }

    fun disableCalendarSync() {
        val settings = _state.value.settings.copy(calendarSyncEnabled = false)
        _state.update {
            it.copy(
                settings = settings,
                calendarStatus = CalendarStatus.Disabled,
                calendarHolidayDates = emptySet(),
                calendarWorkdayDates = emptySet(),
                calendarSummary = null,
            )
        }
        viewModelScope.launch { settingsRepository.save(settings) }
        recompute()
    }

    fun onCalendarPermissionDenied() {
        val settings = _state.value.settings.copy(calendarSyncEnabled = false)
        _state.update {
            it.copy(
                settings = settings,
                calendarStatus = CalendarStatus.Denied,
                calendarSummary = "未授权日历，继续使用内置节假日数据。",
            )
        }
        viewModelScope.launch { settingsRepository.save(settings) }
        recompute()
    }

    fun clearAllData() {
        viewModelScope.launch {
            settingsRepository.clearAll()
            _state.update {
                PlannerUiState(
                    loading = false,
                    settings = AppSettings(),
                    holidayTable = it.holidayTable,
                    consentRequired = true,
                )
            }
        }
    }

    fun dismissError() = _state.update { it.copy(error = null) }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_state.value.settings)
        _state.update { it.copy(settings = updated) }
        viewModelScope.launch { settingsRepository.save(updated) }
        recompute()
    }

    private fun recompute() {
        computeJob?.cancel()
        computeJob = viewModelScope.launch {
            delay(60)
            val snapshot = _state.value
            val settings = snapshot.settings
            val includeCalendar = settings.calendarSyncEnabled
            val input = PlannerInput(
                planDate = settings.planDate,
                fareCents = settings.fareYuan * 100,
                ridesPerCommuteDay = settings.ridesPerCommuteDay,
                workdays = settings.workdays,
                extraRestDays = settings.extraRestDays +
                    if (includeCalendar) snapshot.calendarHolidayDates else emptySet(),
                extraWorkDays = settings.extraWorkDays +
                    if (includeCalendar) snapshot.calendarWorkdayDates else emptySet(),
                monthlySpentOverrideCents = settings.monthlySpentOverrideYuan?.times(100),
                fixedPackage = PassPackage.fromRides(settings.fixedPackageRides),
                convenienceCostCents = settings.convenienceYuan * 100,
                horizonDays = 180,
                searchDays = 90,
            )
            val result = withContext(Dispatchers.Default) {
                runCatching { engine.plan(input, snapshot.holidayTable) }
            }
            _state.update {
                result.fold(
                    onSuccess = { plan -> it.copy(result = plan, loading = false, error = null) },
                    onFailure = { error -> it.copy(error = error.message ?: "测算失败", loading = false) },
                )
            }
        }
    }
}
