package com.catjiang.xiaozhangben

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.view.WindowCompat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.catjiang.xiaozhangben.ui.LocalArtMotion
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.catjiang.xiaozhangben.capture.CaptureService
import com.catjiang.xiaozhangben.data.AppViewModel
import com.catjiang.xiaozhangben.ui.AddEditSheet
import com.catjiang.xiaozhangben.ui.CategoriesScreen
import com.catjiang.xiaozhangben.ui.HomeScreen
import com.catjiang.xiaozhangben.ui.PendingScreen
import com.catjiang.xiaozhangben.ui.XzbTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val startPending = intent?.getStringExtra("page") == "pending"
        setContent {
            val vm: AppViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            // 屏幕方向：默认固定竖屏；可选跟随系统。改动后立即生效，无需重启
            LaunchedEffect(settings.orientation) {
                requestedOrientation = if (settings.orientation == "auto")
                    ActivityInfo.SCREEN_ORIENTATION_USER
                else
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars =
                !isThemeDark(settings.mode)
            XzbTheme(settings.mode, "blue", settings.style) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    CompositionLocalProvider(LocalArtMotion provides settings.artMotion) {
                        AppRoot(vm, startPending)
                    }
                }
            }
        }
    }
}

@Composable
fun AppRoot(vm: AppViewModel, startPending: Boolean = false) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val cats by vm.cats.collectAsStateWithLifecycle()
    val txs by vm.txs.collectAsStateWithLifecycle()
    val pendings by vm.pendings.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf("bills") }
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var initialDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showCats by remember { mutableStateOf(false) }
    var catFilter by rememberSaveable { mutableStateOf("") }
    var showPending by rememberSaveable { mutableStateOf(startPending) }
    var fabCenter by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var themePicker by remember { mutableStateOf(false) }
    var profileOpen by remember { mutableStateOf(false) }
    var nowTick by remember { mutableStateOf(System.currentTimeMillis()) }
    var savedPulse by remember { mutableIntStateOf(0) }
    var savedFocusId by remember { mutableLongStateOf(-1L) }
    var pendingFlashId by remember { mutableLongStateOf(-1L) }
    val (billPeriod, changeBills) = com.catjiang.xiaozhangben.ui.rememberExpensePeriod(nowTick) { catFilter = "" }
    var dayVisit by rememberSaveable { mutableIntStateOf(0) }
    androidx.activity.compose.BackHandler(showCats || showPending || tab == "stats") {
        when {
            showCats -> showCats = false
            tab == "stats" -> tab = "bills"
            else -> showPending = false
        }
    }
    LaunchedEffect(pendingFlashId) {
        if (pendingFlashId > 0) {
            kotlinx.coroutines.delay(280)
            savedFocusId = pendingFlashId
            savedPulse++
            pendingFlashId = -1L
        }
    }
    LaunchedEffect(savedPulse) {
        if (savedPulse > 0) {
            kotlinx.coroutines.delay(650)
            savedFocusId = -1L
        }
    }
    val blurRadius by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (themePicker) 16.dp else 0.dp,
        animationSpec = androidx.compose.animation.core.tween(220),
        label = "blur"
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, settings.captureOn) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                nowTick = System.currentTimeMillis()
                if (settings.captureOn && CaptureService.listenerEnabled(ctx)) {
                    CaptureService.ensureRunning(ctx)
                    CaptureService.sweepNow()
                } else if (!settings.captureOn) {
                    CaptureService.stopNow(ctx)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    Box(Modifier.fillMaxSize().onGloballyPositioned { rootSize = it.size }) {
    Box(
        Modifier
            .fillMaxSize()
            .blur(blurRadius.coerceAtLeast(0.01.dp))
            .pointerInput(themePicker) {
                // 浮层打开时不再监听：否则它和浮层的滑动/点击手势互相打架
                if (themePicker) return@pointerInput
                // 在 Main pass 观察指针（子控件优先消费），用 Handler 计时判长按
                val handler = android.os.Handler(android.os.Looper.getMainLooper())
                var fired = false
                var moved = false
                val trigger = Runnable { if (!moved) { fired = true; themePicker = true } }
                awaitPointerEventScope {
                    while (true) {
                        // Main pass 里子控件先拿到事件：可点击行 / 图例 / + 按钮会消费 down，
                        // requireUnconsumed = true 让我们直接跳过它们，不再抢走「按得稍慢的点击」。
                        val down = awaitFirstDown(requireUnconsumed = true, pass = androidx.compose.ui.input.pointer.PointerEventPass.Main)
                        fired = false
                        moved = false
                        handler.postDelayed(trigger, viewConfiguration.longPressTimeoutMillis)
                        while (true) {
                            val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Main)
                            if (fired) e.changes.forEach { it.consume() }
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            // 一旦移动超过触摸阈值就判定为滑动，立刻取消长按计时
                            if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                moved = true
                                handler.removeCallbacks(trigger)
                                break
                            }
                        }
                        handler.removeCallbacks(trigger)
                    }
                }
            }
    ) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!showCats) {
                val currentSkin = com.catjiang.xiaozhangben.ui.LocalSkin.current
                val navDivider = MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .drawBehind {
                            drawRect(
                                color = navDivider,
                                topLeft = androidx.compose.ui.geometry.Offset(0f, 0f),
                                size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx())
                            )
                        }
                        .navigationBarsPadding()
                        .height(68.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    XzbNavItem(
                        selected = tab == "bills",
                        label = "账单",
                        onClick = { tab = "bills" }
                    ) { tint ->
                        Icon(Icons.Filled.List, contentDescription = "账单", tint = tint)
                    }
                    Box(Modifier.width(88.dp), contentAlignment = Alignment.Center) {
                        val fabInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        val pressed by fabInteraction.collectIsPressedAsState()
                        val fabScale by animateFloatAsState(
                            targetValue = if (pressed) 0.92f else 1f,
                            animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
                            label = "fabPress"
                        )
                        Box(
                            Modifier
                                .graphicsLayer { scaleX = fabScale; scaleY = fabScale }
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .clickable(
                                    onClickLabel = "记一笔",
                                    interactionSource = fabInteraction,
                                    indication = null
                                ) { initialDay = null; showAdd = true },
                            contentAlignment = Alignment.Center
                        ) {
                            FabPlus(onCenter = { fabCenter = it })
                        }
                    }
                    XzbNavItem(
                        selected = tab == "stats",
                        label = "统计",
                        onClick = { tab = "stats" }
                    ) { tint ->
                        Box(
                            Modifier.size(22.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Row(
                                Modifier.fillMaxWidth().height(18.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Box(Modifier.width(4.dp).height(8.dp).clip(RoundedCornerShape(2.dp)).background(tint))
                                Box(Modifier.width(4.dp).height(15.dp).clip(RoundedCornerShape(2.dp)).background(tint))
                                Box(Modifier.width(4.dp).height(11.dp).clip(RoundedCornerShape(2.dp)).background(tint))
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            val billsVisible = tab == "bills" && !showCats && !showPending
            val statsVisible = tab == "stats" && !showCats
            Box(Modifier.fillMaxSize().pageLayer(billsVisible)) {
                HomeScreen(
                    active = billsVisible && !profileOpen && !themePicker,
                    period = billPeriod, changePeriod = changeBills, dayVisit = dayVisit,
                    cats = cats,
                    txs = txs,
                    catFilter = catFilter,
                    pendingCount = pendings.size,
                    onFilterChange = { catFilter = it },
                    onEdit = { editId = it.id },
                    onDelete = { vm.deleteTx(it) },
                    onOpenPending = { showPending = true },
                    pulseKey = savedPulse,
                    pulseId = savedFocusId,
                    avatarText = settings.avatar.ifBlank { "猫" },
                    avatarPath = settings.avatarPath,
                    onOpenTheme = { themePicker = true },
                    onOpenProfile = { profileOpen = true }
                )
            }
            Box(Modifier.fillMaxSize().pageLayer(statsVisible)) {
                com.catjiang.xiaozhangben.ui.StatisticsScreen(
                    cats = cats,
                    txs = txs,
                    nowTick = nowTick,
                    onOpenTheme = { themePicker = true },
                    artPulse = savedPulse,
                    active = statsVisible && !themePicker,
                    onViewDay = { day ->
                        changeBills(com.catjiang.xiaozhangben.ui.PeriodUnit.DAY,
                            com.catjiang.xiaozhangben.ui.daysBack(nowTick, day))
                        catFilter = ""
                        dayVisit++
                        showPending = false
                        tab = "bills"
                    },
                    onAddDay = { day -> initialDay = day; showAdd = true }
                )
            }
            if (showCats) {
                CategoriesScreen(vm, cats, onBack = { showCats = false })
            }
            if (showPending && tab == "bills") {
                PendingScreen(vm, cats, onBack = { showPending = false })
            }
        }
    }
    }
    // 左侧 2/5 宽抽屉：我的信息 + 统计 + 常用功能 + 自动抓取 + 设置入口
    if (profileOpen) {
        com.catjiang.xiaozhangben.ui.ProfileDrawer(
            vm = vm,
            onDismiss = { profileOpen = false },
            onOpenCats = { profileOpen = false; showCats = true },
            onOpenTheme = { profileOpen = false; themePicker = true }
        )
    }

    if (themePicker) {
        com.catjiang.xiaozhangben.ui.ThemePickerOverlay(
            style = settings.style,
            mode = settings.mode,
            onPickStyle = vm::setTheme,
            onMotionChange = vm::setArtMotion,
            onDismiss = { themePicker = false }
        )
    }
    }

    if (showAdd) {
        AddEditSheet(
            vm, cats, null, initialDay = initialDay,
            onDismiss = { showAdd = false },
            fabOrigin = fabCenter,
            rootSize = rootSize,
            onSaved = { id -> pendingFlashId = id }
        )
    }
    editId?.let { id -> txs.firstOrNull { it.id == id } }?.let { t ->
        // 编辑也走同一个居中水滴弹窗，和记一笔保持一致的外观
        AddEditSheet(
            vm, cats, t,
            onDismiss = { editId = null },
            fabOrigin = fabCenter,
            rootSize = rootSize,
            onSaved = { id -> pendingFlashId = id }
        )
    }
}

/**
 * 底部中间的加号：自己画的粗加号（两条圆角短棒），
 * 顺带把自身中心坐标上报给宿主，供弹窗做「从加号弹出」的动画原点。
 */
@Composable
private fun FabPlus(onCenter: (Offset) -> Unit) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .onGloballyPositioned { c ->
                val p = c.positionInRoot()
                onCenter(Offset(p.x + c.size.width / 2f, p.y + c.size.height / 2f))
            }
            .shadow(12.dp, CircleShape)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.width(27.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White))
        Box(Modifier.width(6.dp).height(27.dp).clip(RoundedCornerShape(3.dp)).background(Color.White))
    }
}

