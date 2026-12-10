package com.catjiang.xiaozhangben.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.catjiang.xiaozhangben.data.AppViewModel
import com.catjiang.xiaozhangben.data.Category
import com.catjiang.xiaozhangben.data.Trip
import com.catjiang.xiaozhangben.data.Tx

/**
 * 旅程归纳列表：出去玩时把这段期间的支出归到一起。
 * 进行中的旅程会出现在「记一笔」的选择器里；结束后不再出现，但已归入的账单永久保留归属。
 */
@Composable
fun TripsScreen(vm: AppViewModel, cats: List<Category>, txs: List<Tx>, onBack: () -> Unit) {
    val trips by vm.trips.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf<Trip?>(null) }
    var ending by remember { mutableStateOf<Trip?>(null) }
    var deleting by remember { mutableStateOf<Trip?>(null) }

    // 每次重组按 tripId 现算，保证账单增删后立即同步
    fun statsOf(t: Trip): Pair<Long, Int> {
        val list = txs.filter { it.tripId == t.id }
        return list.sumOf { it.amount } to list.size
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "返回") }
            Text("旅程归纳", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 32.dp)
        ) {
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .clickable { nameInput = ""; adding = true }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("＋ 新建旅程", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(12.dp))
            }

            if (trips.isEmpty()) {
                item {
                    Text(
                        "还没有旅程。出去玩之前点上面「新建旅程」，这期间的支出就能归到一起，回来点「结束」即可。",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp
                    )
                }
            }

            items(trips, key = { it.id }) { t ->
                val (sum, count) = statsOf(t)
                val active = t.endAt == null
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        t.name, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (active) {
                                        Spacer(Modifier.width(6.dp))
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text("进行中", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    fmtDateCN(t.startAt) + " — " + (t.endAt?.let { fmtDateCN(it) } ?: "至今"),
                                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    money(sum), fontSize = 17.sp, fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(count.toString() + " 笔", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallChip("查看账单") { detail = t }
                            if (active) SmallChip("结束旅程") { ending = t }
                            SmallChip("删除", danger = true) { deleting = t }
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("新建旅程") },
            text = {
                Column {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(20) },
                        label = { Text("名字，如：成都三日游") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "建好后去记一笔，就能把支出归到这次旅程。",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { if (nameInput.isNotBlank()) { vm.addTrip(nameInput); adding = false } },
                    enabled = nameInput.isNotBlank()
                ) { Text("创建") }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("取消") } }
        )
    }

    detail?.let { t ->
        TripDetailDialog(vm, cats, txs.filter { it.tripId == t.id }, t, onDismiss = { detail = null })
    }

    ending?.let { t ->
        AlertDialog(
            onDismissRequest = { ending = null },
            title = { Text("结束这次旅程？") },
            text = { Text("结束后，「记一笔」里不再出现「${t.name}」。已归入的账单仍保留在这次旅程里。") },
            confirmButton = { TextButton(onClick = { vm.endTrip(t); ending = null }) { Text("结束") } },
            dismissButton = { TextButton(onClick = { ending = null }) { Text("取消") } }
        )
    }

    deleting?.let { t ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("删除这次旅程？") },
            text = { Text("只删除「${t.name}」这个归纳，里面的账单不会删，只是不再归属这次旅程。") },
            confirmButton = {
                TextButton(onClick = { vm.deleteTrip(t); deleting = null }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } }
        )
    }
}

/** 小胶囊按钮 */
@Composable
private fun SmallChip(text: String, danger: Boolean = false, onClick: () -> Unit) {
    val c = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(c.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(text, fontSize = 12.sp, color = c, fontWeight = FontWeight.SemiBold)
    }
}

/** 某次旅程的账单明细 */
@Composable
private fun TripDetailDialog(
    vm: AppViewModel,
    cats: List<Category>,
    list: List<Tx>,
    trip: Trip,
    onDismiss: () -> Unit
) {
    val catMap = remember(cats) { cats.associateBy { it.id } }
    val total = list.sumOf { it.amount }
    val sorted = list.sortedByDescending { it.at }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(trip.name, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(
                    list.size.toString() + " 笔 · 合计 " + money(total),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            if (sorted.isEmpty()) {
                Text("这次旅程还没有归入账单。记一笔时选它即可。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(Modifier.height(320.dp)) {
                    items(sorted, key = { it.id }) { t ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                (catMap[t.catId]?.icon ?: "") + " " + (t.note.ifBlank { catMap[t.catId]?.name ?: "未分类" }),
                                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "-" + moneyAligned(t.amount), fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}
