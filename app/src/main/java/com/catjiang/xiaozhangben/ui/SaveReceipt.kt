package com.catjiang.xiaozhangben.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.catjiang.xiaozhangben.data.ExpenseSave
import com.catjiang.xiaozhangben.data.SaveNotice
import kotlinx.coroutines.delay

/** 独立的模态窗口覆盖当前页与抽屉，卡片退出后继续拦截触摸直到玻璃完全淡出。 */
@Composable
internal fun SaveReceiptOverlay(
    notice: SaveNotice?, glass: Float, writing: Boolean, onFeedback: () -> Unit, onFinish: (SaveNotice) -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false,
            usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val view = LocalView.current
        DisposableEffect(view) {
            val window = (view.parent as? DialogWindowProvider)?.window
            window?.setDimAmount(0f)
            window?.setWindowAnimations(0)
            onDispose { }
        }
        val opacity = if (android.os.Build.VERSION.SDK_INT >= 31) .40f else .72f
        Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = opacity * glass))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }, contentAlignment = Alignment.Center) {
            if (notice != null) key(notice) {
                SaveReceipt(notice.saved, { if (notice.claimFeedback()) onFeedback() }) { onFinish(notice) }
            } else if (writing) {
                var showProgress by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    delay(500)
                    showProgress = true
                }
                if (showProgress) CircularProgressIndicator()
            }
        }
    }
}

/** 只接收已提交的金额。由外层玻璃遮罩拦截触摸，卡片淡出完成后再恢复页面。 */
@Composable
private fun SaveReceipt(saved: ExpenseSave.Saved, onFeedback: () -> Unit, onFinish: () -> Unit) {
    val style = LocalSkin.current.style
    val illustrated = style.illustrated
    val timeout = LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(
        1900L, containsIcons = true, containsText = true, containsControls = false
    ) ?: 1900L
    val visibility = remember { Animatable(1f) }
    // 外层按保存事件创建回执。只在新增成功的回执首次出现时触发一次。
    LaunchedEffect(Unit) {
        // 与对勾的首个动画帧对齐，冷启动或低帧率时不在窗口绘制前提前响铃。
        withFrameNanos { }
        onFeedback()
        delay(timeout)
        visibility.animateTo(0f, tween(160))
        onFinish()
    }
    val shape = RoundedCornerShape(26.dp)
    val ink = Color(0xFF182134)
    val tint = lerp(MaterialTheme.colorScheme.primary, ink, 0.23f)
    val glass = Brush.linearGradient(listOf(Color.White.copy(alpha = .96f), Color.White.copy(alpha = .78f)))
    Column(Modifier.widthIn(min = 158.dp, max = 260.dp)
        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
        .graphicsLayer {
            alpha = visibility.value
            scaleX = .94f + .06f * alpha
            scaleY = scaleX
        }
        .shadow(14.dp, shape, clip = false, ambientColor = tint, spotColor = ink.copy(alpha = .34f))
        .background(glass, shape).border(1.dp, Color.White.copy(alpha = .9f), shape)
        .padding(horizontal = 24.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val badge = if (illustrated) Modifier.size(136.dp, 108.dp) else Modifier.size(60.dp, 48.dp)
        LedgerArt(style, badge, Scene.SAVED)
        val title = when {
            saved.edited -> "修改成功"
            saved.count > 1 -> "成功记入 ${saved.count} 笔"
            else -> "记录成功"
        }
        Text(title, fontWeight = FontWeight.Bold,
            color = ink, fontSize = 18.sp, modifier = Modifier.padding(top = 4.dp))
        val total = if (saved.count > 1) "合计 " + moneyAligned(saved.amount) else moneyAligned(saved.amount)
        Text(total, fontWeight = FontWeight.SemiBold, color = tint,
            modifier = Modifier.padding(top = 3.dp))
    }
}

/** 使用真实的场景组件预览，不调保存接口，不需要创建测试账单。 */
@Composable
internal fun SceneGallery(style: UiStyle, onFeedback: () -> Unit, onDismiss: () -> Unit) {
    var selected by remember { mutableStateOf(Scene.SAVED) }
    var replay by remember { mutableIntStateOf(0) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(style.label + " · 场景预览", fontSize = 20.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                LedgerArt(style, Modifier.fillMaxWidth().height(140.dp), selected, trigger = replay)
                Text(if (LocalArtMotion.current) "点「记录成功」可预览音效和震动" else "插画动效已关闭，仍可试听和试震",
                    fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
                Scene.entries.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { item ->
                            FilterChip(selected = item == selected, onClick = {
                                selected = item
                                replay++
                                if (item == Scene.SAVED) onFeedback()
                            },
                                label = { Text(item.label, fontSize = 13.sp) }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = onDismiss) { Text("完成") } })
}
