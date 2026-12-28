package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.diagnostics.BatvioCrashLogger
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatvioDiagnosticsRobolectricTest {

    @Test
    fun crashLoggerRecordsReadsAndClearsTechnicalReport() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        BatvioCrashLogger.clearLastCrash(context)
        assertNull(BatvioCrashLogger.readLastCrash(context))

        BatvioCrashLogger.recordCrash(
            context = context,
            threadName = "main",
            throwable = IllegalStateException("Synthetic diagnostics check"),
        )

        val saved = BatvioCrashLogger.readLastCrash(context)
        assertNotNull(saved)
        assertTrue(saved!!.contains("BATVIO Crash Report"))
        assertTrue(saved.contains("App Version:"))
        assertTrue(saved.contains("Thread: main"))
        assertTrue(saved.contains("IllegalStateException: Synthetic diagnostics check"))

        BatvioCrashLogger.clearLastCrash(context)
        assertNull(BatvioCrashLogger.readLastCrash(context))
    }
}
