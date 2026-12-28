package app.fluffy.drive

import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PrivateDriveIoTest {
    @Test fun sameProcessProviderRequestRunsOffTheMainThread() {
        var callerMain = false
        var workMain = true
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            callerMain = Looper.myLooper() == Looper.getMainLooper()
            workMain = PrivateDrive.onIo { Looper.myLooper() == Looper.getMainLooper() }
        }
        assertTrue(callerMain)
        assertFalse(workMain)
    }
}
