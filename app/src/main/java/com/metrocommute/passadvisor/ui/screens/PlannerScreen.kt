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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerScreen(
    state: PlannerUiState,
    viewModel: PlannerViewModel,
    onOpenPrivacy: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showAdvanced by rememberSaveable { mutableStateOf(false) }
    var showCalendarRationale by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.syncCalendar() else viewModel.onCalendarPermissionDenied()
    }

    if (showDatePicker) {
        JiciDatePickerDialog(
            initialDate = state.settings.planDate,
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { HeroCard() }
        item {
            InputCard(
                state = state,
                viewModel = viewModel,
                showAdvanced = showAdvanced,
                onToggleAdvanced = { showAdvanced = !showAdvanced },
                onPickDate = { showDatePicker = true },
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
                ResultCard(result = result, settings = state.settings)
            }
        }
        state.error?.let { message ->
            item {
                SectionCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                    Text(
                        text = "测算失败：$message",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }
        state.result?.let { result ->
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
            if (result.warnings.isNotEmpty()) {
                item { WarningCard(result) }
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
private fun HeroCard() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.secondaryContainer,
                    ),
                ),
                shape = RoundedCornerShape(24.dp),
            )
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill(
                text = "2026.12 新票价 · 计次票",
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
            Text(
                text = "先刷交通卡，还是现在买计次票？",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = "按你的通勤规律和 2027 年放假安排，算出最划算的激活日。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InputCard(
    state: PlannerUiState,
    viewModel: PlannerViewModel,
    showAdvanced: Boolean,
    onToggleAdvanced: () -> Unit,
    onPickDate: () -> Unit,
) {
    val settings = state.settings
    SectionCard {
        SectionHeader(
            title = "你的通勤",
            subtitle = "只影响本机测算，不会上传",
        )
        DatePickerField(
            label = "计划激活日",
            date = settings.planDate,
            onClick = onPickDate,
        )

        ThinDivider()
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("单程常规票价", style = MaterialTheme.typography.bodyLarge)
            Text(
                text = "填交通卡/乘车码的单程扣款",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            NumberField(
                value = settings.fareYuan,
                onValueChange = viewModel::setFareYuan,
                range = 1..50,
                label = "票价",
                suffix = "元/次",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(3, 4, 5, 6, 8, 10).forEach { value ->
                FilterChip(
                    selected = settings.fareYuan == value,
                    onClick = { viewModel.setFareYuan(value) },
                    label = { Text("¥$value") },
                )
            }
        }

        ThinDivider()
        Text("每个通勤日乘几次", style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..4).forEach { value ->
                FilterChip(
                    selected = settings.ridesPerCommuteDay == value,
                    onClick = { viewModel.setRidesPerDay(value) },
                    label = { Text("$value 次") },
                )
            }
        }
        Text(
            text = "往返通勤一般选 2 次；只坐单程或有接驳时按实际调整。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        ThinDivider()
        Text("计次票套餐", style = MaterialTheme.typography.bodyLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val options: List<PassPackage?> = listOf(null) + PassPackage.entries
            options.forEach { packageOption ->
                FilterChip(
                    selected = settings.fixedPackageRides == packageOption?.rides,
                    onClick = { viewModel.setFixedPackage(packageOption) },
                    label = {
                        Text(
                            if (packageOption == null) "自动" else "${packageOption.rides}次",
                        )
                    },
                )
            }
        }
        Text(
            text = if (settings.fixedPackageRides == null) {
                "自动会在四档里选最划算的；长假期附近可能选 35 次而不是 45 次。"
            } else {
                "只看 ${settings.fixedPackageRides} 次票；如果它不划算，会建议继续用交通卡。"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        TextButton(onClick = onToggleAdvanced) {
            Text(if (showAdvanced) "收起高级设置" else "高级设置（本月累计、麻烦成本）")
        }
        AnimatedVisibility(visible = showAdvanced) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OptionalYuanField(
                    value = settings.monthlySpentOverrideYuan,
                    onValueChange = viewModel::setMonthlySpentOverride,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "每次买票的麻烦成本：¥${settings.convenienceYuan}",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = "只用于判断“为几块钱换票值不值”，不计入实际花费。",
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
    }
}

@Composable
private fun ResultCard(result: PlanResult, settings: com.metrocommute.passadvisor.data.settings.AppSettings) {
    val purchase = result.firstPurchase
    if (purchase == null) {
        SectionCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
            Text(
                text = "先别买计次票",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "按当前票价和通勤规律，未来约 6 个月计次票不比交通卡更省。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ThinDivider()
            val cheapest = PassPackage.entries.minByOrNull { it.perRideCents }
            KeyValueRow(
                label = "最低计次票单次价",
                value = cheapest?.let { formatPerRide(it.perRideCents) } ?: "—",
            )
            val effectiveFare = if (result.initialSpentCents >= 9_000) settings.fareYuan * 90 else settings.fareYuan * 100
            KeyValueRow(
                label = "当前常规票单次价",
                value = formatPerRide(effectiveFare),
            )
            Text(
                text = "票价越低、假期越长，计次票越难用回本。可以继续用交通卡，等票价或通勤变化再算。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val sameAsRequested = purchase.activationDate == result.startDate
    val activationLabel = purchase.activationDate.formatMonthDayWeekCn() +
        if (purchase.activationIsMakeupWorkday) "（调休上班）" else ""
    val background = MaterialTheme.colorScheme.primaryContainer
    val foreground = MaterialTheme.colorScheme.onPrimaryContainer
    SectionCard(containerColor = background) {
        Text(
            text = if (sameAsRequested) "按计划买就行" else "先别买，等到 $activationLabel",
            style = MaterialTheme.typography.headlineSmall,
            color = foreground,
        )
        Text(
            text = if (sameAsRequested) {
                "${purchase.activationDate.formatFullCn()}激活 ${purchase.packageOption.rides} 次票"
            } else {
                "${purchase.activationDate.formatMonthDayCn()}前继续用交通卡；当天再买并激活 ${purchase.packageOption.rides} 次票。"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = foreground.copy(alpha = 0.82f),
        )
        ThinDivider(color = foreground.copy(alpha = 0.18f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${purchase.packageOption.rides} 次票",
                    style = MaterialTheme.typography.bodySmall,
                    color = foreground.copy(alpha = 0.72f),
                )
                Text(
                    text = formatYuanWithSymbol(purchase.priceCents),
                    style = MaterialTheme.typography.headlineMedium,
                    color = foreground,
                )
                Text(
                    text = formatPerRide(purchase.packageOption.perRideCents),
                    style = MaterialTheme.typography.bodySmall,
                    color = foreground.copy(alpha = 0.72f),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "预计比全程交通卡省",
                    style = MaterialTheme.typography.bodySmall,
                    color = foreground.copy(alpha = 0.72f),
                )
                Text(
                    text = formatYuanWithSymbol(result.savingsCents),
                    style = MaterialTheme.typography.headlineMedium,
                    color = foreground,
                )
                Text(
                    text = "未来约 6 个月",
                    style = MaterialTheme.typography.bodySmall,
                    color = foreground.copy(alpha = 0.72f),
                )
            }
        }
        ThinDivider(color = foreground.copy(alpha = 0.18f))
        Text(
            text = "购买窗口：${purchase.purchaseWindowStart.formatMonthDayCn()}—${purchase.purchaseWindowEnd.formatMonthDayCn()}。" +
                "建议激活当天再买；购买后 7 天内必须激活，别提前囤。",
            style = MaterialTheme.typography.bodySmall,
            color = foreground.copy(alpha = 0.82f),
        )
        if (purchase.nextPurchase != null) {
            val next = purchase.nextPurchase
            Text(
                text = "这张用完后：${next.date.formatMonthDayCn()}再买 ${next.packageOption.rides} 次票（${formatYuanWithSymbol(next.priceCents)}）。",
                style = MaterialTheme.typography.bodySmall,
                color = foreground.copy(alpha = 0.82f),
            )
        }
        val requested = result.requestedAnalysis
        if (!sameAsRequested && requested != null) {
            val delta = requested.deltaVsOptimalCents
            val deltaText = when {
                delta > 0 -> "多花 ${formatYuanWithSymbol(delta)}"
                delta < 0 -> "少花 ${formatYuanWithSymbol(-delta)}"
                else -> "基本持平"
            }
            Text(
                text = "如果按原计划 ${requested.requestedDate.formatMonthDayCn()} 买 ${requested.packageOption.rides} 次：" +
                    "窗口内 ${requested.regularRidesInWindow} 次需补常规票、票剩 ${requested.ridesWasted} 次；" +
                    "整个测算期比推荐方案$deltaText。",
                style = MaterialTheme.typography.bodySmall,
                color = foreground.copy(alpha = 0.82f),
            )
        }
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
            BulletRow("票期内没有法定长假，30 天窗口能覆盖较多通勤日，不需要为了避假而等待。")
        } else {
            BulletRow("推荐票期避开了假期，30 天窗口能覆盖更完整的通勤日；这次等待是值得的。")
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
            title = "四档套餐对比",
            subtitle = "“窗口内省”只比较激活后 30 天，不含买票麻烦成本",
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            Text("套餐", modifier = Modifier.weight(1.1f), style = MaterialTheme.typography.labelMedium)
            Text("最佳日", modifier = Modifier.weight(1.25f), style = MaterialTheme.typography.labelMedium)
            Text("窗口内省", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
            Text("余次", modifier = Modifier.weight(0.65f), style = MaterialTheme.typography.labelMedium)
        }
        ThinDivider()
        result.packageOptions.forEach { option ->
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
