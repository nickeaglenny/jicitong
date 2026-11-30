package com.metrocommute.passadvisor.ui.screens

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.metrocommute.passadvisor.core.model.PassPackage
import com.metrocommute.passadvisor.core.planner.PlanResult
import com.metrocommute.passadvisor.core.planner.PlanSegment
import com.metrocommute.passadvisor.core.planner.PurchaseRecommendation
import com.metrocommute.passadvisor.core.time.formatDateRangeCn
import com.metrocommute.passadvisor.core.time.formatDateCn
import com.metrocommute.passadvisor.core.time.formatMonthDayCn
import com.metrocommute.passadvisor.core.time.formatMonthDayWeekCn
import com.metrocommute.passadvisor.core.time.formatFullCn
import com.metrocommute.passadvisor.ui.CalendarStatus
import com.metrocommute.passadvisor.ui.PlannerUiState
import com.metrocommute.passadvisor.ui.PlannerViewModel
import com.metrocommute.passadvisor.ui.components.BulletRow
import com.metrocommute.passadvisor.ui.components.DatePickerField
import com.metrocommute.passadvisor.ui.components.JiciDatePickerDialog
import com.metrocommute.passadvisor.ui.components.KeyValueRow
import com.metrocommute.passadvisor.ui.components.NumberField
import com.metrocommute.passadvisor.ui.components.OptionalYuanField
import com.metrocommute.passadvisor.ui.components.Pill
import com.metrocommute.passadvisor.ui.components.SectionCard
import com.metrocommute.passadvisor.ui.components.SectionHeader
import com.metrocommute.passadvisor.ui.components.SettingRow
import com.metrocommute.passadvisor.ui.components.ThinDivider
import com.metrocommute.passadvisor.ui.formatPerRide
import com.metrocommute.passadvisor.ui.formatYuan
import com.metrocommute.passadvisor.ui.formatYuanWithSymbol
import kotlin.math.roundToInt

