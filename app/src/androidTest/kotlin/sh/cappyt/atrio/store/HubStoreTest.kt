package sh.cappyt.atrio.store

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class HubStoreTest {
    private val name = "hub-store-test"
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun open() = HubStore(context.getSharedPreferences(name, Context.MODE_PRIVATE))

    @Before
    @After
    fun wipe() {
        context.deleteSharedPreferences(name)
    }

    @Test
    fun emptyFileGivesTheDefaults() = runBlocking {
        val store = open()
        assertEquals(emptyList<String>(), store.pinned.first())
        assertEquals(emptySet<String>(), store.hidden.first())
        assertEquals("landscape", store.backdrop.first())
        assertEquals("", store.iconPack.first())
        assertEquals(true, store.sounds.first())
        assertEquals(true, store.haptics.first())
        assertEquals(emptyMap<String, Long>(), store.opened.first())
        assertEquals(false, store.setupDone.first())
    }

    @Test
    fun everyKeyReadsBackInANewInstance() = runBlocking {
        val a = "com.a/com.a.Main"
        val b = "com.b/com.b.Main"
        val written = HubState(
            pinned = listOf(b, a),
            hidden = setOf("com.c/com.c.Main"),
            backdrop = "wallpaper",
            iconPack = "com.pack",
            sounds = false,
            haptics = false,
            opened = mapOf(a to 1_700_000_000_000L),
            setupDone = true,
        )
        open().update { written }
        val read = open()
        assertEquals(written.pinned, read.pinned.first())
        assertEquals(written.hidden, read.hidden.first())
        assertEquals(written.backdrop, read.backdrop.first())
        assertEquals(written.iconPack, read.iconPack.first())
        assertEquals(written.sounds, read.sounds.first())
        assertEquals(written.haptics, read.haptics.first())
        assertEquals(written.opened, read.opened.first())
        assertEquals(written.setupDone, read.setupDone.first())
    }

    @Test
    fun removedOpenedKeyDisappearsFromTheFile() = runBlocking {
        val a = "com.a/com.a.Main"
        val store = open()
        store.update { it.opened(a, 1L) }
        store.update { it.removeGone(emptySet()) }
        assertEquals(emptyMap<String, Long>(), open().opened.first())
    }

    @Test
    fun flowEmitsAfterAnUpdate() = runBlocking {
        val store = open()
        store.update { it.pin("com.a/com.a.Main") }
        assertEquals(listOf("com.a/com.a.Main"), store.pinned.first())
    }
}
