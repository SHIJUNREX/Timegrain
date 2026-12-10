package com.timegrain

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.timegrain.data.Prefs
import com.timegrain.ui.AppRoot
import com.timegrain.ui.theme.TimeGrainTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var themeMode by remember { mutableIntStateOf(Prefs.themeMode(this)) }
            val dark = when (themeMode) {
                Prefs.THEME_DARK -> true
                Prefs.THEME_LIGHT -> false
                else -> isSystemInDarkTheme()
            }
            TimeGrainTheme(darkTheme = dark) {
                AppRoot(
                    themeMode = themeMode,
                    onThemeChange = {
                        themeMode = it
                        Prefs.setThemeMode(this, it)
                    }
                )
            }
        }
    }
}
