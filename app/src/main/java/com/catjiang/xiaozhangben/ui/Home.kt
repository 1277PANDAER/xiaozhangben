package com.catjiang.xiaozhangben.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.catjiang.xiaozhangben.data.Category
import com.catjiang.xiaozhangben.data.Tx
import com.catjiang.xiaozhangben.data.emo
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

val palette = listOf(
    Color(0xFF4C6FFF), Color(0xFF10B981), Color(0xFFF59E0B), Color(0xFF8B5CF6),
    Color(0xFFEC4899), Color(0xFF06B6D4), Color(0xFFF97316), Color(0xFF84CC16)
)

private val snapEase = CubicBezierEasing(0.2f, 0f, 0f, 1f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeScreen(
    active: Boolean, period: ExpensePeriod, changePeriod: (PeriodUnit, Int) -> Unit, dayVisit: Int,
    cats: List<Category>,
    txs: List<Tx>,
    catFilter: String,
    pendingCount: Int,
    onFilterChange: (String) -> Unit,
    onEdit: (Tx) -> Unit,
    onDelete: (Tx) -> Unit,
    onOpenPending: () -> Unit,
    pulseKey: Int = 0,
    pulseId: Long = -1L,
    avatarText: String = "猫",
    avatarPath: String = "",
    onOpenTheme: () -> Unit,
    onOpenProfile: () -> Unit = {}
) {
    var actionTx by remember { mutableStateOf<Tx?>(null) }
    var actionDelete by remember { mutableStateOf(false) }
    var searchOn by rememberSaveable(dayVisit) { mutableStateOf(false) }
    var query by rememberSaveable(dayVisit) { mutableStateOf("") }
    // 0 = 时间倒序（按天分组）　1 = 金额从高到低　2 = 金额从低到高
    var sortMode by rememberSaveable { mutableStateOf(0) }
    val skin = LocalSkin.current
    var periodOnly by rememberSaveable(dayVisit) { mutableStateOf(false) }
    fun closeSearch() { searchOn = false; query = ""; periodOnly = false }
    androidx.activity.compose.BackHandler(active && (searchOn || catFilter.isNotEmpty())) {
        if (searchOn) closeSearch() else onFilterChange("")
    }
    val catMap = remember(cats) { cats.associateBy { it.id } }
    val q = query.trim()
    val searchHits = remember(txs, q, catMap, periodOnly, period.window) {
        searchExpenses(txs, q, catMap, if (periodOnly) period.window else null)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // —— 固定标题区（不参与滑动） ——
            Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp)) {
                if (!searchOn) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.clip(CircleShape).semantics { contentDescription = "打开我的" }.clickable(onClick = onOpenProfile)
                        .padding(vertical = 3.dp)) {
                        UserAvatar(emoji = avatarText, path = avatarPath, size = 42.dp)
                    }
                    Spacer(Modifier.weight(1f))
                    ThemeShortcut(onOpenTheme, active, Scene.HOME, period)
                    IconButton(onClick = { searchOn = true }) {
                        Icon(Icons.Filled.Search, contentDescription = "搜索账单", tint = MaterialTheme.colorScheme.onBackground)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            SearchBar(
                                query = query,
                                onQueryChange = { query = it },
                                autoFocus = true
                            )
                        }
                        TextButton(onClick = ::closeSearch) {
                            Text("取消", fontFamily = skin.titleFamily, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // 只有图表卡处理翻期，列表横滑留给单条账单操作。
            androidx.compose.runtime.key(searchOn, dayVisit) {
                HomePage(
                    period = period, onPeriodChange = changePeriod, searchOn = searchOn,
                    txs = txs, cats = cats, catMap = catMap, catFilter = catFilter,
                    sortMode = sortMode, searchHits = searchHits, searchQuery = q,
                    periodOnly = periodOnly, onScope = { periodOnly = it }, onSortChange = { sortMode = it },
                    onFilterChange = onFilterChange, onEdit = onEdit,
                    onDelete = { actionTx = it; actionDelete = true },
                    onRowClick = { actionTx = it; actionDelete = false },
                    bottomPadding = if (pendingCount > 0) 96.dp else 24.dp,
                    pulseKey = pulseKey, pulseId = pulseId
                )
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = pendingCount > 0 && !searchOn,
            enter = androidx.compose.animation.slideInHorizontally(initialOffsetX = { it }) +
                androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.slideOutHorizontally(targetOffsetX = { it }) +
                androidx.compose.animation.fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(y = maxHeight * 0.75f)
        ) {
            PendingFab(count = pendingCount, onClick = onOpenPending)
        }
    }

    actionTx?.let { t ->
        TxActionDialog(
            tx = t,
            cat = catMap[t.catId],
            deleteConfirm = actionDelete,
            onDismiss = { actionTx = null; actionDelete = false },
            onEdit = { actionTx = null; actionDelete = false; onEdit(t) },
            onDelete = { actionTx = null; actionDelete = false; onDelete(t) },
            onAskDelete = { actionDelete = true },
            onBack = { actionDelete = false }
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun StatisticsScreen(
    cats: List<Category>, txs: List<Tx>, nowTick: Long,
    onAddDay: (Long) -> Unit,
    onOpenTheme: () -> Unit, active: Boolean
) {
    val skin = LocalSkin.current
    val catMap = remember(cats) { cats.associateBy { it.id } }
    var selectedCat by rememberSaveable { mutableStateOf("") }
    val (period, changePeriod) = rememberExpensePeriod(nowTick) { selectedCat = "" }
    var heatPage by rememberSaveable { mutableStateOf(36) }
    var detailDay by remember { mutableStateOf(0L) }
    var trendMode by rememberSaveable { mutableStateOf("month") } // "month": 每月趋势; "day": 每日趋势
    var trendPoint by rememberSaveable { mutableStateOf(-1) }
    var trendMonth by rememberSaveable { mutableStateOf(0) }
    var trendYearPick by rememberSaveable { mutableStateOf(0) }
    val nowCal = remember(nowTick) { java.util.Calendar.getInstance().apply { timeInMillis = nowTick } }
    val trendYearNow = nowCal.get(java.util.Calendar.YEAR)
    val trendYear = trendYearPick.takeIf { it in 1..trendYearNow } ?: trendYearNow
    val trendMonthNow = nowCal.get(java.util.Calendar.MONTH) + 1
    val lastMonth = if (trendYear == trendYearNow) trendMonthNow else 12
    val trendScopeMonth = (trendMonth.takeIf { it > 0 } ?: trendMonthNow).coerceAtMost(lastMonth)
    val todayStart = remember(nowTick) { dayStart(nowTick) }
    val allDayTotals = remember(txs, todayStart) {
        txs.asSequence().filter { it.type == 0 && it.deletedAt == null }.groupingBy { dayStart(it.at) }
            .fold(0L) { sum, t -> sum + t.amount }
    }
    val heatMonthStart = remember(todayStart, heatPage) {
        val base = java.util.Calendar.getInstance().apply { timeInMillis = todayStart; set(java.util.Calendar.DAY_OF_MONTH, 1) }.timeInMillis
        val c = java.util.Calendar.getInstance().apply { timeInMillis = base }
        c.add(java.util.Calendar.MONTH, heatPage - 36)
        dayStart(c.timeInMillis)
    }
    val summary = remember(txs, period.window) { summarizeExpenses(txs, period.window) }

    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().blur(if (detailDay > 0L) 10.dp else 0.01.dp),
        contentPadding = PaddingValues(18.dp, 10.dp, 18.dp, 110.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("统计", fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = skin.titleFamily,
                    color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                ThemeShortcut(onOpenTheme, active, Scene.STATS, period)
            }
            Spacer(Modifier.height(14.dp))
            ExpenseCard(period, changePeriod, summary, cats, catMap, selectedCat, { selectedCat = it }, ring = true)
            Spacer(Modifier.height(14.dp))
        }

        item {
            val monthCal = java.util.Calendar.getInstance().apply { timeInMillis = heatMonthStart }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("支出热力图", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                Text(monthCal.get(java.util.Calendar.YEAR).toString() + "年" + (monthCal.get(java.util.Calendar.MONTH) + 1) + "月", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))
            SkinCard {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("左右滑动切换月份", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text("点日期查看当日明细", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    BillsMonthHeat(
                        todayStart = todayStart,
                        dayTotals = allDayTotals,
                        page = heatPage,
                        onPageChange = { heatPage = it },
                        onDayClick = { ts -> detailDay = ts }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        // 趋势图（筛选日期独立，和上方统计时间段互不影响）
        item {
            Spacer(Modifier.height(12.dp))
            SkinCard {
                Column(Modifier.padding(14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("支出趋势", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "点柱子查看金额",
                                fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(Modifier.clip(RoundedCornerShape(999.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                            listOf("month" to "每月", "day" to "每日").forEach { (k, label) ->
                                Box(Modifier.clip(RoundedCornerShape(999.dp)).background(if (trendMode == k) MaterialTheme.colorScheme.surface else Color.Transparent).clickable { trendMode = k; trendPoint = -1 }.padding(horizontal = 10.dp, vertical = 5.dp)) {
                                    Text(label, fontSize = 11.sp, fontWeight = if (trendMode == k) FontWeight.Bold else FontWeight.Normal, color = if (trendMode == k) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val years = remember(allDayTotals, trendYearNow) {
                        val zone = java.time.ZoneId.systemDefault()
                        (allDayTotals.keys.map { java.time.Instant.ofEpochMilli(it).atZone(zone).year }
                            .filter { it <= trendYearNow } + (trendYearNow - 2..trendYearNow)).distinct().sortedDescending()
                    }
                    val trendBars = remember(allDayTotals, trendMode, trendYear, trendScopeMonth, todayStart) {
                        expenseTrend(allDayTotals, nowTick, trendYear, if (trendMode == "month") null else trendScopeMonth)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TrendChoice(trendYear, years, "年") {
                            trendYearPick = it
                            if (it == trendYearNow) trendMonth = trendMonth.coerceAtMost(trendMonthNow)
                            trendPoint = -1
                        }
                        if (trendMode == "day") {
                            TrendChoice(trendScopeMonth, (1..lastMonth).toList(), "月") { trendMonth = it; trendPoint = -1 }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (trendBars.any { it.second > 0L }) {
                        TrendBars(
                            bars = trendBars,
                            selected = trendPoint,
                            onSelect = { i -> trendPoint = if (trendPoint == i) -1 else i }
                        )
                    } else {
                        Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                            Text("所选时间暂无支出", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (trendPoint in trendBars.indices && trendBars.any { it.second > 0L }) {
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)).padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (trendMode == "month") trendYear.toString() + "年" + (trendPoint + 1) + "月" else trendScopeMonth.toString() + "月" + (trendPoint + 1) + "日", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                            Text("支出 " + money(trendBars[trendPoint].second), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

    }
    if (detailDay > 0L) DayDetailOverlay(
        day = detailDay,
        txs = txs,
        cats = cats,
        onAdd = { val day = detailDay; detailDay = 0L; onAddDay(day) },
        onDismiss = { detailDay = 0L }
    )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayDetailOverlay(
    day: Long,
    txs: List<Tx>,
    cats: List<Category>,
    onAdd: () -> Unit,
    onDismiss: () -> Unit
) {
    val catMap = remember(cats) { cats.associateBy { it.id } }
    val items = remember(txs, day) {
        txs.filter { it.type == 0 && it.deletedAt == null && dayStart(it.at) == day }.sortedByDescending { it.at }
    }
    if (LocalSkin.current.style == UiStyle.RECEIPT) {
        val receipt = remember(day, items) { ReceiptBatch("day-$day", items, false, emptyDay = day) }
        PinnedDayReceipt(receipt, catMap, onAdd, onDismiss)
        return
    }
    val total = items.sumOf { it.amount }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false
    )) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.34f)).clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss
        ))
        SkinCard(Modifier.align(Alignment.Center).padding(horizontal = 20.dp).fillMaxWidth().heightIn(max = 560.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(fmtDateCN(day), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.width(10.dp))
                    Text(money(total), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("关闭") }
                }
                Spacer(Modifier.height(4.dp))
                if (items.isEmpty()) {
                    Text("这一天没有支出记录", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp))
                } else {
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                        items.forEach { t ->
                            val cat = catMap[t.catId]
                            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(cat?.icon ?: emo(0x1F4E6), fontSize = 18.sp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(if (t.note.isNotBlank()) t.note else (cat?.name ?: "未知"), fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                    Text((cat?.name ?: "") + " · " + fmtHM(t.at), fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("-" + moneyAligned(t.amount), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().height(44.dp)) { Text("补记这一天") }
            }
        }
    }
    }
}

@Composable
private fun TrendChoice(selected: Int, choices: List<Int>, suffix: String, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box {
        Text("$selected$suffix ▾", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.primary,
            modifier = Modifier.clip(CircleShape).background(colors.surfaceVariant)
                .clickable { open = true }.padding(horizontal = 14.dp, vertical = 9.dp))
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { value ->
                DropdownMenuItem(text = { Text("$value$suffix") }, onClick = { open = false; onPick(value) },
                    trailingIcon = { if (selected == value) Icon(Icons.Filled.Check, "已选") })
            }
        }
    }
}

/** 趋势柱状图：圆角柱 + 底部日期标签，支持点选查看金额。 */
@Composable
private fun TrendBars(
    bars: List<Pair<String, Long>>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    val maxVal = (bars.maxOfOrNull { it.second } ?: 1L).coerceAtLeast(1L)
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Row(
        Modifier.fillMaxWidth().height(150.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom
    ) {
        bars.forEachIndexed { i, (label, v) ->
            val ratio = if (v <= 0L) 0f else (v.toFloat() / maxVal.toFloat()).coerceIn(0.08f, 1f)
            val isSel = i == selected
            val showLabel = bars.size <= 12 || i % 3 == 0 || i == selected
            Column(
                Modifier.weight(1f).fillMaxHeight().selectable(isSel) { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Box(
                    Modifier.width(if (bars.size > 20) 6.dp else 11.dp)
                        .fillMaxHeight((0.72f * ratio.coerceAtLeast(0.035f)).coerceAtLeast(0.035f))
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (v <= 0L) track.copy(alpha = 0.75f) else if (isSel) primary else primary.copy(alpha = 0.42f))
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (showLabel) label else "",
                    fontSize = if (bars.size > 20) 7.sp else 9.sp,
                    color = if (isSel) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/** 统计页月份热力图：横向翻月，点日期查看当天。 */
@Composable
private fun BillsMonthHeat(
    todayStart: Long,
    dayTotals: Map<Long, Long>,
    page: Int,
    onPageChange: (Int) -> Unit,
    onDayClick: (Long) -> Unit
) {
    val baseCal = java.util.Calendar.getInstance().apply { timeInMillis = todayStart; set(java.util.Calendar.DAY_OF_MONTH, 1) }
    val baseMonth = baseCal.timeInMillis
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(initialPage = page.coerceIn(0, 36), pageCount = { 37 })
    LaunchedEffect(pagerState.currentPage) { onPageChange(pagerState.currentPage) }
    androidx.compose.foundation.pager.HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth()) { page ->
        val c = java.util.Calendar.getInstance().apply { timeInMillis = baseMonth; add(java.util.Calendar.MONTH, page - 36) }
        val year = c.get(java.util.Calendar.YEAR); val month = c.get(java.util.Calendar.MONTH)
        val daysInMonth = java.util.Calendar.getInstance().apply { set(year, month, 1) }.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
        val firstOffset = (java.util.Calendar.getInstance().apply { set(year, month, 1) }.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7
        val dates = remember(year, month) {
            val zone = java.time.ZoneId.systemDefault()
            (1..daysInMonth).map { java.time.LocalDate.of(year, month + 1, it).atStartOfDay(zone).toInstant().toEpochMilli() }
        }
        val maxVal = dates.maxOf { dayTotals[it] ?: 0L }.coerceAtLeast(1L)
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth()) { "一二三四五六日".forEach { w -> Text(w.toString(), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) } }
            Spacer(Modifier.height(4.dp))
            val rows = (daysInMonth + firstOffset + 6) / 7
            repeat(rows) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(7) { col ->
                        val idx = row * 7 + col; val day = idx - firstOffset + 1
                        Box(Modifier.weight(1f).height(40.dp)) {
                            if (day in 1..daysInMonth) {
                                val ts = dates[day - 1]
                                val v = dayTotals[ts] ?: 0L
                                val future = ts > todayStart
                                val cellColors = expenseHeatCellColors(v, maxVal, future, MaterialTheme.colorScheme)
                                val fg = cellColors.foreground
                                Box(
                                    Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
                                        .background(cellColors.background)
                                        .then(if (future) Modifier else Modifier.clickable(
                                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                            indication = null,
                                            role = androidx.compose.ui.semantics.Role.Button
                                        ) { onDayClick(ts) })
                                        .padding(2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(day.toString(), fontSize = 10.sp, fontWeight = FontWeight.Medium, color = fg)
                                        if (v > 0L) Text("¥" + amountText(v), fontSize = 7.sp, lineHeight = 8.sp, color = fg.copy(alpha = 0.92f), maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 账单单击操作层：遮罩渐入 + 底部面板弹簧上滑 + 选项错峰出现。
 * 删除再切到确认态，避免单击即进编辑/删除。
 */
@Composable
private fun TxActionDialog(
    tx: Tx,
    cat: Category?,
    deleteConfirm: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAskDelete: () -> Unit,
    onBack: () -> Unit
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val panelP by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = if (shown) spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow) else tween(150),
        label = "txActionPanel"
    )
    val scope = rememberCoroutineScope()
    fun close(after: () -> Unit = {}) {
        shown = false
        scope.launch {
            kotlinx.coroutines.delay(190)
            onDismiss()
            after()
        }
    }
    Dialog(
        onDismissRequest = { close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.34f * panelP))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { close() }
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .graphicsLayer {
                        translationY = (1f - panelP) * size.height * 0.45f
                        alpha = panelP.coerceIn(0f, 1f)
                    }
                    .padding(start = 12.dp, top = 10.dp, end = 12.dp, bottom = 80.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 10.dp,
                    shadowElevation = 18.dp
                ) {
                    Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) { Text(cat?.icon ?: emo(0x1F4E6), fontSize = 21.sp) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (tx.note.isBlank()) (cat?.name ?: "未知") else tx.note,
                                    fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    (cat?.name ?: "") + "　-" + moneyAligned(tx.amount) + "　" + fmtMD(tx.at) + " " + fmtHM(tx.at),
                                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        AnimatedContent(
                            targetState = deleteConfirm,
                            transitionSpec = {
                                (fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(180))) togetherWith
                                    (fadeOut(tween(120)) + scaleOut(targetScale = 0.96f, animationSpec = tween(120)))
                            },
                            label = "txActionContent"
                        ) { confirming ->
                            if (!confirming) {
                                Column {
                                    ActionChoice(
                                        label = "修改这笔账单",
                                        hint = "调整金额、分类、日期或备注",
                                        accent = MaterialTheme.colorScheme.primary,
                                        icon = emo(0x270F),
                                        onClick = { close(onEdit) }
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    ActionChoice(
                                        label = "删除这笔账单",
                                        hint = "删除前还会再确认一次",
                                        accent = MaterialTheme.colorScheme.error,
                                        icon = emo(0x1F5D1),
                                        onClick = onAskDelete
                                    )
                                }
                            } else {
                                Column {
                                    Text(
                                        "确定删除？",
                                        fontSize = 17.sp, fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "删除后，这笔账单将从列表和统计中移除。",
                                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 18.sp
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedButton(
                                            onClick = onBack,
                                            modifier = Modifier.weight(1f).height(44.dp),
                                            shape = RoundedCornerShape(14.dp)
                                        ) { Text("返回") }
                                        Button(
                                            onClick = { close(onDelete) },
                                            modifier = Modifier.weight(1f).height(44.dp),
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                        ) { Text("确认删除") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionChoice(
    label: String,
    hint: String,
    accent: Color,
    icon: String,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = 0.07f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, fontSize = 20.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = accent)
            Text(hint, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("›", fontSize = 22.sp, color = accent.copy(alpha = 0.6f))
    }
}

/** 账单与全局搜索共用列表，只有账单模式展示分类条。 */
@Composable
private fun HomePage(
    period: ExpensePeriod,
    onPeriodChange: (PeriodUnit, Int) -> Unit,
    searchOn: Boolean,
    txs: List<Tx>,
    cats: List<Category>,
    catMap: Map<String, Category>,
    catFilter: String,
    sortMode: Int,
    searchHits: List<Tx>,
    searchQuery: String,
    periodOnly: Boolean, onScope: (Boolean) -> Unit,
    onSortChange: (Int) -> Unit,
    onFilterChange: (String) -> Unit,
    onEdit: (Tx) -> Unit,
    onDelete: (Tx) -> Unit,
    onRowClick: (Tx) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
    pulseKey: Int = 0,
    pulseId: Long = -1L
) {
    val summary = remember(txs, period.window) { summarizeExpenses(txs, period.window) }
    val listTxs = remember(summary, catFilter, searchOn, searchHits) {
        when {
            searchOn -> searchHits
            catFilter.isBlank() -> summary.expenses
            else -> summary.expenses.filter { it.catId == catFilter }
        }
    }
    val displayTxs = remember(listTxs, sortMode) { sortedExpenses(listTxs, sortMode) }
    val receiptStyle = LocalSkin.current.style == UiStyle.RECEIPT
    val groups = remember(displayTxs, sortMode, receiptStyle) {
        if (sortMode == 0 && !receiptStyle) displayTxs.groupBy { dayStart(it.at) } else emptyMap()
    }
    val receipts = remember(displayTxs, sortMode, receiptStyle) {
        if (receiptStyle) receiptBatches(displayTxs, sortMode) else emptyList()
    }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(searchQuery, periodOnly, sortMode) {
        if (searchOn) listState.scrollToItem(0)
    }
    val searchSummary = remember(searchHits) { "${searchHits.size} 笔 · 合计 ${moneyAligned(searchHits.sumOf { it.amount })}" }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 2.dp, 16.dp, bottomPadding)
    ) {
        if (searchOn) item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false to "全部账单", true to period.label).forEach { (limited, label) ->
                    val selected = periodOnly == limited
                    val colors = MaterialTheme.colorScheme
                    Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        color = if (selected) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.clip(CircleShape)
                            .background(if (selected) colors.primary.copy(alpha = 0.12f) else colors.surface)
                            .selectable(selected) { onScope(limited) }.padding(horizontal = 14.dp, vertical = 10.dp))
                }
            }
        }
        if (!searchOn) {
            item {
                ExpenseCard(period, onPeriodChange, summary, cats, catMap, catFilter, onFilterChange, ring = false)
                Spacer(Modifier.height(12.dp))
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (!searchOn) (if (receiptStyle) "账单小票" else "账单明细") else if (searchQuery.isBlank()) "搜索账单" else searchSummary,
                    modifier = Modifier.weight(1f),
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center
                    ) { SortMenu(sortMode, onSortChange) }
                }
            }
            if (!searchOn && catFilter.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                            .clickable { onFilterChange("") }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${catMap[catFilter]?.name ?: "未知"} · ${listTxs.size} 笔 · ${moneyAligned(listTxs.sumOf { it.amount })}  ×",
                            fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (displayTxs.isEmpty()) {
            val emptyHint: String? = when {
                        searchOn && searchQuery.isEmpty() -> "输入备注、分类，或输入准确金额（如 18.80）"
                        searchOn -> "没有找到包含「" + searchQuery + "」的账单"
                        catFilter.isNotEmpty() -> "这个分类在所选时间段没有账单"
                        // 统计卡里已经写过「这个时间段还没有支出记录」，这里不再重复
                        else -> null
                    }
            if (emptyHint != null) {
                item {
                    Text(
                        emptyHint,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 30.dp)
                    )
                }
            }
        }

        if (receiptStyle) {
            receiptItems(receipts, catMap, sortMode, pulseKey, pulseId, onEdit, onDelete, onRowClick)
        } else if (sortMode == 0) {
            groups.forEach { (day, list) ->
                item(key = "h$day") {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(dayLabel(day), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val dayExp = list.sumOf { it.amount }
                        Text(
                            "支出 " + money(dayExp),
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item(key = "c$day") {
                    SkinCard {
                        Column {
                            list.forEachIndexed { i, t ->
                                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                SwipeRow(
                                    rowKey = t.id,
                                    onEdit = { onEdit(t) },
                                    onDelete = { onDelete(t) },
                                    onClick = { onRowClick(t) },
                                    content = {
                                        TxRow(
                                            t, catMap[t.catId],
                                            MaterialTheme.colorScheme.onSurface,
                                            MaterialTheme.colorScheme.onSurfaceVariant,
                                            flash = pulseKey > 0 && t.id == pulseId,
                                            flashKey = pulseKey
                                        )
                                    }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        } else {
            displayTxs.chunked(20).forEachIndexed { idx, chunk ->
                item(key = "s$idx") {
                    SkinCard {
                        Column {
                            chunk.forEachIndexed { i, t ->
                                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                SwipeRow(
                                    rowKey = t.id,
                                    onEdit = { onEdit(t) },
                                    onDelete = { onDelete(t) },
                                    onClick = { onRowClick(t) },
                                    content = {
                                        TxRow(
                                            t, catMap[t.catId],
                                            MaterialTheme.colorScheme.onSurface,
                                            MaterialTheme.colorScheme.onSurfaceVariant,
                                            showDate = true,
                                            flash = pulseKey > 0 && t.id == pulseId,
                                            flashKey = pulseKey
                                        )
                                    }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}


@Composable
fun palFor(cats: List<Category>, catId: String): Color {
    val list = LocalSkin.current.chart.ifEmpty { palette }
    val idx = cats.indexOfFirst { it.id == catId }.coerceAtLeast(0)
    return list[idx % list.size]
}


/** 悬浮的「待确认」按钮：只在有待确认账单时出现，浮在底部中间 */

@Composable
fun PendingFab(count: Int, onClick: () -> Unit) {
    val skin = LocalSkin.current
    val t = rememberInfiniteTransition(label = "pendingPulse")
    val scale by t.animateFloat(
        initialValue = 1f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    Row(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(12.dp, RoundedCornerShape(topStart = 999.dp, bottomStart = 999.dp))
            .clip(RoundedCornerShape(topStart = 999.dp, bottomStart = 999.dp))
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emo(0x1F514), fontSize = 15.sp)
        Spacer(Modifier.width(8.dp))
        Text(
            "$count 笔待确认",
            fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            fontFamily = skin.titleFamily,
            color = MaterialTheme.colorScheme.onPrimary
        )
        Spacer(Modifier.width(6.dp))
        Text("›", fontSize = 17.sp, color = MaterialTheme.colorScheme.onPrimary)
    }
}

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    autoFocus: Boolean = true
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            kotlinx.coroutines.delay(120)
            focus.requestFocus()
        }
    }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        singleLine = true,
        placeholder = { Text("备注、分类或金额", fontSize = 14.sp) },
        leadingIcon = {
            Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = "清空", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        shape = RoundedCornerShape(14.dp)
    )
}

@Composable
private fun SortMenu(mode: Int, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(44.dp)) {
            Icon(
                Icons.Filled.Menu,
                contentDescription = "排序方式",
                tint = if (mode == 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf(
                0 to "按时间（默认）",
                1 to "按金额：从高到低",
                2 to "按金额：从低到高"
            ).forEach { (m, label) ->
                DropdownMenuItem(
                    text = { Text(label, fontSize = 14.sp) },
                    leadingIcon = {
                        if (mode == m) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        else Spacer(Modifier.size(24.dp))
                    },
                    onClick = { onPick(m); open = false }
                )
            }
        }
    }
}

@Composable
fun SwipeRow(
    rowKey: Long = 0L,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    editLabel: String = "编辑",
    deleteLabel: String = "删除",
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val offsetX = remember(rowKey) { Animatable(0f) }
    val maxSwipe = with(LocalDensity.current) { 144.dp.toPx() }
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.matchParentSize(), horizontalArrangement = Arrangement.End) {
            Box(
                Modifier
                    .width(72.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable { scope.launch { offsetX.animateTo(0f, tween(200, easing = snapEase)) }; onEdit() },
                contentAlignment = Alignment.Center
            ) { Text(editLabel, color = Color.White, fontSize = 13.sp) }
            Box(
                Modifier
                    .width(72.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.error)
                    .clickable { scope.launch { offsetX.animateTo(0f, tween(200, easing = snapEase)) }; onDelete() },
                contentAlignment = Alignment.Center
            ) { Text(deleteLabel, color = Color.White, fontSize = 13.sp) }
        }
        Box(
            Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .background(MaterialTheme.colorScheme.surface)
                // 点整行 = 打开编辑。左滑手势仍由下面的 pointerInput 优先处理，两者不冲突。
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .pointerInput(offsetX) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                val target = if (offsetX.value < -maxSwipe / 2) -maxSwipe else 0f
                                offsetX.animateTo(target, tween(220, easing = snapEase))
                            }
                        },
                        onHorizontalDrag = { _, drag ->
                            scope.launch {
                                val v = (offsetX.value + drag).coerceIn(-maxSwipe, 0f)
                                offsetX.snapTo(v)
                            }
                        }
                    )
                }
        ) { content() }
    }
}

@Composable
fun TxRow(
    t: Tx,
    cat: Category?,
    textColor: Color,
    subColor: Color,
    showDate: Boolean = false,
    flash: Boolean = false,
    flashKey: Int = 0
) {
    val flashAnim = remember { Animatable(0f) }
    LaunchedEffect(flashKey, flash) {
        if (flash && flashKey > 0) {
            flashAnim.snapTo(0.16f)
            flashAnim.animateTo(0f, tween(360, easing = FastOutSlowInEasing))
        } else {
            flashAnim.snapTo(0f)
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = flashAnim.value))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) { Text(cat?.icon ?: emo(0x1F4E6), fontSize = 19.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (t.note.isNotBlank()) t.note else (cat?.name ?: "未知"),
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = textColor,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                (if (t.note.isNotBlank() && cat != null) cat.name + " · " else "") + (if (t.src == 1) "自动 · " else "") +
                    (if (showDate) fmtMD(t.at) + " " + fmtHM(t.at) else fmtHM(t.at)),
                fontSize = 12.sp, color = subColor,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            "-" + moneyAligned(t.amount),
            fontSize = 15.sp, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.error
        )
    }
}
