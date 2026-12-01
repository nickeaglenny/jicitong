package com.metrocommute.passadvisor.data.holiday

import android.content.Context
import com.metrocommute.passadvisor.core.model.HolidayTable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class HolidayRepository(private val context: Context) {
    @Volatile
    private var cached: HolidayTable? = null

    private val remoteFile: File get() = File(context.filesDir, REMOTE_FILE_NAME)

    suspend fun load(): HolidayTable? = withContext(Dispatchers.IO) {
        cached?.let { return@withContext it }
        val remote = runCatching {
            remoteFile.takeIf { it.exists() }?.readText(Charsets.UTF_8)?.let(HolidayJson::parse)
        }.getOrNull()
        if (remote != null) {
            cached = remote
            return@withContext remote
        }
        loadBundled().also { cached = it }
    }

    suspend fun loadBundled(): HolidayTable? = withContext(Dispatchers.IO) {
        runCatching {
            context.assets.open(ASSET_NAME).bufferedReader(Charsets.UTF_8).use { reader ->
                HolidayJson.parse(reader.readText())
            }
        }.getOrNull()
    }

    suspend fun saveRemote(table: HolidayTable): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val temp = File(context.filesDir, "$REMOTE_FILE_NAME.tmp")
            temp.writeText(HolidayJson.encode(table), Charsets.UTF_8)
            if (!temp.renameTo(remoteFile)) {
                remoteFile.writeText(temp.readText(Charsets.UTF_8), Charsets.UTF_8)
                temp.delete()
            }
            cached = table
            true
        }.getOrDefault(false)
    }

    suspend fun clearRemote(): HolidayTable? = withContext(Dispatchers.IO) {
        remoteFile.delete()
        cached = null
        loadBundled().also { cached = it }
    }

    companion object {
        const val ASSET_NAME = "holidays_cn.json"
        private const val REMOTE_FILE_NAME = "holiday_remote.json"
    }
}
