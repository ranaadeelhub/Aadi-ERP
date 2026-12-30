package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.assistant.BatvioSmartAssistantEngine
import com.example.assistant.configureAppCheck
import com.example.diagnostics.BatvioCrashLogger
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper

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

    @Test
    fun assistantIdsRemainUniqueAbovePersistedHistoryMaxAfterRestart() {
        BatvioSmartAssistantEngine.ensureIdAbove(500L)
        val first = BatvioSmartAssistantEngine.nextUniqueId()
        val second = BatvioSmartAssistantEngine.nextUniqueId()
        assertTrue("Expected ID > 500, got $first", first > 500L)
        assertTrue("Expected strictly increasing ID, got $second after $first", second > first)

        // Calling ensureIdAbove with a smaller value must never move counter backwards.
        BatvioSmartAssistantEngine.ensureIdAbove(10L)
        val third = BatvioSmartAssistantEngine.nextUniqueId()
        assertTrue("Expected strictly increasing ID, got $third after $second", third > second)
    }

    @Test
    fun configureAppCheckIsIdempotentAndNeverCrashes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        configureAppCheck(context, Intent())
        configureAppCheck(context, Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", "test-debug-token"))
        configureAppCheck(context, null)
    }

    @Test
    fun mainActivityCreatesStartsResumesAndRecreatesWithoutCrashing() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity)
            }
            // Simulate configuration change / process recreate calling onCreate + configureAppCheck again.
            scenario.recreate()
            scenario.onActivity { activity ->
                assertNotNull(activity)
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
    }
}
