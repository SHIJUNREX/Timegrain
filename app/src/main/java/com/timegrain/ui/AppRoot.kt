package com.timegrain.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import com.timegrain.ui.theme.LocalPalette
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timegrain.data.Prefs
import com.timegrain.ui.components.BouncyClickable
import com.timegrain.ui.theme.Ink
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild

@Composable
fun AppRoot(themeMode: Int, onThemeChange: (Int) -> Unit) {
    val context = LocalContext.current
    // 从左到右：睡眠 / 统计 / 计时 / 记录 / 设置，计时居中
    var tab by rememberSaveable { mutableIntStateOf(2) }
    var showWake by remember { mutableStateOf(false) }
    var sleepRefresh by remember { mutableIntStateOf(0) }
    val hazeState = remember { HazeState() }

    // 睡前点了「我睡了」，第二天打开 App：跳出来问几点醒的
    LaunchedEffect(Unit) {
        val start = Prefs.sleepStartedAt(context)
        if (start > 0L && System.currentTimeMillis() - start >= 4L * 3600 * 1000) {
            showWake = true
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Ink.Bg)
    ) {
        // 内容铺满全屏并作为模糊源：滚动内容会从悬浮导航栏底下透出来
        Box(Modifier.fillMaxSize().haze(hazeState)) {
            // 切页做淡入淡出，别硬切
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "tabContent"
            ) { t ->
                when (t) {
                    0 -> SleepScreen(refreshKey = sleepRefresh, onWakeRequest = { showWake = true })
                    1 -> StatsScreen()
                    2 -> HomeScreen()
                    3 -> RecordsScreen()
                    else -> SettingsScreen(themeMode, onThemeChange)
                }
            }
        }

        BottomBar(
            tab = tab,
            onSelect = { tab = it },
            hazeState = hazeState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        if (showWake) {
            WakeDialog(
                onDismiss = { showWake = false },
                onSaved = { sleepRefresh++ }
            )
        }
    }
}

private data class TabItem(val label: String, val icon: ImageVector)

@Composable
private fun BottomBar(
    tab: Int,
    onSelect: (Int) -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        TabItem("睡眠", Icons.Filled.Star),
        TabItem("统计", Icons.Filled.DateRange),
        TabItem("计时", Icons.Filled.PlayArrow),
        TabItem("记录", Icons.AutoMirrored.Filled.List),
        TabItem("设置", Icons.Filled.Settings)
    )
    val pillShape = RoundedCornerShape(28.dp)
    val isDarkGlass = LocalPalette.current.isDark
    // 玻璃再透一点：底色稍微压薄，噪点保持很低
    val glassBase = if (isDarkGlass) Ink.Card else Color.White
    val glassStyle = HazeStyle(
        backgroundColor = glassBase.copy(alpha = 0.45f),
        tints = emptyList(),
        blurRadius = 20.dp,
        noiseFactor = 0.02f,
        fallbackTint = HazeTint(glassBase.copy(alpha = 0.94f))
    )
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (isDarkGlass) 16.dp else 10.dp,
                    shape = pillShape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = if (isDarkGlass) 0.45f else 0.12f),
                    spotColor = Color.Black.copy(alpha = if (isDarkGlass) 0.45f else 0.16f)
                )
                .clip(pillShape)
                .hazeChild(hazeState, glassStyle)
                .drawBehind {
                    // 顶部高光：上面亮一点，做出玻璃厚度
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isDarkGlass) 0.16f else 0.35f),
                                Color.Transparent
                            ),
                            endY = size.height * 0.55f
                        )
                    )
                    // 底部暗边：压一点内阴影
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = if (isDarkGlass) 0.30f else 0.08f)
                            ),
                            startY = size.height * 0.55f,
                            endY = size.height
                        )
                    )
                }
                .border(
                    width = 1.2.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (isDarkGlass) 0.55f else 0.95f),
                            Color.White.copy(alpha = if (isDarkGlass) 0.10f else 0.30f),
                            Color.Black.copy(alpha = if (isDarkGlass) 0.35f else 0.10f)
                        )
                    ),
                    shape = pillShape
                )
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                val selected = tab == index
                val tabScale by animateFloatAsState(
                    targetValue = if (selected) 1.1f else 1f,
                    animationSpec = spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium),
                    label = "tabScale"
                )
                BouncyClickable(onClick = { onSelect(index) }, modifier = Modifier.weight(1f)) {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .graphicsLayer {
                                    scaleX = tabScale
                                    scaleY = tabScale
                                }
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) Ink.Cyan.copy(alpha = 0.16f) else Color.Transparent
                                )
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = if (selected) Ink.Cyan else Ink.TextDim,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            color = if (selected) Ink.Cyan else Ink.TextDim,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}
