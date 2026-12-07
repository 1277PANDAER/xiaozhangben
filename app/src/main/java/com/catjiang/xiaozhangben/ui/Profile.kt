package com.catjiang.xiaozhangben.ui

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.catjiang.xiaozhangben.BuildConfig
import com.catjiang.xiaozhangben.capture.CaptureService
import com.catjiang.xiaozhangben.data.AppViewModel
import com.catjiang.xiaozhangben.data.emo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

private val avatarChoices = listOf(
    emo(0x1F431), emo(0x1F436), emo(0x1F43B), emo(0x1F42F),
    emo(0x1F438), emo(0x1F430), emo(0x1F43C), emo(0x1F981),
    emo(0x1F984), emo(0x1F427), emo(0x1F426), emo(0x1F42F),
    emo(0x1F9D1), emo(0x1F468), emo(0x1F469), emo(0x1F466),
    emo(0x2600, 0xFE0F), emo(0x1F319), emo(0x2B50), emo(0x1F340)
)

/** 我的：头像 / 剩余资产 / 账本统计 / 功能入口 / 内嵌设置 */
@Composable
fun ProfileScreen(
    vm: AppViewModel,
    onOpenCats: () -> Unit,
    onOpenTheme: () -> Unit
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val txs by vm.txs.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val expenseTxs = remember(txs) { txs.filter { it.type == 0 } }
    val incomeTxs = remember(txs) { txs.filter { it.type == 1 } }
    val totalExpense = remember(expenseTxs) { expenseTxs.sumOf { it.amount } }
    val totalIncome = remember(incomeTxs) { incomeTxs.sumOf { it.amount } }
    // 账面结余（收入 − 支出）与「剩余资产」分开：后者还要加上人工校正量
    val calcBalance = totalIncome - totalExpense
    val balance = calcBalance + settings.balanceAdjust
    val count = txs.size
    val days = remember(txs) { txs.map { dayStart(it.at) }.distinct().sorted() }
    val dayCount = days.size
    val firstAt = remember(txs) { txs.minOfOrNull { it.at } ?: 0L }
    val streak = remember(days) { streakOf(days) }
    val avg = if (dayCount > 0) totalExpense / dayCount else 0L
    val monthExpense = remember(expenseTxs) {
        val ms = monthStart()
        expenseTxs.filter { it.at >= ms }.sumOf { it.amount }
    }
    val monthIncome = remember(incomeTxs) {
        val ms = monthStart()
        incomeTxs.filter { it.at >= ms }.sumOf { it.amount }
    }

    var editProfile by remember { mutableStateOf(false) }
    var diag by remember { mutableStateOf(false) }
    var balEdit by remember { mutableStateOf(false) }
    var balInput by remember { mutableStateOf("") }
    var nick by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf("") }

    var avatarPath by remember { mutableStateOf(settings.avatarPath) }
    val avatarFile = remember(settings.avatarPath) {
        settings.avatarPath.takeIf { it.isNotBlank() }?.let { java.io.File(it) }?.takeIf { it.exists() }
    }
    val avatarBitmap = remember(avatarFile?.path, avatarFile?.lastModified()) {
        avatarFile?.let { decodeAvatar(it, 256) }
    }
    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val f = java.io.File(ctx.filesDir, "avatar.jpg")
                    withContext(Dispatchers.IO) {
                        ctx.contentResolver.openInputStream(uri)?.use { input ->
                            f.outputStream().use { out -> input.copyTo(out) }
                        }
                    }
                    avatarPath = f.absolutePath
                    vm.setAvatarPath(f.absolutePath)
                    Toast.makeText(ctx, "头像已更新", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(ctx, "读取图片失败", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // 抓取状态
    var permOn by remember { mutableStateOf(CaptureService.listenerEnabled(ctx)) }
    var batt by remember { mutableStateOf(CaptureService.batteryIgnored(ctx)) }
    var conn by remember { mutableStateOf(CaptureService.isListening()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                permOn = CaptureService.listenerEnabled(ctx)
                batt = CaptureService.batteryIgnored(ctx)
                conn = CaptureService.isListening()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    CaptureService.ensureChannel(ctx)

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = vm.exportJson()
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    Toast.makeText(ctx, "已导出", Toast.LENGTH_SHORT).show()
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

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Text("我的", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(12.dp))

        // —— 主视觉卡：头像 / 昵称 / 剩余资产 ——
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                        )
                    )
                )
        ) {
            // 贴纸感：卡片右半边铺一块「虚化 + 左淡右浓」的头像，与头像同步
            if (avatarBitmap != null) {
                Image(
                    bitmap = avatarBitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .fillMaxWidth(0.66f)
                        .graphicsLayer { alpha = 0.58f }
                        .blur(11.dp)
                        .drawWithContent {
                            drawContent()
                            // 左侧渐隐，右侧保留，避免糊住文字区
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0.00f to Color.Transparent,
                                    0.35f to Color.Black.copy(alpha = 0.55f),
                                    1.00f to Color.Black
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                )
            } else {
                Text(
                    settings.avatar.ifBlank { emo(0x1F431) },
                    fontSize = 108.sp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 2.dp)
                        .graphicsLayer { alpha = 0.16f; rotationZ = -8f }
                )
            }
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(54.dp)
                            .shadow(6.dp, RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap.asImageBitmap(),
                                contentDescription = "头像",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(settings.avatar.ifBlank { emo(0x1F431) }, fontSize = 28.sp)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            settings.nick.ifBlank { "账本主人" },
                            fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "记账 " + dayCount + " 天 · 当前连续 " + streak + " 天",
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
                            .clickable {
                                nick = settings.nick
                                avatar = settings.avatar.ifBlank { emo(0x1F431) }
                                editProfile = true
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("编辑", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("剩余资产", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = "校正剩余资产",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    // 与主页「结余」（仅所选时间段）区分：这里是全部历史的收入 − 支出
                    Text("全部账单", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            balInput = balanceInput(balance)
                            balEdit = true
                        }
                        .padding(horizontal = 2.dp, vertical = 1.dp)
                ) {
                    Text(
                        money(balance),
                        fontSize = 34.sp, fontWeight = FontWeight.ExtraBold,
                        color = if (balance >= 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillChip("总记录支出 " + money(totalExpense), MaterialTheme.colorScheme.error)
                }
            }
        }

        // —— 2×2 统计 ——
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(
                "总笔数", count.toString(),
                if (firstAt > 0) "从 " + fmtMonth(firstAt) + " 记起" else "还没有记录",
                Modifier.weight(1f)
            )
            StatCard(
                "记账天数", dayCount.toString() + " 天",
                "最长连续 " + longestStreak(days) + " 天",
                Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // 「共 N 天」与主卡、记账天数卡重复，改成说清日均口径
            StatCard("日均支出", money(avg), "按记账日均摊", Modifier.weight(1f))
            StatCard(
                "本月结余", money(monthIncome - monthExpense),
                // v1.8.9 起汇总位不露收入，这里保持一致，只说口径
                "本月收入 − 支出",
                Modifier.weight(1f),
                if (monthIncome - monthExpense >= 0) Color(0xFF10B981) else MaterialTheme.colorScheme.error
            )
        }

        // —— 功能胶囊 ——
        Spacer(Modifier.height(14.dp))
        Text("常用", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FuncPill("分类管理", Modifier.weight(1f)) { onOpenCats() }
            FuncPill("导出", Modifier.weight(1f)) { exportLauncher.launch("xiaozhangben-" + BuildConfig.VERSION_NAME + ".json") }
            FuncPill("导入", Modifier.weight(1f)) { importLauncher.launch(arrayOf("application/json", "text/*", "*/*")) }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FuncPill(
                if (settings.orientation == "auto") "屏幕方向：跟随" else "屏幕方向：竖屏",
                Modifier.weight(1.4f)
            ) { vm.setOrientation(if (settings.orientation == "auto") "portrait" else "auto") }
            FuncPill("抓取诊断", Modifier.weight(1f)) { diag = true }
        }

        // —— 自动抓取 ——
        Spacer(Modifier.height(14.dp))
        Text("自动抓取", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("读取支付通知", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    Text("微信 / 支付宝扣费自动进待确认，纯本地解析", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = settings.captureOn,
                    onCheckedChange = {
                        vm.setCaptureOn(it)
                        if (it) CaptureService.ensureRunning(ctx) else CaptureService.stopNow(ctx)
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            StatusDot("通知使用权", permOn) { CaptureService.openListenerSettings(ctx) }
            StatusDot("监听连接", conn) { CaptureService.restartListener(ctx) }
            StatusDot("后台不被杀", batt) { CaptureService.openBatterySettings(ctx) }
        }

        // —— 关于 ——
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("小账本", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.weight(1f))
            Text("v" + BuildConfig.VERSION_NAME, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // 底部导航已加 navigationBarsPadding，这里再多留一点，滚到底不会贴到导航上
        Spacer(Modifier.height(40.dp))
    }

    if (diag) {
        AlertDialog(
            onDismissRequest = { diag = false },
            title = { Text("抓取诊断") },
            text = {
                Column {
                    DiagLine("通知使用权", permOn, if (permOn) "已开启" else "未开启")
                    DiagLine("监听连接", conn, if (conn) "已连接" else "未连接")
                    DiagLine("后台白名单", batt, if (batt) "已加入" else "未加入")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "最近成功抓取：" + (if (settings.lastCap > 0) agoText(settings.lastCap) else "从未抓到"),
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (settings.lastCap == 0L) "还没有成功抓过支付通知" else "共 " + txs.count { it.src == 1 } + " 笔自动记录",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!permOn || !conn) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "抓取当前不通：请在系统设置里允许「通知使用权」，并把小账本加入电池白名单 / 自启动",
                            fontSize = 11.5.sp, color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { CaptureService.openListenerSettings(ctx) }) { Text("去开启") }
            },
            dismissButton = { TextButton(onClick = { diag = false }) { Text("知道了") } }
        )
    }

    if (balEdit) {
        AlertDialog(
            onDismissRequest = { balEdit = false },
            title = { Text("校正剩余资产") },
            text = {
                Column {
                    Text(
                        "账面结余（收入 − 支出）" + money(calcBalance),
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = balInput,
                        onValueChange = { balInput = signedAmountInput(it) },
                        label = { Text("实际余额（元）") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "填你现在钱包里实际有多少，差额只改这个数字，不会生成账单。",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (settings.balanceAdjust != 0L) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "已校正 " + money(settings.balanceAdjust),
                                fontSize = 11.sp, color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = {
                                vm.setBalanceAdjust(0L)
                                balEdit = false
                            }) { Text("恢复账面值", fontSize = 12.sp) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setBalanceAdjust(centsFromSigned(balInput) - calcBalance)
                    balEdit = false
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { balEdit = false }) { Text("取消") } }
        )
    }

    if (editProfile) {
        AlertDialog(
            onDismissRequest = { editProfile = false },
            title = { Text("编辑资料") },
            text = {
                Column {
                    OutlinedTextField(
                        value = nick,
                        onValueChange = { nick = it.take(12) },
                        label = { Text("昵称") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("头像", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = {
                            pickAvatar.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }) { Text("从相册选择", fontSize = 12.sp) }
                        if (settings.avatarPath.isNotBlank()) {
                            TextButton(onClick = {
                                vm.setAvatarPath("")
                                avatarPath = ""
                            }) { Text("用表情", fontSize = 12.sp) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    avatarChoices.distinct().chunked(8).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { e ->
                                val on = e == avatar
                                Box(
                                    Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent)
                                        .border(
                                            if (on) 2.dp else 0.dp,
                                            if (on) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { avatar = e },
                                    contentAlignment = Alignment.Center
                                ) { Text(e, fontSize = 18.sp) }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setNick(nick.trim())
                    vm.setAvatar(avatar)
                    editProfile = false
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { editProfile = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun PillChip(text: String, color: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, fontSize = 11.sp, color = color, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StatCard(label: String, value: String, sub: String, modifier: Modifier = Modifier, valueColor: Color? = null) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp)
    ) {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(3.dp))
        Text(
            value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold,
            color = valueColor ?: MaterialTheme.colorScheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(sub, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun FuncPill(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

@Composable
private fun StatusDot(label: String, ok: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (ok) Color(0xFF10B981) else MaterialTheme.colorScheme.error)
        )
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.weight(1f))
        Text(
            if (ok) "正常" else "去开启",
            fontSize = 11.sp,
            color = if (ok) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
        )
    }
}

/** 诊断弹窗里的一行状态 */
@Composable
private fun DiagLine(label: String, ok: Boolean, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(8.dp).clip(CircleShape)
                .background(if (ok) Color(0xFF10B981) else MaterialTheme.colorScheme.error)
        )
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.weight(1f))
        Text(
            value, fontSize = 12.sp,
            color = if (ok) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
        )
    }
}

/** 把时间戳说成「3 分钟前」这种 */
private fun agoText(ts: Long): String {
    val diff = System.currentTimeMillis() - ts
    if (diff < 0) return "刚刚"
    val min = diff / 60_000
    return when {
        min < 1 -> "刚刚"
        min < 60 -> min.toString() + " 分钟前"
        min < 60 * 24 -> (min / 60).toString() + " 小时前"
        else -> (min / 60 / 24).toString() + " 天前"
    }
}

/** 连续记账天数：从今天（或昨天）往前数，中间断一天就停 */
private fun streakOf(days: List<Long>): Int {
    if (days.isEmpty()) return 0
    val set = days.toHashSet()
    var cursor = dayStart(System.currentTimeMillis())
    if (cursor !in set) cursor -= 86_400_000L
    var n = 0
    while (cursor in set) {
        n++
        cursor -= 86_400_000L
    }
    return n
}

/** 历史最长连续天数 */
private fun longestStreak(days: List<Long>): Int {
    if (days.isEmpty()) return 0
    var best = 1
    var cur = 1
    for (i in 1 until days.size) {
        cur = if (days[i] - days[i - 1] == 86_400_000L) cur + 1 else 1
        if (cur > best) best = cur
    }
    return best
}

/** 相册头像解码：按 2 的幂降采样，避免大图 OOM */
private fun decodeAvatar(f: java.io.File, max: Int): android.graphics.Bitmap? = try {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.path, opts)
    var sample = 1
    while (opts.outWidth / sample > max * 2) sample *= 2
    val real = BitmapFactory.Options().apply { inSampleSize = sample }
    BitmapFactory.decodeFile(f.path, real)
} catch (e: Exception) {
    null
}

private fun fmtMonth(ts: Long): String {
    val c = java.util.Calendar.getInstance().apply { timeInMillis = ts }
    return (c.get(java.util.Calendar.YEAR)).toString() + "." + (c.get(java.util.Calendar.MONTH) + 1)
}

/** 把带符号的余额（分）变成输入框初值，如 -1234 → "-12.34" */
private fun balanceInput(cents: Long): String =
    (if (cents < 0) "-" else "") + amountText(if (cents < 0) -cents else cents)

/** 金额输入框清洗：允许一个前导负号，其余交给 sanitizeAmount */
private fun signedAmountInput(raw: String): String {
    val neg = raw.trim().startsWith("-")
    val body = sanitizeAmount(raw)
    return if (neg) "-" + body else body
}

/** 带符号输入 → 分 */
private fun centsFromSigned(raw: String): Long {
    val neg = raw.trim().startsWith("-")
    val v = centsFromInput(sanitizeAmount(raw))
    return if (neg) -v else v
}
