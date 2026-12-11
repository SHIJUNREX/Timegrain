package com.timegrain.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.timegrain.data.Category
import com.timegrain.data.Prefs
import com.timegrain.data.TimeRepository
import com.timegrain.data.TimeUtils
import com.timegrain.data.TimerMode
import com.timegrain.data.TimerSnapshot
import com.timegrain.data.TimerState
import com.timegrain.service.TimerService
import com.timegrain.ui.components.AmbientGlow
import com.timegrain.ui.components.BouncyClickable
import com.timegrain.ui.components.GlassCard
import com.timegrain.ui.theme.Ink
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val repo = remember { TimeRepository.get(context) }
    val scope = rememberCoroutineScope()

    var categories by remember { mutableStateOf<List<Category>>(emptyList()) }
    var running by remember { mutableStateOf<TimerSnapshot?>(null) }
    var todayTotal by remember { mutableLongStateOf(0L) }
    var streak by remember { mutableIntStateOf(0) }
    var goalMinutes by remember { mutableIntStateOf(Prefs.dailyGoal(context)) }
    var reward by remember { mutableStateOf<Long?>(null) }
    var weekly by remember { mutableStateOf<com.timegrain.data.WeeklyReport?>(null) }
    val timerScale by animateFloatAsState(
        targetValue = if (reward != null) 1.045f else 1f,
        animationSpec = spring(dampingRatio = 0.32f, stiffness = Spring.StiffnessMediumLow),
        label = "timerScale"
    )
    val totalScale by animateFloatAsState(
        targetValue = if (reward != null) 1.018f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
        label = "totalScale"
    )
    var selectedCat by remember { mutableLongStateOf(0L) }
    var mode by remember { mutableIntStateOf(TimerMode.NORMAL) }

    LaunchedEffect(Unit) {
        repo.ensureDefaults()
        categories = repo.categories()
        if (selectedCat == 0L) selectedCat = categories.firstOrNull()?.id ?: 0L
        running = TimerState.snapshot(context)
        todayTotal = repo.todayTotal()
        streak = repo.streak()
        goalMinutes = Prefs.dailyGoal(context)

        // 周日且本周没弹过 → 弹周报
        runCatching {
            val cal = java.util.Calendar.getInstance()
            if (cal.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.SUNDAY) {
                val key = "${cal.get(java.util.Calendar.YEAR)}-W${cal.get(java.util.Calendar.WEEK_OF_YEAR)}"
                if (Prefs.lastWeeklyReport(context) != key) {
                    weekly = repo.weeklyReport()
                    Prefs.setLastWeeklyReport(context, key)
                }
            }
        }
    }

    val runningCat = categories.find { it.id == running?.categoryId }

    fun startTimer() {
        if (selectedCat <= 0L) return
        TimerState.start(
            context,
            selectedCat,
            mode,
            Prefs.pomoMinutes(context),
            Prefs.breakMinutes(context)
        )
        running = TimerState.snapshot(context)
        TimerService.start(context)
    }

    fun pauseTimer() {
        TimerState.pause(context)
        running = TimerState.snapshot(context)
        TimerService.start(context)
    }

    fun resumeTimer() {
        TimerState.resume(context)
        running = TimerState.snapshot(context)
        TimerService.start(context)
    }

    fun stopTimer() {
        val snap = running ?: return
        val now = System.currentTimeMillis()
        val effective = if (snap.paused) {
            (snap.pausedAt - snap.startMillis - snap.pauseAccum).coerceAtLeast(0L)
        } else {
            (now - snap.startMillis - snap.pauseAccum).coerceAtLeast(0L)
        }
        val pauseTotal = snap.pauseAccum +
            if (snap.paused) (now - snap.pausedAt).coerceAtLeast(0L) else 0L
        running = null
        TimerState.stop(context)
        TimerService.stop(context)
        reward = effective
        scope.launch {
            repo.addSession(
                snap.categoryId,
                snap.startMillis,
                snap.startMillis + effective,
                snap.mode,
                "",
                pauseTotal
            )
            todayTotal = repo.todayTotal()
            streak = repo.streak()
            kotlinx.coroutines.delay(900)
            reward = null
        }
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
            Text(
                "TimeGrain",
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = Ink.Text
            )
            Text(
                "把时间变成看得见的积累",
                fontSize = 12.sp,
                color = Ink.TextSub
            )
            Spacer(Modifier.height(18.dp))

            GlassCard(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = totalScale
                        scaleY = totalScale
                    }
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("今天累计", fontSize = 12.sp, color = Ink.TextSub)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                TimeUtils.formatDuration(todayTotal),
                                fontSize = 26.sp,
                                color = Ink.Text,
                                fontWeight = FontWeight.Light
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (todayTotal > 0) "今天已记录" else "今天还没开始",
                                fontSize = 12.sp,
                                color = if (todayTotal > 0) Ink.Green else Ink.TextDim
                            )
                            if (streak > 0) {
                                Spacer(Modifier.height(4.dp))
                                // 连续天数作为次要信息，不制造焦虑
                                Text("连续 $streak 天", fontSize = 10.sp, color = Ink.TextDim)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    val goalMillis = goalMinutes * 60_000L
                    val progress = if (goalMillis > 0) (todayTotal.toFloat() / goalMillis).coerceIn(0f, 1f) else 0f
                    val progressAnim by animateFloatAsState(
                        targetValue = progress,
                        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow),
                        label = "goalProgress"
                    )
                    val reached = todayTotal >= goalMillis
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (reached) "今日目标已达成" else "目标 ${goalMinutes / 60} 小时 · 还差 ${TimeUtils.formatDuration(goalMillis - todayTotal)}",
                            color = if (reached) Ink.Green else Ink.TextDim,
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f)
                        )
                        if (reached) Text("🎉", fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Ink.CardHi)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(progressAnim)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (reached) Ink.Green else Ink.Cyan)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Box(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = timerScale
                        scaleY = timerScale
                    }
                    .then(
                        if (running != null) {
                            Modifier.border(
                                width = 1.dp,
                                color = Ink.Cyan.copy(alpha = 0.38f),
                                shape = RoundedCornerShape(32.dp)
                            )
                        } else {
                            Modifier
                        }
                    )
            ) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.height(8.dp))
                        if (running != null && running!!.paused) {
                            // 暂停时冻结在暂停那一刻的时长
                            val frozen = (running!!.pausedAt - running!!.startMillis - running!!.pauseAccum).coerceAtLeast(0L)
                            Text(
                                text = TimeUtils.formatClock(frozen),
                                fontSize = 56.sp,
                                color = Ink.TextDim,
                                fontWeight = FontWeight.Light,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        } else if (running != null) {
                            // 计时中的卡片突出显示
                            ElapsedClock(running!!.startMillis, Ink.Cyan)
                        } else if (reward != null) {
                            Text(
                                text = TimeUtils.formatClock(reward!!),
                                fontSize = 56.sp,
                                color = Ink.Cyan,
                                fontWeight = FontWeight.Light,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        } else {
                            Text(
                                text = "00:00",
                                fontSize = 56.sp,
                                color = Ink.TextDim,
                                fontWeight = FontWeight.Light,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = when {
                                running != null && running!!.paused -> "已暂停"
                                running != null && running!!.mode == TimerMode.POMODORO ->
                                    "${runningCat?.name ?: ""} · 番茄 ${running!!.pomoMinutes} 分"
                                running != null -> runningCat?.name ?: ""
                                reward != null -> "收工，记下来了"
                                else -> "准备好了就点开始"
                            },
                            fontSize = 13.sp,
                            color = Ink.TextSub
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("分类", fontSize = 12.sp, color = Ink.TextSub)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { cat ->
                    val selected = if (running != null) running!!.categoryId == cat.id else selectedCat == cat.id
                    val catColor = parseColor(cat.colorHex)
                    val chipScale by animateFloatAsState(
                        targetValue = if (selected) 1.06f else 1f,
                        animationSpec = spring(dampingRatio = 0.38f, stiffness = Spring.StiffnessMedium),
                        label = "chipScale"
                    )
                    BouncyClickable(onClick = { if (running == null) selectedCat = cat.id }) {
                        Box(
                            Modifier
                                .graphicsLayer {
                                    scaleX = chipScale
                                    scaleY = chipScale
                                }
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (selected) catColor else Ink.CardHi)
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                cat.name,
                                color = if (selected) Color(0xFF1E1E2E) else Ink.Text,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("模式", fontSize = 12.sp, color = Ink.TextSub)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeChip("正计时", mode == TimerMode.NORMAL) {
                    if (running == null) mode = TimerMode.NORMAL
                }
                ModeChip("番茄钟", mode == TimerMode.POMODORO) {
                    if (running == null) mode = TimerMode.POMODORO
                }
            }

            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (running != null) {
                    BouncyClickable(
                        onClick = { if (running!!.paused) resumeTimer() else pauseTimer() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(26.dp))
                                .background(Ink.CardHi)
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (running!!.paused) "继续" else "暂停",
                                color = Ink.Text,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                BouncyClickable(
                    onClick = { if (running != null) stopTimer() else startTimer() },
                    modifier = Modifier.weight(if (running != null) 1.4f else 1f)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(if (running != null) Ink.Red else Ink.Cyan)
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (running != null) "结束" else "开始计时",
                            color = Color(0xFF1E1E2E),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }

    }
}



@Composable
private fun ModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    BouncyClickable(onClick = onClick) {
        Box(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(if (selected) Ink.CardHi else Ink.CardHi.copy(alpha = 0.35f))
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                label,
                color = if (selected) Ink.Text else Ink.TextSub,
                fontSize = 13.sp
            )
        }
    }
}

private val colorCache = HashMap<String, Color>()

fun parseColor(hex: String): Color = colorCache.getOrPut(hex) {
    try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (t: Throwable) {
        Color(0xFF89B4FA)
    }
}

/** 只有这个组件每秒重组，避免整个首页重建 */
@Composable
private fun ElapsedClock(startMillis: Long, color: Color) {
    var now by remember(startMillis) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startMillis) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }
    Text(
        text = TimeUtils.formatClock((now - startMillis).coerceAtLeast(0L)),
        fontSize = 56.sp,
        color = color,
        fontWeight = FontWeight.Light,
        style = TextStyle(fontFeatureSettings = "tnum")
    )
}


/** 周报弹卡 */
@Composable
private fun WeeklyDialog(report: com.timegrain.data.WeeklyReport, onDismiss: () -> Unit) {
    val diff = report.thisWeekMillis - report.lastWeekMillis
    Dialog(onDismissRequest = onDismiss) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("本周小结", fontSize = 16.sp, color = Ink.Text, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text("这一周，你的努力", fontSize = 11.sp, color = Ink.TextDim)
            Spacer(Modifier.height(14.dp))
            Text(
                TimeUtils.formatDuration(report.thisWeekMillis),
                fontSize = 30.sp,
                color = Ink.Cyan,
                fontWeight = FontWeight.Light
            )
            Spacer(Modifier.height(4.dp))
            Text(
                when {
                    report.lastWeekMillis <= 0L -> "上周没有记录，这是新的开始"
                    diff > 0 -> "比上周多 ${TimeUtils.formatDuration(diff)}"
                    diff < 0 -> "比上周少 ${TimeUtils.formatDuration(-diff)}"
                    else -> "和上周持平"
                },
                fontSize = 12.sp,
                color = if (diff > 0) Ink.Green else Ink.TextSub
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("最投入的日子", fontSize = 11.sp, color = Ink.TextDim)
                    Spacer(Modifier.height(3.dp))
                    Text(report.bestDayLabel, fontSize = 14.sp, color = Ink.Text)
                }
                Column(Modifier.weight(1f)) {
                    Text("活跃天数", fontSize = 11.sp, color = Ink.TextDim)
                    Spacer(Modifier.height(3.dp))
                    Text("${report.activeDays} 天", fontSize = 14.sp, color = Ink.Text)
                }
                Column(Modifier.weight(1f)) {
                    Text("主攻", fontSize = 11.sp, color = Ink.TextDim)
                    Spacer(Modifier.height(3.dp))
                    Text(report.topCategoryName, fontSize = 14.sp, color = Ink.Text)
                }
            }
            Spacer(Modifier.height(16.dp))
            BouncyClickable(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Ink.Cyan)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("知道了", color = Color(0xFF1E1E2E), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
