package com.timegrain.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.timegrain.data.AchievementDef
import com.timegrain.data.AchievementTracker
import com.timegrain.data.Category
import com.timegrain.data.Prefs
import com.timegrain.data.TimeRepository
import com.timegrain.data.TimeUtils
import com.timegrain.data.TimerMode
import com.timegrain.data.TimerSnapshot
import com.timegrain.data.TimerState
import com.timegrain.service.PomodoroAlarm
import com.timegrain.service.TimerService
import com.timegrain.ui.components.AmbientGlow
import com.timegrain.ui.components.AnimatedNumberText
import com.timegrain.ui.components.BouncyClickable
import com.timegrain.ui.components.RevealOnce
import com.timegrain.ui.components.GlassCard
import com.timegrain.ui.theme.AppSerif
import com.timegrain.ui.theme.Ink
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val repo = remember { TimeRepository.get(context) }
    val scope = rememberCoroutineScope()

    var categories by remember { mutableStateOf<List<Category>>(emptyList()) }
    // 含已归档分类，只用来显示正在计时那条记录的分类名
    var historyCategories by remember { mutableStateOf<List<Category>>(emptyList()) }
    var running by remember { mutableStateOf<TimerSnapshot?>(null) }
    var todayTotal by remember { mutableLongStateOf(0L) }
    var streak by remember { mutableIntStateOf(0) }
    var goalMinutes by remember { mutableIntStateOf(Prefs.dailyGoal(context)) }
    var reward by remember { mutableStateOf<Long?>(null) }
    var weekly by remember { mutableStateOf<com.timegrain.data.WeeklyReport?>(null) }
    // 结束补记：这条记录的 id、卡片是否显示、备注、状态
    var captureId by remember { mutableLongStateOf(0L) }
    var showCapture by remember { mutableStateOf(false) }
    var captureTask by remember { mutableStateOf("") }
    var captureEnergy by remember { mutableIntStateOf(0) }
    var captureMinutes by remember { mutableLongStateOf(0L) }
    // 刚解锁的成就，排队一张一张弹
    var unlockQueue by remember { mutableStateOf<List<AchievementDef>>(emptyList()) }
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
    // 页面进来时两张卡依次浮现，只播一次（短一点，切 tab 回来不拖沓）
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val firstAppear by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "firstAppear"
    )
    val secondAppear by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 220, delayMillis = 60),
        label = "secondAppear"
    )
    var selectedCat by remember { mutableLongStateOf(0L) }
    // 跟随设置里的默认模式，别写死正计时
    var mode by remember { mutableIntStateOf(Prefs.defaultMode(context)) }
    // 番茄开始前提醒用户给「闹钟和提醒」权限
    var showExactAlarmPrompt by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        repo.ensureDefaults()
        categories = repo.categories()
        historyCategories = repo.categoriesForHistory()
        if (selectedCat == 0L) selectedCat = categories.firstOrNull()?.id ?: 0L
        running = TimerState.snapshot(context)
        // 进程被杀过的话服务也跟着没了，这里把服务拉回来：
        // 不然界面显示在计时，番茄到点不会结算，暂停超时也不会触发
        if (running != null) TimerService.start(context)
        todayTotal = repo.todayTotal()
        streak = repo.streak()
        goalMinutes = Prefs.dailyGoal(context)

        // 周日且本周没弹过 → 弹周报
        runCatching {
            val cal = java.util.Calendar.getInstance()
            if (cal.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.SUNDAY) {
                val key = TimeUtils.dateKey(TimeUtils.startOfWeek())
                if (Prefs.lastWeeklyReport(context) != key) {
                    weekly = repo.weeklyReport()
                }
            }
        }

        // 第一次跑：把已经拿到的成就静默记账，升级后不补弹一堆旧的
        runCatching { AchievementTracker.ensureBaseline(context) }
        // 后台自动结算攒下的解锁，回到前台补弹
        runCatching {
            val pendingDefs = AchievementTracker.consumePending(context)
            if (pendingDefs.isNotEmpty()) unlockQueue = unlockQueue + pendingDefs
        }
    }

    val runningCat = historyCategories.find { it.id == running?.categoryId }
        ?: categories.find { it.id == running?.categoryId }

    // 后台自动收工的（番茄到点 / 暂停超时）回前台补弹补记卡：
    // 只认两分钟内结束、且没评过分的那条，避免把很久以前的记录翻出来问
    suspend fun maybeShowAutoCapture() {
        if (!Prefs.endCaptureEnabled(context) || captureId != 0L || showCapture) return
        val latest = runCatching { repo.latestSession() }.getOrNull()
        if (latest != null && latest.energy == 0 && latest.task.isBlank() &&
            System.currentTimeMillis() - latest.endMillis < 120_000L
        ) {
            captureId = latest.id
            captureMinutes = latest.durationMillis / 60_000L
            captureTask = ""
            captureEnergy = 0
            showCapture = true
        }
    }

    // 从后台切回来时补一次：服务可能在后台结算了计时并攒下待提示的成就
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch {
            runCatching {
                // 服务把计时结算掉时 UI 不知道，这里跟真实状态对齐，
                // 否则会一直显示「已暂停」，再点结束还会多写一条记录
                val snap = TimerState.snapshot(context)
                if (snap == null) {
                    if (running != null) {
                        running = null
                        todayTotal = repo.todayTotal()
                        streak = repo.streak()
                        maybeShowAutoCapture()
                    }
                } else {
                    running = snap
                }
                val pendingDefs = AchievementTracker.consumePending(context)
                if (pendingDefs.isNotEmpty()) unlockQueue = unlockQueue + pendingDefs
            }
        }
    }

    // 前台时也要跟着服务走：暂停超时、番茄到点都是在服务里结算的，
    // 界面不刷新就会一直停在「计时中」。每秒看一眼状态，只有变化才改 state
    LaunchedEffect(running != null) {
        if (running == null) return@LaunchedEffect
        while (true) {
            delay(1000L)
            if (TimerState.snapshot(context) == null) {
                running = null
                todayTotal = repo.todayTotal()
                streak = repo.streak()
                val pendingDefs = runCatching { AchievementTracker.consumePending(context) }
                    .getOrDefault(emptyList())
                if (pendingDefs.isNotEmpty()) unlockQueue = unlockQueue + pendingDefs
                maybeShowAutoCapture()
                return@LaunchedEffect
            }
        }
    }

    fun doStartTimer() {
        // 补记卡填了内容还没提交就直接开始：先把内容存回刚才那条记录，别丢
        val pendingCaptureId = captureId
        val pendingTask = captureTask.trim()
        val pendingEnergy = captureEnergy
        if (pendingCaptureId > 0L && (pendingEnergy > 0 || pendingTask.isNotBlank())) {
            scope.launch {
                runCatching { repo.updateSessionMeta(pendingCaptureId, pendingEnergy, pendingTask) }
            }
        }
        // 补记卡没填内容就直接开始，算跳过
        showCapture = false
        captureId = 0L
        captureTask = ""
        captureEnergy = 0
        // 分类可能已经被删掉，回退到第一个可用的，别把记录挂到不存在的分类上
        val catId = selectedCat.takeIf { id -> categories.any { it.id == id } }
            ?: categories.firstOrNull()?.id ?: return
        selectedCat = catId
        TimerState.start(
            context,
            catId,
            mode,
            Prefs.pomoMinutes(context),
            Prefs.breakMinutes(context)
        )
        running = TimerState.snapshot(context)
        TimerService.start(context)
        // 番茄钟设个到点闹钟兜底：进程被杀也能提醒
        running?.let { snap ->
            if (snap.mode == TimerMode.POMODORO && PomodoroAlarm.canScheduleExact(context)) {
                PomodoroAlarm.schedule(
                    context,
                    snap.startMillis + snap.pomoMinutes * 60_000L,
                    snap.breakMinutes
                )
            }
        }
    }

    fun startTimer() {
        // 番茄模式先确认「闹钟和提醒」权限，没有就问一句（可以先不给）
        if (mode == TimerMode.POMODORO && !PomodoroAlarm.canScheduleExact(context)) {
            showExactAlarmPrompt = true
            return
        }
        doStartTimer()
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
        PomodoroAlarm.cancel(context)
        reward = effective
        scope.launch {
            // 写库异常不该把界面协程带崩，失败就只丢这一笔
            runCatching {
                val sid = repo.addSession(
                    snap.categoryId,
                    snap.startMillis,
                    snap.startMillis + effective,
                    snap.mode,
                    "",
                    pauseTotal
                )
                todayTotal = repo.todayTotal()
                streak = repo.streak()
                val fresh = AchievementTracker.detect(context)
                if (fresh.isNotEmpty()) unlockQueue = unlockQueue + fresh
                // 写成功了才弹补记卡
                if (sid > 0L && Prefs.endCaptureEnabled(context)) {
                    captureId = sid
                    captureMinutes = effective / 60_000L
                    captureTask = ""
                    captureEnergy = 0
                    showCapture = true
                }
            }
            kotlinx.coroutines.delay(900)
            reward = null
        }
    }

    /** 提交补记：状态和备注写回刚才那条记录 */
    fun submitCapture() {
        val sid = captureId
        val task = captureTask.trim()
        val energy = captureEnergy
        showCapture = false
        captureId = 0L
        captureTask = ""
        captureEnergy = 0
        if (sid > 0L) {
            scope.launch {
                runCatching { repo.updateSessionMeta(sid, energy, task) }
            }
        }
    }

    /** 跳过补记：记录保留，只是不写状态和备注 */
    fun skipCapture() {
        showCapture = false
        captureId = 0L
        captureTask = ""
        captureEnergy = 0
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
            RevealOnce {
                Text(
                    "TimeGrain",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = AppSerif,
                    color = Ink.Text
                )
            }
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
                        alpha = firstAppear
                        translationY = (1f - firstAppear) * 18f
                    }
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("今天累计", fontSize = 12.sp, color = Ink.TextSub)
                            Spacer(Modifier.height(4.dp))
                            AnimatedNumberText(
                                text = TimeUtils.formatDuration(todayTotal),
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
                        alpha = secondAppear
                        translationY = (1f - secondAppear) * 18f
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

            if (showCapture) {
                Spacer(Modifier.height(12.dp))
                CaptureCard(
                    minutes = captureMinutes,
                    task = captureTask,
                    onTaskChange = { if (it.length <= 30) captureTask = it },
                    energy = captureEnergy,
                    onEnergy = { captureEnergy = it },
                    canSubmit = captureEnergy > 0 || captureTask.isNotBlank(),
                    onSubmit = { submitCapture() },
                    onSkip = { skipCapture() }
                )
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
                // 番茄钟不给暂停：打断即作废是番茄钟的规矩，正计时才需要
                if (running != null && running!!.mode != TimerMode.POMODORO) {
                    // 继续按钮用主色实底，暂停态一眼能看出来
                    val pausedNow = running!!.paused
                    val pauseBtnBg by animateColorAsState(
                        targetValue = if (pausedNow) Ink.Cyan else Ink.CardHi,
                        animationSpec = tween(durationMillis = 220),
                        label = "pauseBtnBg"
                    )
                    val pauseBtnText by animateColorAsState(
                        targetValue = if (pausedNow) Color(0xFF1E1E2E) else Ink.Text,
                        animationSpec = tween(durationMillis = 220),
                        label = "pauseBtnText"
                    )
                    BouncyClickable(
                        onClick = { running?.let { r -> if (r.paused) resumeTimer() else pauseTimer() } },
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(26.dp))
                                .background(pauseBtnBg)
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (pausedNow) "继续" else "暂停",
                                color = pauseBtnText,
                                fontSize = 15.sp,
                                fontWeight = if (pausedNow) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }
                BouncyClickable(
                    onClick = { if (running != null) stopTimer() else startTimer() },
                    modifier = Modifier.weight(
                        if (running != null && running!!.mode != TimerMode.POMODORO) 1.4f else 1f
                    )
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
            Spacer(Modifier.height(100.dp))
        }

        unlockQueue.firstOrNull()?.let { def ->
            AchievementUnlockDialog(def) { unlockQueue = unlockQueue.drop(1) }
        }

        weekly?.let { report ->
            WeeklyDialog(report) {
                weekly = null
                // 真正关掉弹窗才标记「本周已看」，中途被杀下次还会弹
                Prefs.setLastWeeklyReport(context, TimeUtils.dateKey(TimeUtils.startOfWeek()))
            }
        }

        if (showExactAlarmPrompt) {
            ExactAlarmPrompt(
                onDismiss = { showExactAlarmPrompt = false },
                onStartAnyway = {
                    showExactAlarmPrompt = false
                    doStartTimer()
                },
                onOpenSettings = {
                    showExactAlarmPrompt = false
                    runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    }
                }
            )
        }
    }
}



