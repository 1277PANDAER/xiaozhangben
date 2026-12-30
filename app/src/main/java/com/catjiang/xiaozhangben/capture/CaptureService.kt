package com.catjiang.xiaozhangben.capture

import android.app.Notification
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class CaptureService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dao by lazy { AppDb.get(applicationContext).dao() }
    private val scanLock = Mutex()

    override fun onCreate() {
        super.onCreate()
        ensureChannel(applicationContext)
        ensureRunChannel(applicationContext)
        log("服务进程启动(onCreate)")
    }

    override fun onListenerConnected() {
        live = this
        connection.value = true
        log("监听已连接（开始接收系统通知）")
        scope.launch {
            if (live !== this@CaptureService) return@launch
            if (enabled()) {
                startFg()
                rescan()
            } else stopFg()
        }
    }

    override fun onListenerDisconnected() {
        log("监听已断开 → 请求系统重新绑定")
        if (live === this) {
            live = null
            connection.value = false
        }
        scheduleRebind(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startFg()
        scope.launch { if (!enabled()) stopFg() }
        return START_STICKY
    }

    override fun onDestroy() {
        log("服务销毁(onDestroy)")
        if (live === this) {
            live = null
            connection.value = false
        }
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun enabled(): Boolean {
        return try {
            val (on, wx, ali) = CapturePrefs.read(applicationContext)
            on && (wx || ali) && listenerEnabled(applicationContext)
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { false }
    }

    private suspend fun scan(): Int? = scanLock.withLock {
        if (!enabled() || live !== this) return@withLock null
        val active = runCatching { activeNotifications }.getOrNull() ?: return@withLock null
        var count = 0
        for (sbn in active) count += feed(sbn, fromSweep = true)
        count
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != Rules.PKG_WX && sbn.packageName != Rules.PKG_ALI &&
            !(sbn.packageName == packageName && sbn.tag == SELF_TAG)) return
        scope.launch { feed(sbn, fromSweep = false) }
    }

    private suspend fun feed(sbn: StatusBarNotification, fromSweep: Boolean): Int {
        val self = sbn.packageName == packageName && sbn.tag == SELF_TAG
        if (self && fromSweep) return 0
        val pkg = if (self) Rules.PKG_WX else sbn.packageName
        if (pkg != Rules.PKG_WX && pkg != Rules.PKG_ALI) return 0
        var count = 0
        try {
            val (on, wx, ali) = CapturePrefs.read(applicationContext)
            if (!on || (pkg == Rules.PKG_WX && !wx) || (pkg == Rules.PKG_ALI && !ali)) return 0
            val n = sbn.notification
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return 0
            val now = System.currentTimeMillis()
            val timestamp = noticeTime(n.`when`, sbn.postTime, now)
            val extras = n.extras ?: return 0
            fun field(key: String) = extras.getCharSequence(key)?.toString().orEmpty()
            val fields = buildList {
                add(field(Notification.EXTRA_BIG_TEXT))
                add(field(Notification.EXTRA_TEXT))
                extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach { add(it.toString()) }
                add(field(Notification.EXTRA_SUB_TEXT))
                add(field(Notification.EXTRA_SUMMARY_TEXT))
                add(field(Notification.EXTRA_INFO_TEXT))
            }
            val messages = runCatching {
                NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)?.messages?.map {
                    NoticeMessage(it.person?.name?.toString(), it.text.toString(), it.timestamp)
                }
            }.getOrNull().orEmpty()
            val notices = paymentNotices(field(Notification.EXTRA_TITLE), field(Notification.EXTRA_TITLE_BIG),
                field(Notification.EXTRA_CONVERSATION_TITLE), fields, messages, timestamp, now)
            for (notice in notices) {
                if (fromSweep && now - notice.at > 12 * 3600_000L) continue
                val payment = Rules.parse(pkg, notice.title, notice.body)
                if (payment == null) {
                    if (!fromSweep && Rules.titleOk(notice.title)) log("忽略(" + Rules.diagnose(notice.title, notice.body) + ")")
                    continue
                }
                val order = notice.orderId
                val legacy = "$pkg|${sbn.key}|${notice.at}|${payment.amount}"
                val sig = if (order.isBlank()) legacy else orderSignal(payment.channel, order)
                if (dao.hasSignal(sig) != 0 && (sig == legacy || dao.hasSignal(legacy) != 0)) continue
                val suggestion = CategorySuggestion(dao.catFlow().first(), dao.txFlow().first())
                val cat = suggestion.suggest(payment.merchant, notice.title + " " + notice.body)
                val at = if (notice.body.contains("时间")) receiptTime(notice.body, now) ?: notice.at else notice.at
                if (fromSweep && now - at > 12 * 3600_000L) continue
                val pending = Pending(channel = payment.channel, amount = payment.amount, merchant = payment.merchant,
                    catId = cat, at = at, created = now)
                if (!dao.acceptNotice(pending, Signal(legacy, now), sig)) continue
                count++
                dao.pruneSignals(now - 7 * 24 * 3600_000L)
                markLast()
                log("命中" + (if (fromSweep) "[补扫]" else "") + (Rules.channelLabel[payment.channel] ?: ""))
                runCatching { notifyReview(payment) }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (e: Exception) {
            log("读取失败 " + e.javaClass.simpleName)
        }
        return count
    }

    private suspend fun markLast() {
        applicationContext.dataStore.edit { it[CapturePrefs.LAST] = System.currentTimeMillis() }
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
            val pi = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java).putExtra("page", "pending"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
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
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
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
            nm.notify(SELF_TAG, id, n)
            // 权限开着但服务没被系统连上（ColorOS 冻结的典型表现）：仍发了通知，只是收不到
            return if (isListening()) 1 else -2
        }

        fun restartListener(ctx: Context) {
            if (!listenerEnabled(ctx)) return
            runCatching { live?.requestUnbind() }
            scheduleRebind(ctx.applicationContext)
            ensureRunning(ctx)
        }

        private val connection = MutableStateFlow(false)
        val connected = connection.asStateFlow()

        private fun scheduleRebind(ctx: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                kotlinx.coroutines.delay(1500L)
                runCatching {
                    val (on, wx, ali) = CapturePrefs.read(ctx)
                    if (on && (wx || ali) && listenerEnabled(ctx) && live == null) {
                        requestRebind(ComponentName(ctx, CaptureService::class.java))
                    }
                }
            }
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
            if (live == null) scheduleRebind(ctx.applicationContext)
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
            live?.scope?.launch { rescan() }
        }

        suspend fun rescan(): Int? = live?.scan()

        fun stopNow(ctx: Context) {
            live?.stopFg()
            try {
                ctx.stopService(Intent(ctx, CaptureService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
