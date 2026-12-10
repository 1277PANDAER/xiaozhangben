package com.catjiang.xiaozhangben.ui

import android.widget.Toast
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.catjiang.xiaozhangben.data.AppViewModel
import com.catjiang.xiaozhangben.data.Trip
import com.catjiang.xiaozhangben.data.Category
import com.catjiang.xiaozhangben.data.Tx
import kotlin.math.abs
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

private fun localDateToUtc(local: Long): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = local
    val u = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    u.clear()
    u.set(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
    return u.timeInMillis
}

private fun utcToLocalDate(utc: Long): Long {
    val u = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    u.timeInMillis = utc
    val c = Calendar.getInstance()
    c.clear()
    c.set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH))
    return c.timeInMillis
}

private fun todayUtc(): Long = localDateToUtc(dayStart(System.currentTimeMillis()))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditSheet(
    vm: AppViewModel,
    cats: List<Category>,
    editing: Tx?,
    onDismiss: () -> Unit,
    fabOrigin: Offset? = null,
    rootSize: IntSize? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val trips by vm.trips.collectAsStateWithLifecycle()
    val activeTrips by vm.activeTrips.collectAsStateWithLifecycle()
    val openedAt = remember { System.currentTimeMillis() }
    var amount by remember { mutableLongStateOf(editing?.amount ?: 0L) }
    var amountInput by remember { mutableStateOf(if (editing != null && editing.amount > 0) inputFromCents(editing.amount) else "") }
    val amountFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    // 只记支出：type 恒为 0（收入概念已从界面移除，历史数据仍保留在库里）
    var type by remember { mutableIntStateOf(0) }
    var catId by remember { mutableStateOf(editing?.catId ?: "") }
    var dateYmd by remember { mutableLongStateOf(if (editing != null) dayStart(editing.at) else dayStart(openedAt)) }
    var h by remember { mutableIntStateOf(if (editing != null) hourOf(editing.at) else hourOf(openedAt)) }
    var m by remember { mutableIntStateOf(if (editing != null) minuteOf(editing.at) else minuteOf(openedAt)) }
    var s by remember { mutableIntStateOf(if (editing != null) secondOf(editing.at) else secondOf(openedAt)) }
    var note by remember { mutableStateOf(editing?.note ?: "") }
    // 旅程归属：默认 null（不归入），由用户手动选，绝不自动计入
    var tripId by remember { mutableStateOf(editing?.tripId) }
    var showTripPick by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    val ctx = LocalContext.current

    // 旅程选项：进行中的旅程；编辑时若这笔原本归在已结束的旅程，也要列出来以保留归属
    val tripOptions = remember(activeTrips, trips, editing) {
        val base = activeTrips.toMutableList()
        val cur = editing?.tripId
        if (cur != null && base.none { it.id == cur }) {
            trips.firstOrNull { it.id == cur }?.let { base.add(it) }
        }
        base
    }

    val body: @Composable (Modifier) -> Unit = { outer ->
        Column(outer) {
        Column(
            Modifier
                // fill=false：内容少时不强行撑满（否则备注和保存之间出现大片空白）；
                // 内容超出时由 verticalScroll 滚动
                .weight(1f, fill = false)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (editing == null) "记一笔" else "编辑账单",
                    fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("¥", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(10.dp))
                BasicTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = sanitizeAmount(it)
                        amount = centsFromInput(amountInput)
                    },
                    modifier = Modifier.weight(1f).focusRequester(amountFocus),
                    textStyle = TextStyle(
                        fontSize = 34.sp, fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    singleLine = true,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    decorationBox = { inner ->
                        Box {
                            if (amountInput.isEmpty()) {
                                Text("0", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.outline)
                            }
                            inner()
                        }
                    }
                )
            }
            Text(
                "直接输入金额，最多两位小数",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(12.dp))

            Text(
                "选择分类",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Column {
            cats.filter { it.kind == type }.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { c ->
                        val on = c.id == catId
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant)
                                .border(
                                    width = if (on) 2.dp else 0.dp,
                                    color = if (on) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { catId = c.id }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(c.icon, fontSize = 22.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                c.name, fontSize = 12.sp,
                                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (on) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(10.dp))
            }
            }

            Spacer(Modifier.height(2.dp))
            FormRow(
                label = "发生日期",
                value = (if (dateYmd == dayStart(openedAt) && editing == null) "今天 · " else fmtDateCN(dateYmd) + " · ") + String.format(java.util.Locale.CHINA, "%02d:%02d:%02d", h, m, s),
                onClick = { showDate = true }
            )

            // 旅程归纳：只有存在「进行中」的旅程（或这笔原本就归在某旅程）时才显示这一行。
            // 默认「不归入」——买的东西和这趟旅游无关就不选，绝不自动计入。
            if (tripOptions.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                FormRow(
                    label = "归入旅程",
                    value = tripOptions.firstOrNull { it.id == tripId }?.name ?: "不归入",
                    accent = tripId != null,
                    onClick = { showTripPick = true }
                )
            }

            if (editing != null) {
                Spacer(Modifier.height(10.dp))
                FormRow(
                    label = "发生时间",
                    value = String.format(java.util.Locale.CHINA, "%02d:%02d:%02d", h, m, s),
                    accent = true,
                    onClick = { showTime = true }
                )
                Spacer(Modifier.height(10.dp))
                FormRow(
                    label = "最后编辑时间",
                    value = editing.updated?.let { fmtDateTime(it) } ?: "—（尚未编辑过）",
                    muted = true,
                    onClick = null
                )
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("备注") },
                placeholder = { Text("买的什么？如：食堂午饭") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(12.dp))
        }
        // —— 固定底栏：保存按钮不参与滚动，键盘弹出时整体被 imePadding 顶上来 ——
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp)) {
            Button(
                onClick = {
                    if (amount <= 0) { Toast.makeText(ctx, "请选择金额", Toast.LENGTH_SHORT).show(); return@Button }
                    if (catId.isEmpty()) { Toast.makeText(ctx, "请选择分类", Toast.LENGTH_SHORT).show(); return@Button }
                    val occurred = combine(dateYmd, h, m, s)
                    if (editing != null) {
                        vm.updateTx(editing.copy(catId = catId, amount = amount, note = note.trim(), at = occurred, type = type, tripId = tripId))
                        Toast.makeText(ctx, "已保存修改", Toast.LENGTH_SHORT).show()
                    } else {
                        vm.addTx(catId, amount, note.trim(), occurred, 0, tripId)
                        val tripName = activeTrips.firstOrNull { it.id == tripId }?.name
                        Toast.makeText(
                            ctx,
                            "已记一笔 " + money(amount) + (if (tripName != null) " · " + tripName else ""),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(if (editing == null) "保存" else "保存修改", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        }
    }

    // 记一笔与编辑账单统一用同一个居中水滴弹窗（原来编辑走 ModalBottomSheet，两套外观）
    if (fabOrigin != null && rootSize != null) {
        FloatingAddDialog(fabOrigin, rootSize, onDismiss) { shape ->
            Surface(
                shape = shape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 22.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                body(Modifier.fillMaxWidth())
            }
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            body(Modifier.fillMaxWidth())
        }
    }

    if (showDate) {
        val dpState = rememberDatePickerState(
            initialSelectedDateMillis = localDateToUtc(dateYmd),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayUtc()
                override fun isSelectableYear(year: Int): Boolean = year <= Calendar.getInstance().get(Calendar.YEAR)
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { dateYmd = utcToLocalDate(it) }
                    showDate = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("取消") } }
        ) {
            DatePicker(state = dpState, showModeToggle = false)
        }
    }

    if (showTime) {
        var hh by remember { mutableIntStateOf(h) }
        var mm by remember { mutableIntStateOf(m) }
        var ss by remember { mutableIntStateOf(s) }
        WheelDialog(
            title = "选择时间",
            preview = String.format(java.util.Locale.CHINA, "%02d:%02d:%02d", hh, mm, ss),
            columns = listOf(
                WheelSpec("时", 24, hh) { hh = it },
                WheelSpec("分", 60, mm) { mm = it },
                WheelSpec("秒", 60, ss) { ss = it }
            ),
            onConfirm = {
                h = hh; m = mm; s = ss
                showTime = false
            },
            onDismiss = { showTime = false }
        )
    }

    // 旅程选择：默认「不归入」，用户主动挑才计入
    if (showTripPick) {
        val options = listOf<Trip?>(null) + tripOptions
        AlertDialog(
            onDismissRequest = { showTripPick = false },
            title = { Text("归入哪次旅程") },
            text = {
                Column {
                    Text(
                        "只有和这趟旅游相关的支出才需要归入，其余保持「不归入」。",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    options.forEach { opt ->
                        val sel = (opt?.id) == tripId
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { tripId = opt?.id; showTripPick = false }
                                .padding(horizontal = 8.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                opt?.name ?: "不归入",
                                fontSize = 14.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (sel) Icon(
                                Icons.Filled.Check, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTripPick = false }) { Text("关闭") } }
        )
    }
}

@Composable
fun FormRow(label: String, value: String, accent: Boolean = false, muted: Boolean = false, onClick: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Text(
            value, fontSize = 14.sp,
            color = when {
                muted -> MaterialTheme.colorScheme.onSurfaceVariant
                accent -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            },
            fontWeight = if (accent) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

data class WheelSpec(val label: String, val count: Int, val initial: Int, val onSelected: (Int) -> Unit)

/**
 * 「记一笔」弹窗：从底部加号的位置像水滴一样「流」出来 —— 起始是一个小圆点，
 * 竖向先拉长（水滴），再回弹成圆角卡片，最后停在屏幕正中。
 */
@Composable
private fun FloatingAddDialog(
    origin: Offset,
    root: IntSize,
    onDismiss: () -> Unit,
    content: @Composable (Shape) -> Unit
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val p by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = if (shown) spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow) else tween(150),
        label = "droplet"
    )
    LaunchedEffect(shown) {
        if (!shown) {
            kotlinx.coroutines.delay(180)
            onDismiss()
        }
    }
    Dialog(
        onDismissRequest = { shown = false },
        // decorFitsSystemWindows=false 是让 IME insets 派发进 dialog 窗口的前提；
        // 默认 true 时 imePadding() 在 Dialog 内完全无效（v1.5.4 踩过），
        // 表现为键盘弹出后备注框和保存按钮被整片挡住。
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(Modifier.fillMaxSize().imePadding()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.36f * p))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { shown = false }
            )
            // 卡片高度：宽度撑满、高度跟随内容，但**上限由外层 imePadding 的 Box 决定**
            // （不用固定 dp 上限——键盘弹出后可用区只有约 569dp，固定值会让底部落进键盘里）。
            // 内容超出可用区时由内部 verticalScroll 兜住，保存按钮固定在底栏。
            BoxWithConstraints(
                Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val s = 0.06f + 0.94f * p
                        scaleX = s * (1f + 0.05f * (1f - p))
                        // 竖向先拉长再回落，做出「水滴被拽出来」的形变
                        scaleY = s * (1f + 0.60f * (1f - p) * (1f - p))
                        alpha = (p * 1.8f).coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(0.5f, 1.16f)
                    }
                    .padding(horizontal = 16.dp, vertical = 24.dp)
            ) {
                val radius = androidx.compose.ui.unit.lerp(150.dp, 24.dp, p.coerceIn(0f, 1f))
                Box(Modifier.heightIn(max = maxHeight)) {
                    content(RoundedCornerShape(radius))
                }
            }
        }
    }
}

