package com.timegrain.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.timegrain.data.Prefs
import com.timegrain.data.SleepRecord
import com.timegrain.data.TimeRepository
import com.timegrain.data.TimeUtils
import com.timegrain.ui.components.AmbientGlow
import com.timegrain.ui.components.BouncyClickable
import com.timegrain.ui.components.GlassCard
import com.timegrain.ui.components.NumberWheel
import com.timegrain.ui.components.RevealOnce
import com.timegrain.ui.components.SectionTitle
import com.timegrain.ui.theme.AppSerif
import com.timegrain.ui.theme.Ink
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

/** 睡眠页：独立一块，和学习记录完全分开 */
@Composable
fun SleepScreen(
    refreshKey: Int,
    onWakeRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repo = remember { TimeRepository.get(context) }
    val scope = rememberCoroutineScope()
    var sleepStart by remember { mutableLongStateOf(0L) }
    var records by remember { mutableStateOf<List<SleepRecord>>(emptyList()) }
    var pendingDelete by remember { mutableStateOf<SleepRecord?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshKey, reload) {
        sleepStart = Prefs.sleepStartedAt(context)
        records = repo.recentSleeps(30)
    }

    fun goToSleep() {
        val now = System.currentTimeMillis()
        Prefs.setSleepStartedAt(context, now)
        sleepStart = now
    }

    fun deleteRecord(r: SleepRecord) {
        scope.launch {
            runCatching { repo.deleteSleep(r.id) }
            reload++
        }
    }

    Box(modifier.fillMaxSize()) {
        AmbientGlow()
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Spacer(Modifier.height(14.dp))
            RevealOnce { Text("睡眠", fontSize = 26.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppSerif, color = Ink.Text) }
            Text("记下来，才好调作息", fontSize = 12.sp, color = Ink.TextSub)
            Spacer(Modifier.height(18.dp))

            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Ink.Sleep.copy(alpha = 0.18f))
                            .padding(10.dp)
                    ) {
                        Text("🌙", fontSize = 22.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (sleepStart > 0L) "正在睡" else "还没开始记录",
                            fontSize = 11.sp,
                            color = Ink.TextSub
                        )
                        Spacer(Modifier.height(3.dp))
                        if (sleepStart > 0L) {
                            SleepElapsedText(sleepStart)
                        } else {
                            Text(
                                records.firstOrNull()?.let {
                                    "上次睡了 ${TimeUtils.formatDuration(it.durationMillis)}"
                                } ?: "点「我睡了」开始记录",
                                fontSize = 15.sp,
                                color = Ink.Text,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (sleepStart > 0L) {
                    BigButton("☀️ 我起了", morningBrush(), Color(0xFF2B1B0E), onWakeRequest)
                } else {
                    BigButton("🌙 我睡了", nightBrush(), Color.White, { goToSleep() })
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionTitle("最近记录", if (records.isEmpty()) null else "${records.size} 条")
                Spacer(Modifier.height(10.dp))
                if (records.isEmpty()) {
                    Text(
                        "还没有睡眠记录。晚上点「我睡了」，早上点「我起了」，时长会自动算好。",
                        fontSize = 11.sp,
                        color = Ink.TextSub
                    )
                } else {
                    records.forEachIndexed { i, r ->
                        if (i > 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(Ink.CardHi.copy(alpha = 0.6f))
                            )
                        }
                        SleepRow(r, onDelete = { pendingDelete = r })
                    }
                }
            }
            Spacer(Modifier.height(100.dp))
        }

        pendingDelete?.let { r ->
            DeleteSleepConfirm(
                onCancel = { pendingDelete = null },
                onConfirm = {
                    pendingDelete = null
                    deleteRecord(r)
                }
            )
        }
    }
}

@Composable
private fun SleepRow(r: SleepRecord, onDelete: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(TimeUtils.dayLabel(r.wakeMillis), fontSize = 11.sp, color = Ink.TextSub)
            Spacer(Modifier.weight(1f))
            Text(
                TimeUtils.formatDuration(r.durationMillis),
                fontSize = 14.sp,
                color = Ink.Text,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.width(10.dp))
            BouncyClickable(onClick = onDelete) {
                Text("删除", fontSize = 10.sp, color = Ink.TextDim)
            }
        }
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${TimeUtils.formatTimeOfDay(r.bedMillis)} → ${TimeUtils.formatTimeOfDay(r.wakeMillis)}",
                fontSize = 10.sp,
                color = Ink.TextDim
            )
            if (r.restMillis > 0L) {
                Spacer(Modifier.width(8.dp))
                Text(
                    "含躺床 ${r.restMillis / 60_000L} 分",
                    fontSize = 10.sp,
                    color = Ink.Sleep
                )
            }
        }
    }
}

/** 删除确认，和记录页一个路子 */
@Composable
private fun DeleteSleepConfirm(onCancel: () -> Unit, onConfirm: () -> Unit) {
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
            SectionTitle("删除这条睡眠记录？")
            Spacer(Modifier.height(8.dp))
            Text("删掉之后，统计里的睡眠数据也会跟着少这一条。", fontSize = 12.sp, color = Ink.TextSub)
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

/** 睡着时秒级计时，只有这块重组 */
@Composable
private fun SleepElapsedText(startMillis: Long) {
    var now by remember(startMillis) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startMillis) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }
    Text(
        "已睡 ${TimeUtils.formatDuration((now - startMillis).coerceAtLeast(0L))}",
        fontSize = 15.sp,
        color = Ink.Sleep,
        fontWeight = FontWeight.Medium
    )
}

