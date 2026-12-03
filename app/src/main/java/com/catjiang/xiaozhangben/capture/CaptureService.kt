package com.catjiang.xiaozhangben.capture

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.datastore.preferences.core.edit
import com.catjiang.xiaozhangben.MainActivity
import com.catjiang.xiaozhangben.R
import com.catjiang.xiaozhangben.data.AppDb
import com.catjiang.xiaozhangben.data.CapturePrefs
import com.catjiang.xiaozhangben.data.Pending
import com.catjiang.xiaozhangben.data.Signal
import com.catjiang.xiaozhangben.data.dataStore
import com.catjiang.xiaozhangben.ui.money
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class CaptureService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dao by lazy { AppDb.get(applicationContext).dao() }
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        ensureChannel(applicationContext)
        ensureRunChannel(applicationContext)
        log("服务进程启动(onCreate)")
    }

    override fun onListenerConnected() {
        live = this
        log("监听已连接（开始接收系统通知）")
        startFg()
        sweepActive()
    }

    override fun onListenerDisconnected() {
        log("监听已断开 → 请求系统重新绑定")
        if (live === this) live = null
        // ColorOS 会周期性断开监听/冻结进程；主动 requestRebind 能把重连从「等下次通知」提前到几秒内
        main.postDelayed({
            try {
                requestRebind(ComponentName(this, CaptureService::class.java))
            } catch (e: Exception) {
                log("requestRebind 失败 ${e.message}")
            }
        }, 3_000L)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startFg()
        return START_STICKY
    }

    override fun onDestroy() {
        log("服务销毁(onDestroy)")
        if (live === this) live = null
        super.onDestroy()
    }

    fun sweepActive() {
        scope.launch {
            try {
                activeNotifications?.forEach { sbn -> feed(sbn, fromSweep = true) }
            } catch (_: Exception) {
            }
        }
    }

    private fun channelOf(pkg: String): String = when (pkg) {
        Rules.PKG_WX -> "微信"
        Rules.PKG_ALI -> "支付宝"
        else -> pkg
    }

    private fun feed(sbn: StatusBarNotification, fromSweep: Boolean = false) {
        val selfTest = sbn.tag == SELF_TAG
        if (selfTest && fromSweep) return
        val pkg = if (selfTest) Rules.PKG_WX else (sbn.packageName ?: return)
        if (!selfTest && pkg != Rules.PKG_WX && pkg != Rules.PKG_ALI) return
        if (sbn.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0) return
        val ex = sbn.notification.extras
        val title = ex.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = (ex.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString() ?: "") +
            "\n" + (ex.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)?.toString() ?: "")
        var ts = sbn.notification.`when`
        if (ts <= 0L || ts > System.currentTimeMillis() + 60_000L) ts = sbn.postTime
        // 补捞窗口：原先 30 分钟会漏掉被冻结几小时的通知，放宽到 12 小时
        if (fromSweep && System.currentTimeMillis() - ts > 12 * 3600_000L) return
        // 诊断：先把「确实收到了通知」记下来，用来区分「根本没收到」和「收到了但没识别」
        if (!selfTest && !fromSweep) log("收到 " + channelOf(pkg) + " | " + redact(title))
        val sig = "$pkg|${sbn.key}|$ts"
        scope.launch {
            try {
                handle(pkg, title, text, ts, sig, selfTest, fromSweep)
            } catch (e: Exception) {
                log("handle异常 ${e.message}")
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        feed(sbn)
    }

    private suspend fun handle(pkg: String, title: String, text: String, ts: Long, sigBase: String, selfTest: Boolean, fromSweep: Boolean) {
        val (on, wx, ali) = CapturePrefs.read(applicationContext)
        val c = Rules.parse(pkg, title, text)
        if (c == null) {
            if (Rules.titleOk(title) && !selfTest) {
                log("忽略(${Rules.diagnose(title, text)})${if (on) "" else "[总开关关]"} ${channelOf(pkg)} | ${redact(title)} | ${redact(text.replace("\n", " ").take(120))}")
            }
            return
        }
        if (!on) { log("拒绝(总开关关) $title"); return }
        if (c.channel == "wechat" && !wx) return
        if (c.channel == "alipay" && !ali) return
        val sig = "$sigBase|${c.amount}"
        if (dao.hasSignal(sig) > 0) { log("去重(同一事件) -¥** ${channelOf(pkg)}"); return }
        val cats = dao.catFlow().first()
        val catId = Rules.suggest(cats, title + text + c.merchant)
        dao.insertPending(
            Pending(channel = c.channel, amount = c.amount, merchant = c.merchant, catId = catId, at = ts, created = System.currentTimeMillis())
        )
        dao.putSignal(Signal(sig, System.currentTimeMillis()))
        dao.pruneSignals(System.currentTimeMillis() - 7 * 24 * 3600_000L)
        markLast()
        log("命中${if (selfTest) "[自测]" else ""}${if (fromSweep) "[补捞]" else ""} ${channelOf(pkg)} -¥** ${redact(c.merchant)} | ${redact(title)}")
        notifyReview(c)
    }

    private suspend fun markLast() {
        try {
            applicationContext.dataStore.edit { it[CapturePrefs.LAST] = System.currentTimeMillis() }
        } catch (_: Exception) {
        }
    }

    /** 日志脱敏：数字→*，商户只保留首字，避免日志里留下金额和完整商户名 */
    private fun redact(s: String): String {
        if (s.isEmpty()) return s
        val noDigits = s.replace(Regex("[0-9０-９]"), "*")
        return if (noDigits.length <= 6) noDigits else noDigits.take(6) + "…"
    }

    private fun log(msg: String) {
        try {
            val dir = getExternalFilesDir(null) ?: return
            val f = java.io.File(dir, "capture_log.txt")
            if (f.length() > 65536) f.delete()
            f.appendText(
                java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.CHINA).format(java.util.Date()) + " " + msg + "\n"
            )
        } catch (_: Exception) {
        }
    }

    private fun startFg() {
        try {
            val pi = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(this, RUN_CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_fg)
                .setContentTitle("小账本正在监听支付通知")
                .setContentText("点击可打开查看待确认账单")
                .setOngoing(true)
                .setContentIntent(pi)
                .build()
            if (Build.VERSION.SDK_INT >= 34) {
                ServiceCompat.startForeground(this, RUN_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(RUN_ID, n)
            }
        } catch (_: Exception) {
        }
    }

    fun stopFg() {
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
            stopSelf()
        } catch (_: Exception) {
        }
    }

    private fun notifyReview(c: Captured) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.areNotificationsEnabled()) return
        ensureChannel(applicationContext)
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra("page", "pending")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pi = PendingIntent.getActivity(this, System.currentTimeMillis().toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val label = Rules.channelLabel[c.channel] ?: ""
        val body = "-" + money(c.amount) + (if (c.merchant.isNotBlank()) " " + c.merchant else "") + " · $label"
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_fg)
            .setContentTitle(getString(R.string.pending_notify_title))
            .setContentText(body)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        nm.notify(System.currentTimeMillis().toInt(), n)
    }

    companion object {
        const val CHANNEL = "xzb_capture_v2"
        const val RUN_CHANNEL = "xzb_capture_run2"
        private const val RUN_ID = 101
        const val SELF_TAG = "xzb-selftest"
        private const val SELF_ID = 998

        private val selfIds = mutableListOf<Int>()

        fun selfTest(ctx: Context): Int {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (!nm.areNotificationsEnabled()) return 0
            if (!listenerEnabled(ctx)) return -1
            ensureChannel(ctx)
            selfIds.forEach { nm.cancel(SELF_TAG, it) }
            selfIds.clear()
            val id = (System.currentTimeMillis() % 80_000L).toInt() + 2000
            selfIds.add(id)
            val n = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_fg)
                .setContentTitle("微信支付【自测】")
                .setContentText("你已支付￥0.01 商户：连通性测试")
                .setAutoCancel(true)
                .build()
            nm.notify(SELF_TAG, (System.currentTimeMillis() % 80_000L).toInt() + 2000, n)
            // 权限开着但服务没被系统连上（ColorOS 冻结的典型表现）：仍发了通知，只是收不到
            return if (isListening()) 1 else -2
        }

        fun restartListener(ctx: Context) {
            try {
                ctx.stopService(Intent(ctx, CaptureService::class.java))
            } catch (_: Exception) {
            }
            ensureRunning(ctx)
        }

        @Volatile
        private var live: CaptureService? = null

        fun ensureChannel(ctx: Context) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            try { nm.deleteNotificationChannel("xzb_capture") } catch (_: Exception) {}
            if (nm.getNotificationChannel(CHANNEL) == null) {
                val ch = NotificationChannel(CHANNEL, ctx.getString(R.string.capture_channel_name), NotificationManager.IMPORTANCE_HIGH)
                ch.setShowBadge(true)
                ch.enableVibration(true)
                nm.createNotificationChannel(ch)
            }
        }

        private fun ensureRunChannel(ctx: Context) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(RUN_CHANNEL) == null) {
                // IMPORTANCE_MIN 的常驻通知在 ColorOS 上会被折叠/隐藏，进程更容易被清理；
                // 用 LOW 保持可见但不响铃，稳定性明显更好
                val ch = NotificationChannel(RUN_CHANNEL, ctx.getString(R.string.capture_run_channel_name), NotificationManager.IMPORTANCE_LOW)
                ch.setShowBadge(false)
                nm.createNotificationChannel(ch)
            }
        }

        fun listenerEnabled(ctx: Context): Boolean {
            val flat = Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners") ?: ""
            val cn = ComponentName(ctx, CaptureService::class.java)
            return flat.split(":").any { ComponentName.unflattenFromString(it) == cn }
        }

        fun isListening(): Boolean = live != null

        fun openListenerSettings(ctx: Context) {
            ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        fun openBatterySettings(ctx: Context) {
            try {
                ctx.startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:" + ctx.packageName))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
                ctx.startActivity(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }

        fun batteryIgnored(ctx: Context): Boolean {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            return pm.isIgnoringBatteryOptimizations(ctx.packageName)
        }

        fun ensureRunning(ctx: Context) {
            if (!listenerEnabled(ctx)) return
            try {
                ctx.startForegroundService(Intent(ctx, CaptureService::class.java))
            } catch (_: Exception) {
                try {
                    ctx.startService(Intent(ctx, CaptureService::class.java))
                } catch (_: Exception) {
                }
            }
        }

        fun sweepNow() {
            live?.sweepActive()
        }

        fun stopNow(ctx: Context) {
            live?.stopFg()
            try {
                ctx.stopService(Intent(ctx, CaptureService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
