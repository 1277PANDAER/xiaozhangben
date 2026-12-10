package com.catjiang.xiaozhangben

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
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
import com.catjiang.xiaozhangben.data.Tx
import com.catjiang.xiaozhangben.ui.AddEditSheet
import com.catjiang.xiaozhangben.ui.CategoriesScreen
import com.catjiang.xiaozhangben.ui.HomeScreen
import com.catjiang.xiaozhangben.ui.PendingScreen
import com.catjiang.xiaozhangben.ui.SettingsScreen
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
            XzbTheme(settings.mode, "blue", settings.style) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppRoot(vm, startPending)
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
    var tab by rememberSaveable { mutableStateOf("home") }
    var showAdd by remember { mutableStateOf(false) }
    var editTx by remember { mutableStateOf<Tx?>(null) }
    var showCats by remember { mutableStateOf(false) }
    var showTrips by remember { mutableStateOf(false) }
    var catFilter by rememberSaveable { mutableStateOf("") }
    var showPending by rememberSaveable { mutableStateOf(startPending) }
    var fabCenter by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var settingsTaps by remember { mutableIntStateOf(0) }
    var themePicker by remember { mutableStateOf(false) }
    val blurRadius by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (themePicker) 16.dp else 0.dp,
        animationSpec = androidx.compose.animation.core.tween(220),
        label = "blur"
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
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
            .pointerInput(Unit) {
                // 在 Initial 阶段观察指针（抢在列表行之前），用 Handler 计时判长按；
                // 触发后把后续事件消费掉，避免抬手时又点到下面的控件
                val handler = android.os.Handler(android.os.Looper.getMainLooper())
                var fired = false
                var moved = false
                val trigger = Runnable { if (!moved) { fired = true; themePicker = true } }
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        fired = false
                        moved = false
                        handler.postDelayed(trigger, viewConfiguration.longPressTimeoutMillis)
                        while (true) {
                            val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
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
                // 自绘底部导航：背景与页面同色（不出现断层），选中态是围绕图标的圆形
                val currentSkin = com.catjiang.xiaozhangben.ui.LocalSkin.current
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        // 必须避开系统手势条：实测 1080×2400 机上不加这条时，
                        // 「主页/我的」文字（y 2351–2389）与 + 按钮下半截（y≥2350）全部点不动
                        .navigationBarsPadding()
                        .height(66.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    XzbNavItem(
                        selected = tab == "home",
                        label = "主页",
                        onClick = { tab = "home" }
                    ) { tint ->
                        val s by animateFloatAsState(
                            if (tab == "home") 1.12f else 1f,
                            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
                            label = "homeBounce"
                        )
                        Box(Modifier.graphicsLayer { scaleX = s; scaleY = s }) {
                            com.catjiang.xiaozhangben.ui.BadgedIcon(tab == "home") { t ->
                                Icon(Icons.Filled.Home, contentDescription = "主页", tint = tint)
                            }
                        }
                    }

                    Box(Modifier.width(88.dp), contentAlignment = Alignment.Center) {
                        // FabPlus 本身只负责画圆 + 上报中心点，点击必须由外层提供
                        Box(
                            Modifier
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .clickable { showAdd = true },
                            contentAlignment = Alignment.Center
                        ) {
                            FabPlus(onCenter = { fabCenter = it })
                        }
                    }

                    XzbNavItem(
                        selected = tab == "settings",
                        label = "我的",
                        onClick = { settingsTaps++; tab = "settings" }
                    ) { tint ->
                        com.catjiang.xiaozhangben.ui.BadgedIcon(tab == "settings") { _ ->
                            Icon(Icons.Filled.Person, contentDescription = "我的", tint = tint)
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when {
                showCats -> CategoriesScreen(vm, cats, onBack = { showCats = false })
                showTrips -> com.catjiang.xiaozhangben.ui.TripsScreen(vm, cats, txs, onBack = { showTrips = false })
                showPending && tab == "home" -> PendingScreen(vm, cats, onBack = { showPending = false })
                tab == "home" -> HomeScreen(
                    cats = cats,
                    txs = txs,
                    catFilter = catFilter,
                    pendingCount = pendings.size,
                    onFilterChange = { catFilter = it },
                    onEdit = { editTx = it },
                    onDelete = { vm.deleteTx(it) },
                    onOpenPending = { showPending = true }
                )
                else -> com.catjiang.xiaozhangben.ui.ProfileScreen(
                    vm = vm,
                    onOpenCats = { showCats = true },
                    onOpenTrips = { showTrips = true },
                    onOpenTheme = { themePicker = true }
                )
            }
        }
    }
    }

    if (themePicker) {
        com.catjiang.xiaozhangben.ui.ThemePickerOverlay(
            style = settings.style,
            mode = settings.mode,
            onPickStyle = { st, md -> vm.setStyle(st); vm.setMode(md) },
            onDismiss = { themePicker = false }
        )
    }
    }

    if (showAdd) {
        AddEditSheet(vm, cats, null, onDismiss = { showAdd = false }, fabOrigin = fabCenter, rootSize = rootSize)
    }
    editTx?.let { t ->
        // 编辑也走同一个居中水滴弹窗，和记一笔保持一致的外观
        AddEditSheet(vm, cats, t, onDismiss = { editTx = null }, fabOrigin = fabCenter, rootSize = rootSize)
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
