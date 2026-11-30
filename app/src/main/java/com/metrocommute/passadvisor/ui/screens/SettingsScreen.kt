package com.metrocommute.passadvisor.ui.screens

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.metrocommute.passadvisor.BuildConfig
import com.metrocommute.passadvisor.core.model.PassPackage
import com.metrocommute.passadvisor.core.time.formatDateCn
import com.metrocommute.passadvisor.core.time.formatFullCn
import com.metrocommute.passadvisor.core.time.formatMonthDayCn
import com.metrocommute.passadvisor.ui.CalendarStatus
import com.metrocommute.passadvisor.ui.PlannerUiState
import com.metrocommute.passadvisor.ui.PlannerViewModel
import com.metrocommute.passadvisor.ui.components.BulletRow
import com.metrocommute.passadvisor.ui.components.JiciDatePickerDialog
import com.metrocommute.passadvisor.ui.components.OptionalYuanField
import com.metrocommute.passadvisor.ui.components.SectionCard
import com.metrocommute.passadvisor.ui.components.SectionHeader
import com.metrocommute.passadvisor.ui.components.SettingRow
import com.metrocommute.passadvisor.ui.components.ThinDivider
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

private enum class ExtraDayMode { REST, WORK }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: PlannerUiState,
    viewModel: PlannerViewModel,
    onOpenPrivacy: () -> Unit,
    onOpenAgreement: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val context = LocalContext.current
    val settings = state.settings
    var showExtraPicker by rememberSaveable { mutableStateOf(false) }
    var extraMode by remember { mutableStateOf(ExtraDayMode.REST) }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    var showCalendarRationale by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.syncCalendar() else viewModel.onCalendarPermissionDenied()
    }

    if (showExtraPicker) {
        JiciDatePickerDialog(
            initialDate = LocalDate.now(),
            onDismiss = { showExtraPicker = false },
            onConfirm = { date ->
                showExtraPicker = false
                if (extraMode == ExtraDayMode.REST) viewModel.addExtraRestDay(date) else viewModel.addExtraWorkDay(date)
            },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("清除本地数据？") },
            text = { Text("将删除本机保存的票价、通勤规律、额外日期等设置，并回到首次启动状态。此操作不可撤销。") },
            confirmButton = {
                Button(onClick = {
                    showClearDialog = false
                    viewModel.clearAllData()
                }) { Text("清除") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("取消") }
            },
        )
    }

    if (showCalendarRationale) {
        AlertDialog(
            onDismissRequest = { showCalendarRationale = false },
            title = { Text("读取本机日历") },
            text = {
                Text(
                    text = "只读取未来约 18 个月的全天事件标题和日期，用于识别法定节假日与调休上班日。" +
                        "读取仅在本机进行，不会上传、修改或删除日历。拒绝后仍可使用内置的国务院放假安排。",
                )
            },
            confirmButton = {
                Button(onClick = {
                    showCalendarRationale = false
                    if (viewModel.hasCalendarPermission()) {
                        viewModel.syncCalendar()
                    } else {
                        permissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                    }
                }) { Text("继续") }
            },
            dismissButton = {
                TextButton(onClick = { showCalendarRationale = false }) { Text("取消") }
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionCard {
                SectionHeader("通勤规律", "决定每月大约能坐多少次")
                Text("每周哪几天上班", style = MaterialTheme.typography.bodyMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DayOfWeek.entries.forEach { day ->
                        FilterChip(
                            selected = day in settings.workdays,
                            onClick = { viewModel.toggleWorkday(day) },
                            label = { Text(dayLabel(day)) },
                        )
                    }
                }
                ThinDivider()
                Text("每个通勤日乘几次", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..4).forEach { rides ->
                        FilterChip(
                            selected = settings.ridesPerCommuteDay == rides,
                            onClick = { viewModel.setRidesPerDay(rides) },
                            label = { Text("$rides 次") },
                        )
                    }
                }
                BulletRow("法定节假日和调休上班日已按国务院 2027 年安排自动处理；公司特殊排班可在下方补充。")
            }
        }

        item {
            SectionCard {
                SectionHeader("购票偏好")
                Text("计次票套餐", style = MaterialTheme.typography.bodyMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val options: List<PassPackage?> = listOf(null) + PassPackage.entries
                    options.forEach { packageOption ->
                        FilterChip(
                            selected = settings.fixedPackageRides == packageOption?.rides,
                            onClick = { viewModel.setFixedPackage(packageOption) },
                            label = { Text(if (packageOption == null) "自动" else "${packageOption.rides} 次") },
                        )
                    }
                }
                ThinDivider()
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "每次买票的麻烦成本：¥${settings.convenienceYuan}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "只影响“为几块钱换票值不值”的判断，不计入实际花费。默认 5 元。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = settings.convenienceYuan.toFloat(),
                        onValueChange = { viewModel.setConvenienceYuan(it.roundToInt()) },
                        valueRange = 0f..20f,
                        steps = 19,
                    )
                }
            }
        }

        item {
            SectionCard {
                SectionHeader("本月累计", "满 90 元后常规票 9 折")
                OptionalYuanField(
                    value = settings.monthlySpentOverrideYuan,
                    onValueChange = { viewModel.setMonthlySpentOverride(it) },
                )
                BulletRow("计次票购买金额和乘次不计入满额优惠；使用计次票期间不会累积 90 元。")
            }
        }

        item {
            SectionCard {
                SectionHeader("额外休息 / 上班日", "年假、出差、公司特殊排班")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(onClick = {
                        extraMode = ExtraDayMode.REST
                        showExtraPicker = true
                    }) { Text("添加休息日") }
                    TextButton(onClick = {
                        extraMode = ExtraDayMode.WORK
                        showExtraPicker = true
                    }) { Text("添加上班日") }
                }
                val extra = (settings.extraRestDays.map { it to true } +
                    settings.extraWorkDays.map { it to false }).sortedBy { it.first }
                if (extra.isEmpty()) {
                    Text(
                        text = "没有额外日期。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    extra.forEach { (date, rest) ->
                        SettingRow(
                            title = date.formatDateCn(),
                            subtitle = if (rest) "休息（不计通勤）" else "上班（计入通勤）",
                            trailing = {
                                IconButton(onClick = { viewModel.removeExtraDay(date) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "删除 ${date.formatFullCn()}")
                                }
                            },
                        )
                    }
                }
            }
        }

        item {
            SectionCard {
                SectionHeader("系统日历", "可选；只读取全天事件标题和日期")
                SettingRow(
                    title = "从系统日历补充节假日",
                    subtitle = when (state.calendarStatus) {
                        CalendarStatus.Disabled -> "未开启；内置数据已够用"
                        CalendarStatus.PermissionMissing -> "尚未授权日历"
                        CalendarStatus.Synced -> state.calendarSummary ?: "已读取"
                        CalendarStatus.Denied -> "未授权；继续用内置数据"
                        CalendarStatus.Error -> state.calendarSummary ?: "读取失败"
                    },
                    trailing = {
                        Switch(
                            checked = settings.calendarSyncEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) showCalendarRationale = true else viewModel.disableCalendarSync()
                            },
                        )
                    },
                )
                if (settings.calendarSyncEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { viewModel.syncCalendar() }) { Text("重新读取") }
                        TextButton(onClick = { viewModel.disableCalendarSync() }) { Text("关闭") }
                    }
                }
                if (state.calendarStatus == CalendarStatus.Denied || state.calendarStatus == CalendarStatus.Error) {
                    TextButton(onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                "package:${context.packageName}".toUri(),
                            ),
                        )
                    }) { Text("去系统设置") }
                }
                val detected = (
                    state.calendarHolidayDates.map { it to true } +
                        state.calendarWorkdayDates.map { it to false }
                    ).sortedBy { it.first }
                if (state.calendarStatus == CalendarStatus.Synced && detected.isNotEmpty()) {
                    Text(
                        text = "识别结果（前 12 条）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = detected.take(12).joinToString("、") { (date, rest) ->
                            date.formatMonthDayCn() + if (rest) "休" else "班"
                        } + if (detected.size > 12) "…" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                BulletRow("读取仅在本机进行，不会上传、修改或删除日历；拒绝不影响测算。")
            }
        }

        item {
            SectionCard {
                SectionHeader("数据与隐私")
                SettingRow(
                    title = "隐私政策",
                    onClick = onOpenPrivacy,
                    trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                )
                ThinDivider()
                SettingRow(
                    title = "用户协议",
                    onClick = onOpenAgreement,
                    trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                )
                ThinDivider()
                SettingRow(
                    title = "关于计次通",
                    onClick = onOpenAbout,
                    trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                )
                ThinDivider()
                SettingRow(
                    title = "清除本地数据",
                    subtitle = "删除票价、通勤规律、额外日期等本机设置",
                    onClick = { showClearDialog = true },
                    trailing = {
                        Text("清除", color = MaterialTheme.colorScheme.error)
                    },
                )
            }
        }

        item {
            Text(
                text = "计次通 ${BuildConfig.VERSION_NAME}（${BuildConfig.VERSION_CODE}）· 完全离线",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            )
        }
    }
}

private fun dayLabel(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "周一"
    DayOfWeek.TUESDAY -> "周二"
    DayOfWeek.WEDNESDAY -> "周三"
    DayOfWeek.THURSDAY -> "周四"
    DayOfWeek.FRIDAY -> "周五"
    DayOfWeek.SATURDAY -> "周六"
    DayOfWeek.SUNDAY -> "周日"
}
