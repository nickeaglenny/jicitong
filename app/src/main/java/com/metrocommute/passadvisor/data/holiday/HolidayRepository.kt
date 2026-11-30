package com.metrocommute.passadvisor.data.holiday

import android.content.Context
import com.metrocommute.passadvisor.core.model.HolidayTable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class HolidayRepository(private val context: Context) {
    @Volatile
    private var cached: HolidayTable? = null

    suspend fun load(): HolidayTable? = withContext(Dispatchers.IO) {
        cached?.let { return@withContext it }
        val table = runCatching {
            context.assets.open(ASSET_NAME).bufferedReader().use { reader ->
                HolidayJson.parse(reader.readText())
            }
        }.getOrNull()
        cached = table
        table
    }

    companion object {
        const val ASSET_NAME = "holidays_cn.json"
    }
}