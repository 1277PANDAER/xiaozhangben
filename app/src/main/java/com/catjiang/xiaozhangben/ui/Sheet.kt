package com.catjiang.xiaozhangben.ui

import android.widget.Toast
import com.catjiang.xiaozhangben.data.ExpenseSave
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.catjiang.xiaozhangben.data.AppViewModel
import com.catjiang.xiaozhangben.data.Category
import com.catjiang.xiaozhangben.data.Tx
import kotlin.math.abs
import androidx.compose.runtime.saveable.rememberSaveable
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
    rootSize: IntSize? = null,
    initialDay: Long? = null,
    onSaved: (Long) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val openedAt = rememberSaveable { System.currentTimeMillis() }
    val initialAmount = editing?.let { inputFromCents(it.amount) }.orEmpty()
    var amountInput by rememberSaveable { mutableStateOf(initialAmount) }
    val amount = parseCents(amountInput)
    val invalid = amountInput.isNotEmpty() && amount == null
    val amountPulse = remember { Animatable(1f) }
    LaunchedEffect(amountInput) {
        if (amountInput.isNotEmpty()) {
            amountPulse.stop()
            amountPulse.snapTo(1f)
            amountPulse.animateTo(1.018f, tween(70, easing = FastOutSlowInEasing))
            amountPulse.animateTo(1f, tween(90, easing = FastOutSlowInEasing))
        }
    }
    val amountFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) {
        // 弹窗水滴滴完再要焦点，否则会被 Dialog 的入场动画吞掉
        kotlinx.coroutines.delay(320)
        runCatching { amountFocus.requestFocus() }
    }
    // 只记支出：type 恒为 0（收入概念已从界面移除，历史数据仍保留在库里）
    val type = 0
    var catId by rememberSaveable { mutableStateOf(editing?.catId ?: "") }
    var dateYmd by rememberSaveable { mutableLongStateOf(if (editing != null) dayStart(editing.at) else dayStart(initialDay ?: openedAt)) }
    var h by rememberSaveable { mutableIntStateOf(if (editing != null) hourOf(editing.at) else hourOf(openedAt)) }
    var m by rememberSaveable { mutableIntStateOf(if (editing != null) minuteOf(editing.at) else minuteOf(openedAt)) }
    var s by rememberSaveable { mutableIntStateOf(if (editing != null) secondOf(editing.at) else secondOf(openedAt)) }
    var note by rememberSaveable { mutableStateOf(editing?.note ?: "") }
    var showTime by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    var closing by remember { mutableStateOf(false) }
    val outcome by vm.expenseSave.collectAsStateWithLifecycle()
    val saving = outcome != ExpenseSave.Ready
    var discard by remember { mutableStateOf(false) }
    val initialTime = editing?.at ?: openedAt
    fun requestClose() {
        if (saving || closing) return
        if (amountInput != initialAmount || note != editing?.note.orEmpty() || catId != editing?.catId.orEmpty() ||
            dateYmd != dayStart(editing?.at ?: initialDay ?: openedAt) || h != hourOf(initialTime) ||
            m != minuteOf(initialTime) || s != secondOf(initialTime)) discard = true
        else closing = true
    }
    LaunchedEffect(outcome) {
        when (outcome) {
            is ExpenseSave.Saved -> closing = true
            ExpenseSave.Failed -> {
                Toast.makeText(ctx, "保存失败，内容已保留，请重试", Toast.LENGTH_LONG).show()
                vm.acknowledgeSave()
            }
            else -> Unit
        }
    }
    val saveInteraction = remember { MutableInteractionSource() }
    val savePressed by saveInteraction.collectIsPressedAsState()
    val saveScale by animateFloatAsState(
        targetValue = if (savePressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "savePress"
    )
    // 内容在面板刚开始收起时淡出，避免“外框先走、文字还压在屏幕上”
    val bodyAlpha by animateFloatAsState(
        targetValue = if (closing) 0f else 1f,
        animationSpec = tween(if (closing) 130 else 180),
        label = "bodyAlpha"
    )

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
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (editing == null) "记一笔" else "编辑账单",
                        fontSize = 19.sp, fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        if (editing == null) "支出金额" else "修改支出金额",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                LedgerArt(LocalSkin.current.style, Modifier.width(88.dp).height(38.dp))
                Box(
                    Modifier.size(44.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClickLabel = "关闭", onClick = ::requestClose),
                    contentAlignment = Alignment.Center
                ) { Text("×", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Spacer(Modifier.height(10.dp))

            Row(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { scaleX = amountPulse.value; scaleY = amountPulse.value }
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("¥", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    readOnly = saving,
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
            if (invalid) Text("请输入有效金额：整数最多 7 位，小数最多 2 位", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(12.dp))

            Text(
                "选择分类",
                fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Column {
            cats.filter { it.kind == type }.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { c ->
                        val on = c.id == catId
                        val bgShift by animateFloatAsState(
                            targetValue = if (on) 1f else 0f,
                            animationSpec = tween(170, easing = FastOutSlowInEasing),
                            label = "catBg"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (on) 1.10f else 1f,
                            animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
                            label = "catScale"
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    androidx.compose.ui.graphics.lerp(
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        bgShift
                                    )
                                )
                                .border(
                                    width = 1.dp + bgShift.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = bgShift.coerceIn(0f, 1f)),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable(enabled = !saving) { catId = c.id }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                c.icon,
                                fontSize = 22.sp,
                                modifier = Modifier.graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                c.name, fontSize = 12.sp,
                                color = androidx.compose.ui.graphics.lerp(
                                    MaterialTheme.colorScheme.onSurface,
                                    MaterialTheme.colorScheme.primary,
                                    bgShift.coerceIn(0f, 1f)
                                ),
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
                value = if (dateYmd == dayStart(openedAt)) "今天" else fmtDateCN(dateYmd),
                onClick = { if (!saving) showDate = true }
            )
            Spacer(Modifier.height(10.dp))
            FormRow(
                label = "发生时间",
                value = String.format(java.util.Locale.CHINA, "%02d:%02d:%02d", h, m, s),
                accent = true,
                onClick = { if (!saving) showTime = true }
            )
            if (editing != null) {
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
                readOnly = saving,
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
                enabled = !saving && !closing && !invalid,
                onClick = {
                    if (closing || saving) return@Button
                    if (amount == null || amount <= 0) {
                        amountFocus.requestFocus()
                        Toast.makeText(ctx, "请输入大于 0 的金额", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (catId.isEmpty()) { Toast.makeText(ctx, "请选择分类", Toast.LENGTH_SHORT).show(); return@Button }
                    focusManager.clearFocus()
                    vm.saveExpense(editing?.id, catId, amount, note.trim(), combine(dateYmd, h, m, s))
                },
                modifier = Modifier.fillMaxWidth().height(52.dp)
                    .graphicsLayer { scaleX = saveScale; scaleY = saveScale },
                shape = RoundedCornerShape(16.dp),
                interactionSource = saveInteraction
            ) {
                Text(if (saving) "保存中…" else if (editing == null) "保存" else "保存修改", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        }
    }

    LaunchedEffect(closing) {
        if (closing) {
            kotlinx.coroutines.delay(230)
            (outcome as? ExpenseSave.Saved)?.let {
                Toast.makeText(ctx, if (editing != null) "已保存修改" else "已记一笔 " + money(amount ?: 0L),
                    Toast.LENGTH_SHORT).show()
                onSaved(it.id)
                vm.acknowledgeSave()
            }
            onDismiss()
        }
    }

    // 记一笔与编辑账单统一用同一个居中水滴弹窗（原来编辑走 ModalBottomSheet，两套外观）
    if (fabOrigin != null && rootSize != null) {
        FloatingAddDialog(fabOrigin, rootSize, closing, onRequestClose = ::requestClose) { shape ->
            Surface(
                shape = shape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 22.dp,
                modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = bodyAlpha }
            ) {
                body(Modifier.fillMaxWidth())
            }
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = ::requestClose,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            body(Modifier.fillMaxWidth())
        }
    }

    if (discard) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { discard = false },
            title = { Text("放弃未保存的修改？") },
            confirmButton = { TextButton(onClick = { discard = false; closing = true }) {
                Text("放弃修改", color = MaterialTheme.colorScheme.error)
            } },
            dismissButton = { TextButton(onClick = { discard = false }) { Text("继续填写") } }
        )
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
    closing: Boolean,
    onRequestClose: () -> Unit,
    content: @Composable (Shape) -> Unit
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val target = if (shown && !closing) 1f else 0f
    val p by animateFloatAsState(
        targetValue = target,
        animationSpec = if (target == 1f) spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)
        else tween(190, easing = FastOutSlowInEasing),
        label = "droplet"
    )
    Dialog(
        onDismissRequest = onRequestClose,
        // decorFitsSystemWindows=false 是让 IME insets 派发进 dialog 窗口的前提；
        // 默认 true 时 imePadding() 在 Dialog 内完全无效（v1.5.4 踩过），
        // 表现为键盘弹出后备注框和保存按钮被整片挡住。
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        // 部分 ROM（实测 Flyme 16）不会给 Dialog 派发 IME inset，imePadding 也拿不到
        // 都拿不到键盘高度，卡片会伸到键盘下面。改用窗口可见区域反推键盘高度。
        val imeBottomPx = rememberImeBottomPx()
        val imeBottomDp = with(androidx.compose.ui.platform.LocalDensity.current) { imeBottomPx.toDp() }
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = imeBottomDp)
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.36f * p))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onRequestClose() }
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
                        val ox = if (root.width > 0) (origin.x / root.width).coerceIn(0.18f, 0.82f) else 0.5f
                        transformOrigin = TransformOrigin(ox, 1.10f)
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
                .navigationBarsPadding()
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

/**
 * 读 IME 底部高度。Dialog 是独立窗口，Flyme 16 上既不派发 Compose 的 WindowInsets.ime，
 * getRootWindowInsets 也返回 0；改为从 Activity 窗口（键盘真正的 layering target）读，
 * 再回退到「屏幕高度 - 可见区域高度」。
 */
@Composable
private fun rememberImeBottomPx(): Int {
    val view = androidx.compose.ui.platform.LocalView.current
    var px by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.compose.runtime.DisposableEffect(view) {
        val activity = view.context.findActivity()
        val target = activity?.window?.decorView ?: view.rootView
        fun update() {
            val insets = androidx.core.view.ViewCompat.getRootWindowInsets(target)
            val ime = insets?.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime())?.bottom ?: 0
            val visible = android.graphics.Rect()
            target.getWindowVisibleDisplayFrame(visible)
            val hidden = (target.rootView.height - visible.bottom).coerceAtLeast(0)
            px = maxOf(ime, hidden)
        }
        val listener = android.view.ViewTreeObserver.OnGlobalLayoutListener { update() }
        target.viewTreeObserver.addOnGlobalLayoutListener(listener)
        update()
        onDispose { target.viewTreeObserver.removeOnGlobalLayoutListener(listener) }
    }
    return px
}

private fun android.content.Context.findActivity(): android.app.Activity? {
    var c: android.content.Context? = this
    while (c is android.content.ContextWrapper) {
        if (c is android.app.Activity) return c
        c = c.baseContext
    }
    return null
}
