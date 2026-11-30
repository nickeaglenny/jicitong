package com.metrocommute.passadvisor.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalDate

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private val store = context.settingsDataStore

    val settings: Flow<AppSettings> = store.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map(::toSettings)

    suspend fun current(): AppSettings = settings.first()

    suspend fun save(settings: AppSettings) {
        store.edit { preferences ->
            preferences[KEY_CONSENT] = settings.consentGranted
            preferences[KEY_PLAN_DATE] = settings.planDate.toEpochDay()
            preferences[KEY_FARE] = settings.fareYuan
            preferences[KEY_RIDES] = settings.ridesPerCommuteDay
            preferences[KEY_WORKDAYS] = settings.workdays.sortedBy { it.value }.joinToString(",") { it.value.toString() }
            preferences[KEY_SPENT_OVERRIDE] = settings.monthlySpentOverrideYuan ?: NO_VALUE
            preferences[KEY_FIXED_PACKAGE] = settings.fixedPackageRides ?: NO_VALUE
            preferences[KEY_CONVENIENCE] = settings.convenienceYuan
            preferences[KEY_CALENDAR_SYNC] = settings.calendarSyncEnabled
            preferences[KEY_EXTRA_REST] = settings.extraRestDays.sorted().joinToString(",") { it.toEpochDay().toString() }
            preferences[KEY_EXTRA_WORK] = settings.extraWorkDays.sorted().joinToString(",") { it.toEpochDay().toString() }
        }
    }

    suspend fun setConsent(granted: Boolean) {
        store.edit { it[KEY_CONSENT] = granted }
    }

    suspend fun clearAll() {
        store.edit { it.clear() }
    }

    private fun toSettings(preferences: Preferences): AppSettings {
        val defaults = AppSettings()
        val planEpoch = preferences[KEY_PLAN_DATE] ?: defaults.planDate.toEpochDay()
        val workdayValues = preferences[KEY_WORKDAYS]
            ?.split(',')
            ?.mapNotNull { it.toIntOrNull() }
            ?.mapNotNull { value -> DayOfWeek.entries.firstOrNull { it.value == value } }
            ?.toSet()
            .orEmpty()
        val spentOverride = preferences[KEY_SPENT_OVERRIDE] ?: NO_VALUE
        val fixedPackage = preferences[KEY_FIXED_PACKAGE] ?: NO_VALUE
        return AppSettings(
            consentGranted = preferences[KEY_CONSENT] ?: defaults.consentGranted,
            planDate = LocalDate.ofEpochDay(planEpoch),
            fareYuan = preferences[KEY_FARE] ?: defaults.fareYuan,
            ridesPerCommuteDay = preferences[KEY_RIDES] ?: defaults.ridesPerCommuteDay,
            workdays = if (workdayValues.isEmpty()) defaults.workdays else workdayValues,
            monthlySpentOverrideYuan = spentOverride.takeIf { it >= 0 },
            fixedPackageRides = fixedPackage.takeIf { it > 0 },
            convenienceYuan = preferences[KEY_CONVENIENCE] ?: defaults.convenienceYuan,
            calendarSyncEnabled = preferences[KEY_CALENDAR_SYNC] ?: defaults.calendarSyncEnabled,
            extraRestDays = parseDates(preferences[KEY_EXTRA_REST]),
            extraWorkDays = parseDates(preferences[KEY_EXTRA_WORK]),
        )
    }

    private fun parseDates(value: String?): Set<LocalDate> =
        value
            ?.split(',')
            ?.mapNotNull { it.toLongOrNull() }
            ?.map(LocalDate::ofEpochDay)
            ?.toSet()
            .orEmpty()

    companion object {
        private const val NO_VALUE = -1
        private val KEY_CONSENT = booleanPreferencesKey("consent_granted")
        private val KEY_PLAN_DATE = longPreferencesKey("plan_date_epoch_day")
        private val KEY_FARE = intPreferencesKey("fare_yuan")
        private val KEY_RIDES = intPreferencesKey("rides_per_day")
        private val KEY_WORKDAYS = stringPreferencesKey("workdays")
        private val KEY_SPENT_OVERRIDE = intPreferencesKey("monthly_spent_override_yuan")
        private val KEY_FIXED_PACKAGE = intPreferencesKey("fixed_package_rides")
        private val KEY_CONVENIENCE = intPreferencesKey("convenience_yuan")
        private val KEY_CALENDAR_SYNC = booleanPreferencesKey("calendar_sync_enabled")
        private val KEY_EXTRA_REST = stringPreferencesKey("extra_rest_days")
        private val KEY_EXTRA_WORK = stringPreferencesKey("extra_work_days")
    }
}
