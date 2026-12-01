package com.xzb.fakenotifier

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * 小账本 · 支付通知模拟器（只在模拟器上用于调试抓取链路，不交付给用户）
 *
 * 原理：本 App 通过 productFlavors 伪装包名为 com.tencent.mm / com.eg.android.AlipayGphone，
 * 发通知时小账本的 NotificationListenerService 会当成真实微信/支付宝扣费通知处理，
 * 从而可以用任意文案回归 capture/Rules.kt（真机上不可能这么干：会与真微信/支付宝冲突）。
 *
 * 支持 adb 驱动（无需点屏幕）：
 *   adb shell am start -n com.tencent.mm/com.xzb.fakenotifier.MainActivity \
 *       --es title "微信支付" --es text "你已支付￥18.80" --ez send true
 */
class MainActivity : Activity() {

    private lateinit var etTitle: EditText
    private lateinit var etText: EditText

    /** 模拟微信/支付宝复用同一通知槽位（同一 id 反复更新），这是真机上的常见形态 */
    private var slotId = 1001

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ensureChannel()

        val pad = dp(14)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(pad, pad, pad, pad)

        root.addView(
            tv(
                "XZB 支付通知模拟器\n包名：" + packageName +
                    "\n改标题/正文后点发送，小账本会按真实通知解析（走 Rules.kt）。",
                13f
            )
        )

        etTitle = EditText(this)
        etTitle.hint = "通知标题（如：微信支付）"
        etTitle.isSingleLine = true
        root.addView(etTitle, lp())

        etText = EditText(this)
        etText.hint = "通知正文（如：你已支付￥18.80）"
        etText.minLines = 2
        root.addView(etText, lp())

        root.addView(btn("发送（复用同一通知槽位）") { send(false) })
        root.addView(btn("发送（新通知槽位）") { send(true) })
        root.addView(btn("清空本 App 的通知") {
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
            toast("已清空")
        })

        root.addView(tv("历史真机文案（点一下填入，便于回归）", 12f))
        for (p in PRESETS) {
            root.addView(btn(p.first + " ｜ " + p.second.replace("\n", " ").take(30)) {
                etTitle.setText(p.first)
                etText.setText(p.second)
            })
        }

        val sc = ScrollView(this)
        sc.addView(root)
        setContentView(sc)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }
        applyIntent(intent)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        applyIntent(intent)
    }

    private fun applyIntent(i: Intent?) {
        if (i == null) return
        val t = i.getStringExtra("title")
        val x = i.getStringExtra("text")
        if (t != null) etTitle.setText(t)
        if (x != null) etText.setText(x)
        if (i.getBooleanExtra("send", false) && t != null && x != null) {
            send(i.getBooleanExtra("newSlot", false))
        }
    }

    private fun send(newSlot: Boolean) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.areNotificationsEnabled()) {
            toast("系统未允许本 App 发通知，请先授权")
        }
        val title = etTitle.text.toString().ifBlank { "微信支付" }
        val body = etText.text.toString().ifBlank { "你已支付￥0.01" }
        if (newSlot) slotId++
        val n = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_more)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setAutoCancel(false)
            .build()
        nm.notify(slotId, n)
        toast("已发送：" + title)
    }

    private fun ensureChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "模拟支付通知", NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    private fun lp(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)

    private fun tv(s: String, size: Float): TextView = TextView(this).apply {
        text = s
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setPadding(0, dp(8), 0, dp(4))
    }

    private fun btn(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        isAllCaps = false
        visibility = View.VISIBLE
        setOnClickListener { onClick() }
    }

    companion object {
        private const val CHANNEL_ID = "fake_pay"

        /** 前三条来自真机日志（docs/auto-capture-design.md），其余为常见文案 */
        private val PRESETS = listOf(
            "微信支付" to "你已支付￥18.80\n商户名称：罗森便利店",
            "支付成功" to "你有一笔13.40元的支出，点击领取6个支付宝积分。",
            "支付宝卡包" to "你有1个红包待领取，支付立减￥12",
            "微信支付" to "你已向张三转账￥50.00",
            "微信支付" to "退款到账 ￥18.80",
            "微信支付" to "你已支付￥0.01 商户：连通性测试"
        )
    }
}
