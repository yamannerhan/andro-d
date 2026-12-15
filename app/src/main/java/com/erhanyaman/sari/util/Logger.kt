package com.erhanyaman.sari.util

import android.util.Log
import com.erhanyaman.sari.memory.LogEntry
import com.erhanyaman.sari.memory.SariDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Hata ve API kayitlari: Ayarlar > Kayitlar ekraninda gorulur. */
class Logger(private val dao: SariDao) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun log(category: String, message: String) {
        Log.i("SARI/$category", message)
        scope.launch {
            runCatching {
                dao.insertLog(LogEntry(category = category, message = message.take(2000)))
                dao.pruneLogs(System.currentTimeMillis() - 14L * 86400_000)
            }
        }
    }
}
