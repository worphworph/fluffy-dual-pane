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
    @Test fun sameProcessUiCannotStartOrWaitForDriveNetwork() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var executed = false
        var failed = false
        instrumentation.runOnMainSync {
            assertTrue(Looper.myLooper() == Looper.getMainLooper())
            failed = runCatching { PrivateDrive.onIo { executed = true } }.isFailure
        }
        assertTrue(failed)
        assertFalse(executed)
        assertTrue(PrivateDrive.onIo { Looper.myLooper() != Looper.getMainLooper() })
    }
}
