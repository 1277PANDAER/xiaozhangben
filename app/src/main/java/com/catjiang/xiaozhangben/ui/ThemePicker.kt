package com.catjiang.xiaozhangben.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class Option(val style: UiStyle, val mode: String = "light", val label: String = style.label)
private val options = listOf(
    Option(UiStyle.PUPPY), Option(UiStyle.POCKET),
    Option(UiStyle.DEFAULT, label = "默认 · 浅色"), Option(UiStyle.DEFAULT, "dark", "默认 · 深色"),
    Option(UiStyle.FLAT), Option(UiStyle.FRESH), Option(UiStyle.RETRO),
    Option(UiStyle.DEFAULT, "system", "跟随系统")
)

/** 预览使用实际主题，避免配色、标签、选中态和应用各维护一份。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePickerOverlay(style: String, mode: String, onPickStyle: (String, String) -> Unit, onMotionChange: (Boolean) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("外观主题", fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text("完成") }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp, 8.dp, 16.dp, 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            options.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { opt ->
                        val current = style == opt.style.key && (opt.style != UiStyle.DEFAULT || opt.mode == mode)
                        XzbTheme(opt.mode, "blue", opt.style.key) {
                            val colors = MaterialTheme.colorScheme
                            val shape = LocalSkin.current.cardShape
                            Column(Modifier.weight(1f).clip(shape).background(colors.background)
                                .border(if (current) 2.dp else 1.dp, if (current) colors.primary else colors.outline, shape)
                                .selectable(current, role = Role.RadioButton) { onPickStyle(opt.style.key, opt.mode) }
                                .padding(12.dp)) {
                                if (opt.style == UiStyle.PUPPY || opt.style == UiStyle.POCKET) {
                                    LedgerArt(opt.style, Modifier.fillMaxWidth().height(84.dp), full = true, animate = current)
                                } else {
                                    Row(Modifier.height(36.dp), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        LocalSkin.current.chart.take(4).forEach { color ->
                                            Box(Modifier.size(17.dp).clip(CircleShape).background(color))
                                        }
                                    }
                                }
                                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(opt.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                                        color = colors.onBackground, modifier = Modifier.weight(1f))
                                    if (current) Icon(Icons.Filled.Check, "当前主题", tint = colors.primary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Row(Modifier.fillMaxWidth().toggleable(LocalArtMotion.current, role = Role.Switch,
                onValueChange = onMotionChange).padding(horizontal = 4.dp).heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("插画动效", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("切换页面或记账成功时播放", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = LocalArtMotion.current, onCheckedChange = null)
            }
        }
    }
}
