package com.catjiang.xiaozhangben

import android.app.Application
import android.util.Log
import androidx.datastore.preferences.core.emptyPreferences
import com.catjiang.xiaozhangben.capture.CaptureService
import com.catjiang.xiaozhangben.data.CapturePrefs
import com.catjiang.xiaozhangben.data.dataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class XzbApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val def = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val dir = getExternalFilesDir(null)
                if (dir != null) {
                    File(dir, "crash.txt").appendText(
                        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date()) + "\n" + Log.getStackTraceString(e) + "\n\n"
                    )
                }
            } catch (_: Exception) {
            }
            def?.uncaughtException(t, e)
        }
        Thread {
            try {
                val on = runBlocking(Dispatchers.IO) {
                    dataStore.data.catch { emit(emptyPreferences()) }.map { it[CapturePrefs.ON] ?: true }.first()
                }
                if (on && CaptureService.listenerEnabled(this)) CaptureService.ensureRunning(this)
            } catch (_: Exception) {
            }
        }.start()
    }
}