@Composable
private fun ModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    // 选中的弹一下，切换模式手感更明显
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium),
        label = "modeChipScale"
    )
    BouncyClickable(onClick = onClick) {
        Box(
            Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(20.dp))
                .background(if (selected) Ink.Cyan else Ink.CardHi.copy(alpha = 0.45f))
                .then(
                    if (selected) {
                        Modifier
                    } else {
                        Modifier.border(
                            width = 1.dp,
                            color = Ink.TextDim.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(20.dp)
                        )
                    }
                )
                .padding(horizontal = 16.dp, vertical = 9.dp)
        ) {
            Text(
                label,
                color = if (selected) Color(0xFF1E1E2E) else Ink.TextSub,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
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
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.CardHi.copy(alpha = 0.6f)))
            Spacer(Modifier.height(12.dp))
            // 周报里的睡眠：独立一块，和学习时长分开看
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("睡眠", fontSize = 11.sp, color = Ink.TextDim)
                Spacer(Modifier.weight(1f))
                Text(
                    if (report.sleepNights > 0) "本周 ${report.sleepNights} 晚 · 目标 ${sleepGoalLabel(report.sleepGoalMinutes)}"
                    else "目标 ${sleepGoalLabel(report.sleepGoalMinutes)}",
                    fontSize = 10.sp,
                    color = Ink.TextDim
                )
            }
            Spacer(Modifier.height(4.dp))
            if (report.sleepNights > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "平均每晚 ${TimeUtils.formatDuration(report.sleepAvgMillis)}",
                        fontSize = 14.sp,
                        color = Ink.Sleep
                    )
                    Spacer(Modifier.weight(1f))
                    Text("达标 ${report.sleepGoalNights} 晚", fontSize = 12.sp, color = Ink.Sleep)
                }
            } else {
                Text("本周还没有睡眠记录", fontSize = 11.sp, color = Ink.TextSub)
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

/** 番茄开始前的精确闹钟权限说明：可以先不给，不影响使用 */
@Composable
private fun ExactAlarmPrompt(
    onDismiss: () -> Unit,
    onStartAnyway: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("让番茄提醒更准时？", fontSize = 16.sp, color = Ink.Text, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "番茄到点要准时提醒，需要允许「闹钟和提醒」权限。\n" +
                    "不给也能用，只是系统省电时提醒可能晚几分钟，时长记录不受影响。",
                fontSize = 11.sp,
                color = Ink.TextSub
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                BouncyClickable(onClick = onStartAnyway, modifier = Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Ink.CardHi)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("直接开始", color = Ink.TextSub, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.width(10.dp))
                BouncyClickable(onClick = onOpenSettings, modifier = Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Ink.Cyan)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("去允许", color = Color(0xFF1E1E2E), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private val energyOptions = listOf(
    1 to "😫 累",
    2 to "😐 一般",
    3 to "🙂 专注",
    4 to "⚡ 爆棚"
)

/** 结束补记卡：备注和状态都可以不填，跳过就行 */
@Composable
private fun CaptureCard(
    minutes: Long,
    task: String,
    onTaskChange: (String) -> Unit,
    energy: Int,
    onEnergy: (Int) -> Unit,
    canSubmit: Boolean,
    onSubmit: () -> Unit,
    onSkip: () -> Unit
) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text(
            if (minutes > 0) "刚记了 $minutes 分钟" else "刚记了一段",
            fontSize = 14.sp,
            color = Ink.Text,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(10.dp))
        Text("刚才在做什么？（可选）", fontSize = 11.sp, color = Ink.TextSub)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = task,
            onValueChange = onTaskChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("比如：复习第三章", fontSize = 12.sp, color = Ink.TextDim) },
            textStyle = TextStyle(fontSize = 13.sp, color = Ink.Text),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Ink.Cyan.copy(alpha = 0.6f),
                unfocusedBorderColor = Ink.CardHi,
                focusedContainerColor = Ink.CardHi,
                unfocusedContainerColor = Ink.CardHi,
                cursorColor = Ink.Cyan
            )
        )
        Spacer(Modifier.height(10.dp))
        Text("现在状态？", fontSize = 11.sp, color = Ink.TextSub)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            energyOptions.forEach { (value, label) ->
                val selected = energy == value
                BouncyClickable(onClick = { onEnergy(value) }) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Ink.Cyan else Color.Transparent)
                            .then(
                                if (selected) {
                                    Modifier
                                } else {
                                    Modifier.border(
                                        width = 1.dp,
                                        color = Ink.TextDim.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                }
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            label,
                            fontSize = 11.sp,
                            color = if (selected) Color(0xFF1E1E2E) else Ink.TextSub,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            BouncyClickable(onClick = onSkip, modifier = Modifier.weight(1f)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(
                            width = 1.dp,
                            color = Ink.TextDim.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("跳过", color = Ink.TextSub, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.width(10.dp))
            BouncyClickable(
                onClick = { if (canSubmit) onSubmit() },
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (canSubmit) Ink.Cyan else Ink.CardHi)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "记下",
                        color = if (canSubmit) Color(0xFF1E1E2E) else Ink.TextDim,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
