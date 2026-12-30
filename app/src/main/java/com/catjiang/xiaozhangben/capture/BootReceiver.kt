package com.catjiang.xiaozhangben.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.catjiang.xiaozhangben.data.CapturePrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 开机 / 覆盖安装之后把抓取服务拉起来。
 *
 * 为什么需要：NotificationListenerService 在 App 被「替换安装」时会被系统解绑并杀掉，
 * 系统不会自动重新绑定 —— 表现出来就是「装完新版本后，支付通知要等你打开 App 才补捞」。
 * 监听器权限本身还在，只是进程没起来，所以这里主动 ensureRunning 一次即可恢复。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val ctx = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (CaptureService.listenerEnabled(ctx)) {
                    val (on, wx, ali) = CapturePrefs.read(ctx)
                    if (on && (wx || ali)) CaptureService.ensureRunning(ctx)
                }
            } catch (_: Exception) {
            } finally {
                pending.finish()
            }
        }
    }
}
