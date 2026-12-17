package sh.cappyt.atrio

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.lang.ref.WeakReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Recreates [HomeActivity] in the same process, as a configuration change does. The store must hold at least four
 * Library apps. Each screenshot goes to the external files directory of the app, for `adb pull`.
 */
class HomeActivityReviewDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    // With a new store, the first start takes the home role, and the system then moves this activity out of the
    // front. These tests are about a recreation, so they mark the home role steps as done.
    @Before
    fun skipTheHomeRoleSteps() {
        instrumentation.targetContext.getSharedPreferences("hub", Context.MODE_PRIVATE)
            .edit().putBoolean("setup_done", true).commit()
    }

    private fun press(code: Int) {
        instrumentation.sendKeyDownUpSync(code)
        Thread.sleep(500)
    }

    private fun stack(scenario: ActivityScenario<HomeActivity>): PageStack {
        var stack: PageStack? = null
        scenario.onActivity { activity ->
            val field = HomeActivity::class.java.getDeclaredField("pages").apply { isAccessible = true }
            stack = field.get(activity) as PageStack
        }
        return stack!!
    }

    /** True when the first-row Library plate [column] has the light fill of the plate in focus. */
    private fun focused(shot: Bitmap, column: Int): Boolean {
        // Plate centres of the Library grid at 1920 x 1080, measured on a screenshot: x 230 + 292.4 per column.
        val pixel = shot.getPixel((230 + column * 292.4).toInt(), 300)
        return android.graphics.Color.red(pixel) > 200 && android.graphics.Color.blue(pixel) > 180
    }

    private fun screenshot(name: String): Bitmap {
        Thread.sleep(800)
        val shot = instrumentation.uiAutomation.takeScreenshot()
        val dir = instrumentation.targetContext.getExternalFilesDir(null)
        File(dir, "review-$name.png").outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return shot
    }

    @Test
    fun aRecreationKeepsThePageOnTop() {
        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            Thread.sleep(1500)
            press(KeyEvent.KEYCODE_BUTTON_R1)
            assertEquals(Page.Library, stack(scenario).top)
            scenario.recreate()
            Thread.sleep(1000)
            assertEquals(Page.Library, stack(scenario).top)
        }
    }

    @Test
    fun aRecreationKeepsTheFocusOfThePageOnTop() {
        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            Thread.sleep(1500)
            press(KeyEvent.KEYCODE_BUTTON_R1)
            repeat(3) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
            assertTrue("the fourth app has the focus before the recreation", focused(screenshot("library-before-recreate"), 3))

            scenario.recreate()
            Thread.sleep(1500)
            assertEquals(Page.Library, stack(scenario).top)
            assertTrue("the fourth app keeps the focus", focused(screenshot("library-after-recreate"), 3))
        }
    }

    @Test
    fun aLibraryOpenedAfterARecreationStartsWithTheFirstAppInFocus() {
        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            Thread.sleep(1500)
            press(KeyEvent.KEYCODE_BUTTON_R1)
            repeat(3) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
            val libraryId = stack(scenario).topId

            scenario.recreate()
            Thread.sleep(1500)
            press(KeyEvent.KEYCODE_BACK)
            assertEquals("the stack after the back", Page.Home, stack(scenario).top)
            press(KeyEvent.KEYCODE_BUTTON_R1)
            assertNotEquals("the new Library entry takes the id of the dead one", libraryId, stack(scenario).topId)
            val after = screenshot("library-reopened")
            assertTrue("the first app has the focus in a Library that opens", focused(after, 0))
        }
    }

    @Test
    fun aRecreationDoesNotApplyTheDebugOptionsAgain() {
        val intent = Intent(instrumentation.targetContext, HomeActivity::class.java).putExtra("atrio.page", "settings")
        ActivityScenario.launch<HomeActivity>(intent).use { scenario ->
            Thread.sleep(1500)
            assertEquals(Page.Settings, stack(scenario).top)
            press(KeyEvent.KEYCODE_BACK)
            assertEquals(Page.Home, stack(scenario).top)
            scenario.recreate()
            Thread.sleep(1000)
            assertEquals(Page.Home, stack(scenario).top)
        }
    }

    @Test
    fun theEarlierActivityIsReleasedAfterARecreation() {
        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            Thread.sleep(1500)
            var earlier: WeakReference<HomeActivity>? = null
            scenario.onActivity { earlier = WeakReference(it) }
            scenario.recreate()
            Thread.sleep(1000)
            repeat(10) {
                Runtime.getRuntime().gc()
                System.runFinalization()
                Thread.sleep(200)
            }
            assertNull("the earlier HomeActivity is still reachable", earlier!!.get())
        }
    }
}
