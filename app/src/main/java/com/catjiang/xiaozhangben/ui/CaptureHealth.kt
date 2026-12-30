package com.catjiang.xiaozhangben.ui

import android.app.NotificationManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.catjiang.xiaozhangben.capture.CaptureService
import com.catjiang.xiaozhangben.capture.PermGuide
import com.catjiang.xiaozhangben.capture.PermState
import com.catjiang.xiaozhangben.data.AppSettings
import com.catjiang.xiaozhangben.data.AppViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// 连接回调和系统权限是两件事。即使连接没有变化，从系统设置回来也要重查权限。
@Composable
private fun rememberCapturePermissions(): PermState {
    val ctx = LocalContext.current
    val connected by CaptureService.connected.collectAsStateWithLifecycle()
    var permissions by remember(ctx) { mutableStateOf(PermGuide.state(ctx)) }
    LifecycleResumeEffect(ctx, connected) {
        val state = PermGuide.state(ctx)
        val channel = ctx.getSystemService(NotificationManager::class.java)
            ?.getNotificationChannel(CaptureService.CHANNEL)
        permissions = state.copy(notify = state.notify && channel?.importance != NotificationManager.IMPORTANCE_NONE)
        onPauseOrDispose { }
    }
    return permissions.copy(live = connected)
}

private fun AppSettings.statusLabel(p: PermState): String = when {
    !captureOn -> "已关闭"
    !captureWx && !captureAli -> "未选择支付来源"
    !p.listener -> "未开启通知使用权"
    !p.live -> "监听未连接"
    !captureAli -> "仅监听微信"
    !captureWx -> "仅监听支付宝"
    else -> "监听已连接"
}

@Composable
fun captureStatus(settings: AppSettings): String = settings.statusLabel(rememberCapturePermissions())

@Composable
fun CaptureHealth(vm: AppViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val permissions = rememberCapturePermissions()
    var open by rememberSaveable { mutableStateOf(false) }
    SkinCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { open = true }
                .heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("自动记账 · " + settings.statusLabel(permissions), Modifier.weight(1f),
                fontWeight = FontWeight.Medium, fontSize = 13.sp)
            Text("设置", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        }
    }
    if (open) CaptureSettingsDialog(vm, settings, permissions) { open = false }
}

@Composable
private fun CaptureSettingsDialog(vm: AppViewModel, settings: AppSettings, p: PermState, close: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val active = settings.captureOn && (settings.captureWx || settings.captureAli)
    val canConnect = active && p.listener
    var scanning by remember { mutableStateOf(false) }
    var message by remember(settings.captureOn, settings.captureWx, settings.captureAli, p.listener, p.live) {
        mutableStateOf("")
    }
    LaunchedEffect(message, scroll.maxValue) {
        if (message.isNotEmpty()) scroll.animateScrollTo(scroll.maxValue)
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("自动记账", fontFamily = LocalSkin.current.titleFamily) },
        text = {
            Column(Modifier.verticalScroll(scroll)) {
                Caption("仅在手机上识别支付通知。识别后先放入待确认，核对后再入账。")
                CaptureSwitch("读取支付通知", settings.captureOn, !scanning, vm::setCaptureOn)
                CaptureSwitch("微信支付", settings.captureWx, settings.captureOn && !scanning, vm::setCaptureWx)
                CaptureSwitch("支付宝", settings.captureAli, settings.captureOn && !scanning, vm::setCaptureAli)
                if (settings.captureOn && !active) Caption("请至少选择一个支付来源。")
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                HealthRow("通知使用权", if (p.listener) "已授权" else "未授权，无法读取", if (p.listener) "管理" else "去授权") {
                    PermGuide.openListener(ctx)
                }
                HealthRow("监听连接", when {
                    !active -> "已暂停"
                    !p.listener -> "等待授权"
                    !p.live -> "未连接"
                    else -> "已连接"
                }, if (canConnect) "重新连接" else null, !scanning) {
                    CaptureService.restartListener(ctx)
                    message = "已请求重新连接。若仍未连接，请关闭通知使用权后再开启。"
                }
                HealthRow("待确认提醒", if (p.notify) "已开启" else "已关闭，不影响识别", "设置") {
                    PermGuide.openNotify(ctx)
                }
                if (!p.battery && active) {
                    HealthRow("电池优化", "若后台漏记，可放宽限制", "设置") { PermGuide.openBattery(ctx) }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text("最近成功识别", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Caption(if (settings.lastCap > 0) fmtDateTime(settings.lastCap) else "暂无识别记录")
                Caption("补扫仅检查近 12 小时仍在通知栏的支付通知，已清除的通知无法恢复。")
                if (message.isNotEmpty()) {
                    Text(message, Modifier.padding(top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("完成") } },
        dismissButton = {
            TextButton(enabled = canConnect && p.live && !scanning, onClick = {
                scanning = true
                message = ""
                scope.launch {
                    try {
                        val count = withContext(Dispatchers.IO) { CaptureService.rescan() }
                        message = when (count) {
                            null -> "暂时无法补扫，请检查连接后重试。"
                            0 -> "补扫完成，没有新的待确认支出。"
                            else -> "补扫完成，新增 $count 笔待确认支出。"
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        message = "补扫失败，请稍后重试。"
                    } finally {
                        scanning = false
                    }
                }
            }) { Text(if (scanning) "补扫中…" else "补扫通知") }
        }
    )
}

@Composable
private fun CaptureSwitch(label: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked, enabled, Role.Switch, change).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 14.sp)
        Switch(checked = checked, enabled = enabled, onCheckedChange = null)
    }
}

@Composable
private fun HealthRow(label: String, detail: String, action: String?, enabled: Boolean = true, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Caption(detail)
        }
        if (action != null) TextButton(onClick = click, enabled = enabled) { Text(action) }
    }
}

@Composable
private fun Caption(text: String) {
    Text(text, fontSize = 12.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
