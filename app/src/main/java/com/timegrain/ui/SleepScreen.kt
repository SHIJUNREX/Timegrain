package com.timegrain.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.timegrain.data.AchievementTracker
import com.timegrain.data.Prefs
import com.timegrain.data.SleepAnalysis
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

private val QUALITY_EMOJIS = listOf("", "😣", "😕", "😐", "🙂", "😄")
private val QUALITY_LABELS = listOf("", "很差", "一般", "还行", "挺好", "超棒")

private fun qualityText(q: Int): String =
    if (q in 1..5) "${QUALITY_EMOJIS[q]} ${QUALITY_LABELS[q]}" else ""

/** 睡眠目标显示成「7.5 小时」这种短格式 */
internal fun sleepGoalLabel(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return if (m == 0) "$h 小时" else "%.1f 小时".format(minutes / 60.0)
}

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
    var analysisRecords by remember { mutableStateOf<List<SleepRecord>>(emptyList()) }
    var pendingDelete by remember { mutableStateOf<SleepRecord?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var rangeDays by remember { mutableIntStateOf(7) }
    var goalMinutes by remember { mutableIntStateOf(Prefs.sleepGoalMinutes(context)) }
    var editing by remember { mutableStateOf<SleepRecord?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var showGoal by remember { mutableStateOf(false) }
    // 睡眠目标的首次引导：没看过时在分析卡里显示一条提示，点开目标弹窗后就不再出现
    var showGoalTip by remember { mutableStateOf(!Prefs.sleepGoalTipSeen(context)) }

    fun openGoal() {
        showGoal = true
        if (showGoalTip) {
            showGoalTip = false
            Prefs.setSleepGoalTipSeen(context, true)
        }
    }

    LaunchedEffect(refreshKey, reload) {
        sleepStart = Prefs.sleepStartedAt(context)
        records = repo.recentSleeps(30)
        // 分析用：近 30 天 + 上一个 30 天做对比，取最近 60 天就够
        analysisRecords = repo.sleepSince(TimeUtils.startOfDay(59))
        goalMinutes = Prefs.sleepGoalMinutes(context)
    }

    fun goToSleep() {
        val now = System.currentTimeMillis()
        Prefs.setSleepStartedAt(context, now)
        sleepStart = now
    }

    fun detectSleepAchievements() {
        scope.launch {
            val fresh = runCatching { AchievementTracker.detect(context) }.getOrDefault(emptyList())
            if (fresh.isNotEmpty()) AchievementTracker.pushPending(context, fresh)
        }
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
            Spacer(Modifier.height(14.dp))

            // 睡眠分析放最上面
            SleepAnalysisCard(
                records = analysisRecords,
                rangeDays = rangeDays,
                onRangeChange = { rangeDays = it },
                goalMinutes = goalMinutes,
                showGoalTip = showGoalTip,
                onGoalClick = { openGoal() },
                onGoalTipClick = { openGoal() }
            )

            Spacer(Modifier.height(12.dp))
            SleepRecordsCard(
                records = records,
                onDelete = { pendingDelete = it },
                onEdit = { editing = it },
                onAdd = { showAdd = true }
            )

            // 给下面固定的操作卡 + 底部导航留出空间，滚到底不被挡住
            Spacer(Modifier.height(260.dp))
        }

        // 底部渐隐遮罩：滚动内容在操作卡后面淡出，不会透出文字
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(280.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Ink.Bg.copy(alpha = 0.90f),
                            Ink.Bg.copy(alpha = 0.98f),
                            Ink.Bg
                        )
                    )
                )
        )

        // 我睡了 / 我起了：固定在屏幕下三分之一，随时点得到
        SleepActionCard(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 18.dp)
                .padding(bottom = 100.dp),
            sleepStart = sleepStart,
            lastDuration = records.firstOrNull()?.durationMillis ?: 0L,
            onSleep = { goToSleep() },
            onWake = onWakeRequest
        )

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

    if (showAdd) {
        SleepEditDialog(
            existing = null,
            onDismiss = { showAdd = false },
            onSaved = {
                reload++
                detectSleepAchievements()
            }
        )
    }
    editing?.let { r ->
        SleepEditDialog(
            existing = r,
            onDismiss = { editing = null },
            onSaved = {
                reload++
                detectSleepAchievements()
            }
        )
    }
    if (showGoal) {
        SleepGoalDialog(
            current = goalMinutes,
            onDismiss = { showGoal = false },
            onSaved = { v ->
                Prefs.setSleepGoalMinutes(context, v)
                goalMinutes = Prefs.sleepGoalMinutes(context)
                showGoal = false
            }
        )
    }
}

