package com.timegrain.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.timegrain.data.TimeRepository
import com.timegrain.data.TimeUtils
import com.timegrain.ui.components.BouncyClickable
import com.timegrain.ui.components.GlassCard
import com.timegrain.ui.theme.Ink

data class AchievementStats(
    val totalMillis: Long,
    val streak: Int,
    val maxDayMillis: Long,
    val sessionCount: Int
)

data class AchievementDef(
    val id: String,
    val title: String,
    val desc: String,
    val emoji: String,
    val check: (AchievementStats) -> Boolean
)

val achievements = listOf(
    AchievementDef("h1", "起步", "累计 1 小时", "🌱") { it.totalMillis >= 3_600_000L },
    AchievementDef("h10", "渐入佳境", "累计 10 小时", "🌿") { it.totalMillis >= 10 * 3_600_000L },
    AchievementDef("h50", "小有所成", "累计 50 小时", "🌳") { it.totalMillis >= 50 * 3_600_000L },
    AchievementDef("h100", "百时斩", "累计 100 小时", "🏅") { it.totalMillis >= 100 * 3_600_000L },
    AchievementDef("h500", "五百小时", "累计 500 小时", "👑") { it.totalMillis >= 500 * 3_600_000L },
    AchievementDef("s3", "三天不断", "连续记录 3 天", "🔥") { it.streak >= 3 },
    AchievementDef("s7", "一周不断", "连续记录 7 天", "⚡") { it.streak >= 7 },
    AchievementDef("s30", "三十天", "连续记录 30 天", "💎") { it.streak >= 30 },
    AchievementDef("d4", "专注四小时", "单日累计 4 小时", "🎯") { it.maxDayMillis >= 4 * 3_600_000L },
    AchievementDef("d8", "埋头八小时", "单日累计 8 小时", "🏆") { it.maxDayMillis >= 8 * 3_600_000L },
    AchievementDef("c100", "一百次计时", "完成 100 次计时", "⏱️") { it.sessionCount >= 100 }
)

/** 成就页（全屏弹窗） */
@Composable
fun AchievementDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { TimeRepository.get(context) }
    var stats by remember { mutableStateOf<AchievementStats?>(null) }

    LaunchedEffect(Unit) {
        runCatching {
            val total = repo.totalAllTime()
            val streak = repo.streak()
            val sessions = repo.sessionsBetween(0L, System.currentTimeMillis())
            val maxDay = sessions.groupBy {
                val c = java.util.Calendar.getInstance().apply { timeInMillis = it.startMillis }
                "${c.get(java.util.Calendar.YEAR)}-${c.get(java.util.Calendar.DAY_OF_YEAR)}"
            }.maxOfOrNull { e -> e.value.sumOf { it.durationMillis } } ?: 0L
            stats = AchievementStats(total, streak, maxDay, sessions.size)
        }
    }

    val s = stats
    val unlockedCount = s?.let { st -> achievements.count { it.check(st) } } ?: 0

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xCC000000))
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("成就", fontSize = 18.sp, color = Ink.Text, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("$unlockedCount / ${achievements.size}", fontSize = 12.sp, color = Ink.Cyan)
                }
                Spacer(Modifier.height(12.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    achievements.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { def ->
                                val unlocked = s?.let { def.check(it) } ?: false
                                AchievementCard(def, unlocked, Modifier.weight(1f))
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                BouncyClickable(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Ink.Cyan)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("收起", color = Color(0xFF1E1E2E), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun AchievementCard(def: AchievementDef, unlocked: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .alpha(if (unlocked) 1f else 0.45f)
            .clip(RoundedCornerShape(14.dp))
            .background(if (unlocked) Ink.Cyan.copy(alpha = 0.12f) else Ink.CardHi.copy(alpha = 0.5f))
            .padding(10.dp)
    ) {
        Column {
            Text(def.emoji, fontSize = 20.sp)
            Spacer(Modifier.height(4.dp))
            Text(def.title, fontSize = 12.sp, color = Ink.Text, fontWeight = FontWeight.Medium)
            Text(def.desc, fontSize = 9.sp, color = Ink.TextDim)
        }
    }
}
