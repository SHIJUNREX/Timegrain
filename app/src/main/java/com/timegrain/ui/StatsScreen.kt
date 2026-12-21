@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.timegrain.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.timegrain.data.CalendarInfo
import com.timegrain.data.Category
import com.timegrain.data.HourEnergy
import com.timegrain.data.Prefs
import com.timegrain.data.Session
import com.timegrain.data.SleepRecord
import com.timegrain.data.TimeRepository
import com.timegrain.data.TimeUtils
import com.timegrain.ui.components.AmbientGlow
import com.timegrain.ui.components.AnimatedNumberText
import com.timegrain.ui.components.GlassCard
import com.timegrain.ui.components.RevealOnce
import com.timegrain.ui.components.liquidGlass
import com.timegrain.ui.components.SectionTitle
import com.timegrain.ui.theme.AppSerif
import com.timegrain.ui.theme.Ink
import com.timegrain.ui.theme.LocalPalette
import java.util.Calendar

@Composable
fun StatsScreen() {
    val context = LocalContext.current
    val repo = remember { TimeRepository.get(context) }

    var today by remember { mutableLongStateOf(0L) }
    var week by remember { mutableLongStateOf(0L) }
    var month by remember { mutableLongStateOf(0L) }
    var yearTotal by remember { mutableLongStateOf(0L) }
    var heat by remember { mutableStateOf<Map<Int, Long>>(emptyMap()) }
    var monthHeat by remember { mutableStateOf<Map<Int, Long>>(emptyMap()) }
    var categories by remember { mutableStateOf<List<Category>>(emptyList()) }
    var byCat by remember { mutableStateOf<Map<Long, Long>>(emptyMap()) }
    var totalAll by remember { mutableLongStateOf(0L) }
    var annualGoalHours by remember { mutableIntStateOf(Prefs.annualGoal(context)) }
    var dailyGoalMin by remember { mutableIntStateOf(Prefs.dailyGoal(context)) }
    var todaySessions by remember { mutableStateOf<List<Session>>(emptyList()) }
    var sleepList by remember { mutableStateOf<List<SleepRecord>>(emptyList()) }
    var hourEnergy by remember { mutableStateOf<List<HourEnergy>>(emptyList()) }
    var showEnergySummary by remember { mutableStateOf(Prefs.energySummaryEnabled(context)) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var resumedOnce by remember { mutableStateOf(false) }
    val monthLabel = remember {
        val c = java.util.Calendar.getInstance()
        "${c.get(java.util.Calendar.YEAR)} 年 ${c.get(java.util.Calendar.MONTH) + 1} 月"
    }
    val calendarMarks = remember {
        val c = java.util.Calendar.getInstance()
        CalendarInfo.marks(
            c.get(java.util.Calendar.YEAR),
            c.get(java.util.Calendar.MONTH),
            c.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
        )
    }

    // 回前台自动刷新：停留在统计页时后台结算了计时，数据也能跟上
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (resumedOnce) reloadKey++ else resumedOnce = true
    }

    // 先出汇总卡片，图表数据稍后算
    LaunchedEffect(reloadKey) {
        today = repo.todayTotal()
        week = repo.weekTotal()
        month = repo.monthTotal()
        categories = repo.categoriesForHistory()
        todaySessions = repo.todaySessions()
        byCat = todaySessions.groupBy { it.categoryId }
            .mapValues { e -> e.value.sumOf { it.durationMillis } }
    }

    LaunchedEffect(reloadKey) {
        kotlinx.coroutines.delay(120)
        heat = repo.yearHeat()
        yearTotal = heat.values.sum()
        monthHeat = repo.monthHeat()
        totalAll = repo.totalAllTime()
        // 睡眠单独查，按起床日算归属，不混进学习统计
        sleepList = repo.sleepSince(TimeUtils.startOfDay(6))
        hourEnergy = repo.energyByHour()
        showEnergySummary = Prefs.energySummaryEnabled(context)
        annualGoalHours = Prefs.annualGoal(context)
        dailyGoalMin = Prefs.dailyGoal(context)
    }

    Box(Modifier.fillMaxSize()) {
        AmbientGlow()
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Spacer(Modifier.height(14.dp))
            RevealOnce { Text("统计", fontSize = 26.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppSerif, color = Ink.Text) }
            Text("你的努力，看得见", fontSize = 12.sp, color = Ink.TextSub)
            Spacer(Modifier.height(18.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatBox("今天", today, Modifier.weight(1f))
                StatBox("本周", week, Modifier.weight(1f))
                StatBox("本月", month, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 目标 = 剩余天数 × 每日目标，永远贴合实际
                    val cal = java.util.Calendar.getInstance()
                    val dayOfYear = cal.get(java.util.Calendar.DAY_OF_YEAR)
                    val daysInYear = cal.getActualMaximum(java.util.Calendar.DAY_OF_YEAR)
                    val remainingDays = (daysInYear - dayOfYear + 1).coerceAtLeast(1)

                    val effectiveGoalHours = (remainingDays.toLong() * dailyGoalMin / 60).coerceAtLeast(1L)
                    val goalMs = effectiveGoalHours * 3_600_000L
                    val progress = if (goalMs > 0) (yearTotal.toFloat() / goalMs).coerceIn(0f, 1f) else 0f
                    if (Prefs.annualGoalEnabled(context)) {
                        YearRing(progress)
                        Spacer(Modifier.width(14.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("今年累计", fontSize = 12.sp, color = Ink.TextSub)
                        Spacer(Modifier.height(4.dp))
                        if (Prefs.annualGoalEnabled(context)) {
                            Text(
                                "${TimeUtils.formatDuration(yearTotal)} / $effectiveGoalHours 小时",
                                fontSize = 15.sp,
                                color = Ink.Text,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "剩 $remainingDays 天 · 每天 ${dailyGoalMin / 60} 小时",
                                fontSize = 11.sp,
                                color = Ink.Cyan
                            )
                        } else {
                            Text(
                                TimeUtils.formatDuration(yearTotal),
                                fontSize = 22.sp,
                                color = Ink.Text,
                                fontWeight = FontWeight.Light
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "历史总计 ${TimeUtils.formatDuration(totalAll)}",
                                fontSize = 11.sp,
                                color = Ink.Cyan
                            )
                        }
                    }
                }
                val milestone = milestoneOf(totalAll)
                if (milestone.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(milestone, fontSize = 11.sp, color = Ink.TextDim)
                }
            }

            Spacer(Modifier.height(12.dp))
            // 月历卡片：Android 13+ 挂 AGSL 液态玻璃（其他版本自动回退）
            GlassCard(Modifier.fillMaxWidth().liquidGlass()) {
                // 挂历式标题：衬线大字 + 节气/月相小字
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        monthLabel,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = AppSerif,
                        color = Ink.Text,
                        modifier = Modifier.weight(1f)
                    )
                    Text("按天看", fontSize = 13.sp, color = Ink.TextSub)
                }
                if (calendarMarks.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    // FlowRow：大字体放不下时整项换行，不会把「满月 24日」拆开
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        calendarMarks.forEach { mark ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (mark.name == "新月" || mark.name == "满月") {
                                    val full = mark.name == "满月"
                                    Box(
                                        Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .then(
                                                if (full) Modifier.background(Ink.Cyan)
                                                else Modifier.border(1.dp, Ink.Cyan, CircleShape)
                                            )
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(
                                    "${mark.name} ${mark.day}日",
                                    fontSize = 12.sp,
                                    fontFamily = AppSerif,
                                    color = Ink.TextSub,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                MonthCalendar(monthHeat)
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionTitle("今天的时间轴", "0 点 → 24 点")
                Spacer(Modifier.height(12.dp))
                DayTimeline(todaySessions, categories)
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text("0", fontSize = 9.sp, color = Ink.TextDim)
                    Spacer(Modifier.weight(1f))
                    Text("6", fontSize = 9.sp, color = Ink.TextDim)
                    Spacer(Modifier.weight(1f))
                    Text("12", fontSize = 9.sp, color = Ink.TextDim)
                    Spacer(Modifier.weight(1f))
                    Text("18", fontSize = 9.sp, color = Ink.TextDim)
                    Spacer(Modifier.weight(1f))
                    Text("24", fontSize = 9.sp, color = Ink.TextDim)
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionTitle("今年热力图", "每天一格")
                Spacer(Modifier.height(12.dp))
                YearHeatmap(heat)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text("少", fontSize = 9.sp, color = Ink.TextDim)
                    Spacer(Modifier.width(4.dp))
                    listOf(0.2f, 0.4f, 0.6f, 0.85f, 1f).forEach { a ->
                        Box(
                            Modifier
                                .padding(horizontal = 1.dp)
                                .size(9.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Ink.Cyan.copy(alpha = a))
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("多", fontSize = 9.sp, color = Ink.TextDim)
                }
            }

            Spacer(Modifier.height(12.dp))
            EnergyCard(hourEnergy, showEnergySummary)
            Spacer(Modifier.height(12.dp))
            SleepSection(sleepList)

            if (byCat.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                GlassCard(Modifier.fillMaxWidth()) {
                    SectionTitle("今天的时间花在哪", "按分类")
                    Spacer(Modifier.height(12.dp))
                    val total = byCat.values.sum().coerceAtLeast(1L)
                    categories.forEach { cat ->
                        val v = byCat[cat.id] ?: 0L
                        if (v <= 0L) return@forEach
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(parseColor(cat.colorHex))
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(cat.name, fontSize = 13.sp, color = Ink.Text, modifier = Modifier.weight(1f))
                            Text(
                                TimeUtils.formatDuration(v),
                                fontSize = 13.sp,
                                color = Ink.TextSub
                            )
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Ink.CardHi)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth((v.toFloat() / total).coerceIn(0.02f, 1f))
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(parseColor(cat.colorHex))
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(100.dp))
        }
    }
}

@Composable
private fun StatBox(label: String, millis: Long, modifier: Modifier = Modifier) {
    GlassCard(modifier) {
        Column {
            Text(label, fontSize = 11.sp, color = Ink.TextSub)
            Spacer(Modifier.height(4.dp))
            AnimatedNumberText(
                text = TimeUtils.formatDuration(millis),
                fontSize = 15.sp,
                color = Ink.Text,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun YearHeatmap(heat: Map<Int, Long>) {
    val todayDoy = TimeUtils.todayOfYear()
    val maxV = (heat.values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    // Canvas 的绘制作用域里不能读主题，提前取出来
    val cyan = Ink.Cyan
    val firstWeekday = remember {
        val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_YEAR, 1) }
        (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
    }
    // 高度跟着格子走，别在卡片下面留一大块空白
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cell = maxWidth / 53f
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(cell * 7f)
        ) {
            val cols = 53
            val rows = 7
            val c = size.width / cols
            // 间距加大 + 圆角，和 GitHub 的紧密小方块区分开
            val gap = c * 0.30f
            val cell = c - gap
            for (row in 0 until rows) {
                for (col in 0 until cols) {
                    val doy = col * 7 + row - firstWeekday + 1
                    if (doy < 1 || doy > todayDoy) continue
                    val v = heat[doy] ?: 0L
                    val alpha = if (v <= 0L) 0.10f else (0.25f + 0.75f * (v.toFloat() / maxV))
                    drawRoundRect(
                        color = cyan.copy(alpha = alpha),
                        topLeft = Offset(col * c, row * c),
                        size = Size(cell, cell),
                        cornerRadius = CornerRadius(cell * 0.32f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DayTimeline(sessions: List<Session>, categories: List<Category>) {
    val bg = Ink.CardHi
    val fallback = Ink.Cyan
    val palette = remember(categories) { categories.associate { it.id to parseColor(it.colorHex) } }
    val dayStart = remember { TimeUtils.startOfDay() }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(26.dp)
    ) {
        val w = size.width
        val h = size.height
        // 背景圆角路径，后面的条全部裁剪在里面，绝不会露出
        val bgPath = Path().apply {
            addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(h / 2f)))
        }
        drawPath(bgPath, bg)
        clipPath(bgPath) {
            val pad = 1.5f
            sessions.forEach { s ->
                val startFrac = ((s.startMillis - dayStart).coerceIn(0L, 86_400_000L)).toFloat() / 86_400_000f
                val durFrac = (s.durationMillis.toFloat() / 86_400_000f).coerceAtLeast(0.001f)
                val x = (startFrac * w).coerceIn(0f, w)
                val bw = (durFrac * w).coerceAtLeast(4f).coerceAtMost(w - x)
                if (bw > 0f) {
                    drawRoundRect(
                        color = palette[s.categoryId] ?: fallback,
                        topLeft = Offset(x, pad),
                        size = Size(bw, h - pad * 2),
                        cornerRadius = CornerRadius(2f)
                    )
                }
            }
        }
    }
}

/** 把累计时长翻译成有意义的说法 */
fun milestoneOf(millis: Long): String {
    val hours = millis / 3_600_000L
    return when {
        hours >= 500 -> "500 小时 ≈ 入门两个领域"
        hours >= 100 -> "100 小时 ≈ 入门一个领域"
        hours >= 50 -> "50 小时 ≈ 一门课的基础"
        hours >= 10 -> "10 小时 ≈ 读完一本薄书"
        hours >= 1 -> "已经开始了，继续保持"
        else -> ""
    }
}


@Composable
private fun MonthCalendar(heat: Map<Int, Long>) {
    val firstWeekday = remember {
        val c = java.util.Calendar.getInstance()
        c.set(java.util.Calendar.DAY_OF_MONTH, 1)
        (c.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7
    }
    val cal = remember { java.util.Calendar.getInstance() }
    val daysInMonth = remember { cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH) }
    val today = remember { cal.get(java.util.Calendar.DAY_OF_MONTH) }
    val base = Ink.Cyan
    val isDarkTheme = LocalPalette.current.isDark
    // 小格子里的字号按 dp 固定（手动抵消系统字体缩放），格子高度则随内容自适应，窄屏/大字号都不会裁字
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
    val dayFontSize = (11f / fontScale).sp
    val dayLineHeight = (12f / fontScale).sp
    val timeFontSize = (9f / fontScale).sp
    val timeLineHeight = (10f / fontScale).sp

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach { w ->
                Text(
                    w,
                    color = Ink.TextDim,
                    fontSize = 10.sp,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        var day = 1
        for (week in 0 until 6) {
            if (day > daysInMonth) break
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (dow in 0 until 7) {
                    Box(Modifier.weight(1f).height(46.dp)) {
                        when {
                            week == 0 && dow < firstWeekday -> Unit
                            day > daysInMonth -> Unit
                            else -> {
                                val v = heat[day] ?: 0L
                                val recorded = v > 0L
                                val isToday = day == today
                                // 极简：今天整格主色实底；有记录（非今天）柔和青色；没记录不画底
                                val fillAlpha = when {
                                    isToday -> 1f
                                    recorded -> if (isDarkTheme) 0.52f else 0.26f
                                    else -> 0f
                                }
                                if (fillAlpha > 0f) {
                                    Box(
                                        Modifier
                                            .matchParentSize()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(base.copy(alpha = fillAlpha))
                                    )
                                }
                                // 日期数字放正中：今天/有记录加粗；没记录的日期统一一个柔和的灰，不再区分周末
                                val dayColor = when {
                                    isToday -> if (isDarkTheme) Color(0xFF11111B) else Color(0xFFF5F7FA)
                                    recorded -> Ink.Text
                                    else -> Ink.TextSub.copy(alpha = 0.72f)
                                }
                                Text(
                                    "$day",
                                    color = dayColor,
                                    fontSize = dayFontSize,
                                    lineHeight = dayLineHeight,
                                    fontWeight = if (recorded || isToday) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                                // 时长小字放在下半部的中间（距底约 1/4 格高）
                                if (recorded) {
                                    Text(
                                        if (v < 60_000L) "<1MIN" else "${v / 60_000L}MIN",
                                        color = if (isToday) dayColor.copy(alpha = 0.75f) else Ink.Text.copy(alpha = 0.62f),
                                        fontSize = timeFontSize,
                                        lineHeight = timeLineHeight,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 6.dp, start = 1.dp, end = 1.dp)
                                    )
                                }
                                day++
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}


/** 年度目标环 */
@Composable
private fun YearRing(progress: Float) {
    val track = Ink.CardHi
    val accent = Ink.Cyan
    Box(Modifier.size(66.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.10f
            val radius = (size.minDimension - stroke) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = track,
                radius = radius,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(stroke)
            )
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
                style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
        }
        Text(
            "${(progress * 100).toInt()}%",
            fontSize = 12.sp,
            color = accent,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** 状态与时段：按小时看平均状态，样本少就先不画图 */
@Composable
private fun EnergyCard(data: List<HourEnergy>, showSummary: Boolean) {
    val total = data.sumOf { it.count }
    GlassCard(Modifier.fillMaxWidth()) {
        SectionTitle("状态与时段", "按小时平均")
        Spacer(Modifier.height(12.dp))
        if (total < 10) {
            Text(
                "目前 $total 段有状态记录。计时结束后顺手标一下状态，记够 10 段就能看出你几点状态最好。",
                fontSize = 11.sp,
                color = Ink.TextSub
            )
        } else {
            val byHour = remember(data) { data.associateBy { it.hour } }
            val maxAvg = remember(data) { data.maxOf { it.avg }.coerceAtLeast(1.0) }
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(82.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                for (h in 0..23) {
                    val item = byHour[h]
                    val barH = if (item != null) {
                        (item.avg / maxAvg * 64.0).coerceAtLeast(4.0).toFloat()
                    } else 2f
                    Box(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 1.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(barH.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (item != null) Ink.Cyan.copy(alpha = 0.75f) else Ink.CardHi)
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth()) {
                listOf("0", "6", "12", "18", "24").forEach { label ->
                    Text(label, fontSize = 9.sp, color = Ink.TextDim, modifier = Modifier.weight(1f))
                }
            }
            if (showSummary) {
                bestHourRange(data)?.let { sentence ->
                    Spacer(Modifier.height(8.dp))
                    Text(sentence, fontSize = 11.sp, color = Ink.TextSub)
                }
            }
        }
    }
}

/** 找连续三小时里平均状态最高的一段 */
private fun bestHourRange(data: List<HourEnergy>): String? {
    val byHour = data.associateBy { it.hour }
    var bestStart = -1
    var bestAvg = 0.0
    for (start in 0..21) {
        val hours = (start..start + 2).filter { byHour.containsKey(it) }
        if (hours.size < 2) continue
        val avg = hours.sumOf { byHour[it]!!.avg } / hours.size
        if (avg > bestAvg) {
            bestAvg = avg
            bestStart = start
        }
    }
    if (bestStart < 0) return null
    return "你在 $bestStart–${bestStart + 2} 点之间状态最好。"
}

/** 睡眠区块：紫色单独一块，和学习时长分开看，方便调作息 */
@Composable
private fun SleepSection(records: List<SleepRecord>) {
    val sleepColor = Ink.Sleep
    val days = remember { (6 downTo 0).map { TimeUtils.startOfDay(it) } }
    val byDay = remember(records) { records.groupBy { TimeUtils.dateKey(it.wakeMillis) } }
    val values = days.map { start ->
        byDay[TimeUtils.dateKey(start)]?.sumOf { it.durationMillis } ?: 0L
    }
    val maxV = values.maxOrNull() ?: 0L

    GlassCard(Modifier.fillMaxWidth()) {
        SectionTitle("睡眠", "最近 7 天")
        Spacer(Modifier.height(12.dp))
        if (records.isEmpty()) {
            Text(
                "还没有睡眠记录。回首页点「我睡了」，早上点「我起了」就记上了。",
                fontSize = 11.sp,
                color = Ink.TextSub
            )
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(76.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEachIndexed { i, start ->
                    val v = values[i]
                    val h = if (maxV > 0L) {
                        (v.toFloat() / maxV * 56f).coerceAtLeast(if (v > 0L) 4f else 2f)
                    } else 2f
                    val dayNum = remember(start) {
                        java.util.Calendar.getInstance()
                            .apply { timeInMillis = start }
                            .get(java.util.Calendar.DAY_OF_MONTH)
                    }
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(h.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (v > 0L) sleepColor else Ink.CardHi)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("$dayNum", fontSize = 9.sp, color = Ink.TextDim)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth()) {
                SleepStat("平均入睡", avgClock(records, wake = false), Modifier.weight(1f))
                SleepStat("平均起床", avgClock(records, wake = true), Modifier.weight(1f))
                SleepStat("这 7 天", TimeUtils.formatDuration(values.sum()), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SleepStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, fontSize = 10.sp, color = Ink.TextDim)
        Spacer(Modifier.height(3.dp))
        Text(value, fontSize = 14.sp, color = Ink.Sleep, fontWeight = FontWeight.Medium)
    }
}

/** 平均入睡/起床时刻。入睡过了午夜时，把凌晨那几个小时算成前一晚 */
private fun avgClock(records: List<SleepRecord>, wake: Boolean): String {
    if (records.isEmpty()) return "—"
    val mins = records.map {
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = if (wake) it.wakeMillis else it.bedMillis
        cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
    }
    val adjusted = mins.map { m -> if (!wake && m < 12 * 60) m + 24 * 60 else m }
    val avg = (adjusted.average().toInt()) % (24 * 60)
    return "%02d:%02d".format(avg / 60, avg % 60)
}
