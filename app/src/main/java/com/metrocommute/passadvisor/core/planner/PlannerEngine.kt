package com.metrocommute.passadvisor.core.planner

import com.metrocommute.passadvisor.core.fare.FareRules
import com.metrocommute.passadvisor.core.model.HolidayTable
import com.metrocommute.passadvisor.core.model.PassPackage
import com.metrocommute.passadvisor.core.time.CommuteCalendar
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.min

/**
 * 计次票决策引擎。
 *
 * 模型：
 * - 每个通勤日按 [PlannerInput.ridesPerCommuteDay] 次乘车；
 * - 计次票在激活日及之后 [PlannerInput.validityDays - 1] 个自然日内有效（共 31 天），优先消耗次数，过期作废；
 * - 同一时间只持有一份计次票，用完或过期后才能买下一份；
 * - 计次票金额和乘次都不计入每月 90 元满额累计；
 * - 常规票按自然月累计，满 90 元后后续票价 9 折；
 * - 每次购票计入一笔“麻烦成本”，避免为几块钱反复换票。
 */
class PlannerEngine {

    fun plan(input: PlannerInput, holidayTable: HolidayTable?): PlanResult {
        val startDate = input.effectivePlanDate
        val calendar = CommuteCalendar(
            workdays = input.workdays,
            holidayTable = holidayTable,
            extraRestDays = input.extraRestDays,
            extraWorkDays = input.extraWorkDays,
        )
        val fares = FareRules(input.fareCents)
        val days = List(input.horizonDays + 1) { startDate.plusDays(it.toLong()) }
        val solver = Solver(
            days = days,
            calendar = calendar,
            fares = fares,
            ridesPerDay = input.ridesPerCommuteDay,
            packages = input.packages,
            penaltyCents = input.convenienceCostCents,
            validityDays = input.validityDays,
        )

        val initialSpent = input.monthlySpentOverrideCents
            ?: estimateInitialSpent(startDate, fares, calendar, input.ridesPerCommuteDay, input.fareEffectiveDate)
        val initialState = fares.spentState(initialSpent)

        val baseline = solver.baseline(initialState)
        solver.solve(0, initialState)
        val optimalWalk = solver.walk(0, initialState)
        val optimalCents = optimalWalk.costCents

        val firstCandidate = if (optimalWalk.passCount == 0) {
            null
        } else {
            solver.findFirstPurchase(
                initialSpent = initialState,
                maxSearchDay = min(input.searchDays, days.lastIndex),
                tieToleranceCents = input.tieToleranceCents,
            )
        }

        val requested = solver.requestedAnalysis(
            initialSpent = initialState,
            optimalCents = optimalCents,
            baselineCents = baseline,
            searchLastDay = min(input.searchDays, days.lastIndex),
        )

        val firstPurchase = firstCandidate?.let { candidate ->
            val nextStart = days.getOrNull(candidate.simulation.nextDay)
            val next = nextStart?.let {
                nextPurchaseAfter(
                    input = input,
                    calendar = calendar,
                    fares = fares,
                    startDate = it,
                    spentCents = candidate.simulation.endSpentCents,
                )
            }
            PurchaseRecommendation(
                activationDate = candidate.date,
                activationIsMakeupWorkday = calendar.isMakeupWorkday(candidate.date),
                packageOption = candidate.packageOption,
                priceCents = candidate.packageOption.priceCents,
                validityDays = input.validityDays,
                windowEnd = days[candidate.simulation.validityEndDay],
                ridesUsed = candidate.simulation.used,
                ridesWasted = candidate.simulation.leftover,
                regularRidesInWindow = candidate.simulation.windowRegularRides,
                regularCostInWindowCents = candidate.simulation.windowRegularCostCents,
                windowSavingsCents = candidate.windowSavingsCents,
                purchaseWindowStart = maxOf(candidate.date.minusDays(7), SALE_START_DATE),
                purchaseWindowEnd = candidate.date,
                nextPurchase = next,
            )
        }

        val packageOptions = solver.packageOptions(
            initialSpent = initialState,
            maxSearchDay = min(input.searchDays, days.lastIndex),
            recommended = firstPurchase?.packageOption,
        )

        val segments = if (firstCandidate != null) {
            buildList {
                addAll(solver.regularSegments(0, firstCandidate.dayIndex - 1, initialState))
                add(
                    PlanSegment.Pass(
                        start = firstCandidate.date,
                        end = days[firstCandidate.simulation.validityEndDay],
                        packageOption = firstCandidate.packageOption,
                        priceCents = firstCandidate.packageOption.priceCents,
                        ridesUsed = firstCandidate.simulation.used,
                        ridesWasted = firstCandidate.simulation.leftover,
                        regularCostCents = firstCandidate.simulation.regularCostCents,
                    ),
                )
                addAll(solver.walk(firstCandidate.simulation.nextDay, firstCandidate.simulation.endSpentCents).segments)
            }
        } else {
            optimalWalk.segments
        }

        val warnings = buildList {
            if (input.planDate.isBefore(input.fareEffectiveDate)) {
                add(
                    PlanWarning(
                        PlanWarningCode.PLAN_DATE_ADJUSTED,
                        "新票价自 ${input.fareEffectiveDate} 起执行，已按该日期计算。",
                    ),
                )
            }
            if (!calendar.isCommuteDay(startDate)) {
                add(
                    PlanWarning(
                        PlanWarningCode.PLAN_DATE_NOT_COMMUTE,
                        "计划日不是你的通勤日，购票建议会自动落在最近的上班日。",
                    ),
                )
            }
            if (holidayTable == null) {
                add(
                    PlanWarning(
                        PlanWarningCode.DATA_UNAVAILABLE,
                        "未能读取内置节假日数据，当前仅按每周通勤日推算。",
                    ),
                )
            } else if (!holidayTable.covers(days.last())) {
                add(
                    PlanWarning(
                        PlanWarningCode.DATA_COVERAGE_PARTIAL,
                        "内置节假日数据覆盖至 ${holidayTable.coverageEnd}，之后的日期仅按周末推算；可在设置中手动补充休息/上班日。",
                    ),
                )
            }
            if (input.monthlySpentOverrideCents == null) {
                add(
                    PlanWarning(
                        PlanWarningCode.INITIAL_SPENT_ESTIMATED,
                        "本月已累计金额按“从月初起每天常规票通勤”估算，可在高级设置中修改。",
                    ),
                )
            }
            if (input.fixedPackage != null && firstPurchase == null) {
                add(
                    PlanWarning(
                        PlanWarningCode.FIXED_PACKAGE_NOT_BENEFICIAL,
                        "在只买 ${input.fixedPackage.rides} 次票的限制下，未来一段时间没有比交通卡更划算的激活日。",
                    ),
                )
            }
            if (input.fareCents < 500) {
                add(
                    PlanWarning(
                        PlanWarningCode.LOW_FARE,
                        "单程票价较低，计次票单次折合价可能高于 9 折后的常规票。",
                    ),
                )
            }
        }

        return PlanResult(
            startDate = startDate,
            horizonEnd = days.last(),
            planDateAdjusted = input.planDate.isBefore(input.fareEffectiveDate),
            startDateIsCommuteDay = calendar.isCommuteDay(startDate),
            startDateHolidayName = holidayTable?.holidayName(startDate),
            startDateIsMakeupWorkday = calendar.isMakeupWorkday(startDate),
            initialSpentCents = initialSpent,
            initialSpentEstimated = input.monthlySpentOverrideCents == null,
            baselineCents = baseline,
            optimalCents = optimalCents,
            savingsCents = baseline - optimalCents,
            firstPurchase = firstPurchase,
            requestedAnalysis = requested,
            packageOptions = packageOptions,
            segments = segments,
            warnings = warnings,
            holidayTableVersion = holidayTable?.version,
            holidayTableSource = holidayTable?.sourceName,
            coveredThrough = holidayTable?.coverageEnd,
        )
    }

