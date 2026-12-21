package com.timegrain.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timegrain.data.Category
import com.timegrain.data.Session
import com.timegrain.data.TimeRepository
import com.timegrain.data.TimeUtils
import com.timegrain.ui.components.AmbientGlow
import com.timegrain.ui.components.BouncyClickable
import com.timegrain.ui.components.GlassCard
import com.timegrain.ui.components.RevealOnce
import com.timegrain.ui.components.SectionTitle
import com.timegrain.ui.theme.AppSerif
import com.timegrain.ui.theme.Ink
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecordsScreen() {
    val context = LocalContext.current
    val repo = remember { TimeRepository.get(context) }
    val scope = rememberCoroutineScope()

    var records by remember { mutableStateOf<List<Session>>(emptyList()) }
    var categories by remember { mutableStateOf<List<Category>>(emptyList()) }
    var weekTotal by remember { mutableLongStateOf(0L) }
    var monthTotal by remember { mutableLongStateOf(0L) }
    var confirmDelete by remember { mutableStateOf<Session?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(reloadKey) {
        categories = repo.categoriesForHistory()
        weekTotal = repo.weekTotal()
        monthTotal = repo.monthTotal()
        records = repo.recentSessions(TimeUtils.startOfYear(), 200)
    }

    val catMap = remember(categories) { categories.associateBy { it.id } }
    val fmt = remember { SimpleDateFormat("M月d日 HH:mm", Locale.getDefault()) }

    Box(Modifier.fillMaxSize()) {
        AmbientGlow()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 18.dp),
            contentPadding = PaddingValues(bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Column {
                    Spacer(Modifier.height(14.dp))
                    RevealOnce { Text("记录", fontSize = 26.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppSerif, color = Ink.Text) }
                    Text("每一笔都是你的努力", fontSize = 12.sp, color = Ink.TextSub)
                    Spacer(Modifier.height(16.dp))
                }
            }

            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row {
                        Column(Modifier.weight(1f)) {
                            Text("本周", fontSize = 11.sp, color = Ink.TextSub)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                TimeUtils.formatDuration(weekTotal),
                                fontSize = 16.sp,
                                color = Ink.Text,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text("本月", fontSize = 11.sp, color = Ink.TextSub)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                TimeUtils.formatDuration(monthTotal),
                                fontSize = 16.sp,
                                color = Ink.Text,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (records.isEmpty()) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(
                            "还没有记录。开始一次计时，这里就会出现。",
                            fontSize = 13.sp,
                            color = Ink.TextSub
                        )
                    }
                }
            } else {
                items(records, key = { it.id }) { s ->
                    val cat = catMap[s.categoryId]
                    val color = parseColor(cat?.colorHex ?: "#89B4FA")
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // 色条代替圆点，更像时间记录
                            Box(
                                Modifier
                                    .width(4.dp)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(color)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    cat?.name ?: "未知分类",
                                    fontSize = 14.sp,
                                    color = Ink.Text,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    buildString {
                                        append(fmt.format(Date(s.startMillis)))
                                        if (s.pauseMillis > 0) {
                                            append(" · 含暂停 ")
                                            append(TimeUtils.formatDuration(s.pauseMillis))
                                        }
                                        if (s.task.isNotBlank()) {
                                            append(" · ")
                                            append(s.task)
                                        }
                                    },
                                    fontSize = 10.sp,
                                    color = Ink.TextDim
                                )
                            }
                            Text(
                                TimeUtils.formatDuration(s.durationMillis),
                                fontSize = 13.sp,
                                color = Ink.TextSub
                            )
                            Spacer(Modifier.width(10.dp))
                            BouncyClickable(onClick = { confirmDelete = s }) {
                                Text("删除", fontSize = 11.sp, color = Ink.TextDim)
                            }
                        }
                    }
                }
            }
        }

        confirmDelete?.let { s ->
            DeleteConfirm(
                onCancel = { confirmDelete = null },
                onConfirm = {
                    confirmDelete = null
                    scope.launch {
                        repo.deleteSession(s.id)
                        reloadKey++
                    }
                }
            )
        }
    }
}

@Composable
private fun DeleteConfirm(onCancel: () -> Unit, onConfirm: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x88000000))
            // 拦住点击，别让下面的列表还能滚/还能点
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(Modifier.fillMaxWidth()) {
            SectionTitle("删除这条记录？")
            Spacer(Modifier.height(8.dp))
            Text("删掉不会影响其他数据。", fontSize = 12.sp, color = Ink.TextSub)
            Spacer(Modifier.height(16.dp))
            Row {
                BouncyClickable(onClick = onCancel, modifier = Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Ink.CardHi)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("取消", color = Ink.Text, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.width(10.dp))
                BouncyClickable(onClick = onConfirm, modifier = Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Ink.Red)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("删除", color = Color(0xFF1E1E2E), fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
