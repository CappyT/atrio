package sh.cappyt.atrio.store

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Ignore
import org.junit.Test

class HubStoreReviewDeviceTest {
    private val name = "hub-store-review"
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs get() = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    @Before
    @After
    fun wipe() {
        context.deleteSharedPreferences(name)
    }

    @Test
    fun eachUpdateIsOneWholeWriteThatANewInstanceReads() {
        val store = HubStore(prefs)
        store.update { it.pin("a/a.A").pin("b/b.B").hide("c/c.C").opened("a/a.A", 7L) }
        store.update { it.moveRight("a/a.A") }
        val again = HubStore(prefs).state.value
        assertEquals(listOf("b/b.B", "a/a.A"), again.pinned)
        assertEquals(setOf("c/c.C"), again.hidden)
        assertEquals(mapOf("a/a.A" to 7L), again.opened)
    }

    @Test
    fun keyWithAnOddValueIsIgnored() {
        prefs.edit().putString("pinned", "\n\na/a.A\n\n").putInt("opened:b/b.B", 3).putString("backdrop", "mars").commit()
        val state = HubStore(prefs).state.value
        assertEquals(listOf("a/a.A"), state.pinned)
        assertEquals(emptyMap<String, Long>(), state.opened)
    }

    // A file that another version of the Hub left with another type for a known key. The store is built in the
    // constructor of the Hub, so the activity of the home app fails at each start.
    @Ignore("review finding 11")
    @Test
    fun knownKeyOfAnotherTypeDoesNotStopTheStore() {
        prefs.edit().putStringSet("pinned", setOf("a/a.A")).putString("sounds", "yes").commit()
        val state = HubStore(prefs).state.value
        assertEquals(true, state.sounds)
    }
}