/** 我睡了：冷色调，偏暗，像入夜 */
private fun nightBrush(): Brush = Brush.linearGradient(
    listOf(Color(0xFF3E4C7A), Color(0xFF5B6BA8))
)

/** 我起了：暖色调，偏亮，像日出 */
private fun morningBrush(): Brush = Brush.linearGradient(
    listOf(Color(0xFFFFC46B), Color(0xFFFF8A4C))
)

@Composable
private fun BigButton(label: String, brush: Brush, textColor: Color, onClick: () -> Unit) {
    BouncyClickable(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(brush)
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(label, color = textColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * 起床确认弹窗：让用户自己选几点醒的，再选躺了多久才睡着，
 * 把「躺在床上没睡着」那段扣掉，入睡时间更准。
 */
@Composable
fun WakeDialog(onDismiss: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { TimeRepository.get(context) }
    val scope = rememberCoroutineScope()
    val bedAt = remember { Prefs.sleepStartedAt(context) }
    val nowCal = remember { Calendar.getInstance() }

    var hour by remember { mutableIntStateOf(nowCal.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableIntStateOf(nowCal.get(Calendar.MINUTE)) }
    var rest by remember { mutableIntStateOf(0) }
    // 快捷选择会重置滚轮位置，用这个 key 让滚轮跟着跳
    var wheelKey by remember { mutableIntStateOf(0) }
    val restOptions = remember { listOf(0, 5, 10, 15, 20, 30, 45, 60) }

    val wakeAt = remember(hour, minute) {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val restMs = rest * 60_000L
    val realBed = (bedAt + restMs).coerceAtMost(wakeAt)
    val duration = (wakeAt - realBed).coerceIn(0L, 24L * 3600 * 1000)

    fun save() {
        if (bedAt <= 0L) {
            onDismiss()
            return
        }
        val savedBed = (bedAt + restMs).coerceAtMost(wakeAt)
        val savedDuration = (wakeAt - savedBed).coerceIn(0L, 24L * 3600 * 1000)
        Prefs.setSleepStartedAt(context, 0L)
        scope.launch {
            runCatching { repo.addSleep(savedBed, savedBed + savedDuration, restMs) }
            onSaved()
            onDismiss()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("记下这一觉", fontSize = 17.sp, color = Ink.Text, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "你 ${TimeUtils.formatTimeOfDay(bedAt)} 点的「我睡了」",
                fontSize = 11.sp,
                color = Ink.TextSub
            )
            Spacer(Modifier.height(14.dp))

            Text("几点醒的", fontSize = 12.sp, color = Ink.TextSub)
            Spacer(Modifier.height(6.dp))
            // 从最近的时间点开始：懒得滚就从现在往回挑
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 15, 30, 60).forEach { back ->
                    Box(Modifier.weight(1f)) {
                        ChoiceMini(
                            label = when {
                                back == 0 -> "现在"
                                back == 60 -> "1 小时前"
                                else -> "$back 分前"
                            },
                            selected = false
                        ) {
                            val c = Calendar.getInstance().apply { add(Calendar.MINUTE, -back) }
                            hour = c.get(Calendar.HOUR_OF_DAY)
                            minute = c.get(Calendar.MINUTE)
                            wheelKey++
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            key(wheelKey) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        NumberWheel(
                            values = (0..23).toList(),
                            initialIndex = hour,
                            suffix = "时"
                        ) { hour = it }
                    }
                    Box(Modifier.weight(1f)) {
                        NumberWheel(
                            values = (0..59).toList(),
                            initialIndex = minute,
                            suffix = "分"
                        ) { minute = it }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            Text("躺了多久才睡着", fontSize = 12.sp, color = Ink.TextSub)
            Spacer(Modifier.height(6.dp))
            // 一行放不下 8 个，拆成两行四个，等宽排开
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                restOptions.chunked(4).forEach { rowValues ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowValues.forEach { v ->
                            Box(Modifier.weight(1f)) {
                                ChoiceMini(
                                    label = if (v == 0) "倒头就睡" else "$v 分",
                                    selected = rest == v
                                ) { rest = v }
                            }
                        }
                        if (rowValues.size < 4) {
                            repeat(4 - rowValues.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))

            Text(
                "实际睡了 ${TimeUtils.formatDuration(duration)}",
                fontSize = 15.sp,
                color = Ink.Sleep,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(14.dp))

            Row(Modifier.fillMaxWidth()) {
                BouncyClickable(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Ink.CardHi)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("取消", color = Ink.TextSub, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.width(10.dp))
                BouncyClickable(onClick = { save() }, modifier = Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Ink.Sleep)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("记下来", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoiceMini(label: String, selected: Boolean, onClick: () -> Unit) {
    BouncyClickable(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (selected) Ink.Sleep else Ink.CardHi)
                .padding(horizontal = 6.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label,
                color = if (selected) Color.White else Ink.TextSub,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}
