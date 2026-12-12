package com.catjiang.xiaozhangben.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt

val palette = listOf(
    Color(0xFF4C6FFF), Color(0xFF10B981), Color(0xFFF59E0B), Color(0xFF8B5CF6),
    Color(0xFFEC4899), Color(0xFF06B6D4), Color(0xFFF97316), Color(0xFF84CC16)
)

private val snapEase = CubicBezierEasing(0.2f, 0f, 0f, 1f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    cats: List<Category>,
    txs: List<Tx>,
    catFilter: String,
    pendingCount: Int,
    onFilterChange: (String) -> Unit,
    onEdit: (Tx) -> Unit,
    onDelete: (Tx) -> Unit,
    onOpenPending: () -> Unit
) {
    var rangeKey by rememberSaveable { mutableStateOf("month") }
    var customStart by rememberSaveable { mutableStateOf(0L) }
    var customEnd by rememberSaveable { mutableStateOf(0L) }
    var customOpen by remember { mutableStateOf(false) }
    var actionTx by remember { mutableStateOf<Tx?>(null) }
    var actionDelete by remember { mutableStateOf(false) }
    var searchOn by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    // 0 = 时间倒序（按天分组）　1 = 金额从高到低　2 = 金额从低到高
    var sortMode by rememberSaveable { mutableStateOf(0) }
    val skin = LocalSkin.current
    val rangeOrder = listOf("week", "month", "year", "custom")

    // 四个时间段各自是一个完整板块，横向轮播：手指拖动时整块跟着走
    val pagerState = rememberPagerState(initialPage = rangeOrder.indexOf(rangeKey).coerceAtLeast(0)) { rangeOrder.size }
    LaunchedEffect(pagerState.currentPage) {
        val rk = rangeOrder[pagerState.currentPage]
        if (rk != rangeKey) {
            rangeKey = rk
            if (rk == "custom") customOpen = true
        }
    }

    // 跨零点/跨月：回到前台时刷新一次“现在”，避免时间区间停留在昨天
    var nowTick by remember { mutableStateOf(System.currentTimeMillis()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) nowTick = System.currentTimeMillis()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val catMap = remember(cats) { cats.associateBy { it.id } }
    val q = query.trim()
    // 搜索：跨全部账单（不受时间段/分类筛选限制），匹配备注或分类名；只搜支出
    val searchHits = remember(txs, q, cats) {
        if (q.isEmpty()) emptyList()
        else txs.filter { it.type == 0 && txMatchesQuery(it, q, catMap[it.catId]?.name) }.sortedByDescending { it.at }
    }
    val dayTotals = remember(txs) { txs.filter { it.type == 0 }.groupBy { dayStart(it.at) }.mapValues { g -> g.value.sumOf { t -> t.amount } } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // —— 固定标题区（不参与滑动） ——
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "小账本", fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        fontFamily = skin.titleFamily, color = MaterialTheme.colorScheme.onBackground
                    )
                }
                if (searchOn) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            SearchBar(
                                query = query,
                                onQueryChange = { query = it },
                                onClose = { searchOn = false; query = "" },
                                autoFocus = true
                            )
                        }
                        TextButton(onClick = { searchOn = false; query = "" }) {
                            Text("取消", fontFamily = skin.titleFamily, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // —— 板块区：搜索时单页，否则四个时间段横向轮播 ——
            if (searchOn) {
                HomePage(
                    nowTick = nowTick,
                    rangeKey = null,
                    txs = txs, cats = cats, catMap = catMap, catFilter = catFilter,
                    sortMode = sortMode,
                    customStart = customStart, customEnd = customEnd, customOpen = false,
                    onCustomOpen = {}, onCustomApply = { _, _ -> },
                    searchHits = searchHits, searchQuery = q,
                    onOpenSearch = { searchOn = true },
                    onSortChange = { sortMode = it },
                    onFilterChange = onFilterChange, onEdit = onEdit,
                    onDelete = { actionTx = it; actionDelete = true },
                    onRowClick = { actionTx = it; actionDelete = false },
                    dayTotals = dayTotals,
                    bottomPadding = 120.dp
                )
            } else {
                // 自己接管横向拖拽：跟手滚动 + 松手时「拖过 20% 就落到目标卡片」，
                // 不会出现停在两页中间的情况（行内左滑仍由 SwipeRow 先消费，不会误翻页）
                var dragAcc by remember { mutableStateOf(0f) }
                var boxW by remember { mutableStateOf(0) }
                val dragState = rememberDraggableState { delta ->
                    dragAcc += delta
                    pagerState.dispatchRawDelta(-delta)
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .onSizeChanged { boxW = it.width }
                        .draggable(
                            state = dragState,
                            orientation = Orientation.Horizontal,
                            onDragStopped = {
                                val w = boxW.toFloat().coerceAtLeast(1f)
                                val pos = pagerState.currentPage + pagerState.currentPageOffsetFraction
                                val frac = dragAcc / w
                                val target = when {
                                    frac <= -0.18f -> kotlin.math.floor(pos).toInt() + 1
                                    frac >= 0.18f -> kotlin.math.ceil(pos).toInt() - 1
                                    else -> kotlin.math.round(pos).toInt()
                                }.coerceIn(0, rangeOrder.lastIndex)
                                pagerState.animateScrollToPage(target)
                                dragAcc = 0f
                            }
                        )
                ) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = false,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    HomePage(
                        nowTick = nowTick,
                        rangeKey = rangeOrder[page],
                        txs = txs, cats = cats, catMap = catMap, catFilter = catFilter,
                        sortMode = sortMode,
                        customStart = customStart, customEnd = customEnd, customOpen = customOpen,
                        onCustomOpen = { customOpen = true },
                        onCustomApply = { st, en -> customStart = st; customEnd = en; customOpen = false },
                        searchHits = emptyList(), searchQuery = "",
                        onOpenSearch = { searchOn = true },
                        onSortChange = { sortMode = it },
                        onFilterChange = onFilterChange, onEdit = onEdit,
                        onDelete = { actionTx = it; actionDelete = true },
                        onRowClick = { actionTx = it; actionDelete = false },
                        dayTotals = dayTotals,
                        bottomPadding = if (pendingCount > 0) 96.dp else 24.dp
                    )
                }
                }
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = pendingCount > 0,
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
                                        "删除后不会立即从统计中挽回，请确认不是误触。",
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

/**
 * 一个时间段的完整板块：统计卡 + 账单明细。
 * 每个板块自带滚动位置与数字动画；被 pager 包起来时整块一起滑动。
 * rangeKey == null 表示搜索结果模式。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomePage(
    nowTick: Long,
    rangeKey: String?,
    txs: List<Tx>,
    cats: List<Category>,
    catMap: Map<String, Category>,
    catFilter: String,
    sortMode: Int,
    customStart: Long,
    customEnd: Long,
    customOpen: Boolean,
    onCustomOpen: () -> Unit,
    onCustomApply: (Long, Long) -> Unit,
    searchHits: List<Tx>,
    searchQuery: String,
    onOpenSearch: () -> Unit,
    onSortChange: (Int) -> Unit,
    onFilterChange: (String) -> Unit,
    onEdit: (Tx) -> Unit,
    onDelete: (Tx) -> Unit,
    onRowClick: (Tx) -> Unit,
    dayTotals: Map<Long, Long>,
    bottomPadding: androidx.compose.ui.unit.Dp
) {
    val skin = LocalSkin.current
    val searchOn = rangeKey == null
    val now = nowTick
    // 摘要卡布局：false = 饼图在上、明细在下；true = 饼图在左、明细在右
    var sideLayout by rememberSaveable { mutableStateOf(false) }
    var legendExpanded by rememberSaveable { mutableStateOf(false) }
    val start: Long
    val end: Long
    when (rangeKey) {
        "week" -> { start = weekStart(); end = dayEnd(now) }
        "month" -> { start = monthStart(); end = dayEnd(now) }
        "year" -> { start = yearStart(); end = dayEnd(now) }
        else -> {
            start = if (customStart > 0) dayStart(customStart) else monthStart()
            end = dayEnd(if (customEnd > 0) customEnd else now)
        }
    }
    // 用 remember 固定列表身份：避免每帧重组都生成新 List，导致下游动画/remember 反复重启
    val inRange = remember(txs, rangeKey, customStart, customEnd, nowTick) {
        if (searchOn) emptyList() else txs.filter { it.at in start..end }
    }
    // 只记支出：账单列表、图表、合计全部基于支出
    val expenseInRange = remember(inRange) { inRange.filter { it.type == 0 } }
    val expenseTotal = remember(expenseInRange) { expenseInRange.sumOf { it.amount } }
    val shown = remember(inRange, catFilter) {
        val base = inRange.filter { it.type == 0 }
        if (catFilter.isNotEmpty()) base.filter { it.catId == catFilter } else base
    }
    // 环形图与图例始终展示整段时间范围的全部分类：保留全局比例，
    // 筛选分类只做两件事——高亮该扇区、把下方账单列表过滤掉
    val legend = remember(expenseInRange) {
        expenseInRange.groupBy { it.catId }
            .map { (id, list) -> LegendRow(id, list.sumOf { it.amount }) }
            .sortedByDescending { it.amount }
    }
    val legendTotal = remember(legend) { legend.sumOf { it.amount } }
    val total = if (searchOn) searchHits.sumOf { it.amount } else legendTotal

    // 进入板块时总支出从 0 滚到目标值
    val totalAnim = remember { Animatable(0f) }
    LaunchedEffect(searchOn, rangeKey, catFilter, total) {
        totalAnim.snapTo(0f)
        totalAnim.animateTo(total.toFloat(), tween(700, easing = FastOutSlowInEasing))
    }
    val listTxs = if (searchOn) searchHits else shown
    val displayTxs = when (sortMode) {
        1 -> listTxs.sortedWith(compareByDescending<Tx> { it.amount }.thenByDescending { it.at })
        2 -> listTxs.sortedWith(compareBy<Tx> { it.amount }.thenByDescending { it.at })
        else -> listTxs
    }
    val groups = remember(listTxs) {
        val map = LinkedHashMap<Long, MutableList<Tx>>()
        listTxs.sortedByDescending { it.at }.forEach { t ->
            map.getOrPut(dayStart(t.at)) { mutableListOf() }.add(t)
        }
        map.entries.map { it.key to it.value }
    }
    val rangeLabel = when (rangeKey) {
        "week" -> "本周"
        "year" -> "本年"
        "custom" -> "自定义"
        else -> "本月"
    }
    val shortRange = fmtDateCN(start) + " — " + fmtDateCN(end)
    val searchSummary = if (searchQuery.isEmpty()) "输入关键字开始搜索（备注或分类）"
        else "找到 " + searchHits.size + " 笔 · 合计 " + money(searchHits.sumOf { it.amount })

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 2.dp, 16.dp, bottomPadding)
    ) {
        item {
            if (!searchOn) {
                SkinCard {
                    Column(Modifier.padding(16.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    rangeLabel, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                    fontFamily = skin.titleFamily, color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(shortRange, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (rangeKey == "custom" && !customOpen) {
                                TextButton(onClick = onCustomOpen) {
                                    Text("重新筛选", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(if (sideLayout) "上下排列" else "左右排列", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(4.dp))
                                LayoutToggleButton(side = sideLayout) { sideLayout = !sideLayout }
                            }
                        }
                        // 总数只在图表里出现一次（环形图中心「总支出」/ 左右布局左侧「总支出」），
                        // 不再在这里重复一行「支出 ¥xxx」
                        Spacer(Modifier.height(10.dp))
                        if (rangeKey == "custom" && customOpen) {
                            ExpenseCalendarBody(
                                totals = dayTotals,
                                initialStart = customStart,
                                initialEnd = customEnd,
                                onApply = onCustomApply
                            )
                        } else if (sideLayout) {
                            // 左右布局：左侧总支出 + 竖向 100% 堆叠柱（高度与右侧分类列表对齐），右侧分类
                            Row(
                                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    Modifier.width(104.dp).fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        "总支出", fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        money(totalAnim.value.toLong()),
                                        fontSize = 18.sp, fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    if (legend.isEmpty()) {
                                        Spacer(Modifier.weight(1f))
                                    } else {
                                        VerticalShareBar(
                                            slices = legend.map { row ->
                                                palFor(cats, row.catId) to (if (legendTotal > 0) row.amount.toFloat() / legendTotal.toFloat() else 0f)
                                            },
                                            selectedIndex = legend.indexOfFirst { it.catId == catFilter },
                                            modifier = Modifier.weight(1f).width(56.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    if (legend.isEmpty()) {
                                        Text(
                                            "这个时间段还没有支出记录", fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    legend.forEach { row ->
                                        LegendItemCompact(
                                            cat = catMap[row.catId],
                                            amount = row.amount,
                                            total = legendTotal,
                                            selected = catFilter == row.catId,
                                            color = palFor(cats, row.catId),
                                            onClick = { onFilterChange(if (catFilter == row.catId) "" else row.catId) }
                                        )
                                    }
                                }
                            }
                        } else {
                            DonutChart(
                                slices = legend.map { palFor(cats, it.catId) to (if (legendTotal > 0) it.amount.toFloat() / legendTotal.toFloat() else 0f) },
                                selectedIndex = legend.indexOfFirst { it.catId == catFilter },
                                centerLabel = "总支出",
                                centerValue = money(totalAnim.value.toLong()),
                                chartSize = 132.dp,
                                onSliceClick = { index ->
                                    legend.getOrNull(index)?.let { row ->
                                        onFilterChange(if (catFilter == row.catId) "" else row.catId)
                                    }
                                }
                            )
                            Spacer(Modifier.height(4.dp))
                            if (legend.isEmpty()) {
                                Text(
                                    "这个时间段还没有支出记录", fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                                )
                            }
                            val legendLimit = if (legendExpanded) legend.size else minOf(4, legend.size)
                            legend.take(legendLimit).forEachIndexed { idx, row ->
                                LegendItem(
                                    cat = catMap[row.catId],
                                    amount = row.amount,
                                    total = legendTotal,
                                    selected = catFilter == row.catId,
                                    color = palFor(cats, row.catId),
                                    delayMs = idx * 45,
                                    onClick = { onFilterChange(if (catFilter == row.catId) "" else row.catId) }
                                )
                            }
                            if (legend.size > 4) {
                                TextButton(
                                    onClick = { legendExpanded = !legendExpanded },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text(if (legendExpanded) "收起分类" else "查看全部 " + legend.size + " 类", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            } else {
                SkinCard {
                    Column(Modifier.padding(16.dp)) {
                        // 标题不重复：下面「账单明细」那一行已经写了「搜索结果」并带排序入口
                        Text(searchSummary, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (searchOn) "搜索结果" else "账单明细",
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!searchOn) {
                        IconButton(onClick = onOpenSearch, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = "搜索",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    SortMenu(sortMode, onSortChange)
                }
            }
            if (!searchOn) {
                Text("点分类可筛选 · 左滑编辑/删除", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            "仅看「" + (catMap[catFilter]?.name ?: "") + "」 ✕",
                            fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (displayTxs.isEmpty()) {
            item {
                Text(
                    when {
                        searchOn && searchQuery.isEmpty() -> "输入关键字开始搜索"
                        searchOn -> "没有找到包含「" + searchQuery + "」的账单"
                        catFilter.isNotEmpty() -> "这个分类在所选时间段没有账单"
                        else -> "这个时间段还没有账单\n点下方 " + emo(0x2795) + " 记一笔"
                    },
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 30.dp)
                )
            }
        }

        if (sortMode == 0) {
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
                                    onEdit = { onEdit(t) },
                                    onDelete = { onDelete(t) },
                                    onClick = { onRowClick(t) },
                                    content = { TxRow(t, catMap[t.catId], MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.onSurfaceVariant) }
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
                                    onEdit = { onEdit(t) },
                                    onDelete = { onDelete(t) },
                                    onClick = { onRowClick(t) },
                                    content = {
                                        TxRow(
                                            t, catMap[t.catId],
                                            MaterialTheme.colorScheme.onSurface,
                                            MaterialTheme.colorScheme.onSurfaceVariant,
                                            showDate = true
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


/**
 * 竖向 100% 堆叠柱：每段高度 = 该分类占比，合计正好 100%。
 * 左右布局下替代饼图——分类多时饼图在窄栏里看不清，竖柱还能和右侧列表同高对齐。
 */
@Composable
private fun VerticalShareBar(
    slices: List<Pair<Color, Float>>,
    selectedIndex: Int = -1,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.background(MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
    ) {
        slices.forEachIndexed { i, (color, share) ->
            val animated by androidx.compose.animation.core.animateFloatAsState(
                targetValue = share.coerceAtLeast(0f),
                animationSpec = tween(420, easing = FastOutSlowInEasing),
                label = "vbarShare"
            )
            if (animated > 0.001f) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(animated.coerceAtLeast(0.0001f))
                        .background(if (selectedIndex >= 0 && i != selectedIndex) color.copy(alpha = 0.25f) else color)
                )
            }
        }
    }
}

