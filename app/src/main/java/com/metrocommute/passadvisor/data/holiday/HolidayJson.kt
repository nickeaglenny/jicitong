package com.metrocommute.passadvisor.data.holiday

import com.metrocommute.passadvisor.core.model.HolidayPeriod
import com.metrocommute.passadvisor.core.model.HolidayTable
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

/** 将 assets/holidays_cn.json 解析为领域模型。纯函数，便于单元测试。 */
object HolidayJson {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): HolidayTable {
        val dto = json.decodeFromString<HolidayFileDto>(text)
        val periods = dto.periods.map {
            HolidayPeriod(
                name = it.name,
                start = LocalDate.parse(it.start),
                endInclusive = LocalDate.parse(it.end),
            )
        }.sortedBy { it.start }
        return HolidayTable(
            version = dto.version,
            generatedAt = LocalDate.parse(dto.generatedAt),
            sourceName = dto.sourceName,
            sourceUrl = dto.sourceUrl,
            coverageStart = LocalDate.parse(dto.coverageStart),
            coverageEnd = LocalDate.parse(dto.coverageEnd),
            periods = periods,
            makeupWorkdays = dto.makeupWorkdays.map(LocalDate::parse).toSet(),
            notes = dto.notes,
        )
    }

    fun encode(table: HolidayTable): String = json.encodeToString(
        HolidayFileDto(
            version = table.version,
            generatedAt = table.generatedAt.toString(),
            sourceName = table.sourceName,
            sourceUrl = table.sourceUrl,
            coverageStart = table.coverageStart.toString(),
            coverageEnd = table.coverageEnd.toString(),
            periods = table.periods.map { HolidayPeriodDto(it.name, it.start.toString(), it.endInclusive.toString()) },
            makeupWorkdays = table.makeupWorkdays.sorted().map(LocalDate::toString),
            notes = table.notes,
        ),
    )
}

@Serializable
private data class HolidayFileDto(
    val version: String,
    val generatedAt: String,
    val sourceName: String,
    val sourceUrl: String,
    val coverageStart: String,
    val coverageEnd: String,
    val periods: List<HolidayPeriodDto>,
    val makeupWorkdays: List<String>,
    val notes: String = "",
)

@Serializable
private data class HolidayPeriodDto(
    val name: String,
    val start: String,
    val end: String,
)