@Composable
fun WheelColumn(count: Int, initial: Int, onSelected: (Int) -> Unit, modifier: Modifier = Modifier) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = initial)
    val fling = rememberSnapFlingBehavior(lazyListState = state)
    val itemH = 44.dp
    var selected by remember { mutableIntStateOf(initial) }

    LaunchedEffect(state) {
        snapshotFlow { state.layoutInfo }.collect { info ->
            val centerY = (info.viewportStartOffset + info.viewportEndOffset) / 2
            val best = info.visibleItemsInfo.minByOrNull { abs((it.offset + it.size / 2) - centerY) }
            if (best != null && best.index != selected) {
                selected = best.index
                onSelected(best.index)
            }
        }
    }

    Box(modifier.height(itemH * 5)) {
        Box(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(itemH)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
        )
        LazyColumn(
            state = state,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = itemH * 2),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(List(count) { it }) { i, _ ->
                val isSel = i == selected
                Box(Modifier.fillMaxWidth().height(itemH), contentAlignment = Alignment.Center) {
                    Text(
                        String.format(java.util.Locale.CHINA, "%02d", i),
                        fontSize = if (isSel) 23.sp else 19.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSel) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun WheelDialog(
    title: String,
    preview: String,
    columns: List<WheelSpec>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(18.dp)
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(preview, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                columns.forEach { spec ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        WheelColumn(spec.count, spec.initial, spec.onSelected)
                        Text(spec.label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消") }
                Button(onClick = onConfirm, modifier = Modifier.weight(1f)) { Text("确定") }
            }
        }
        }
    }
}