/** 摘要卡右上角的布局切换按钮：图标显示切换后的排布方式 */
@Composable
private fun LayoutToggleButton(side: Boolean, onClick: () -> Unit) {
    val fg = MaterialTheme.colorScheme.primary
    val sub = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
    Box(
        Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (side) {
            // 当前是左右布局 → 图标提示可切回上下
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(Modifier.size(15.dp, 7.dp).clip(RoundedCornerShape(2.dp)).background(fg))
                Box(Modifier.size(15.dp, 3.dp).clip(RoundedCornerShape(1.dp)).background(sub))
                Box(Modifier.size(15.dp, 3.dp).clip(RoundedCornerShape(1.dp)).background(sub))
            }
        } else {
            // 当前是上下布局 → 图标提示可切成左右
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(Modifier.size(8.dp, 14.dp).clip(RoundedCornerShape(2.dp)).background(fg))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(3) { Box(Modifier.size(6.dp, 3.dp).clip(RoundedCornerShape(1.dp)).background(sub)) }
                }
            }
        }
    }
}

/** 左右布局里的紧凑分类行：名称在上，金额与占比在下 */
@Composable
private fun LegendItemCompact(
    cat: Category?,
    amount: Long,
    total: Long,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(amount) {
        anim.snapTo(0f)
        anim.animateTo(amount.toFloat(), tween(500, easing = FastOutSlowInEasing))
    }
    val shown = anim.value.toLong()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(color))
            Spacer(Modifier.width(6.dp))
            Text(
                (cat?.icon ?: "") + " " + (cat?.name ?: "未知"),
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(1.dp))
        Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(money(shown), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.width(6.dp))
            Text(
                String.format(java.util.Locale.CHINA, "%.1f%%", if (total > 0) shown * 100.0 / total else 0.0),
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 分类行：金额和占比从 0 滚上来，按索引错开一点，切换时间段时有节奏感 */
@Composable
private fun LegendItem(
    cat: Category?,
    amount: Long,
    total: Long,
    selected: Boolean,
    color: Color,
    delayMs: Int,
    onClick: () -> Unit
) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(amount) {
        anim.snapTo(0f)
        if (delayMs > 0) kotlinx.coroutines.delay(delayMs.toLong())
        anim.animateTo(amount.toFloat(), tween(620, easing = FastOutSlowInEasing))
    }
    val shown = anim.value.toLong()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.width(8.dp))
        Text(
            (cat?.icon ?: "") + " " + (cat?.name ?: "未知"),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(money(shown), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Text(
            String.format(java.util.Locale.CHINA, "%.1f%%", if (total > 0) shown * 100.0 / total else 0.0),
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End, modifier = Modifier.width(52.dp)
        )
    }
}

