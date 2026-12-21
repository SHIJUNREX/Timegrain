package com.timegrain.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.timegrain.BuildConfig
import com.timegrain.data.Achievements
import com.timegrain.data.Backup
import com.timegrain.data.Category
import com.timegrain.data.CrashLogger
import com.timegrain.data.Prefs
import com.timegrain.data.TimeRepository
import com.timegrain.data.TimeUtils
import com.timegrain.data.TimerMode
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
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun SettingsScreen(themeMode: Int, onThemeChange: (Int) -> Unit) {
    val context = LocalContext.current
    val repo = remember { TimeRepository.get(context) }
    val scope = rememberCoroutineScope()

    var defaultMode by remember { mutableIntStateOf(Prefs.defaultMode(context)) }
    var dailyGoal by remember { mutableIntStateOf(Prefs.dailyGoal(context)) }
    var pomoMinutes by remember { mutableIntStateOf(Prefs.pomoMinutes(context)) }
    var breakMinutes by remember { mutableIntStateOf(Prefs.breakMinutes(context)) }
    var pauseTimeout by remember { mutableIntStateOf(Prefs.pauseTimeout(context)) }
    var annualEnabled by remember { mutableStateOf(Prefs.annualGoalEnabled(context)) }
    var annualGoalHours by remember { mutableIntStateOf(Prefs.annualGoal(context)) }
    var categories by remember { mutableStateOf<List<Category>>(emptyList()) }
    var newName by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var addMsg by remember { mutableStateOf("") }
    var crashCount by remember { mutableIntStateOf(0) }
    var copied by remember { mutableStateOf(false) }
    var usageBrief by remember { mutableStateOf("") }
    var usageText by remember { mutableStateOf("") }
    var backupMsg by remember { mutableStateOf("") }
    var pendingImport by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    // 导出：系统文件选择器，不需要存储权限
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = Backup.exportJson(context)
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(json.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("写不进这个位置")
                "已导出备份，建议保存到网盘或电脑"
            }.onSuccess { backupMsg = it }
                .onFailure { backupMsg = "导出失败：${it.message}" }
        }
    }

    // 导入：先读进来，确认后再覆盖
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use {
                    it.readBytes().toString(Charsets.UTF_8)
                } ?: throw IllegalStateException("读不到这个文件")
            }.onSuccess { text -> pendingImport = text }
                .onFailure { backupMsg = "读取失败：${it.message}" }
        }
    }

    // 结束补记
    var endCapture by remember { mutableStateOf(Prefs.endCaptureEnabled(context)) }
    var energySummary by remember { mutableStateOf(Prefs.energySummaryEnabled(context)) }
    // 睡眠
    var sleepGoalMinutes by remember { mutableIntStateOf(Prefs.sleepGoalMinutes(context)) }
    var sleepQualityPrompt by remember { mutableStateOf(Prefs.sleepQualityPromptEnabled(context)) }
    var showSleepGoal by remember { mutableStateOf(false) }

    // 弹窗状态
    var wheel by remember { mutableStateOf<WheelConfig?>(null) }
    var showAchievements by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    // 删除分类的确认弹窗
    var pendingDeleteCat by remember { mutableStateOf<Category?>(null) }
    var deleteCatRecordCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey) {
        categories = repo.categories()
        crashCount = CrashLogger.count(context)
        // 汇总一份「使用数据」，方便攒一段时间导出给开发者改进
        runCatching {
            val stats = repo.achievementStats()
            val pomo = repo.pomodoroCount()
            val paused = repo.pausedCount()
            val pauseTotal = repo.pauseTotalMillis()
            val sleeps = repo.latestSleep()
            val sleepCount = repo.sleepCount()
            val sleepTotal = repo.sleepTotalMillis()
            val sleepAvg = if (sleepCount > 0) sleepTotal / sleepCount else 0L
            val unlocked = Achievements.all.count { it.check(stats) }

            usageBrief = "学习 ${stats.sessionCount} 条 · ${TimeUtils.formatDuration(stats.totalMillis)}" +
                " · 睡眠 $sleepCount 条 · 成就 $unlocked/${Achievements.all.size}"

            val sb = StringBuilder()
            sb.appendLine("TimeGrain 使用数据")
            sb.appendLine(
                "版本 ${BuildConfig.VERSION_NAME} · 导出 " +
                    SimpleDateFormat("M月d日 HH:mm").format(Date())
            )
            sb.appendLine()
            sb.appendLine("【学习记录】")
            sb.appendLine("一共 ${stats.sessionCount} 条，合计 ${TimeUtils.formatDuration(stats.totalMillis)}")
            if (stats.sessionCount > 0) {
                sb.appendLine("平均每条 ${TimeUtils.formatDuration(stats.totalMillis / stats.sessionCount)}")
            }
            sb.appendLine("番茄钟 $pomo 条；有暂停的 $paused 条，暂停累计 ${TimeUtils.formatDuration(pauseTotal)}")
            sb.appendLine()
            sb.appendLine("【睡眠】")
            sb.appendLine("一共 $sleepCount 条，平均 ${TimeUtils.formatDuration(sleepAvg)}")
            sleeps?.let {
                sb.appendLine(
                    "最近一次 ${TimeUtils.formatTimeOfDay(it.bedMillis)} → " +
                        "${TimeUtils.formatTimeOfDay(it.wakeMillis)}，${TimeUtils.formatDuration(it.durationMillis)}"
                )
            }
            sb.appendLine()
            sb.appendLine("【成就】")
            sb.appendLine("解锁 $unlocked / ${Achievements.all.size}")
            sb.appendLine()
            sb.appendLine("【设置】")
            sb.appendLine("每日目标 ${dailyGoal / 60} 小时，专注 $pomoMinutes 分，休息 $breakMinutes 分")
            sb.appendLine(
                "暂停超时 $pauseTimeout 分，默认模式 " +
                    if (defaultMode == TimerMode.NORMAL) "正计时" else "番茄钟"
            )
            val themeLabel = when (themeMode) {
                Prefs.THEME_DARK -> "深色"
                Prefs.THEME_LIGHT -> "浅色"
                else -> "跟随系统"
            }
            sb.appendLine("主题 $themeLabel，年度目标环 ${if (annualEnabled) "开" else "关"}")
            sb.appendLine()
            sb.appendLine("【其他】")
            sb.appendLine("分类 ${categories.size} 个，崩溃 $crashCount 次")
            usageText = sb.toString().trim()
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
            RevealOnce { Text("设置", fontSize = 26.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppSerif, color = Ink.Text) }
            Spacer(Modifier.height(16.dp))

            GlassCard(Modifier.fillMaxWidth()) {
                SettingRow("成就", "看看拿到了多少") { showAchievements = true }
                SettingRow("使用说明", "怎么用、权限说明") { showHelp = true }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionTitle("计时")
                SettingRow(
                    "每日目标",
                    "${dailyGoal / 60} 小时"
                ) {
                    wheel = WheelConfig(
                        title = "每天计划学多久",
                        values = (1..8).toList(),
                        initialIndex = (dailyGoal / 60 - 1).coerceIn(0, 7),
                        suffix = "小时"
                    ) { hours ->
                        dailyGoal = hours * 60
                        Prefs.setDailyGoal(context, dailyGoal)
                    }
                }
                SettingRow("专注时长", "$pomoMinutes 分钟") {
                    wheel = WheelConfig(
                        title = "一轮专注多久",
                        values = (5..120 step 5).toList(),
                        initialIndex = ((pomoMinutes / 5) - 1).coerceIn(0, 22),
                        suffix = "分钟"
                    ) { v ->
                        pomoMinutes = v
                        Prefs.setPomoMinutes(context, v)
                    }
                }
                SettingRow("休息时长", "$breakMinutes 分钟") {
                    wheel = WheelConfig(
                        title = "一轮之后休息多久",
                        values = (1..30).toList(),
                        initialIndex = (breakMinutes - 1).coerceIn(0, 29),
                        suffix = "分钟"
                    ) { v ->
                        breakMinutes = v
                        Prefs.setBreakMinutes(context, v)
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("年度目标", fontSize = 14.sp, color = Ink.Text, modifier = Modifier.weight(1f))
                    androidx.compose.material3.Switch(
                        checked = annualEnabled,
                        onCheckedChange = {
                            annualEnabled = it
                            Prefs.setAnnualGoalEnabled(context, it)
                        }
                    )
                }

            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionTitle("暂停")
                Spacer(Modifier.height(6.dp))
                Text("暂停超过多久自动结束（0 表示不自动）", fontSize = 12.sp, color = Ink.TextSub)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    var pauseText by remember { mutableStateOf(if (pauseTimeout == 0) "0" else pauseTimeout.toString()) }
                    Box(
                        Modifier
                            .width(92.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Ink.CardHi)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        BasicTextField(
                            value = pauseText,
                            onValueChange = { v ->
                                val clean = v.filter { it.isDigit() }.take(3)
                                pauseText = clean
                                val n = clean.toIntOrNull() ?: 0
                                pauseTimeout = n.coerceIn(0, 999)
                                Prefs.setPauseTimeout(context, pauseTimeout)
                            },
                            textStyle = TextStyle(color = Ink.Text, fontSize = 15.sp),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            decorationBox = { inner ->
                                if (pauseText.isEmpty()) {
                                    Text("0", fontSize = 15.sp, color = Ink.TextDim)
                                }
                                inner()
                            }
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("分钟", fontSize = 13.sp, color = Ink.TextSub)
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionTitle("默认模式")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip("正计时", defaultMode == TimerMode.NORMAL) {
                        defaultMode = TimerMode.NORMAL
                        Prefs.setDefaultMode(context, TimerMode.NORMAL)
                    }
                    ChoiceChip("番茄钟", defaultMode == TimerMode.POMODORO) {
                        defaultMode = TimerMode.POMODORO
                        Prefs.setDefaultMode(context, TimerMode.POMODORO)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionTitle("结束补记", "记完顺手看一眼")
                Spacer(Modifier.height(8.dp))
                Text(
                    "计时结束后弹一张小卡，可以顺手记「刚才在做什么」和当时状态。都可以跳过，关掉就完全不弹。",
                    fontSize = 11.sp,
                    color = Ink.TextSub
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("结束后补记", fontSize = 13.sp, color = Ink.Text)
                    Spacer(Modifier.weight(1f))
                    androidx.compose.material3.Switch(
                        checked = endCapture,
                        onCheckedChange = {
                            endCapture = it
                            Prefs.setEndCaptureEnabled(context, it)
                        }
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("统计里的状态总结", fontSize = 13.sp, color = Ink.Text)
                    Spacer(Modifier.weight(1f))
                    androidx.compose.material3.Switch(
                        checked = energySummary,
                        onCheckedChange = {
                            energySummary = it
                            Prefs.setEnergySummaryEnabled(context, it)
                        }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionTitle("睡眠")
                Spacer(Modifier.height(4.dp))
                SettingRow("睡眠目标", sleepGoalLabel(sleepGoalMinutes)) { showSleepGoal = true }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("起床后问睡眠质量", fontSize = 13.sp, color = Ink.Text)
                        Text("点「我起了」保存后弹出自评，可随时关掉", fontSize = 10.sp, color = Ink.TextSub)
                    }
                    androidx.compose.material3.Switch(
                        checked = sleepQualityPrompt,
                        onCheckedChange = {
                            sleepQualityPrompt = it
                            Prefs.setSleepQualityPromptEnabled(context, it)
                        }
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "睡眠目标只用于达标统计；不评也能在睡眠记录里手动补评或补记。",
                    fontSize = 10.sp,
                    color = Ink.TextSub
                )
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionTitle("外观")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip("跟随系统", themeMode == Prefs.THEME_SYSTEM) { onThemeChange(Prefs.THEME_SYSTEM) }
                    ChoiceChip("深色", themeMode == Prefs.THEME_DARK) { onThemeChange(Prefs.THEME_DARK) }
                    ChoiceChip("浅色", themeMode == Prefs.THEME_LIGHT) { onThemeChange(Prefs.THEME_LIGHT) }
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionTitle("分类", "${categories.size} 个")
                Spacer(Modifier.height(10.dp))
                categories.forEach { cat ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(9.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(parseColor(cat.colorHex))
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(cat.name, fontSize = 14.sp, color = Ink.Text, modifier = Modifier.weight(1f))
                        // 至少留一个分类；只剩一个时不给删
                        if (categories.size > 1) {
                            BouncyClickable(onClick = {
                                scope.launch {
                                    deleteCatRecordCount = repo.categorySessionCount(cat.id)
                                    pendingDeleteCat = cat
                                }
                            }) {
                                Text("删除", fontSize = 11.sp, color = Ink.TextDim)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Ink.CardHi)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        BasicTextField(
                            value = newName,
                            onValueChange = {
                                newName = it.take(6)
                                if (addMsg.isNotEmpty()) addMsg = ""
                            },
                            textStyle = TextStyle(color = Ink.Text, fontSize = 13.sp),
                            singleLine = true,
                            decorationBox = { inner ->
                                if (newName.isEmpty()) {
                                    Text("新分类名称", fontSize = 13.sp, color = Ink.TextDim)
                                }
                                inner()
                            }
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    BouncyClickable(onClick = {
                        val name = newName.trim()
                        if (name.isNotEmpty() && !adding) {
                            adding = true
                            scope.launch {
                                try {
                                    val id = repo.addCategory(name, randomColorHex())
                                    if (id < 0L) {
                                        addMsg = "这个分类名已经有了"
                                    } else {
                                        addMsg = ""
                                        newName = ""
                                        reloadKey++
                                    }
                                } finally {
                                    adding = false
                                }
                            }
                        }
                    }) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Ink.Cyan)
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text("添加", color = Color(0xFF1E1E2E), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (addMsg.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(addMsg, fontSize = 11.sp, color = Ink.Red)
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionTitle("数据备份", "换手机先导出")
                Spacer(Modifier.height(8.dp))
                Text(
                    "导出一份 JSON，换手机或重装后选这个文件恢复。数据不经过任何服务器。",
                    fontSize = 11.sp,
                    color = Ink.TextSub
                )
                if (backupMsg.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(backupMsg, fontSize = 11.sp, color = Ink.Cyan)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BouncyClickable(onClick = {
                        val name = "TimeGrain-备份-" +
                            SimpleDateFormat("yyyyMMdd-HHmm").format(Date()) + ".json"
                        exportLauncher.launch(name)
                    }) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Ink.Cyan)
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                        ) {
                            Text(
                                "导出备份",
                                color = Color(0xFF1E1E2E),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    BouncyClickable(onClick = { importLauncher.launch(arrayOf("application/json")) }) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Ink.CardHi)
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                        ) {
                            Text("导入备份", color = Ink.TextSub, fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionTitle("使用数据", "帮你改进 App")
                Spacer(Modifier.height(8.dp))
                Text(
                    usageBrief.ifEmpty { "正在统计…" },
                    fontSize = 11.sp,
                    color = Ink.TextSub
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "只在本机汇总，复制后你自己决定发不发。",
                    fontSize = 10.sp,
                    color = Ink.TextDim
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BouncyClickable(onClick = {
                        if (usageText.isEmpty()) return@BouncyClickable
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("TimeGrain usage", usageText))
                        copied = true
                        scope.launch {
                            delay(1500)
                            copied = false
                        }
                    }) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Ink.Cyan)
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                        ) {
                            Text(
                                if (copied) "已复制" else "复制数据",
                                color = Color(0xFF1E1E2E),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (crashCount > 0) {
                        BouncyClickable(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("TimeGrain crashes", CrashLogger.readAll(context)))
                        }) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Ink.CardHi)
                                    .padding(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                Text("复制崩溃日志", color = Ink.TextSub, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionTitle("关于")
                Spacer(Modifier.height(8.dp))
                Text("TimeGrain ${BuildConfig.VERSION_NAME}", fontSize = 13.sp, color = Ink.Text)
                Spacer(Modifier.height(4.dp))
                Text("GitHub：SHIJUNREX", fontSize = 11.sp, color = Ink.TextSub)
                Spacer(Modifier.height(4.dp))
                Text("数据只保存在本机，不联网、不上传。", fontSize = 11.sp, color = Ink.TextSub)
            }
            Spacer(Modifier.height(100.dp))
        }

        wheel?.let { cfg ->
            WheelDialog(cfg, onDismiss = { wheel = null })
        }
        if (showAchievements) {
            AchievementDialog(onDismiss = { showAchievements = false })
        }
        if (showHelp) {
            HelpDialog(onDismiss = { showHelp = false })
        }
        pendingImport?.let { text ->
            ImportConfirm(
                onCancel = { pendingImport = null },
                onConfirm = {
                    pendingImport = null
                    scope.launch {
                        runCatching { Backup.importJson(context, text) }
                            .onSuccess { backupMsg = it }
                            .onFailure { backupMsg = "导入失败：${it.message}" }
                        // 导入可能改了设置，把这些界面状态同步成最新值
                        defaultMode = Prefs.defaultMode(context)
                        dailyGoal = Prefs.dailyGoal(context)
                        pomoMinutes = Prefs.pomoMinutes(context)
                        breakMinutes = Prefs.breakMinutes(context)
                        pauseTimeout = Prefs.pauseTimeout(context)
                        annualEnabled = Prefs.annualGoalEnabled(context)
                        annualGoalHours = Prefs.annualGoal(context)
                        endCapture = Prefs.endCaptureEnabled(context)
                        energySummary = Prefs.energySummaryEnabled(context)
                        sleepGoalMinutes = Prefs.sleepGoalMinutes(context)
                        sleepQualityPrompt = Prefs.sleepQualityPromptEnabled(context)
                        onThemeChange(Prefs.themeMode(context))
                        reloadKey++
                    }
                }
            )
        }
        pendingDeleteCat?.let { cat ->
            DeleteCategoryConfirm(
                name = cat.name,
                count = deleteCatRecordCount,
                onCancel = { pendingDeleteCat = null },
                onConfirm = {
                    pendingDeleteCat = null
                    scope.launch {
                        repo.deleteCategory(cat.id)
                        reloadKey++
                    }
                }
            )
        }
        if (showSleepGoal) {
            SleepGoalDialog(
                current = sleepGoalMinutes,
                onDismiss = { showSleepGoal = false },
                onSaved = { v ->
                    Prefs.setSleepGoalMinutes(context, v)
                    sleepGoalMinutes = Prefs.sleepGoalMinutes(context)
                    showSleepGoal = false
                }
            )
        }
    }
}

private data class WheelConfig(
    val title: String,
    val values: List<Int>,
    val initialIndex: Int,
    val suffix: String,
    val onConfirm: (Int) -> Unit
)

/** 一行：标题 + 当前值 + 箭头 */
@Composable
private fun SettingRow(title: String, value: String, onClick: () -> Unit) {
    BouncyClickable(onClick = onClick) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontSize = 14.sp, color = Ink.Text, modifier = Modifier.weight(1f))
            Text(value, fontSize = 13.sp, color = Ink.Cyan)
            Spacer(Modifier.width(6.dp))
            Text("›", fontSize = 16.sp, color = Ink.TextDim)
        }
    }
}

/** 滚轮选择弹窗 */
@Composable
private fun WheelDialog(cfg: WheelConfig, onDismiss: () -> Unit) {
    var selected by remember { mutableIntStateOf(cfg.values.getOrElse(cfg.initialIndex) { cfg.values.first() }) }
    Dialog(onDismissRequest = onDismiss) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text(cfg.title, fontSize = 15.sp, color = Ink.Text, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            NumberWheel(
                values = cfg.values,
                initialIndex = cfg.initialIndex,
                suffix = cfg.suffix
            ) { idx ->
                selected = cfg.values[idx]
            }
            Spacer(Modifier.height(12.dp))
            Row {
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
                BouncyClickable(onClick = {
                    cfg.onConfirm(selected)
                    onDismiss()
                }, modifier = Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Ink.Cyan)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("确定", color = Color(0xFF1E1E2E), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}


@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    BouncyClickable(onClick = onClick) {
        Box(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(if (selected) Ink.Cyan else Color.Transparent)
                .then(
                    if (selected) {
                        Modifier
                    } else {
                        Modifier.border(
                            width = 1.dp,
                            color = Ink.TextDim.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(16.dp)
                        )
                    }
                )
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                label,
                color = if (selected) Color(0xFF1E1E2E) else Ink.TextSub,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

/** 导入备份确认：会覆盖现有记录，必须先确认 */
@Composable
private fun ImportConfirm(onCancel: () -> Unit, onConfirm: () -> Unit) {
    Dialog(onDismissRequest = onCancel) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("恢复备份？", fontSize = 17.sp, color = Ink.Text, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "会先清空当前的学习记录和睡眠记录，再写入备份里的数据。分类会按名字合并。",
                fontSize = 12.sp,
                color = Ink.TextSub
            )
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
                        Text("取消", color = Ink.TextSub, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.width(10.dp))
                BouncyClickable(onClick = onConfirm, modifier = Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Ink.Cyan)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("恢复", color = Color(0xFF1E1E2E), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private fun randomColorHex(): String {
    val colors = listOf("#89B4FA", "#CBA6F7", "#A6E3A1", "#FAB387", "#F38BA8", "#F9E2AF", "#74C7EC")
    return colors.random()
}

/** 删除分类确认：历史记录保留，只是分类不再可选 */
@Composable
private fun DeleteCategoryConfirm(
    name: String,
    count: Int,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    Dialog(onDismissRequest = onCancel) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("删除分类「$name」？", fontSize = 17.sp, color = Ink.Text, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                if (count > 0) {
                    "这个分类下有 $count 条记录。删除后不再出现在分类选择里，历史记录会保留，仍按原分类显示。"
                } else {
                    "删除后不再出现在分类选择里。"
                },
                fontSize = 12.sp,
                color = Ink.TextSub
            )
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
                        Text("取消", color = Ink.TextSub, fontSize = 13.sp)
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
                        Text("删除", color = Color(0xFF1E1E2E), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