// ---------------- 固定的睡眠操作卡（下三分之一） ----------------

@Composable
private fun SleepActionCard(
    modifier: Modifier = Modifier,
    sleepStart: Long,
    lastDuration: Long,
    onSleep: () -> Unit,
    onWake: () -> Unit
) {
    GlassCard(modifier.fillMaxWidth()) {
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
                        if (lastDuration > 0L) "上次睡了 ${TimeUtils.formatDuration(lastDuration)}"
                        else "点「我睡了」开始记录",
                        fontSize = 15.sp,
                        color = Ink.Text,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (sleepStart > 0L) {
            BigButton("☀️ 我起了", morningBrush(), Color(0xFF2B1B0E), onWake)
        } else {
            BigButton("🌙 我睡了", nightBrush(), Color.White, onSleep)
        }
    }
}

// ---------------- 睡眠分析卡 ----------------

@Composable
private fun SleepAnalysisCard(
    records: List<SleepRecord>,
    rangeDays: Int,
    onRangeChange: (Int) -> Unit,
    goalMinutes: Int,
    showGoalTip: Boolean,
    onGoalClick: () -> Unit,
    onGoalTipClick: () -> Unit
) {
    // 先把 records 归并成每一晚（remember 住）；切范围/改目标时不用重新分组排序
    val allNights = remember(records) { SleepAnalysis.nights(records) }
    val result = remember(allNights, rangeDays, goalMinutes) {
        SleepAnalysis.analyzeNights(allNights, rangeDays, goalMinutes)
    }
    GlassCard(Modifier.fillMaxWidth()) {
        SectionTitle("睡眠分析")
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RangeChip("近 7 天", rangeDays == 7) { onRangeChange(7) }
            Spacer(Modifier.width(8.dp))
            RangeChip("近 30 天", rangeDays == 30) { onRangeChange(30) }
            Spacer(Modifier.weight(1f))
            // 目标值单独显示，改目标是旁边一个独立的小按钮
            Text(
                "目标 ${sleepGoalLabel(goalMinutes)}",
                fontSize = 12.sp,
                color = Ink.Sleep,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.width(8.dp))
            GoalChip(onGoalClick)
        }
        if (showGoalTip) {
            Spacer(Modifier.height(8.dp))
            // 首次引导：第一次用睡眠分析时提示一次，点开目标弹窗后就不再出现
            BouncyClickable(onClick = onGoalTipClick) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ink.Sleep.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "达标线现在是 ${sleepGoalLabel(goalMinutes)}，想改？点这里",
                        fontSize = 11.sp,
                        color = Ink.Sleep,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("去改 ›", fontSize = 11.sp, color = Ink.Sleep, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (result == null) {
            Spacer(Modifier.height(12.dp))
            Text(
                "最近 $rangeDays 天还没有睡眠记录。点下面「我睡了」开始记，或点「补记」补上以前的夜晚。",
                fontSize = 11.sp,
                color = Ink.TextSub
            )
            return@GlassCard
        }
        val st = result.stats
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("平均每晚", fontSize = 10.sp, color = Ink.TextDim)
                Spacer(Modifier.height(2.dp))
                Text(
                    TimeUtils.formatDuration(st.avgDurationMillis),
                    fontSize = 27.sp,
                    color = Ink.Text,
                    fontWeight = FontWeight.Light
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                // 达标 + 当前目标：整块可点，带 › 提示，点开同一个目标弹窗
                BouncyClickable(onClick = onGoalClick) {
                    Column(
                        Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "达标 ${st.goalNights}/${st.nights} 晚",
                                fontSize = 13.sp,
                                color = Ink.Sleep,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.width(3.dp))
                            Text("›", fontSize = 18.sp, color = Ink.Sleep.copy(alpha = 0.85f))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            SleepMetric("平均入睡", clockText(st.avgBedMinutes), Modifier.weight(1f))
            SleepMetric("平均起床", clockText(st.avgWakeMinutes), Modifier.weight(1f))
            SleepMetric(
                "躺多久睡着",
                if (st.avgRestMinutes > 0) "${st.avgRestMinutes} 分钟" else "倒头就睡",
                Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(12.dp))
        val regularity = when {
            st.nights < 3 -> "多记几晚就能看出规律"
            st.bedVolatilityMinutes <= 30 -> "很规律"
            st.bedVolatilityMinutes <= 60 -> "比较规律"
            else -> "波动较大"
        }
        Text(
            if (st.nights >= 3) "入睡时间波动 ${st.bedVolatilityMinutes} 分钟 · $regularity" else regularity,
            fontSize = 11.sp,
            color = Ink.TextSub
        )
        Spacer(Modifier.height(12.dp))
        if (rangeDays == 7) {
            SleepBandChart(result.nights)
        } else {
            SleepBarsChart(result.nights, goalMinutes)
        }
        if (st.prevNights > 0) {
            Spacer(Modifier.height(10.dp))
            val diff = st.avgDurationMillis - st.prevAvgDurationMillis
            Text(
                when {
                    diff > 0 -> "比前 $rangeDays 天平均多睡 ${TimeUtils.formatDuration(diff)}"
                    diff < 0 -> "比前 $rangeDays 天平均少睡 ${TimeUtils.formatDuration(-diff)}"
                    else -> "和前 $rangeDays 天平均差不多"
                },
                fontSize = 11.sp,
                color = Ink.TextSub
            )
        }
    }
}

@Composable
private fun RangeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    BouncyClickable(onClick = onClick) {
        Box(
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(if (selected) Ink.Sleep.copy(alpha = 0.88f) else Ink.CardHi)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                label,
                color = if (selected) Color.White else Ink.TextSub,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

/** 单独的小「调整」按钮：目标值在它左边显示，按钮只管动作 */
@Composable
private fun GoalChip(onClick: () -> Unit) {
    BouncyClickable(onClick = onClick) {
        Row(
            Modifier
                .height(30.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(Ink.Sleep.copy(alpha = 0.16f))
                .border(1.dp, Ink.Sleep.copy(alpha = 0.35f), RoundedCornerShape(15.dp))
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "调整",
                fontSize = 11.sp,
                color = Ink.Sleep,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SleepMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, fontSize = 10.sp, color = Ink.TextDim)
        Spacer(Modifier.height(2.dp))
        Text(value, fontSize = 14.sp, color = Ink.Sleep, fontWeight = FontWeight.Medium)
    }
}

private fun clockText(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

private fun dayShort(millis: Long): String {
    val cal = Calendar.getInstance()
    cal.timeInMillis = millis
    return "${cal.get(Calendar.MONTH) + 1}/${cal.get(Calendar.DAY_OF_MONTH)}"
}

/** 时段图的分钟数：18:00 之前算次日 */
private fun bandMinute(minuteOfDay: Int): Int =
    if (minuteOfDay < 18 * 60) minuteOfDay + 1440 else minuteOfDay

/** 7 天视图：每晚一条横条，横轴 21:00 → 次日 12:00，一眼看出作息漂没漂 */
@Composable
private fun SleepBandChart(nights: List<SleepAnalysis.Night>) {
    val axisStart = 21 * 60
    val axisSpan = 15 * 60
    Column {
        Text("睡眠时段（${nights.size} 晚）", fontSize = 10.sp, color = Ink.TextDim)
        Spacer(Modifier.height(6.dp))
        nights.sortedByDescending { it.dayStart }.forEach { n ->
            // 18:00 之前算次日：这样 20:xx 就早睡的日子不会因为「< 21:00」被错当成凌晨
            val bed = bandMinute(SleepAnalysis.minuteOfDay(n.bedMillis))
            val wake = bandMinute(SleepAnalysis.minuteOfDay(n.wakeMillis))
            val x0 = ((bed - axisStart).toFloat() / axisSpan).coerceIn(0f, 1f)
            val x1 = ((wake - axisStart).toFloat() / axisSpan).coerceIn(0f, 1f)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(dayShort(n.dayStart), fontSize = 9.sp, color = Ink.TextDim, modifier = Modifier.width(34.dp))
                BoxWithConstraints(
                    Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Ink.CardHi)
                ) {
                    val total = maxWidth
                    val wFrac = (x1 - x0).coerceAtLeast(0.06f).coerceAtMost(1f - x0)
                    if (wFrac > 0f) {
                        Box(
                            Modifier
                                .offset(x = total * x0)
                                .width(total * wFrac)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(5.dp))
                                .background(Ink.Sleep)
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                val h = n.durationMillis / 3_600_000L
                val m = (n.durationMillis % 3_600_000L) / 60_000L
                Text(
                    if (m == 0L) "${h}h" else "${h}h${m}",
                    fontSize = 9.sp,
                    color = Ink.TextDim,
                    modifier = Modifier.width(34.dp)
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(Modifier.fillMaxWidth().padding(start = 34.dp)) {
            Text("21:00", fontSize = 8.sp, color = Ink.TextDim)
            Spacer(Modifier.weight(1f))
            Text("次日 12:00", fontSize = 8.sp, color = Ink.TextDim)
        }
    }
}

/** 30 天视图：每天一根柱，满色 = 达标，浅色 = 没达标，灰条 = 当天没记录 */
@Composable
private fun SleepBarsChart(nights: List<SleepAnalysis.Night>, goalMinutes: Int) {
    val today = remember { SleepAnalysis.startOfDay(System.currentTimeMillis()) }
    val days = remember(today) {
        (29 downTo 0).map { offset ->
            val cal = Calendar.getInstance()
            cal.timeInMillis = today
            cal.add(Calendar.DAY_OF_YEAR, -offset)
            cal.timeInMillis
        }
    }
    val byDay = remember(nights) { nights.associateBy { it.dayStart } }
    val maxV = remember(nights) { nights.maxOfOrNull { it.durationMillis }?.coerceAtLeast(1L) ?: 1L }
    Column {
        Text("最近 30 晚", fontSize = 10.sp, color = Ink.TextDim)
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().height(62.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            days.forEach { d ->
                val n = byDay[d]
                val frac = if (n == null) 0.035f else (n.durationMillis.toFloat() / maxV).coerceIn(0.06f, 1f)
                val color = when {
                    n == null -> Ink.CardHi
                    n.durationMillis >= goalMinutes * 60_000L -> Ink.Sleep
                    else -> Ink.Sleep.copy(alpha = 0.45f)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(frac)
                        .clip(RoundedCornerShape(2.dp))
                        .background(color)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth()) {
            Text("30 天前", fontSize = 8.sp, color = Ink.TextDim)
            Spacer(Modifier.weight(1f))
            Text("今天", fontSize = 8.sp, color = Ink.TextDim)
        }
        Spacer(Modifier.height(2.dp))
        Text("满色 = 达标，浅色 = 没达标，灰条 = 没记录", fontSize = 9.sp, color = Ink.TextDim)
    }
}

// ---------------- 最近记录 / 补记 / 编辑 / 评价 ----------------

@Composable
private fun SleepRecordsCard(
    records: List<SleepRecord>,
    onDelete: (SleepRecord) -> Unit,
    onEdit: (SleepRecord) -> Unit,
    onAdd: () -> Unit
) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("最近记录", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ink.Text)
                if (records.isNotEmpty()) {
                    Text("${records.size} 条 · 点「编辑」改时间或补评价", fontSize = 10.sp, color = Ink.TextDim)
                }
            }
            BouncyClickable(onClick = onAdd) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ink.Sleep.copy(alpha = 0.80f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("＋ 补记", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (records.isEmpty()) {
            Text(
                "还没有睡眠记录。晚上点「我睡了」，早上点「我起了」，时长会自动算好；以前的夜晚也能用「补记」补上。",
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
                SleepRow(r, onDelete = { onDelete(r) }, onEdit = { onEdit(r) })
            }
        }
    }
}

@Composable
private fun SleepRow(r: SleepRecord, onDelete: () -> Unit, onEdit: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(TimeUtils.dayLabel(r.wakeMillis), fontSize = 11.sp, color = Ink.TextSub)
            if (r.quality in 1..5) {
                Spacer(Modifier.width(8.dp))
                Text(qualityText(r.quality), fontSize = 10.sp, color = Ink.Sleep)
            }
            Spacer(Modifier.weight(1f))
            Text(
                TimeUtils.formatDuration(r.durationMillis),
                fontSize = 14.sp,
                color = Ink.Text,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.width(10.dp))
            BouncyClickable(onClick = onEdit) {
                Text("编辑", fontSize = 10.sp, color = Ink.TextDim)
            }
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
fun WakeDialog(onDismiss: () -> Unit, onSaved: (Long) -> Unit) {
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
            val savedId = runCatching {
                repo.addSleep(savedBed, savedBed + savedDuration, restMs)
            }.getOrDefault(0L)
            if (savedId > 0L) {
                runCatching {
                    val fresh = AchievementTracker.detect(context)
                    if (fresh.isNotEmpty()) AchievementTracker.pushPending(context, fresh)
                }
            }
            onSaved(savedId)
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

/**
 * 起床后的睡眠质量自评（由「我起了」保存后按设置决定是否弹出）。
 * 也可以从睡眠记录里点「编辑」进来补评/改评。
 */
@Composable
fun SleepQualityDialog(sleepId: Long, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { TimeRepository.get(context) }
    val scope = rememberCoroutineScope()
    var selected by remember { mutableIntStateOf(0) }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("这觉睡得怎么样？", fontSize = 17.sp, color = Ink.Text, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text("随手记一下，之后还能在睡眠记录里改。", fontSize = 11.sp, color = Ink.TextSub)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (q in 1..5) {
                    BouncyClickable(onClick = { selected = q }, modifier = Modifier.weight(1f)) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected == q) Ink.Sleep else Ink.CardHi)
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(QUALITY_EMOJIS[q], fontSize = 20.sp)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                QUALITY_LABELS[q],
                                fontSize = 9.sp,
                                color = if (selected == q) Color.White else Ink.TextSub,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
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
                        Text("先不评", color = Ink.TextSub, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.width(10.dp))
                val save: () -> Unit = {
                    val q = selected
                    if (q <= 0) {
                        onDismiss()
                    } else {
                        scope.launch {
                            runCatching { repo.updateSleepQuality(sleepId, q) }
                            onSaved()
                        }
                    }
                }
                BouncyClickable(onClick = save, modifier = Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected > 0) Ink.Sleep else Ink.CardHi)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "记下",
                            color = if (selected > 0) Color.White else Ink.TextDim,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

/**
 * 手动补记/编辑睡眠：选起床日期、入睡和起床时间、躺多久才睡着、自评。
 * existing 为 null 时是补记新的一条。
 */
@Composable
fun SleepEditDialog(existing: SleepRecord?, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { TimeRepository.get(context) }
    val scope = rememberCoroutineScope()

    val today = remember { TimeUtils.startOfDay(0) }
    val initOffset = remember {
        val wakeDay = existing?.let { SleepAnalysis.startOfDay(it.wakeMillis) } ?: today
        ((today - wakeDay) / 86_400_000L).toInt().coerceIn(0, 365)
    }
    var dayOffset by remember { mutableIntStateOf(initOffset) }

    val wakeDayStart = remember(dayOffset) {
        val cal = Calendar.getInstance()
        cal.timeInMillis = today
        cal.add(Calendar.DAY_OF_YEAR, -dayOffset)
        cal.timeInMillis
    }

    val restOptions = remember { listOf(0, 5, 10, 15, 20, 30, 45, 60) }
    val initRest = remember {
        val m = ((existing?.restMillis ?: 0L) / 60_000L).toInt()
        if (m in restOptions) m else 0
    }
    // 弹窗里填的是「上床时间」；实际入睡 = 上床 + 躺床时长（存进 bedMillis）
    // 编辑旧记录时先把躺床时长扣回来，否则保存一次就多算一次躺床
    val initBed = remember {
        existing?.let {
            SleepAnalysis.minuteOfDay(if (initRest > 0) it.bedMillis - it.restMillis else it.bedMillis)
        } ?: (23 * 60)
    }
    var bedHour by remember { mutableIntStateOf(initBed / 60) }
    var bedMinute by remember { mutableIntStateOf(initBed % 60) }
    val initWake = remember {
        existing?.let { SleepAnalysis.minuteOfDay(it.wakeMillis) } ?: (7 * 60)
    }
    var wakeHour by remember { mutableIntStateOf(initWake / 60) }
    var wakeMinute by remember { mutableIntStateOf(initWake % 60) }
    var rest by remember { mutableIntStateOf(initRest) }
    var quality by remember { mutableIntStateOf(existing?.quality ?: 0) }
    var saving by remember { mutableStateOf(false) }

    val wakeAt = wakeDayStart + wakeHour * 3_600_000L + wakeMinute * 60_000L
    // 入睡时刻：在起床时刻之前的那一个（同一天晚上 or 前一天晚上，凌晨也自然落到当天凌晨）
    val bedBase = wakeDayStart + bedHour * 3_600_000L + bedMinute * 60_000L
    val bedAtRaw = if (bedBase < wakeAt) bedBase else bedBase - 86_400_000L
    val restMs = rest * 60_000L
    val realBed = bedAtRaw + restMs
    val valid = wakeAt > realBed
    val duration = (wakeAt - realBed).coerceAtLeast(0L)

    val dayText = when (dayOffset) {
        0 -> "${TimeUtils.dayLabel(wakeDayStart)} · 今天"
        1 -> "${TimeUtils.dayLabel(wakeDayStart)} · 昨天"
        else -> TimeUtils.dayLabel(wakeDayStart)
    }

    fun save() {
        if (!valid || saving) return
        saving = true
        scope.launch {
            runCatching {
                if (existing == null) {
                    repo.addSleep(realBed, wakeAt, restMs, quality)
                } else {
                    repo.updateSleep(existing.id, realBed, wakeAt, restMs, quality)
                }
            }
            saving = false
            onSaved()
            onDismiss()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text(
                if (existing == null) "补记睡眠" else "编辑睡眠",
                fontSize = 17.sp,
                color = Ink.Text,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // 日期
                Text("起床那天", fontSize = 11.sp, color = Ink.TextSub)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DayArrow("‹", enabled = dayOffset < 365) { dayOffset++ }
                    Text(
                        dayText,
                        fontSize = 13.sp,
                        color = Ink.Text,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    DayArrow("›", enabled = dayOffset > 0) { dayOffset-- }
                }
                Spacer(Modifier.height(10.dp))

                // 入睡时间
                Text("上床时间（前一晚）", fontSize = 11.sp, color = Ink.TextSub)
                Spacer(Modifier.height(2.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        NumberWheel((0..23).toList(), bedHour, "时") { bedHour = it }
                    }
                    Box(Modifier.weight(1f)) {
                        NumberWheel((0..59).toList(), bedMinute, "分") { bedMinute = it }
                    }
                }
                Spacer(Modifier.height(6.dp))

                // 起床时间
                Text("起床时间", fontSize = 11.sp, color = Ink.TextSub)
                Spacer(Modifier.height(2.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        NumberWheel((0..23).toList(), wakeHour, "时") { wakeHour = it }
                    }
                    Box(Modifier.weight(1f)) {
                        NumberWheel((0..59).toList(), wakeMinute, "分") { wakeMinute = it }
                    }
                }
                Spacer(Modifier.height(10.dp))

                // 躺了多久才睡着
                Text("躺了多久才睡着", fontSize = 11.sp, color = Ink.TextSub)
                Spacer(Modifier.height(4.dp))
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
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                // 自评
                Text("这觉睡得怎么样（可不评）", fontSize = 11.sp, color = Ink.TextSub)
                Spacer(Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf(0) + (1..5).toList()).chunked(3).forEach { rowValues ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowValues.forEach { q ->
                                Box(Modifier.weight(1f)) {
                                    ChoiceMini(
                                        label = if (q == 0) "不评" else "${QUALITY_EMOJIS[q]} ${QUALITY_LABELS[q]}",
                                        selected = quality == q
                                    ) { quality = q }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                if (valid) {
                    Text(
                        "实际睡了 ${TimeUtils.formatDuration(duration)}",
                        fontSize = 15.sp,
                        color = Ink.Sleep,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Text(
                        "时间不对：起床要晚于入睡（含躺床的时间）",
                        fontSize = 12.sp,
                        color = Ink.Red
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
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
                            .alpha(if (valid && !saving) 1f else 0.4f)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("保存", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayArrow(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    BouncyClickable(onClick = onClick) {
        Box(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Ink.CardHi)
                .alpha(if (enabled) 1f else 0.35f)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(symbol, color = Ink.Text, fontSize = 16.sp)
        }
    }
}

/** 睡眠目标选择：4–12 小时，半小时一档 */
@Composable
fun SleepGoalDialog(current: Int, onDismiss: () -> Unit, onSaved: (Int) -> Unit) {
    val options = remember { (8..24).map { it * 30 } }
    Dialog(onDismissRequest = onDismiss) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("每晚睡够多久算达标？", fontSize = 17.sp, color = Ink.Text, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text("只影响睡眠分析和周报里的达标统计。", fontSize = 11.sp, color = Ink.TextSub)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("当前目标", fontSize = 11.sp, color = Ink.TextSub)
                Spacer(Modifier.weight(1f))
                Text(
                    sleepGoalLabel(current),
                    fontSize = 13.sp,
                    color = Ink.Sleep,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.chunked(3).forEach { rowValues ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowValues.forEach { v ->
                            Box(Modifier.weight(1f)) {
                                ChoiceMini(
                                    label = sleepGoalLabel(v),
                                    selected = v == current
                                ) { onSaved(v) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("点一下即刻生效，达标晚数和柱状图颜色会跟着变", fontSize = 10.sp, color = Ink.TextDim)
            Spacer(Modifier.height(10.dp))
            BouncyClickable(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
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
