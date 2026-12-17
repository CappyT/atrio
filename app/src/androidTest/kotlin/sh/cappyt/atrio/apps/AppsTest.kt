package sh.cappyt.atrio.apps

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import sh.cappyt.atrio.store.HubStore

class AppsTest {
    private val name = "apps-test"
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var store: HubStore
    private lateinit var apps: Apps

    @Before
    fun open() {
        context.deleteSharedPreferences(name)
        store = HubStore(context.getSharedPreferences(name, Context.MODE_PRIVATE))
        apps = Apps(context, store)
    }

    @After
    fun close() {
        if (::apps.isInitialized) apps.close()
        context.deleteSharedPreferences(name)
    }

    private suspend fun all() = apps.pinned.first() + apps.library.first() + apps.hidden.first()

    @Test
    fun libraryHasTheFrontend() = runBlocking {
        assertTrue(apps.library.first().any { it.packageName == "org.es_de.frontend" })
    }

    @Test
    fun noListHasAtrio() = runBlocking {
        assertFalse(all().any { it.packageName == context.packageName })
    }

    @Test
    fun theThreeListsHoldEveryLauncherActivity() = runBlocking {
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val expected = context.packageManager.queryIntentActivities(query, 0).size
        val lists = all()
        Log.i("AppsTest", "launcher activities: query=$expected lists=${lists.size}")
        assertTrue(expected > 0)
        assertEquals(expected, lists.size)
        assertEquals(lists.size, lists.map { it.component }.toSet().size)
    }

    @Test
    fun levelsMoveAnAppBetweenTheLists() = runBlocking {
        val frontend = apps.library.first().first { it.packageName == "org.es_de.frontend" }
        store.update { it.pin(frontend.component) }
        assertEquals(listOf(frontend), apps.pinned.first())
        assertFalse(frontend in apps.library.first())
        store.update { it.hide(frontend.component) }
        assertEquals(listOf(frontend), apps.hidden.first())
        assertEquals(emptyList<AppEntry>(), apps.pinned.first())
    }

    @Test
    fun entriesOfMissingAppsStayInTheStoreAndShowNowhere() = runBlocking {
        apps.close()
        val gone = "com.gone/com.gone.Main"
        store.update { it.pin(gone).hide("com.gone2/com.gone2.Main").opened(gone, 1L) }
        apps = Apps(context, store)
        val state = store.state.value
        assertEquals(listOf(gone), state.pinned)
        assertEquals(setOf("com.gone2/com.gone2.Main"), state.hidden)
        assertEquals(mapOf(gone to 1L), state.opened)
        assertTrue(all().none { it.packageName.startsWith("com.gone") })
    }

    @Test
    fun revisionGrowsWithTheFirstListAndStaysWhileTheListIsTheSame() {
        val first = apps.revision.value
        assertTrue(first > 0)
        apps.refresh()
        apps.refresh()
        assertEquals(first, apps.revision.value)
    }

    @Test
    fun isListedTellsAnInstalledAppFromAMissingOne() = runBlocking {
        val frontend = apps.library.first().first { it.packageName == "org.es_de.frontend" }
        assertTrue(apps.isListed(frontend.component))
        assertFalse(apps.isListed("com.gone/com.gone.Main"))
    }

    @Test
    fun startWritesTheOpenedTime() {
        val settings = apps.let { runBlocking { it.library.first() } }.first { it.packageName == "com.android.settings" }
        val before = System.currentTimeMillis()
        assertTrue(apps.start(settings.component))
        val at = store.state.value.opened.getValue(settings.component)
        assertTrue(at >= before)
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("input keyevent KEYCODE_HOME").close()
    }

    @Test
    fun startOfAnUnknownComponentWritesNothing() {
        assertFalse(apps.start("com.gone/com.gone.Main"))
        assertEquals(emptyMap<String, Long>(), store.state.value.opened)
    }
}
