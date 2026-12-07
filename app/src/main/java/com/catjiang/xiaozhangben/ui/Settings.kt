package com.catjiang.xiaozhangben.ui

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.catjiang.xiaozhangben.BuildConfig
import com.catjiang.xiaozhangben.capture.CaptureService
import com.catjiang.xiaozhangben.data.AppViewModel
import com.catjiang.xiaozhangben.data.Category
import com.catjiang.xiaozhangben.data.Defaults
import com.catjiang.xiaozhangben.data.emo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

private val icTheme = emo(0x1F317)
private val icPalette = emo(0x1F3A8)
private val icCats = emo(0x1F5C2, 0xFE0F)
private val icExport = emo(0x1F4E4)
private val icImport = emo(0x1F4E5)
private val icApp = emo(0x1F9FE)
private val icRobot = emo(0x1F916)
private val icOrient = emo(0x1F4F1)

@Composable
fun SettingsScreen(vm: AppViewModel, onOpenCats: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var showTips by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = vm.exportJson()
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    Toast.makeText(ctx, "已导出到所选位置", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(ctx, "导出失败：" + e.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val text = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
                    val (added, skipped) = vm.importJson(text)
                    Toast.makeText(ctx, "导入完成：新增 $added 笔" + if (skipped > 0) "，跳过 $skipped 笔" else "", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(ctx, "导入失败：文件格式不正确", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    var permOn by remember { mutableStateOf(CaptureService.listenerEnabled(ctx)) }
    var batt by remember { mutableStateOf(CaptureService.batteryIgnored(ctx)) }
    var conn by remember { mutableStateOf(CaptureService.isListening()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permOn = CaptureService.listenerEnabled(ctx)
                batt = CaptureService.batteryIgnored(ctx)
                conn = CaptureService.isListening()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    CaptureService.ensureChannel(ctx)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("设置", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(16.dp))

        Text("外观", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(icPalette, fontSize = 17.sp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("主题", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                    Text("长按页面任意处唤出主题面板（主题 / 主题色）", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(icOrient, fontSize = 17.sp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("屏幕方向", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        if (settings.orientation == "auto") "跟随系统自动旋转" else "固定竖屏，手机横放也不旋转",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OrientChip("竖屏", settings.orientation != "auto") { vm.setOrientation("portrait") }
                    OrientChip("跟随", settings.orientation == "auto") { vm.setOrientation("auto") }
                }
            }
        }
        Spacer(Modifier.height(18.dp))

        Text("记账", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable { onOpenCats() }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(icCats, fontSize = 17.sp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("分类管理", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                    Text("左滑分类可编辑、删除", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(18.dp))

        Text("自动抓取", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(icRobot, fontSize = 17.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("自动抓取支付通知", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text("微信/支付宝扣费通知自动进待确认，纯本地解析、不联网", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.captureOn,
                        onCheckedChange = { v ->
                            vm.setCaptureOn(v)
                            if (v && Build.VERSION.SDK_INT >= 33) {
                                notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            }
                            if (v) CaptureService.ensureRunning(ctx) else CaptureService.stopNow(ctx)
                        }
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(vertical = 12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("通知使用权", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            if (permOn) "已开启，可正常抓取" else "未开启，收不到新扣费",
                            fontSize = 12.sp,
                            color = if (permOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                    if (!permOn) {
                        TextButton(onClick = { CaptureService.openListenerSettings(ctx) }) { Text("去开启") }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(vertical = 12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("监听连接状态", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            if (conn) "已连接：系统正在把通知实时推给小账本" else "未连接：系统没有推送通知（权限开着但被系统冻结/拦截，见下方指引）",
                            fontSize = 12.sp,
                            color = if (conn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                    if (!conn) {
                        TextButton(onClick = {
                            CaptureService.restartListener(ctx)
                            CaptureService.openListenerSettings(ctx)
                        }) { Text("重开权限") }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(vertical = 12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("后台不杀 / 电池白名单", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            if (batt) "已加入白名单，可稳定后台抓取" else "未加入：进程被杀后会漏抓，务必允许",
                            fontSize = 12.sp,
                            color = if (batt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                    if (!batt) {
                        TextButton(onClick = { CaptureService.openBatterySettings(ctx) }) { Text("去设置") }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("最近成功抓取：", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        if (settings.lastCap > 0) fmtDateTime(settings.lastCap) else "尚无（可支付一笔试试）",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (settings.lastCap > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        if (!permOn) {
                            Toast.makeText(ctx, "请先开启通知使用权", Toast.LENGTH_LONG).show()
                        } else {
                            val r = CaptureService.selfTest(ctx)
                            Toast.makeText(ctx, when (r) {
                                1 -> "自测已发送：几秒内出现「连通性测试」0.01 元待确认即链路正常；没出现请看抓取日志"
                                -1 -> "监听绑定异常：去系统里把小账本的通知使用权关掉再重新打开"
                                -2 -> "系统没有把通知推送给小账本（监听未连接）：按下方手机设置指引操作后，重新打开一次通知使用权"
                                else -> "系统禁止了小账本显示通知，请先在系统设置里允许"
                            }, Toast.LENGTH_LONG).show()
                        }
                    }) { Text("自测抓取链路") }
                    TextButton(onClick = {
                        val f = java.io.File(ctx.getExternalFilesDir(null), "capture_log.txt")
                        if (!f.exists() || f.length() == 0L) {
                            Toast.makeText(ctx, "还没有日志（先支付一笔试试）", Toast.LENGTH_SHORT).show()
                        } else {
                            try {
                                val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
                                ctx.startActivity(
                                    android.content.Intent(android.content.Intent.ACTION_VIEW)
                                        .setDataAndType(uri, "text/plain")
                                        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } catch (e: Exception) {
                                Toast.makeText(ctx, "请用文件管理器打开：Android/data/com.catjiang.xiaozhangben/files/capture_log.txt", Toast.LENGTH_LONG).show()
                            }
                        }
                    }) { Text("查看抓取日志") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("抓取微信支付", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    Switch(checked = settings.captureWx && settings.captureOn, enabled = settings.captureOn, onCheckedChange = { vm.setCaptureWx(it) })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("抓取支付宝支付", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    Switch(checked = settings.captureAli && settings.captureOn, enabled = settings.captureOn, onCheckedChange = { vm.setCaptureAli(it) })
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("不经通知直接插一条假账单，仅预览确认流程：", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.testCapture() }) { Text("模拟一笔") }
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showTips = !showTips }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "使用说明 · 后台保活 / 漏抓排查",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (showTips) "收起" else "详情",
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        if (showTips) "  ▴" else "  ▾",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.primary
                    )
                }
                androidx.compose.animation.AnimatedVisibility(visible = showTips) {
                    Column {
                        Text(
                            "后台保活（通用说明）：① 允许本应用「自启动 / 后台运行」；② 加入电池优化白名单（上方未显示「已加入」就点「去设置」）；③ 最近任务里把小账本卡片下拉锁定；④ 各手机把这些入口放在不同位置（常见于「设置 - 电池」「手机管家 - 应用管理」），上面的按钮打不开对应页面时，可在「设置 - 应用 - 小账本」里手动查找。",
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "使用要点：① 不需要每次支付前打开本 App，正常是全程后台自动抓；② 万某笔漏了：那条支付通知别从通知栏划掉，下次打开小账本会自动补捞入账；③ 漏了就点「查看抓取日志」发我：日志为空=通知没送到（按上面指引做）；日志有「忽略(无支出关键词/无金额)」=我改解析规则。日志路径：Android/data/com.catjiang.xiaozhangben/files/capture_log.txt",
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))

        Text("数据", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
            Column {
                Row(
                    Modifier.fillMaxWidth().clickable { exportLauncher.launch(backupFileName()) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(icExport, fontSize = 17.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("导出数据", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text("选择保存位置，导出 JSON 备份文件", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Row(
                    Modifier.fillMaxWidth().clickable { importLauncher.launch(arrayOf("application/json", "text/*", "*/*")) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(icImport, fontSize = 17.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("导入数据", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text("选择备份文件，合并去重导入", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(18.dp))

        Text("关于", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(icApp, fontSize = 17.sp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("小账本", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                    Text("本地记账，数据不出手机", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("版本 " + BuildConfig.VERSION_NAME, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun CategoriesScreen(vm: AppViewModel, cats: List<Category>, onBack: () -> Unit) {
    var editingCat by remember { mutableStateOf<Category?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Category?>(null) }
    // 当前查看的分类类型：0 支出 / 1 收入（之前混在一起，分不清哪个属于哪边）
    var kind by remember { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "返回") }
            Text("分类管理", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.weight(1f))
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(3.dp)
            ) {
                listOf(0 to "支出", 1 to "收入").forEach { (v, label) ->
                    val on = kind == v
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { kind = v }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            label, fontSize = 12.sp,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                            color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 24.dp)
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
                    Column {
                        val list = cats.filter { it.kind == kind }
                        if (list.isEmpty()) {
                            Text(
                                "还没有" + (if (kind == 1) "收入" else "支出") + "分类，点下面新增",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                        list.forEachIndexed { i, c ->
                            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            SwipeRow(
                                onEdit = { editingCat = c },
                                onDelete = { if (!c.locked) deleting = c },
                                onClick = { editingCat = c },
                                content = {
                                    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) { Text(c.icon, fontSize = 19.sp) }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(c.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                            // 只有「其他」需要说明它是保留分类；其余行不再重复
                                            // 「左滑可编辑或删除」——那是全列表通用的操作提示，写在列表下方一次就够
                                            if (c.locked) {
                                                Text(
                                                    "保留分类，不可删除",
                                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .clickable { adding = true }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("＋ 新增分类", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "左滑分类可编辑或删除；「其他」为保留分类，不可删除。删除已被使用的分类时，其账单会自动归入「其他」。",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp
                )
            }
        }
    }

    if (adding || editingCat != null) {
        CategoryDialog(
            initial = editingCat,
            defaultKind = kind,
            onDismiss = { adding = false; editingCat = null },
            onSave = { name, icon, k ->
                val e = editingCat
                if (e == null) vm.addCat(name, icon, k) else vm.saveCat(e.copy(name = name, icon = icon, kind = k))
                adding = false
                editingCat = null
            }
        )
    }

    deleting?.let { c ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("删除分类") },
            text = { Text("确定删除分类「${c.name}」吗？该分类下的账单将自动归入「其他」。") },
            confirmButton = {
                TextButton(onClick = { vm.deleteCat(c); deleting = null }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } }
        )
    }
}

@Composable
fun CategoryDialog(
    initial: Category?,
    defaultKind: Int = 0,
    onDismiss: () -> Unit,
    onSave: (String, String, Int) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var icon by remember { mutableStateOf(initial?.icon ?: Defaults.emojiChoices[15]) }
    var catKind by remember { mutableIntStateOf(initial?.kind ?: defaultKind) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "新增分类" else "编辑分类") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("分类名称") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("归属", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(10.dp))
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(3.dp)
                    ) {
                        listOf(0 to "支出分类", 1 to "收入分类").forEach { (v, label) ->
                            val on = catKind == v
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    .clickable { catKind = v }
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    label, fontSize = 11.sp,
                                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Defaults.emojiChoices.chunked(6).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { e ->
                            val on = e == icon
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant)
                                    .border(if (on) 1.5.dp else 0.dp, if (on) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(10.dp))
                                    .clickable { icon = e },
                                contentAlignment = Alignment.Center
                            ) { Text(e, fontSize = 17.sp) }
                        }
                        repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val n = name.trim()
                if (n.isNotEmpty()) onSave(n, icon, catKind)
            }) { Text(if (initial == null) "添加" else "保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/** 屏幕方向的小胶囊按钮（选中填主色） */
@Composable
private fun OrientChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
