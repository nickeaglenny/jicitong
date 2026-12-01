package com.metrocommute.passadvisor.data.holiday

import com.metrocommute.passadvisor.core.model.HolidayPeriod
import com.metrocommute.passadvisor.core.model.HolidayTable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

/**
 * holiday-cn 的 JSON 适配层。
 *
 * 原始数据按“每个日期一行”给出，这里合并为 HolidayTable 的连续假期区间与调休上班日。
 * 注意：数据只列法定节假日与调休上班日，普通周末仍由 CommuteCalendar 处理。
 */
object HolidayRemoteParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(texts: List<String>): HolidayTable {
        require(texts.isNotEmpty()) { "没有可解析的节假日数据" }
        val files = texts.map { json.decodeFromString<RemoteHolidayFile>(it) }
        require(files.all { it.days.isNotEmpty() }) { "节假日数据为空" }

        val days = files.flatMap { file ->
            file.days.map { day ->
                val date = LocalDate.parse(day.date)
                require(date.year in (file.year - 1)..(file.year + 1)) {
                    "${file.year}.json 含越界日期 $date"
                }
                require(day.name.isNotBlank()) { "节假日名称为空" }
                RemoteDay(date, day.name.trim(), day.isOffDay)
            }
        }.sortedBy { it.date }

        val byDate = linkedMapOf<LocalDate, RemoteDay>()
        days.forEach { day ->
            val existing = byDate[day.date]
            if (existing != null && (existing.name != day.name || existing.isOffDay != day.isOffDay)) {
                throw IllegalArgumentException("节假日数据冲突：${day.date}")
            }
            byDate[day.date] = day
        }

        val periods = mutableListOf<HolidayPeriod>()
        byDate.values.filter { it.isOffDay }.forEach { day ->
            val last = periods.lastOrNull()
            if (last != null && last.name == day.name && last.endInclusive.plusDays(1) == day.date) {
                periods[periods.lastIndex] = last.copy(endInclusive = day.date)
            } else {
                periods += HolidayPeriod(day.name, day.date, day.date)
            }
        }
        require(periods.isNotEmpty()) { "节假日数据没有休息日" }

        val years = files.map { it.year }.sorted()
        val papers = files.flatMap { it.papers }.distinct()
        val minYear = years.first()
        val maxYear = years.last()
        return HolidayTable(
            version = if (minYear == maxYear) "$minYear（在线）" else "$minYear–$maxYear（在线）",
            generatedAt = LocalDate.now(),
            sourceName = "holiday-cn（MIT，社区维护）",
            sourceUrl = "https://github.com/NateScarlet/holiday-cn",
            coverageStart = LocalDate.of(minYear, 1, 1),
            coverageEnd = LocalDate.of(maxYear, 12, 31),
            periods = periods,
            makeupWorkdays = byDate.values.filterNot { it.isOffDay }.map { it.date }.toSet(),
            notes = papers.joinToString("\n"),
        )
    }

    private data class RemoteDay(val date: LocalDate, val name: String, val isOffDay: Boolean)
}

@Serializable
private data class RemoteHolidayFile(
    val year: Int,
    val papers: List<String> = emptyList(),
    val days: List<RemoteHolidayDay>,
)

@Serializable
private data class RemoteHolidayDay(
    val name: String,
    val date: String,
    val isOffDay: Boolean,
)

/** 只负责 HTTPS 拉取；缓存与降级由 HolidayRepository 处理。 */
class HolidayRemoteRepository {
    suspend fun fetch(planYear: Int): Result<HolidayTable> = withContext(Dispatchers.IO) {
        runCatching {
            val texts = buildList {
                // 当年缺失时，下一年度文件仍可单独使用；每年单独校验，互不拖累。
                for (year in listOf(planYear, planYear + 1)) {
                    val text = fetchYear(year) ?: continue
                    if (runCatching { HolidayRemoteParser.parse(listOf(text)) }.isSuccess) {
                        add(text)
                    }
                }
            }
            if (texts.isEmpty()) {
                error("无法获取 $planYear 年或下一年节假日数据，请检查网络后重试")
            }
            HolidayRemoteParser.parse(texts)
        }
    }

    private fun fetchYear(year: Int): String? {
        for (url in listOf(
            "https://cdn.jsdelivr.net/gh/NateScarlet/holiday-cn@master/$year.json",
            "https://fastly.jsdelivr.net/gh/NateScarlet/holiday-cn@master/$year.json",
        )) {
            try {
                return getText(url)
            } catch (_: Exception) {
                // 尝试下一个镜像
            }
        }
        return null
    }

    private fun getText(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 10_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "JiciTong/1.2 (holiday data update)")
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            if (text.length > 200_000) throw IOException("节假日数据过大")
            text
        } finally {
            connection.disconnect()
        }
    }
}
