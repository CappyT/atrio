package sh.cappyt.atrio.device

import android.media.AudioManager
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test

/** [volumeSetsAndFollows] changes the media volume, so it runs only with `-e deviceWrite 1`. */
class VolumeReadingsDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private var readings: DeviceReadings? = null

    @After
    fun stop() {
        readings?.stop()
    }

    private fun shell(command: String) {
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }
    }

    @Test
    fun volumeSetsAndFollows() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("deviceWrite") == "1")
        val audio = context.getSystemService(AudioManager::class.java)
        val volume = Volume(context)
        val start = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = volume.max
        assertEquals(15, max)
        try {
            val first = if (start == 7) 8 else 7
            assertEquals(first, volume.set(first))
            assertEquals(first, audio.getStreamVolume(AudioManager.STREAM_MUSIC))

            val second = if (first == 4) 5 else 4
            val seen = ArrayList<Int>()
            runBlocking {
                withTimeout(5.seconds) {
                    volume.changes().onEach {
                        seen += it
                        if (it == first) {
                            shell("cmd media_session volume --stream 3 --set $second")
                            Log.i(TAG, "shell set $second")
                        }
                    }.first { it == second }
                }
            }
            Log.i(TAG, "events $seen")
            assertEquals(first, seen.first())
            assertEquals(second, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
        } finally {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, start, 0)
        }
        assertEquals(start, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
    }

    @Test
    fun fanSpeedAndPowerAreNotHidden() {
        val readings = DeviceReadings(context).also { this.readings = it }
        readings.start()
        readings.setFunctionReadings(true)
        val state = runBlocking {
            withTimeout(5.seconds) { readings.state.first { it.fanSpeed != null && it.power != null } }
        }
        Log.i(TAG, "fanSpeed ${state.fanSpeed} power ${state.power} text ${powerText(state.power!!, java.util.Locale.getDefault())}")
        assertNotNull(state.fanSpeed)

        readings.setFunctionReadings(false)
        val hidden = runBlocking {
            withTimeout(5.seconds) { readings.state.first { it.fanSpeed == null && it.power == null } }
        }
        assertNull(hidden.power)
    }

    private companion object {
        const val TAG = "AtrioVolumeReadings"
    }
}