    private fun estimateInitialSpent(
        startDate: LocalDate,
        fares: FareRules,
        calendar: CommuteCalendar,
        ridesPerDay: Int,
        effectiveDate: LocalDate,
    ): Int {
        val monthStart = startDate.withDayOfMonth(1)
        var date = maxOf(monthStart, effectiveDate)
        var spent = 0
        while (date.isBefore(startDate)) {
            if (calendar.isCommuteDay(date)) {
                repeat(ridesPerDay) {
                    val cost = fares.rideCost(min(FareRules.THRESHOLD_CENTS, spent))
                    spent += cost
                }
            }
            date = date.plusDays(1)
        }
        return spent
    }

    /**
     * 下一张票独立用完整视界重新找“最早可接受”的首购日。
     * 不能直接取首购后剩余 DP 路径里的第一张票：那条路径受当前视界和
     * 1 元容差影响，可能与用户把日期改到票期结束后重新测算的结果不同。
     */
    private fun nextPurchaseAfter(
        input: PlannerInput,
        calendar: CommuteCalendar,
        fares: FareRules,
        startDate: LocalDate,
        spentCents: Int,
    ): NextPurchase? {
        val nextDays = List(input.horizonDays + 1) { startDate.plusDays(it.toLong()) }
        val nextSolver = Solver(
            days = nextDays,
            calendar = calendar,
            fares = fares,
            ridesPerDay = input.ridesPerCommuteDay,
            packages = input.packages,
            penaltyCents = input.convenienceCostCents,
            validityDays = input.validityDays,
        )
        val candidate = nextSolver.findFirstPurchase(
            initialSpent = fares.spentState(spentCents),
            maxSearchDay = min(input.searchDays, nextDays.lastIndex),
            tieToleranceCents = input.tieToleranceCents,
        ) ?: return null
        return NextPurchase(
            date = candidate.date,
            packageOption = candidate.packageOption,
            priceCents = candidate.packageOption.priceCents,
        )
    }
}

