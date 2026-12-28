package com.example

import android.app.Application
import com.example.diagnostics.BatvioCrashLogger

class BatvioApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        BatvioCrashLogger.install(this)
    }
}