data class LegendRow(val catId: String, val amount: Long)

/** 搜索匹配规则：备注或分类名「包含」关键字（忽略大小写）。抽成纯函数便于单元测试。 */
fun txMatchesQuery(t: Tx, q: String, catName: String?): Boolean {
    if (q.isBlank()) return false
    return t.note.contains(q, ignoreCase = true) ||
        (catName?.contains(q, ignoreCase = true) == true)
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
fun PendingPill(count: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (count > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "待确认",
                fontSize = 12.sp,
                fontWeight = if (count > 0) FontWeight.SemiBold else FontWeight.Normal,
                color = if (count > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (count > 0) {
                Spacer(Modifier.width(4.dp))
                Box(
                    Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (count > 9) "9+" else count.toString(), fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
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
        placeholder = { Text("搜索备注，如 鸡蛋", fontSize = 14.sp) },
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
        IconButton(onClick = { open = true }, modifier = Modifier.size(32.dp)) {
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
fun ChipButton(text: String, selected: Boolean, onClick: () -> Unit) {
    val skin = LocalSkin.current
    val border = skin.cardBorder
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .then(
                if (border != null) Modifier.border(
                    border.width,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    RoundedCornerShape(999.dp)
                ) else Modifier
            )
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text,
            fontSize = 13.sp,
            fontFamily = skin.titleFamily,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun DonutChart(
    slices: List<Pair<Color, Float>>,
    centerLabel: String,
    centerValue: String,
    onSliceClick: (Int) -> Unit,
    selectedIndex: Int = -1,
    modifier: Modifier = Modifier.fillMaxWidth(),
    chartSize: androidx.compose.ui.unit.Dp = 190.dp
) {
    val track = MaterialTheme.colorScheme.outline
    // 进场只扫入一次；之后数据变化只让各扇区平滑伸缩，不再从 0 重扫（否则看着像转了好几圈）
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
    }
    val shown = slices.map { (color, share) ->
        color to androidx.compose.animation.core.animateFloatAsState(
            targetValue = share,
            animationSpec = tween(420, easing = FastOutSlowInEasing),
            label = "sliceShare"
        ).value
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .size(chartSize)
                .pointerInput(slices) {
                    detectTapGestures { off ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = off.x - cx
                        val dy = off.y - cy
                        val r = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
                        val stroke = size.width * 0.145f
                        val radius = size.width / 2f - stroke / 2f
                        if (r < radius - stroke / 2 - 6f || r > radius + stroke / 2 + 6f) return@detectTapGestures
                        var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                        if (deg < 0f) deg += 360f
                        var acc = 0f
                        slices.forEachIndexed { i, s ->
                            val sweep = s.second * 360f
                            if (deg >= acc && deg < acc + sweep) {
                                onSliceClick(i)
                                return@detectTapGestures
                            }
                            acc += sweep
                        }
                    }
                }
        ) {
            val stroke = size.width * 0.145f
            val inset = stroke / 2f
            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Butt)
            )
            var startAngle = -90f
            shown.forEachIndexed { i, (color, share) ->
                val sweep = share * 360f * appear.value
                if (sweep > 0.6f) {
                    // 选中某个分类时，其余扇区变淡，形成高亮
                    val arcColor = if (selectedIndex >= 0 && i != selectedIndex) color.copy(alpha = 0.20f) else color
                    drawArc(
                        color = arcColor,
                        startAngle = startAngle + 0.6f,
                        sweepAngle = sweep - 1.2f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Butt)
                    )
                }
                startAngle += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerLabel, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(centerValue, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun SwipeRow(
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    editLabel: String = "编辑",
    deleteLabel: String = "删除",
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val maxSwipe = with(LocalDensity.current) { 144.dp.toPx() }
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(64.dp), horizontalArrangement = Arrangement.End) {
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
                .pointerInput(Unit) {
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
fun TxRow(t: Tx, cat: Category?, textColor: Color, subColor: Color, showDate: Boolean = false) {
    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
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
                (cat?.name ?: "") + (if (t.src == 1) " · 自动" else "") + " · " +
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