/** 自绘导航项：选中时图标外套一个圆形底，而不是 Material 默认的扁椭圆 */
@Composable
private fun XzbNavItem(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    icon: @Composable (androidx.compose.ui.graphics.Color) -> Unit
) {
    // 用主题内容色，而不是 navFg（那是给深色导航条准备的，放在浅背景上会看不见）
    val primary = MaterialTheme.colorScheme.primary
    val idle = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(42.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(if (selected) primary.copy(alpha = 0.14f) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            icon(if (selected) primary else idle)
        }
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            fontSize = 10.sp,
            color = if (selected) primary else idle
        )
    }
}

/**
 * 页面常驻但不可见时使用：保持真实尺寸与组合状态（滚动位置、动画进度都不丢），
 * 只是完全透明并压到最底层，由可见页盖住，因此也不会抢到点击。
 *
 * 必须用一个 Modifier 同时切换 alpha/zIndex；分两次 then 动态拼接会在重组后失效。
 */
@Composable
private fun Modifier.pageLayer(visible: Boolean): Modifier {
    val p = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "pageLayer"
    )
    return this
        .graphicsLayer {
            alpha = p.value
            val s = 0.985f + 0.015f * p.value
            scaleX = s
            scaleY = s
        }
        .zIndex(if (visible) 1f else 0f)
        .then(if (visible) Modifier else Modifier.clearAndSetSemantics { })
}

/** 「跟随系统」时与系统深色状态一致，固定深色/浅色时以设置值为准。 */
@Composable
private fun isThemeDark(mode: String): Boolean = when (mode) {
    "dark" -> true
    "light" -> false
    else -> androidx.compose.foundation.isSystemInDarkTheme()
}
