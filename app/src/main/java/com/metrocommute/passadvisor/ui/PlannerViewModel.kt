package com.metrocommute.passadvisor.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.metrocommute.passadvisor.core.model.PassPackage
import com.metrocommute.passadvisor.core.planner.PlannerEngine
import com.metrocommute.passadvisor.core.planner.PlannerInput
import com.metrocommute.passadvisor.core.time.formatDateCn
import com.metrocommute.passadvisor.data.holiday.HolidayRemoteRepository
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
    private val remoteHolidayRepository = HolidayRemoteRepository()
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
        recompute()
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

    /** 只在用户主动点击时联网；失败继续使用当前/内置数据。 */
    fun checkHolidayUpdate() {
        if (_state.value.holidayUpdateStatus == HolidayUpdateStatus.Loading) return
        val year = _state.value.settings.planDate.year
        _state.update {
            it.copy(
                holidayUpdateStatus = HolidayUpdateStatus.Loading,
                holidayUpdateMessage = null,
            )
        }
        viewModelScope.launch {
            remoteHolidayRepository.fetch(year)
                .onSuccess { table ->
                    val saved = holidayRepository.saveRemote(table)
                    _state.update {
                        it.copy(
                            holidayTable = table,
                            holidayUpdateStatus = HolidayUpdateStatus.Success,
                            holidayUpdateMessage = if (saved) {
                                "已更新 ${table.version}，覆盖 ${table.coverageStart.formatDateCn()} 至 ${table.coverageEnd.formatDateCn()}"
                            } else {
                                "已取得 ${table.version}，但缓存写入失败；本次可用，重启后可能回退"
                            },
                        )
                    }
                    recompute()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            holidayUpdateStatus = HolidayUpdateStatus.Error,
                            holidayUpdateMessage = "更新失败：${error.message ?: "网络不可用"}；继续使用当前数据",
                        )
                    }
                }
        }
    }

    fun resetHolidayData() {
        viewModelScope.launch {
            val bundled = holidayRepository.clearRemote()
            _state.update {
                it.copy(
                    holidayTable = bundled,
                    holidayUpdateStatus = HolidayUpdateStatus.Idle,
                    holidayUpdateMessage = "已恢复内置节假日数据",
                )
            }
            recompute()
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            settingsRepository.clearAll()
            val bundled = holidayRepository.clearRemote()
            _state.update {
                PlannerUiState(
                    loading = false,
                    settings = AppSettings(),
                    holidayTable = bundled,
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
            val input = PlannerInput(
                planDate = settings.planDate,
                fareCents = settings.fareYuan * 100,
                ridesPerCommuteDay = settings.ridesPerCommuteDay,
                workdays = settings.workdays,
                extraRestDays = settings.extraRestDays,
                extraWorkDays = settings.extraWorkDays,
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
