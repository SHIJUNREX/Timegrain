package com.timegrain.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.timegrain.data.AchievementDef
import com.timegrain.data.AchievementStats
import com.timegrain.data.Achievements
import com.timegrain.data.TimeRepository
import com.timegrain.data.TimeUtils
import com.timegrain.ui.components.BouncyClickable
import com.timegrain.ui.components.GlassCard
import com.timegrain.ui.theme.Ink

/** 成就页（全屏弹窗） */
@Composable
fun AchievementDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { TimeRepository.get(context) }
    var stats by remember { mutableStateOf<AchievementStats?>(null) }

    LaunchedEffect(Unit) {
        runCatching { stats = repo.achievementStats() }
    }

    val s = stats
    val unlockedCount = s?.let { st -> Achievements.all.count { it.check(st) } } ?: 0

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xCC000000))
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(Modifier.fillMaxWidth().fillMaxHeight(0.86f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("成就", fontSize = 18.sp, color = Ink.Text, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("$unlockedCount / ${Achievements.all.size}", fontSize = 12.sp, color = Ink.Cyan)
                }
                Spacer(Modifier.height(12.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    Achievements.all.chunked(2).forEach { row ->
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

/**
 * 刚解锁时的弹卡，一次一张，手动收下。
 * 弹一次只报一个，连着解锁两个就排两张，不叠在一起。
 */
@Composable
fun AchievementUnlockDialog(def: AchievementDef, onDismiss: () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.82f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessLow),
        label = "unlockScale"
    )
    val fade by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(180),
        label = "unlockFade"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0x99000000))
                .padding(horizontal = 34.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        alpha = fade
                    }
            ) {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "成就解锁",
                        fontSize = 10.sp,
                        color = Ink.Cyan,
                        letterSpacing = 3.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(def.emoji, fontSize = 46.sp)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        def.title,
                        fontSize = 20.sp,
                        color = Ink.Text,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(def.desc, fontSize = 12.sp, color = Ink.TextSub)
                    Spacer(Modifier.height(18.dp))
                    BouncyClickable(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Ink.Cyan)
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "收下",
                                color = Color(0xFF1E1E2E),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
