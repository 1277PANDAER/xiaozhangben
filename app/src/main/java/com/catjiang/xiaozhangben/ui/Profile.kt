package com.catjiang.xiaozhangben.ui

import android.graphics.BitmapFactory
import android.media.AudioManager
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
import com.catjiang.xiaozhangben.data.SaveSound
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
    val totalExpense = remember(expenseTxs) { expenseTxs.sumOf { it.amount } }
    val count = expenseTxs.size
    val days = remember(expenseTxs) { expenseTxs.map { dayStart(it.at) }.distinct().sorted() }
    val dayCount = days.size
    val firstAt = remember(expenseTxs) { expenseTxs.minOfOrNull { it.at } ?: 0L }
    val streak = remember(days) { streakOf(days) }
    val avg = if (dayCount > 0) totalExpense / dayCount else 0L
    // 钱包余额：设定过就有值（余额 = 基准 − 设定时刻之后的支出）；没设过为 null
    val walletSet = settings.walletBaseAt > 0L
    val spentAfterSet = remember(expenseTxs, settings.walletBaseAt) {
        if (!walletSet) 0L else expenseTxs.filter { it.at > settings.walletBaseAt }.sumOf { it.amount }
    }
    val walletBalance = if (walletSet) settings.walletBase - spentAfterSet else 0L
    val monthExpense = remember(expenseTxs) {
        val ms = monthStart()
        expenseTxs.filter { it.at >= ms }.sumOf { it.amount }
    }
    // 本月最后一天记了几笔：用来替代原来的「本月结余」，只讲支出
    val monthCount = remember(expenseTxs) {
        val ms = monthStart()
        expenseTxs.count { it.at >= ms }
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
                    com.catjiang.xiaozhangben.data.BackupFiles().write(json) { ctx.contentResolver.openOutputStream(uri) }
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
                    val text = com.catjiang.xiaozhangben.data.BackupFiles().read { ctx.contentResolver.openInputStream(uri) }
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
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.04f)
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
                            if (streak > 0) "当前连续 " + streak + " 天" else "今天还没记账",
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
                // —— 余额（可编辑，大字）——
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("余额", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = "修改余额",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(11.dp)
                    )
                }
                Spacer(Modifier.height(2.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            // 打开时预填「当前显示余额」，方便微调；没设过就填 0
                            balInput = if (walletSet) balanceInput(walletBalance) else ""
                            balEdit = true
                        }
                        .padding(horizontal = 2.dp, vertical = 1.dp)
                ) {
                    Text(
                        if (walletSet) money(walletBalance) else "设置余额",
                        fontSize = if (walletSet) 34.sp else 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (!walletSet) MaterialTheme.colorScheme.primary
                        else if (walletBalance >= 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(8.dp))
                // —— 总记录支出（次要，小字）——
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "总记录支出 " + money(totalExpense),
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
            StatCard("日均支出", moneyAligned(avg), "按记账日均摊", Modifier.weight(1f))
            StatCard(
                "本月支出", moneyAligned(monthExpense),
                "本月 " + monthCount + " 笔",
                Modifier.weight(1f)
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
            title = { Text(if (walletSet) "修改余额" else "设置余额") },
            text = {
                Column {
                    Text(
                        "填你现在钱包 / 余额宝里实际有多少。之后每记一笔支出会自动从这里扣。",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = balInput,
                        onValueChange = { balInput = it },
                        isError = balInput.isNotBlank() && parseCents(balInput, signed = true) == null,
                        supportingText = { Text("可为负数，整数最多 7 位，小数最多 2 位") },
                        label = { Text("实际余额（元）") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (walletSet) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "设定于 " + fmtDateCN(settings.walletBaseAt) + "，之后已花 " + money(spentAfterSet),
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = parseCents(balInput, signed = true) != null, onClick = {
                    val target = parseCents(balInput, signed = true) ?: return@TextButton
                    vm.setWalletBalance(target, System.currentTimeMillis())
                    balEdit = false
                }) { Text("保存") }
            },
            dismissButton = {
                Row {
                    if (walletSet) {
                        TextButton(onClick = { vm.clearWalletBalance(); balEdit = false }) { Text("清除") }
                    }
                    TextButton(onClick = { balEdit = false }) { Text("取消") }
                }
            }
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
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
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

/** 左侧 5/7 宽「我的」抽屉：头像、余额、统计、常用功能、自动抓取与设置入口。 */
@Composable
fun ProfileDrawer(
    vm: AppViewModel,
    onDismiss: () -> Unit,
    onOpenCats: () -> Unit,
    onOpenPending: () -> Unit,
    onOpenTheme: () -> Unit,
    onPreviewSound: (SaveSound) -> Unit
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val txs by vm.txs.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val expenseTxs = remember(txs) { txs.filter { it.type == 0 } }
    val totalExpense = remember(expenseTxs) { expenseTxs.sumOf { it.amount } }
    val count = expenseTxs.size
    val days = remember(expenseTxs) { expenseTxs.map { dayStart(it.at) }.distinct().sorted() }
    val dayCount = days.size
    val streak = remember(days) { streakOf(days) }
    val avg = if (dayCount > 0) totalExpense / dayCount else 0L
    val walletSet = settings.walletBaseAt > 0L
    val spentAfterSet = remember(expenseTxs, settings.walletBaseAt) {
        if (!walletSet) 0L else expenseTxs.filter { it.at > settings.walletBaseAt }.sumOf { it.amount }
    }
    val walletBalance = if (walletSet) settings.walletBase - spentAfterSet else 0L
    var drawerBalEdit by remember { mutableStateOf(false) }
    var drawerBalInput by remember { mutableStateOf("") }
    var drawerProfileEdit by remember { mutableStateOf(false) }
    var soundDraft by rememberSaveable { mutableStateOf<SaveSound?>(null) }
    var showBackup by remember { mutableStateOf(false) }
    var drawerNick by remember { mutableStateOf("") }
    var drawerAvatar by remember { mutableStateOf("") }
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
                    vm.setAvatarPath(f.absolutePath)
                    Toast.makeText(ctx, "头像已更新", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(ctx, "读取图片失败", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    androidx.activity.compose.BackHandler(enabled = true) { onDismiss() }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val slide by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (entered) 0f else -1f,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow),
        label = "profileDrawerSlide"
    )
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = 0.32f * (1f + slide).coerceIn(0f, 1f)))
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) { onDismiss() }
        )
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(5f / 7f)
                .align(Alignment.CenterStart)
                .graphicsLayer { translationX = slide * size.width }
                .clip(RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp))
                .background(MaterialTheme.colorScheme.background)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 10.dp, top = 14.dp, bottom = 28.dp)
            ) {
                val heroShape = RoundedCornerShape(22.dp)
                val heroAccent = MaterialTheme.colorScheme.primary
                Box(
                    Modifier.fillMaxWidth()
                        .shadow(
                            elevation = 12.dp,
                            shape = heroShape,
                            clip = false,
                            ambientColor = heroAccent.copy(alpha = 0.24f),
                            spotColor = Color(0xFF17345A).copy(alpha = 0.14f)
                        )
                        .clip(heroShape)
                        .background(
                            Brush.linearGradient(
                                colorStops = arrayOf(
                                    0.00f to Color.White.copy(alpha = 0.86f),
                                    0.42f to heroAccent.copy(alpha = 0.19f),
                                    0.76f to heroAccent.copy(alpha = 0.11f),
                                    1.00f to Color.White.copy(alpha = 0.58f)
                                ),
                                start = Offset.Zero,
                                end = Offset.Infinite
                            )
                        )
                        .border(
                            width = 0.8.dp,
                            brush = Brush.linearGradient(
                                colorStops = arrayOf(
                                    0.00f to Color.White.copy(alpha = 0.92f),
                                    0.42f to Color.White.copy(alpha = 0.36f),
                                    0.72f to heroAccent.copy(alpha = 0.10f),
                                    1.00f to Color.White.copy(alpha = 0.56f)
                                ),
                                start = Offset.Zero,
                                end = Offset.Infinite
                            ),
                            shape = heroShape
                        )
                ) {
                    // 保留右侧磨砂头像和左缘渐隐，头像按钮仍显示原图。
                    if (avatarBitmap != null) {
                        Image(
                            bitmap = avatarBitmap.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .fillMaxWidth(0.72f)
                                .graphicsLayer { alpha = 0.38f }
                                .blur(14.dp)
                                .drawWithContent {
                                    drawContent()
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            0.00f to Color.Transparent,
                                            0.38f to Color.Black.copy(alpha = 0.55f),
                                            1.00f to Color.Black
                                        ),
                                        blendMode = BlendMode.DstIn
                                    )
                                }
                        )
                        Box(
                            Modifier.matchParentSize().background(
                                Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.30f),
                                        Color.White.copy(alpha = 0.14f),
                                        Color.White.copy(alpha = 0.22f)
                                    )
                                )
                            )
                        )
                    } else {
                        Text(
                            settings.avatar.ifBlank { emo(0x1F431) },
                            fontSize = 112.sp,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 16.dp, bottom = 4.dp)
                                .graphicsLayer { alpha = 0.14f; rotationZ = -8f }
                        )
                    }
                    // ColorOS 式浅色玻璃光影：左上柔和高光 + 右下暖色反光。
                    Box(
                        Modifier.matchParentSize().background(
                            Brush.radialGradient(
                                colorStops = arrayOf(
                                    0.00f to Color.White.copy(alpha = 0.60f),
                                    0.38f to Color.White.copy(alpha = 0.16f),
                                    1.00f to Color.Transparent
                                ),
                                center = Offset(0f, 0f),
                                radius = 520f
                            )
                        )
                    )
                    Box(
                        Modifier.matchParentSize().background(
                            Brush.linearGradient(
                                colorStops = arrayOf(
                                    0.00f to Color.Transparent,
                                    0.64f to Color.Transparent,
                                    0.86f to Color(0xFFFFE3B8).copy(alpha = 0.22f),
                                    1.00f to Color.White.copy(alpha = 0.30f)
                                ),
                                start = Offset.Zero,
                                end = Offset.Infinite
                            )
                        )
                    )
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.clip(CircleShape).clickable {
                                drawerNick = settings.nick
                                drawerAvatar = settings.avatar.ifBlank { emo(0x1F431) }
                                drawerProfileEdit = true
                            }) {
                                UserAvatar(
                                    emoji = settings.avatar.ifBlank { "猫" },
                                    path = settings.avatarPath,
                                    size = 48.dp
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    settings.nick.ifBlank { "账本主人" },
                                    fontSize = 16.sp, fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (streak > 0) "连续 " + streak + " 天" else "今天未记账",
                                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("余额", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "修改余额",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.size(10.dp)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Box(
                            Modifier.clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    drawerBalInput = if (walletSet) balanceInput(walletBalance) else ""
                                    drawerBalEdit = true
                                }
                                .padding(horizontal = 2.dp, vertical = 1.dp)
                        ) {
                            Text(
                                if (walletSet) money(walletBalance) else "未设置",
                                fontSize = 26.sp, fontWeight = FontWeight.ExtraBold,
                                color = if (!walletSet) MaterialTheme.colorScheme.primary
                                else if (walletBalance >= 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "总记录支出 " + money(totalExpense),
                            fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DrawerStat("笔数", count.toString(), Modifier.weight(1f))
                    DrawerStat("天数", dayCount.toString(), Modifier.weight(1f))
                    DrawerStat("日均", money(avg), Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                Text("常用", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                DrawerAction("分类管理", onClick = onOpenCats)
                DrawerAction("账本备份") { showBackup = true }
                DrawerAction("外观主题", showArt = true, onClick = onOpenTheme)
                DrawerAction("记账音效", value = settings.saveSound.label) { soundDraft = settings.saveSound }
                DrawerAction(
                    if (settings.orientation == "auto") "屏幕方向：跟随" else "屏幕方向：竖屏",
                    onClick = { vm.setOrientation(if (settings.orientation == "auto") "portrait" else "auto") }
                )
                Spacer(Modifier.height(12.dp))
                Text("自动记账", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                val pendingItems by vm.pendings.collectAsStateWithLifecycle()
                DrawerAction("待确认与补录", value = if (pendingItems.isEmpty()) null else "${pendingItems.size} 笔", onClick = onOpenPending)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("读取支付通知", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            captureStatus(settings),
                            fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.captureOn,
                        onCheckedChange = vm::setCaptureOn
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text("小账本 v" + BuildConfig.VERSION_NAME, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (showBackup) BackupDialog(vm) { showBackup = false }

    soundDraft?.let { selected ->
        SaveSoundDialog(
            selected = selected,
            onSelect = { sound ->
                soundDraft = sound
                onPreviewSound(sound)
            },
            onSave = {
                vm.setSaveSound(selected)
                soundDraft = null
            },
            onDismiss = { soundDraft = null }
        )
    }

    if (drawerBalEdit) {
        AlertDialog(
            onDismissRequest = { drawerBalEdit = false },
            title = { Text(if (walletSet) "修改余额" else "设置余额") },
            text = {
                Column {
                    Text(
                        "填你现在钱包 / 余额宝里实际有多少。之后每记一笔支出会自动从这里扣。",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = drawerBalInput,
                        onValueChange = { drawerBalInput = it },
                        isError = drawerBalInput.isNotBlank() && parseCents(drawerBalInput, signed = true) == null,
                        supportingText = { Text("可为负数，整数最多 7 位，小数最多 2 位") },
                        label = { Text("实际余额（元）") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (walletSet) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "设定于 " + fmtDateCN(settings.walletBaseAt) + "，之后已花 " + money(spentAfterSet),
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = parseCents(drawerBalInput, signed = true) != null, onClick = {
                    val target = parseCents(drawerBalInput, signed = true) ?: return@TextButton
                    vm.setWalletBalance(target, System.currentTimeMillis())
                    drawerBalEdit = false
                }) { Text("保存") }
            },
            dismissButton = {
                Row {
                    if (walletSet) {
                        TextButton(onClick = { vm.clearWalletBalance(); drawerBalEdit = false }) { Text("清除") }
                    }
                    TextButton(onClick = { drawerBalEdit = false }) { Text("取消") }
                }
            }
        )
    }

    if (drawerProfileEdit) {
        AlertDialog(
            onDismissRequest = { drawerProfileEdit = false },
            title = { Text("编辑资料") },
            text = {
                Column {
                    OutlinedTextField(
                        value = drawerNick,
                        onValueChange = { drawerNick = it.take(12) },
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
                            pickAvatar.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) { Text("从相册选择", fontSize = 12.sp) }
                        if (settings.avatarPath.isNotBlank()) {
                            TextButton(onClick = { vm.setAvatarPath("") }) { Text("用表情", fontSize = 12.sp) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    avatarChoices.distinct().chunked(8).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { e ->
                                val on = e == drawerAvatar
                                Box(
                                    Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                                        .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent)
                                        .border(
                                            if (on) 2.dp else 0.dp,
                                            if (on) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { drawerAvatar = e },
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
                    vm.setNick(drawerNick.trim())
                    vm.setAvatar(drawerAvatar)
                    drawerProfileEdit = false
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { drawerProfileEdit = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun SaveSoundDialog(
    selected: SaveSound,
    onSelect: (SaveSound) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val audio = remember(context) { context.getSystemService(AudioManager::class.java) }
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("记账音效", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("点选试听，保存后生效。删除账单使用短促的嗖声，选关闭也会关闭删除音效。提示音跟随媒体音量，投屏或连接耳机时可能从其他设备播放。",
                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                SaveSound.entries.forEach { sound ->
                    val active = sound == selected
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                            .clip(shape)
                            .background(if (active) colors.primaryContainer else colors.surfaceVariant)
                            .border(1.dp, if (active) colors.primary else Color.Transparent, shape)
                            .selectable(selected = active, role = Role.RadioButton, onClick = {
                                onSelect(sound)
                                if (sound != SaveSound.OFF && audio?.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
                                    Toast.makeText(context, "媒体已静音，请调高媒体音量再试听", Toast.LENGTH_SHORT).show()
                                }
                            })
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RadioButton(selected = active, onClick = null)
                        Text(
                            sound.label, modifier = Modifier.weight(1f), color = colors.onSurface,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                        )
                        if (sound != SaveSound.OFF) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null,
                                tint = if (active) colors.primary else colors.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onSave) { Text("保存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun DrawerStat(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val card = modifier
        .shadow(
            elevation = 4.dp,
            shape = shape,
            clip = false,
            ambientColor = colors.primary.copy(alpha = 0.10f),
            spotColor = Color(0xFF17345A).copy(alpha = 0.06f)
        )
        .clip(shape)
        .background(colors.surface)
        .border(
            width = 0.7.dp,
            brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.90f), Color.White.copy(alpha = 0.18f))
            ),
            shape = shape
        )
    Column(card.padding(horizontal = 8.dp, vertical = 9.dp)) {
        Text(label, fontSize = 10.sp, color = colors.onSurfaceVariant)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DrawerAction(label: String, showArt: Boolean = false, value: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        if (showArt) LedgerArt(LocalSkin.current.style, Modifier.width(74.dp).height(46.dp), Scene.PROFILE)
        if (value != null) {
            Text(value, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Spacer(Modifier.width(8.dp))
        }
        Text("›", fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
