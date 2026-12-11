package com.timegrain.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.timegrain.data.Category
import com.timegrain.data.CrashLogger
import com.timegrain.data.Prefs
import com.timegrain.data.TimeRepository
import com.timegrain.data.TimerMode
import com.timegrain.ui.components.AmbientGlow
import com.timegrain.ui.components.BouncyClickable
import com.timegrain.ui.components.GlassCard
import com.timegrain.ui.components.NumberWheel
import com.timegrain.ui.components.SectionTitle
import com.timegrain.ui.theme.Ink
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    var crashCount by remember { mutableIntStateOf(0) }
    var copied by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableStateOf(0) }

    // 弹窗状态
    var wheel by remember { mutableStateOf<WheelConfig?>(null) }
    var showAchievements by remember { mutableStateOf(false) }

    LaunchedEffect(reloadKey) {
        categories = repo.categories()
        crashCount = CrashLogger.count(context)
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
            Text("设置", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Ink.Text)
            Spacer(Modifier.height(16.dp))

            GlassCard(Modifier.fillMaxWidth()) {
                SettingRow("成就", "看看拿到了多少") { showAchievements = true }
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
                if (annualEnabled) {
                    SettingRow("目标时长", "$annualGoalHours 小时") {
                        wheel = WheelConfig(
                            title = "今年想学多少小时",
                            values = (50..1000 step 50).toList(),
                            initialIndex = ((annualGoalHours / 50) - 1).coerceIn(0, 18),
                            suffix = "小时"
                        ) { v ->
                            annualGoalHours = v
                            Prefs.setAnnualGoal(context, v)
                        }
                    }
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
                        Text(cat.name, fontSize = 14.sp, color = Ink.Text)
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
                            onValueChange = { newName = it.take(6) },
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
                                    repo.addCategory(name, randomColorHex())
                                    newName = ""
                                    reloadKey++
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
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionTitle("崩溃记录", if (crashCount > 0) "$crashCount 条" else null)
                Spacer(Modifier.height(8.dp))
                if (crashCount == 0) {
                    Text("没有崩溃记录，挺好。", fontSize = 12.sp, color = Ink.TextSub)
                } else {
                    Text("有崩溃记录。复制下来发给开发者，修得快。", fontSize = 11.sp, color = Ink.TextSub)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BouncyClickable(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("TimeGrain crashes", CrashLogger.readAll(context)))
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
                                Text(if (copied) "已复制" else "复制全部", color = Color(0xFF1E1E2E), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        BouncyClickable(onClick = {
                            CrashLogger.clear(context)
                            crashCount = 0
                        }) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Ink.CardHi)
                                    .padding(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                Text("清空", color = Ink.TextSub, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionTitle("关于")
                Spacer(Modifier.height(8.dp))
                Text("TimeGrain 1.0", fontSize = 13.sp, color = Ink.Text)
                Spacer(Modifier.height(4.dp))
                Text("数据只保存在本机，不联网、不上传。", fontSize = 11.sp, color = Ink.TextSub)
            }
            Spacer(Modifier.height(24.dp))
        }

        wheel?.let { cfg ->
            WheelDialog(cfg, onDismiss = { wheel = null })
        }
        if (showAchievements) {
            AchievementDialog(onDismiss = { showAchievements = false })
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
                .background(if (selected) Ink.Cyan else Ink.CardHi)
                .padding(horizontal = 12.dp, vertical = 8.dp)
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

private fun randomColorHex(): String {
    val colors = listOf("#89B4FA", "#CBA6F7", "#A6E3A1", "#FAB387", "#F38BA8", "#F9E2AF", "#74C7EC")
    return colors.random()
}
