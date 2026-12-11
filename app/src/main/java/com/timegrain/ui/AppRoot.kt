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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timegrain.data.Prefs
import com.timegrain.ui.components.BouncyClickable
import com.timegrain.ui.theme.Ink

@Composable
fun AppRoot(themeMode: Int, onThemeChange: (Int) -> Unit) {
    val context = LocalContext.current
    // 从左到右：睡眠 / 统计 / 计时 / 记录 / 设置，计时居中
    var tab by rememberSaveable { mutableIntStateOf(2) }
    var showWake by remember { mutableStateOf(false) }
    var sleepRefresh by remember { mutableIntStateOf(0) }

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
        Box(Modifier.fillMaxSize().padding(bottom = 88.dp)) {
            when (tab) {
                0 -> SleepScreen(refreshKey = sleepRefresh, onWakeRequest = { showWake = true })
                1 -> StatsScreen()
                2 -> HomeScreen()
                3 -> RecordsScreen()
                else -> SettingsScreen(themeMode, onThemeChange)
            }
        }

        BottomBar(
            tab = tab,
            onSelect = { tab = it },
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
private fun BottomBar(tab: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val items = listOf(
        TabItem("睡眠", Icons.Filled.Star),
        TabItem("统计", Icons.Filled.DateRange),
        TabItem("计时", Icons.Filled.PlayArrow),
        TabItem("记录", Icons.AutoMirrored.Filled.List),
        TabItem("设置", Icons.Filled.Settings)
    )
    Column(modifier.fillMaxWidth().navigationBarsPadding()) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Ink.Card.copy(alpha = 0.92f))
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                BouncyClickable(onClick = { onSelect(index) }, modifier = Modifier.weight(1f)) {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (tab == index) Ink.Cyan else Ink.TextDim,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            color = if (tab == index) Ink.Cyan else Ink.TextDim,
                            fontSize = 10.sp,
                            fontWeight = if (tab == index) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}
