package com.timegrain

import android.app.Application
import com.timegrain.data.CrashLogger

class TimeGrainApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLogger.install(this)
    }
}
