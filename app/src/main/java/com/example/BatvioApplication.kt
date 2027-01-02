package com.example

import android.app.Application
import com.example.diagnostics.BatvioCrashLogger
import com.example.notifications.LocalNotificationHelper
import com.example.updater.UpdateNotificationHelper

class BatvioApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        BatvioCrashLogger.install(this)
        LocalNotificationHelper.ensureAllChannels(this)
        UpdateNotificationHelper.ensureChannels(this)
    }
}

