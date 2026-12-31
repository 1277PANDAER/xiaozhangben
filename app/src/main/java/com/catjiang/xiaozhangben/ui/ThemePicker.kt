package com.catjiang.xiaozhangben.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.catjiang.xiaozhangben.data.AppTheme

private val options = AppTheme.entries.chunked(2)

/** 预览使用实际主题，避免配色、标签、选中态和应用各维护一份。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePickerOverlay(
    theme: AppTheme,
    onPickStyle: (AppTheme) -> Unit,
    onMotionChange: (Boolean) -> Unit,
    onFeedback: () -> Unit,
    onDismiss: () -> Unit
) {
    val currentStyle = UiStyle.of(theme.style)
    var preview by remember { mutableStateOf(false) }
    if (preview) SceneGallery(currentStyle, onFeedback) { preview = false }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            val compact = maxWidth < with(LocalDensity.current) {
                21.sp.toDp() * 4 + 14.sp.toDp() * 6 + 68.dp
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("外观主题", fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (currentStyle.illustrated) {
                    if (compact) {
                        IconButton(onClick = { preview = true }) { Icon(Icons.Filled.PlayArrow, "场景预览") }
                    } else {
                        TextButton(onClick = { preview = true }) { Text("场景预览") }
                    }
                }
                TextButton(onClick = onDismiss) { Text("完成") }
            }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp, 8.dp, 16.dp, 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                options.forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { opt ->
                            ThemeTile(opt, opt == theme, Modifier.weight(1f)) {
                                onPickStyle(opt)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().toggleable(LocalArtMotion.current, role = Role.Switch,
                onValueChange = onMotionChange).padding(horizontal = 4.dp).heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("插画动效", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("翻页、选分类或保存成功时播放", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = LocalArtMotion.current, onCheckedChange = null)
            }
        }
    }
}

/** 统一预览高度，角标叠在内容上，选中时不占用标题或预览的空间。 */
@Composable
private fun ThemeTile(option: AppTheme, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    XzbTheme(option.mode, "blue", option.style) {
        val style = LocalSkin.current.style
        val label = when (option) {
            AppTheme.LIGHT -> "浅色"
            AppTheme.DARK -> "深色"
            else -> style.label
        }
        val colors = MaterialTheme.colorScheme
        val shape = RoundedCornerShape(20.dp)
        Box(modifier.clip(shape).background(colors.background)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outline, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().height(84.dp), contentAlignment = Alignment.Center) {
                    ThemeWatermark(Modifier.matchParentSize(), style)
                    when {
                        style.illustrated -> LedgerArt(style, Modifier.fillMaxSize(), Scene.PROFILE, animate = selected)
                        style == UiStyle.RECEIPT -> ReceiptThumbnail()
                        else -> LedgerThumbnail()
                    }
                }
                Box(Modifier.height(with(LocalDensity.current) { 24.sp.toDp() }), contentAlignment = Alignment.Center) {
                    Text(label, color = colors.onBackground, fontSize = 14.sp, lineHeight = 20.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (selected) {
                Icon(Icons.Filled.Check, null, tint = colors.onPrimary,
                    modifier = Modifier.align(Alignment.TopEnd).padding(9.dp).size(19.dp)
                        .background(colors.primary, CircleShape).padding(3.dp))
            }
        }
    }
}

/** 深浅预览共用一张微缩账单，直接使用各自的页面、卡片和文字色。 */
@Composable
private fun LedgerThumbnail() {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.padding(horizontal = 12.dp).widthIn(max = 116.dp).fillMaxWidth().height(70.dp)
        .background(colors.surface, shape).border(1.dp, colors.outline, shape).padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween) {
        Box(Modifier.fillMaxWidth(.46f).height(7.dp).background(colors.onSurface, CircleShape))
        repeat(2) { i ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(12.dp).background(LocalSkin.current.chart[i], CircleShape))
                Box(Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth(if (i == 0) .60f else .42f).height(4.dp)
                        .background(colors.onSurfaceVariant.copy(alpha = .48f), CircleShape))
                }
                Box(Modifier.width(16.dp).height(4.dp).background(colors.onSurfaceVariant, CircleShape))
            }
        }
    }
}
