package com.metrocommute.passadvisor.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrocommute.passadvisor.BuildConfig
import com.metrocommute.passadvisor.core.model.PassPackage
import com.metrocommute.passadvisor.core.time.formatDateCn
import com.metrocommute.passadvisor.core.time.formatFullCn
import com.metrocommute.passadvisor.core.time.formatMonthDayCn
import com.metrocommute.passadvisor.ui.HolidayUpdateStatus
import com.metrocommute.passadvisor.ui.PlannerUiState
import com.metrocommute.passadvisor.ui.PlannerViewModel
import com.metrocommute.passadvisor.ui.components.BulletRow
import com.metrocommute.passadvisor.ui.components.JiciDatePickerDialog
import com.metrocommute.passadvisor.ui.components.NumberField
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
    val settings = state.settings
    var showExtraPicker by rememberSaveable { mutableStateOf(false) }
    var extraMode by remember { mutableStateOf(ExtraDayMode.REST) }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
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
            text = { Text("将删除本机保存的票价、通勤规律、额外日期、已缓存的在线节假日数据，并回到首次启动状态。此操作不可撤销。") },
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionCard {
                SectionHeader("通勤规律", "决定每月大约能坐多少次")
                NumberField(
                    value = settings.fareYuan,
                    onValueChange = viewModel::setFareYuan,
                    range = 1..50,
                    label = "单程常规票价",
                    suffix = "元",
                )
                ThinDivider()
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
                BulletRow("法定节假日和调休上班日按当前节假日数据自动处理；公司特殊排班可在下方补充。")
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
                SectionHeader("节假日数据", "默认内置；只在点击时联网")
                val table = state.holidayTable
                if (table == null) {
                    Text(
                        text = "未找到内置节假日数据，测算会按普通周末处理。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Text(
                        text = "当前 ${table.version} · ${table.sourceName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "覆盖 ${table.coverageStart.formatDateCn()} 至 ${table.coverageEnd.formatDateCn()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ThinDivider()
                if (state.holidayUpdateStatus == HolidayUpdateStatus.Loading) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("正在连接 CDN 检查更新…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                state.holidayUpdateMessage?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.holidayUpdateStatus == HolidayUpdateStatus.Error) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { viewModel.checkHolidayUpdate() },
                        enabled = state.holidayUpdateStatus != HolidayUpdateStatus.Loading,
                    ) { Text("检查更新") }
                    TextButton(onClick = { viewModel.resetHolidayData() }) { Text("恢复内置数据") }
                }
                BulletRow("在线更新只访问 jsDelivr/Fastly 获取节假日 JSON；不发送票价、日期或通勤规律。")
                BulletRow("数据来自 holiday-cn（MIT，社区维护），原始依据为国务院公告；失败时继续使用当前/内置数据。")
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
                text = "计次通 ${BuildConfig.VERSION_NAME}（${BuildConfig.VERSION_CODE}）· 内置数据 + 可选在线更新",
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
