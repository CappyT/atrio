package sh.cappyt.atrio.apps

import android.content.Context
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

class AppsReviewDeviceTest {
    private val name = "apps-review"
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var store: HubStore
    private lateinit var apps: Apps

    @Before
    fun open() {
        context.deleteSharedPreferences(name)
        store = HubStore(context.getSharedPreferences(name, Context.MODE_PRIVATE))
        apps = Apps(context, store, clock = { 42L })
    }

    @After
    fun close() {
        if (::apps.isInitialized) apps.close()
        context.deleteSharedPreferences(name)
    }

    @Test
    fun refusedStartsReturnFalseAndWriteNoOpenedTime() {
        // A missing package, a missing class of an installed package, and an activity that is not a launch activity.
        for (component in listOf("com.review.none/com.review.none.Main", "com.android.settings/com.review.Missing", "com.android.settings/com.android.settings.SubSettings")) {
            assertFalse(component, apps.start(component))
        }
        assertEquals(emptyMap<String, Long>(), store.state.value.opened)
    }

    @Test
    fun listsHoldNoDuplicateAndNotAtrio() = runBlocking {
        val all = apps.pinned.first() + apps.library.first() + apps.hidden.first()
        assertTrue(all.isNotEmpty())
        assertEquals(all.size, all.map { it.component }.toSet().size)
        assertTrue(all.none { it.packageName == context.packageName })
    }

    @Test
    fun pinOfAnAppThatIsNotInstalledStaysInTheStoreAndShowsNothing() = runBlocking {
        val missing = "com.review.none/com.review.none.Main"
        val installed = apps.library.first().first().component
        store.update { it.pin(missing).pin(installed) }
        apps.refresh()
        assertEquals(listOf(missing, installed), store.state.value.pinned)
        assertEquals(listOf(installed), apps.pinned.first().map { it.component })
    }
}
