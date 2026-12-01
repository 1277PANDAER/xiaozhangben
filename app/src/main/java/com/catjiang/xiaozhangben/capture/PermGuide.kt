package com.catjiang.xiaozhangben.capture

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

/**
 * 权限/后台存活引导 —— 全通用实现，不针对任何厂商或机型写死逻辑。
 *
 * 原则：
 * 1. 优先使用 Android 公共 API（通知设置、电池优化、应用详情），所有机型都认。
 * 2. 「自启动」没有公共 API，只能用「候选组件探测 + 失败回退」的方式：
 *    逐个尝试系统里可能存在的启动管理页，有一个能开就开，全都打不开就回退到应用详情页。
 *    这是能力探测，不是机型判断 —— 任何手机拿到都能跑，未命中也不会崩。
 */
data class PermState(
    val notify: Boolean,
    val listener: Boolean,
    val battery: Boolean,
    val live: Boolean
) {
    val allOk: Boolean get() = notify && listener && battery
    val doneCount: Int get() = listOf(notify, listener, battery).count { it }
}

object PermGuide {

    fun state(ctx: Context): PermState = PermState(
        notify = notificationsOn(ctx),
        listener = CaptureService.listenerEnabled(ctx),
        battery = batteryIgnored(ctx),
        live = CaptureService.isListening()
    )

    fun notificationsOn(ctx: Context): Boolean = try {
        NotificationManagerCompat.from(ctx).areNotificationsEnabled()
    } catch (_: Exception) {
        true
    }

    fun batteryIgnored(ctx: Context): Boolean = try {
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(ctx.packageName)
    } catch (_: Exception) {
        false
    }

    /** 通知使用权总开关页（系统级，所有 Android 版本都有） */
    fun openListener(ctx: Context) {
        try {
            ctx.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            openAppDetails(ctx)
        }
    }

    /** 本应用的通知设置页（允许通知、横幅、声音） */
    fun openNotify(ctx: Context) {
        try {
            val i = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:" + ctx.packageName))
            }
            ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            openAppDetails(ctx)
        }
    }

    /** 电池优化白名单：直接弹「是否允许忽略电池优化」；部分系统会回退到列表页 */
    fun openBattery(ctx: Context) {
        try {
            ctx.startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:" + ctx.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            try {
                ctx.startActivity(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
                openAppDetails(ctx)
            }
        }
    }

    fun openAppDetails(ctx: Context) {
        try {
            ctx.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:" + ctx.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }

    /**
     * 尝试打开「自启动 / 后台运行管理」页面。
     * 返回 true 表示成功打开了某个厂商的管理页；false 表示没有命中，已回退到应用详情页，
     * 此时界面应提示用户「在应用信息里找到权限/自启动相关入口」。
     */
    fun openAutoStart(ctx: Context): Boolean {
        // 候选：各厂商历史版本出现过的启动管理 Activity。全部用 try/catch 探测，不存在就跳过。
        val candidates = listOf(
            // 通用：部分系统把「后台限制」放在应用详情
            ComponentName("com.android.settings", "com.android.settings.applications.appinfo.AppInfoDashboardActivity"),
            // ColorOS / realme UI / OxygenOS
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
            ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
            // MIUI / HyperOS
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            // EMUI / HarmonyOS / MagicOS
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"),
            ComponentName("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            ComponentName("com.hihonor.systemmanager", "com.hihonor.systemmanager.appcontrol.activity.StartupAppControlActivity"),
            // vivo / iQOO
            ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
            ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
            // 三星
            ComponentName("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"),
            // 魅族
            ComponentName("com.meizu.safe", "com.meizu.safe.permission.SmartBGActivity"),
            // 联想 / 乐视 / 其他常见
            ComponentName("com.lenovo.safecenter", "com.lenovo.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.letv.android.letvsafe", "com.letv.android.letvsafe.AutobootManageActivity"),
            ComponentName("com.asus.mobilemanager", "com.asus.mobilemanager.autostart.AutoStartActivity")
        )
        for (c in candidates) {
            try {
                ctx.startActivity(
                    Intent().setComponent(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                return true
            } catch (_: Exception) {
                // 该机型没有这个页面，继续探测下一个
            }
        }
        openAppDetails(ctx)
        return false
    }

    /** 一键把超时/后台限制相关的系统页都排队打开不现实，只能逐项跳；这里只做「断线自救」 */
    fun rebindNow(ctx: Context) {
        CaptureService.restartListener(ctx)
    }
}
