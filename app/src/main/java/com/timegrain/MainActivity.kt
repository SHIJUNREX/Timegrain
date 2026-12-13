package com.timegrain

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.timegrain.data.Prefs
import com.timegrain.ui.AppRoot
import com.timegrain.ui.SplashScreen
import com.timegrain.ui.theme.TimeGrainTheme

class MainActivity : ComponentActivity() {

    /** 第一次启动就问一次通知权限，不然计时通知和番茄提醒在 Android 13+ 全发不出来 */
    private val notifyPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        askNotificationPermission()
        setContent {
            var themeMode by remember { mutableIntStateOf(Prefs.themeMode(this)) }
            val dark = when (themeMode) {
                Prefs.THEME_DARK -> true
                Prefs.THEME_LIGHT -> false
                else -> isSystemInDarkTheme()
            }
            TimeGrainTheme(darkTheme = dark) {
                // 闪屏只播一次；转屏回来不再重播
                var splashDone by rememberSaveable { mutableStateOf(false) }
                Box(Modifier.fillMaxSize()) {
                    // 主界面先组合，闪屏期间就把数据加载好；收尾时靠圆形揭示从下面透出来
                    AppRoot(
                        themeMode = themeMode,
                        onThemeChange = {
                            themeMode = it
                            Prefs.setThemeMode(this@MainActivity, it)
                        }
                    )
                    if (!splashDone) {
                        SplashScreen(onDone = { splashDone = true })
                    }
                }
            }
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        // 只问一次，用户拒绝就靠他去系统设置里开，别每次启动都弹
        if (Prefs.notifyPermissionAsked(this)) return
        Prefs.setNotifyPermissionAsked(this, true)
        notifyPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