/** 2026 年计次票开售日；用于把购买窗口限制在正式开售之后。 */
private val SALE_START_DATE: LocalDate = LocalDate.of(2026, 11, 26)

private sealed interface Choice {
    data object Skip : Choice
    data object Regular : Choice
    data class Pass(val packageOption: PassPackage, val simulation: PassSimulation) : Choice
}

private data class PassSimulation(
    val regularCostCents: Int,
    val regularRides: Int,
    val windowRegularCostCents: Int,
    val windowRegularRides: Int,
    val endSpentCents: Int,
    val nextDay: Int,
    val lastDay: Int,
    val validityEndDay: Int,
    val used: Int,
    val leftover: Int,
)

private data class Candidate(
    val dayIndex: Int,
    val date: LocalDate,
    val packageOption: PassPackage,
    val simulation: PassSimulation,
    val preCostCents: Int,
    val actualTotalCents: Int,
    val objectiveCents: Int,
    val windowSavingsCents: Int,
)

private data class WalkResult(
    val costCents: Int,
    val passCount: Int,
    val segments: List<PlanSegment>,
)

private class Solver(
    private val days: List<LocalDate>,
    private val calendar: CommuteCalendar,
    private val fares: FareRules,
    private val ridesPerDay: Int,
    private val packages: List<PassPackage>,
    private val penaltyCents: Int,
    private val validityDays: Int,
) {
    private val n = days.size
    private val memo = HashMap<Long, Int>()
    private val choices = HashMap<Long, Choice>()
    private val actualMemo = HashMap<Long, Int>()

    fun baseline(initialSpent: Int): Int {
        var spent = initialSpent
        var cost = 0
        for (day in 0 until n) {
            if (calendar.isCommuteDay(days[day])) {
                val charge = fares.applyRides(spent, ridesPerDay)
                cost += charge.costCents
                spent = charge.spentAfterCents
            }
            spent = nextSpent(day, spent)
        }
        return cost
    }

    fun solve(day: Int, spent: Int): Int {
        if (day >= n) return 0
        val key = key(day, spent)
        memo[key]?.let { return it }

        val result: Int
        val choice: Choice
        if (!calendar.isCommuteDay(days[day])) {
            result = solve(day + 1, nextSpent(day, spent))
            choice = Choice.Skip
        } else {
            val regular = fares.applyRides(spent, ridesPerDay)
            var best = regular.costCents + solve(day + 1, nextSpent(day, regular.spentAfterCents))
            var bestChoice: Choice = Choice.Regular
            for (packageOption in packages) {
                val simulation = simulatePass(day, packageOption, spent)
                val windowBaseline = windowRegularCost(day, spent)
                val windowSavings = windowBaseline - packageOption.priceCents - simulation.windowRegularCostCents
                // 只考虑在自身 31 天票期内就比全程常规票更省的票；
                // 避免为了“给下一张票对齐周期”而先买一张本身亏钱的票。
                if (windowSavings <= 0) continue
                val total = penaltyCents + packageOption.priceCents + simulation.regularCostCents +
                    solve(simulation.nextDay, simulation.endSpentCents)
                if (total < best) {
                    best = total
                    bestChoice = Choice.Pass(packageOption, simulation)
                }
            }
            result = best
            choice = bestChoice
        }
        memo[key] = result
        choices[key] = choice
        return result
    }

    fun walk(startDay: Int, startSpent: Int): WalkResult {
        var day = startDay
        var spent = startSpent
        var cost = 0
        var passCount = 0
        val segments = mutableListOf<PlanSegment>()

        var regularStart: LocalDate? = null
        var regularEnd: LocalDate? = null
        var regularRides = 0
        var regularCost = 0

        fun flushRegular() {
            val start = regularStart
            val end = regularEnd
            if (start != null && end != null && regularRides > 0) {
                segments += PlanSegment.Regular(start, end, regularRides, regularCost)
            }
            regularStart = null
            regularEnd = null
            regularRides = 0
            regularCost = 0
        }

        while (day < n) {
            val key = key(day, spent)
            val choice = choices[key] ?: run {
                solve(day, spent)
                choices.getValue(key)
            }
            when (choice) {
                Choice.Skip -> {
                    spent = nextSpent(day, spent)
                    day += 1
                }
                Choice.Regular -> {
                    val charge = fares.applyRides(spent, ridesPerDay)
                    if (regularStart == null) regularStart = days[day]
                    regularEnd = days[day]
                    regularRides += ridesPerDay
                    regularCost += charge.costCents
                    cost += charge.costCents
                    spent = nextSpent(day, charge.spentAfterCents)
                    day += 1
                }
                is Choice.Pass -> {
                    flushRegular()
                    val simulation = choice.simulation
                    segments += PlanSegment.Pass(
                        start = days[day],
                        end = days[simulation.validityEndDay],
                        packageOption = choice.packageOption,
                        priceCents = choice.packageOption.priceCents,
                        ridesUsed = simulation.used,
                        ridesWasted = simulation.leftover,
                        regularCostCents = simulation.regularCostCents,
                    )
                    cost += choice.packageOption.priceCents + simulation.regularCostCents
                    passCount += 1
                    day = simulation.nextDay
                    spent = simulation.endSpentCents
                }
            }
        }
        flushRegular()
        return WalkResult(cost, passCount, segments)
    }

    fun actualCostFrom(startDay: Int, startSpent: Int): Int {
        if (startDay >= n) return 0
        val key = key(startDay, startSpent)
        actualMemo[key]?.let { return it }
        val choice = choices[key] ?: run {
            solve(startDay, startSpent)
            choices.getValue(key)
        }
        val result = when (choice) {
            Choice.Skip -> actualCostFrom(startDay + 1, nextSpent(startDay, startSpent))
            Choice.Regular -> {
                val charge = fares.applyRides(startSpent, ridesPerDay)
                charge.costCents + actualCostFrom(startDay + 1, nextSpent(startDay, charge.spentAfterCents))
            }
            is Choice.Pass -> {
                choice.packageOption.priceCents + choice.simulation.regularCostCents +
                    actualCostFrom(choice.simulation.nextDay, choice.simulation.endSpentCents)
            }
        }
        actualMemo[key] = result
        return result
    }

    fun findFirstPurchase(
        initialSpent: Int,
        maxSearchDay: Int,
        tieToleranceCents: Int,
    ): Candidate? {
        val candidates = mutableListOf<Candidate>()
        var spent = initialSpent
        var preCost = 0
        val last = min(maxSearchDay, n - 1)
        for (day in 0..last) {
            if (day > 0) {
                val previous = day - 1
                if (calendar.isCommuteDay(days[previous])) {
                    val charge = fares.applyRides(spent, ridesPerDay)
                    preCost += charge.costCents
                    spent = charge.spentAfterCents
                }
                if (YearMonth.from(days[day]) != YearMonth.from(days[previous])) {
                    spent = 0
                }
            }
            if (!calendar.isCommuteDay(days[day])) continue

            for (packageOption in packages) {
                val simulation = simulatePass(day, packageOption, spent)
                val continuation = solve(simulation.nextDay, simulation.endSpentCents)
                val objective = preCost + penaltyCents + packageOption.priceCents +
                    simulation.regularCostCents + continuation
                val actual = preCost + packageOption.priceCents + simulation.regularCostCents +
                    actualCostFrom(simulation.nextDay, simulation.endSpentCents)
                val windowBaseline = windowRegularCost(day, spent)
                val windowSavings = windowBaseline - packageOption.priceCents - simulation.windowRegularCostCents
                if (windowSavings <= 0) continue
                candidates += Candidate(
                    dayIndex = day,
                    date = days[day],
                    packageOption = packageOption,
                    simulation = simulation,
                    preCostCents = preCost,
                    actualTotalCents = actual,
                    objectiveCents = objective,
                    windowSavingsCents = windowSavings,
                )
            }
        }
        if (candidates.isEmpty()) return null
        val bestObjective = candidates.minOf { it.objectiveCents }
        val near = candidates.filter { it.objectiveCents <= bestObjective + tieToleranceCents }
        return near.minWithOrNull(
            compareBy<Candidate> { it.dayIndex }
                .thenBy { it.objectiveCents }
                .thenBy { it.packageOption.priceCents }
                .thenBy { it.packageOption.rides },
        )
    }

    fun requestedAnalysis(
        initialSpent: Int,
        optimalCents: Int,
        baselineCents: Int,
        searchLastDay: Int,
    ): RequestedAnalysis? {
        val day = firstCommuteDay(0, 7) ?: return null
        val last = min(searchLastDay, n - 1)
        if (day > last) return null

        var spent = initialSpent
        var preCost = 0
        for (previous in 0 until day) {
            if (calendar.isCommuteDay(days[previous])) {
                val charge = fares.applyRides(spent, ridesPerDay)
                preCost += charge.costCents
                spent = charge.spentAfterCents
            }
            if (previous + 1 < n && YearMonth.from(days[previous + 1]) != YearMonth.from(days[previous])) {
                spent = 0
            }
        }

        var best: RequestedAnalysis? = null
        for (packageOption in packages) {
            val simulation = simulatePass(day, packageOption, spent)
            val actual = preCost + packageOption.priceCents + simulation.regularCostCents +
                actualCostFrom(simulation.nextDay, simulation.endSpentCents)
            val windowBaseline = windowRegularCost(day, spent)
            val windowSavings = windowBaseline - packageOption.priceCents - simulation.windowRegularCostCents
            if (windowSavings <= 0) continue
            val analysis = RequestedAnalysis(
                requestedDate = days[day],
                packageOption = packageOption,
                windowEnd = days[simulation.validityEndDay],
                ridesUsed = simulation.used,
                ridesWasted = simulation.leftover,
                regularRidesInWindow = simulation.windowRegularRides,
                regularCostInWindowCents = simulation.windowRegularCostCents,
                windowSavingsCents = windowSavings,
                actualCostCents = actual,
                savingsVsBaselineCents = baselineCents - actual,
                deltaVsOptimalCents = actual - optimalCents,
            )
            if (best == null || analysis.actualCostCents < best.actualCostCents ||
                (analysis.actualCostCents == best.actualCostCents && packageOption.priceCents < best.packageOption.priceCents)
            ) {
                best = analysis
            }
        }
        return best
    }

    fun packageOptions(
        initialSpent: Int,
        maxSearchDay: Int,
        recommended: PassPackage?,
    ): List<PackageOption> {
        return packages.map { packageOption ->
            val candidates = mutableListOf<Candidate>()
            var spent = initialSpent
            var preCost = 0
            val last = min(maxSearchDay, n - 1)
            for (day in 0..last) {
                if (day > 0) {
                    val previous = day - 1
                    if (calendar.isCommuteDay(days[previous])) {
                        val charge = fares.applyRides(spent, ridesPerDay)
                        preCost += charge.costCents
                        spent = charge.spentAfterCents
                    }
                    if (YearMonth.from(days[day]) != YearMonth.from(days[previous])) spent = 0
                }
                if (!calendar.isCommuteDay(days[day])) continue
                val simulation = simulatePass(day, packageOption, spent)
                val windowBaseline = windowRegularCost(day, spent)
                candidates += Candidate(
                    dayIndex = day,
                    date = days[day],
                    packageOption = packageOption,
                    simulation = simulation,
                    preCostCents = preCost,
                    actualTotalCents = 0,
                    objectiveCents = 0,
                    windowSavingsCents = windowBaseline - packageOption.priceCents - simulation.windowRegularCostCents,
                )
            }
            val best = candidates.maxWithOrNull(
                compareBy<Candidate> { it.windowSavingsCents }
                    .thenByDescending { it.date },
            )
            PackageOption(
                packageOption = packageOption,
                bestDate = best?.date,
                windowSavingsCents = best?.windowSavingsCents ?: 0,
                ridesUsed = best?.simulation?.used ?: 0,
                ridesWasted = best?.simulation?.leftover ?: 0,
                isRecommended = packageOption == recommended,
            )
        }
    }

    fun regularSegments(fromDay: Int, toDay: Int, initialSpent: Int): List<PlanSegment> {
        if (toDay < fromDay || toDay < 0 || fromDay >= n) return emptyList()
        var spent = initialSpent
        var rides = 0
        var cost = 0
        var start: LocalDate? = null
        var end: LocalDate? = null
        for (day in fromDay..min(toDay, n - 1)) {
            if (calendar.isCommuteDay(days[day])) {
                val charge = fares.applyRides(spent, ridesPerDay)
                if (start == null) start = days[day]
                end = days[day]
                rides += ridesPerDay
                cost += charge.costCents
                spent = charge.spentAfterCents
            }
            spent = nextSpent(day, spent)
        }
        return if (start != null && end != null && rides > 0) {
            listOf(PlanSegment.Regular(start, end, rides, cost))
        } else {
            emptyList()
        }
    }

    private fun firstCommuteDay(fromDay: Int, lookahead: Int): Int? {
        val end = min(fromDay + lookahead, n - 1)
        for (day in fromDay..end) {
            if (calendar.isCommuteDay(days[day])) return day
        }
        return null
    }

    private fun simulatePass(startDay: Int, packageOption: PassPackage, spent: Int): PassSimulation {
        var remaining = packageOption.rides
        var spentAfter = spent
        var regularCost = 0
        var regularRides = 0
        var used = 0
        var lastDay = startDay
        val validityEndDay = min(startDay + validityDays - 1, n - 1)
        var nextDay = min(startDay + validityDays, n)
        val lastOffset = min(validityDays, n - startDay)
        for (offset in 0 until lastOffset) {
            val day = startDay + offset
            lastDay = day
            val rides = if (calendar.isCommuteDay(days[day])) ridesPerDay else 0
            val use = min(remaining, rides)
            remaining -= use
            used += use
            var uncovered = rides - use
            while (uncovered > 0) {
                val charge = fares.applyRide(spentAfter)
                regularCost += charge.costCents
                regularRides += 1
                spentAfter = charge.spentAfterCents
                uncovered -= 1
            }
            if (remaining == 0) {
                nextDay = day + 1
                break
            }
        }
        val endSpent = if (nextDay >= n || YearMonth.from(days[nextDay]) != YearMonth.from(days[lastDay])) {
            0
        } else {
            spentAfter
        }
        val windowRegular = passWindowRegularCost(startDay, packageOption, spent)
        return PassSimulation(
            regularCostCents = regularCost,
            regularRides = regularRides,
            windowRegularCostCents = windowRegular.first,
            windowRegularRides = windowRegular.second,
            endSpentCents = endSpent,
            nextDay = nextDay,
            lastDay = lastDay,
            validityEndDay = validityEndDay,
            used = used,
            leftover = remaining,
        )
    }

    /**
     * 完整 31 天窗口内，票用完后仍需补的常规票成本/次数。
     * 用于“窗口内省”的可比口径；不能用 simulatePass 的 regularCostCents，
     * 因为后者在票提前用完时就停止累计。
     */
    private fun passWindowRegularCost(
        startDay: Int,
        packageOption: PassPackage,
        spent: Int,
    ): Pair<Int, Int> {
        var remaining = packageOption.rides
        var currentSpent = spent
        var cost = 0
        var rides = 0
        val lastOffset = min(validityDays, n - startDay)
        for (offset in 0 until lastOffset) {
            val day = startDay + offset
            if (calendar.isCommuteDay(days[day])) {
                val use = min(remaining, ridesPerDay)
                remaining -= use
                var uncovered = ridesPerDay - use
                while (uncovered > 0) {
                    val charge = fares.applyRide(currentSpent)
                    cost += charge.costCents
                    rides += 1
                    currentSpent = charge.spentAfterCents
                    uncovered -= 1
                }
            }
            currentSpent = nextSpent(day, currentSpent)
        }
        return cost to rides
    }

    private fun windowRegularCost(startDay: Int, spent: Int): Int {
        var currentSpent = spent
        var cost = 0
        val lastOffset = min(validityDays, n - startDay)
        for (offset in 0 until lastOffset) {
            val day = startDay + offset
            if (calendar.isCommuteDay(days[day])) {
                val charge = fares.applyRides(currentSpent, ridesPerDay)
                cost += charge.costCents
                currentSpent = charge.spentAfterCents
            }
            currentSpent = nextSpent(day, currentSpent)
        }
        return cost
    }

    private fun nextSpent(day: Int, spent: Int): Int {
        if (day + 1 >= n) return 0
        return if (YearMonth.from(days[day + 1]) != YearMonth.from(days[day])) 0 else spent
    }

    private fun key(day: Int, spent: Int): Long = day.toLong() * 10_001L + spent.toLong()
}