import androidx.compose.material3.Icon
import com.metrocommute.passadvisor.core.model.HolidayTable
import com.metrocommute.passadvisor.data.settings.AppSettings
import com.metrocommute.passadvisor.ui.TodayDecision
import com.metrocommute.passadvisor.ui.todayDecision
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun PlannerScreen(
    state: PlannerUiState,
    viewModel: PlannerViewModel,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showDetails by rememberSaveable { mutableStateOf(false) }
    var showCalendarRationale by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    val displayDate = state.result?.startDate ?: state.settings.planDate
    val planDateAdjusted = state.result?.planDateAdjusted == true

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.syncCalendar() else viewModel.onCalendarPermissionDenied()
    }

    if (showDatePicker) {
        JiciDatePickerDialog(
            initialDate = displayDate,
            onDismiss = { showDatePicker = false },
            onConfirm = { date ->
                showDatePicker = false
                viewModel.setPlanDate(date)
            },
        )
    }

    if (showCalendarRationale) {
        AlertDialog(
            onDismissRequest = { showCalendarRationale = false },
            title = { Text("读取本机日历") },
            text = {
                Text(
                    text = "计次通只读取本机日历中未来约 18 个月的全天事件标题与日期，用于识别法定节假日和调休上班日。" +
                        "读取仅在本机进行，不会上传、修改或删除日历。你可以拒绝，内置的国务院放假安排仍可正常使用。",
                )
            },
            confirmButton = {
                Button(onClick = {
                    showCalendarRationale = false
                    if (viewModel.hasCalendarPermission()) viewModel.syncCalendar() else permissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                }) { Text("继续") }
            },
            dismissButton = { TextButton(onClick = { showCalendarRationale = false }) { Text("取消") } },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            DateQueryCard(
                date = displayDate,
                today = today,
                adjusted = planDateAdjusted,
                onPickDate = { showDatePicker = true },
                onToday = { viewModel.setPlanDate(today) },
            )
        }
        item {
            val result = state.result
            if (result == null) {
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("正在计算…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                DecisionCard(
                    result = result,
                    holidayTable = state.holidayTable,
                    onMarkWorkday = viewModel::addExtraWorkDay,
                )
            }
        }
        state.error?.let { message ->
            item {
                SectionCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                    Text("测算失败：$message", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        state.result?.let { result ->
            item { SettingsSummary(settings = state.settings, onOpenSettings = onOpenSettings) }
            item {
                TextButton(onClick = { showDetails = !showDetails }) {
                    Text(if (showDetails) "收起详细方案" else "详细方案与原因")
                }
            }
            if (showDetails) {
                item { WhyCard(state = state, result = result) }
                item { ComparisonCard(result = result) }
                item { TimelineCard(result = result) }
                item {
                    HolidayCard(
                        state = state,
                        viewModel = viewModel,
                        onOpenSettings = onOpenSettings,
                        onRequestCalendar = { showCalendarRationale = true },
                        onOpenAppSettings = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    "package:${context.packageName}".toUri(),
                                ),
                            )
                        },
                    )
                }
                if (result.warnings.isNotEmpty()) item { WarningCard(result) }
            }
        }
        item {
            Text(
                text = "计次通是个人测算工具，与上海申通地铁集团无关联。票价与优惠以官方公告为准。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun DateQueryCard(
    date: LocalDate,
    today: LocalDate,
    adjusted: Boolean,
    onPickDate: () -> Unit,
    onToday: () -> Unit,
) {
    val isToday = date == today
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        onClick = onPickDate,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (isToday) "今天" else "查询日期", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text("改日期", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                text = if (date.year == today.year) date.formatMonthDayWeekCn() else date.formatFullCn(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            if (!isToday && !adjusted) {
                TextButton(onClick = onToday) { Text("回到今天") }
            }
            if (adjusted) {
                Text(
                    text = "新票价自 2026 年 12 月 1 日起，已按该日计算",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

@Composable
private fun DecisionCard(
    result: PlanResult,
    holidayTable: HolidayTable?,
    onMarkWorkday: (LocalDate) -> Unit,
) {
    val decision = result.todayDecision()
    val isToday = result.startDate == LocalDate.now()
    val isBuy = decision is TodayDecision.Buy
    val background = if (isBuy) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    SectionCard(containerColor = background) {
        Text(
            text = if (isToday) "今天" else result.startDate.formatFullCn(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val headline = when (decision) {
            is TodayDecision.Buy -> "买 ${decision.purchase.packageOption.rides} 次卡并激活"
            is TodayDecision.UseCard, is TodayDecision.NoPass -> "用交通卡"
            is TodayDecision.RestDay -> "这天不用通勤"
        }
        Text(headline, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        when (decision) {
            is TodayDecision.Buy -> {
                ThinDivider()
                val purchase = decision.purchase
                Text(
                    text = "票期至 ${purchase.windowEnd.formatMonthDayCn()} · 用 ${purchase.ridesUsed} 次，剩 ${purchase.ridesWasted} 次",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (purchase.windowSavingsCents > 0) {
                    Text(
                        text = "票期内比交通卡省 ${formatYuanWithSymbol(purchase.windowSavingsCents)}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                purchase.nextPurchase?.let {
                    Text(
                        text = "下次续购：${it.date.formatMonthDayCn()} 买 ${it.packageOption.rides} 次",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            is TodayDecision.UseCard -> NextPurchaseBlock(result, decision.nextPurchase, holidayTable)
            is TodayDecision.NoPass -> {
                ThinDivider()
                Text("暂不建议买计次票", style = MaterialTheme.typography.titleMedium)
                Text("按当前票价和通勤规律，未来一段时间计次票不划算。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            is TodayDecision.RestDay -> {
                ThinDivider()
                Text(
                    text = if (decision.holidayName != null) "按内置日历，这天是${decision.holidayName}假期。" else "按内置日历，这天是休息日。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                decision.nextPurchase?.let { NextPurchaseBlock(result, it, holidayTable, showDivider = false, showCardRange = false) }
                    ?: Text("暂时没有更划算的激活日。", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { onMarkWorkday(result.startDate) }) {
                    Text("这天要上班？标记为上班日")
                }
            }
        }
    }
}

@Composable
private fun NextPurchaseBlock(
    result: PlanResult,
    next: PurchaseRecommendation,
    holidayTable: HolidayTable?,
    showDivider: Boolean = true,
    showCardRange: Boolean = true,
) {
    if (showDivider) ThinDivider()
    val days = ChronoUnit.DAYS.between(result.startDate, next.activationDate)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column {
            Text("还要", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${days}天", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(next.activationDate.formatMonthDayWeekCn(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            if (next.activationIsMakeupWorkday) {
                Text("调休上班", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Text("买 ${next.packageOption.rides} 次卡并激活", style = MaterialTheme.typography.titleMedium)
        }
    }
    if (showCardRange) {
        Text(
            text = "${result.startDate.formatMonthDayCn()}—${next.activationDate.minusDays(1).formatMonthDayCn()}：通勤时用交通卡",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val waitingHolidays = holidayTable?.periods.orEmpty().filter {
        !it.endInclusive.isBefore(result.startDate) && it.start.isBefore(next.activationDate)
    }
    if (waitingHolidays.isNotEmpty()) {
        val names = waitingHolidays.joinToString("、") { it.name }
        val daysOff = waitingHolidays.sumOf { it.days }
        Text(
            text = "避开${names}${daysOff}天假；${next.activationDate.formatMonthDayCn()}票期能用${next.ridesUsed}次。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Text(
            text = "${next.activationDate.formatMonthDayCn()}票期能用${next.ridesUsed}次，剩${next.ridesWasted}次。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsSummary(settings: AppSettings, onOpenSettings: () -> Unit) {
    val packageLabel = settings.fixedPackageRides?.let { "${it}次" } ?: "自动"
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${settings.fareYuan}元/次 · ${settings.ridesPerCommuteDay}次/工作日 · $packageLabel",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onOpenSettings) { Text("设置") }
    }
}

@Composable
private fun WhyCard(state: PlannerUiState, result: PlanResult) {
    val purchase = result.firstPurchase ?: return
    val table = state.holidayTable
    val overlapping = table?.periods.orEmpty().filter {
        !it.start.isAfter(purchase.windowEnd) && !it.endInclusive.isBefore(purchase.activationDate)
    }
    val requested = result.requestedAnalysis
    val requestedOverlap = requested?.let { analysis ->
        table?.periods.orEmpty().filter {
            !it.start.isAfter(analysis.windowEnd) && !it.endInclusive.isBefore(analysis.requestedDate)
        }
    }.orEmpty()
    SectionCard {
        SectionHeader("为什么是这个日期？")
        BulletRow(
            "票期 ${purchase.activationDate.formatDateCn()}—${purchase.windowEnd.formatDateCn()}，" +
                "窗口内共 ${purchase.ridesUsed + purchase.regularRidesInWindow} 次通勤乘车；" +
                "${purchase.ridesUsed} 次用票、${purchase.regularRidesInWindow} 次补常规票，票剩 ${purchase.ridesWasted} 次。",
        )
        if (purchase.activationIsMakeupWorkday) {
            BulletRow(
                "${purchase.activationDate.formatFullCn()}是调休上班日；虽然落在周末，票期仍从这天开始。",
            )
        }
        if (requested != null && requested.requestedDate != purchase.activationDate && requestedOverlap.isNotEmpty()) {
            val names = requestedOverlap.joinToString("、") { it.name }
            val days = requestedOverlap.sumOf { it.days }
            BulletRow(
                "如果按原计划 ${requested.requestedDate.formatFullCn()} 激活，票期会覆盖 $names 共 $days 天假，" +
                    "票期内通勤日变少、次数更容易剩；所以建议顺延到 ${purchase.activationDate.formatMonthDayWeekCn()}。",
            )
        }
        if (overlapping.isNotEmpty()) {
            val names = overlapping.joinToString("、") { it.name }
            val days = overlapping.sumOf { it.days }
            BulletRow(
                "票期与 $names 重叠，共 $days 天假；假期越多，计次票越容易用不完，所以要把激活日往后挪。",
            )
        } else if (requested == null || requested.requestedDate == purchase.activationDate || requestedOverlap.isEmpty()) {
            BulletRow("票期内没有法定长假，31 天窗口能覆盖较多通勤日，不需要为了避假而等待。")
        } else {
            BulletRow("推荐票期避开了假期，31 天窗口能覆盖更完整的通勤日；这次等待是值得的。")
        }
        val monthly = result.initialSpentCents
        val regularNow = if (monthly >= 9_000) (state.settings.fareYuan * 90) else state.settings.fareYuan * 100
        val spentWord = if (result.initialSpentEstimated) "按常规票估算累计" else "已累计"
        BulletRow(
            "本月$spentWord ${formatYuanWithSymbol(monthly)}；" +
                "常规票当前单程 ${formatPerRide(regularNow)}，" +
                "计次票折合 ${formatPerRide(purchase.packageOption.perRideCents)}。",
        )
        BulletRow("计次票金额和乘次都不计入 90 元满额累计，也不与公交换乘优惠同享。")
        BulletRow("购买后 7 个自然日内必须激活；同一身份证号同时只能持有一份，用完才能续购。")
    }
}

@Composable
private fun ComparisonCard(result: PlanResult) {
    if (result.packageOptions.isEmpty()) return
    SectionCard {
        SectionHeader(
            title = "四档套餐单票对比",
            subtitle = "单票自身 31 天账（含激活日）：票用完后按交通卡补足；不等于全程方案，首购日以顶部为准。",
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            Text("套餐", modifier = Modifier.weight(1.1f), style = MaterialTheme.typography.labelMedium)
            Text("单票最佳日", modifier = Modifier.weight(1.25f), style = MaterialTheme.typography.labelMedium)
            Text("窗口内省", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
            Text("余次", modifier = Modifier.weight(0.65f), style = MaterialTheme.typography.labelMedium)
        }
        ThinDivider()
        result.packageOptions.forEach { option ->
            // 每一行只回答“这张票自己用 31 天值不值”，不替代全程方案推荐。
            val recommended = option.isRecommended
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = if (recommended) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    Color.Transparent
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1.1f)) {
                        Text(
                            text = "${option.packageOption.rides}次",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (recommended) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        Text(
                            text = formatYuanWithSymbol(option.packageOption.priceCents),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = option.bestDate?.formatMonthDayCn() ?: "—",
                        modifier = Modifier.weight(1.25f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = if (option.windowSavingsCents > 0) {
                            formatYuanWithSymbol(option.windowSavingsCents)
                        } else {
                            "不划算"
                        },
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (option.windowSavingsCents > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = if (option.ridesWasted > 0) "${option.ridesWasted}次" else "0",
                        modifier = Modifier.weight(0.65f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineCard(result: PlanResult) {
    if (result.segments.isEmpty()) return
    SectionCard {
        SectionHeader("接下来怎么刷", "按推荐方案排出的前几段")
        result.segments.take(4).forEachIndexed { index, segment ->
            if (index > 0) {
                ThinDivider()
            }
            when (segment) {
                is PlanSegment.Regular -> {
                    KeyValueRow(
                        label = "用交通卡 · ${formatDateRangeCn(segment.start, segment.end)}",
                        value = "${segment.rides} 次 · ${formatYuanWithSymbol(segment.costCents)}",
                    )
                }
                is PlanSegment.Pass -> {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        KeyValueRow(
                            label = "${segment.packageOption.rides}次票 · ${formatDateRangeCn(segment.start, segment.end)}",
                            value = formatYuanWithSymbol(segment.priceCents),
                            valueColor = MaterialTheme.colorScheme.primary,
                        )
                        val leftoverText = if (segment.ridesWasted > 0) {
                            "用 ${segment.ridesUsed} 次，剩 ${segment.ridesWasted} 次到期作废"
                        } else {
                            "用 ${segment.ridesUsed} 次，刚好用完"
                        }
                        val regularText = if (segment.regularCostCents > 0) {
                            "；另补常规票 ${formatYuanWithSymbol(segment.regularCostCents)}"
                        } else {
                            ""
                        }
                        Text(
                            text = leftoverText + regularText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (result.segments.size > 4) {
            Text(
                text = "仅显示前 4 段；后续按同样规则滚动。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HolidayCard(
    state: PlannerUiState,
    viewModel: PlannerViewModel,
    onOpenSettings: () -> Unit,
    onRequestCalendar: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    val result = state.result ?: return
    val holidays = state.holidayTable?.upcoming(result.startDate, 120).orEmpty()
    SectionCard {
        SectionHeader(
            title = "节假日与调休",
            subtitle = "内置国务院办公厅放假安排；调休上班日已计入",
        )
        if (holidays.isEmpty()) {
            Text(
                text = "未来 120 天没有法定节假日。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            holidays.forEach { period ->
                KeyValueRow(
                    label = period.name,
                    value = "${formatDateRangeCn(period.start, period.endInclusive)} · ${period.days} 天",
                )
            }
        }
        ThinDivider()
        SettingRow(
            title = "从系统日历补充",
            subtitle = when (state.calendarStatus) {
                CalendarStatus.Disabled -> "未开启；内置数据已够用"
                CalendarStatus.PermissionMissing -> "需要日历权限；也可以继续用内置数据"
                CalendarStatus.Synced -> state.calendarSummary ?: "已读取本机日历"
                CalendarStatus.Denied -> "未授权；继续用内置数据"
                CalendarStatus.Error -> state.calendarSummary ?: "读取失败"
            },
            trailing = {
                Switch(
                    checked = state.settings.calendarSyncEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) onRequestCalendar() else viewModel.disableCalendarSync()
                    },
                )
            },
        )
        if (state.calendarStatus == CalendarStatus.Denied || state.calendarStatus == CalendarStatus.Error) {
            TextButton(onClick = onOpenAppSettings) { Text("去系统设置") }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = state.holidayTable?.let { "内置数据 ${it.version} · ${it.sourceName}" } ?: "内置数据缺失",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onOpenSettings) { Text("管理") }
        }
    }
}

@Composable
private fun WarningCard(result: PlanResult) {
    SectionCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
        SectionHeader("说明")
        result.warnings.forEach { warning ->
            BulletRow(warning.message)
        }
    }
}
