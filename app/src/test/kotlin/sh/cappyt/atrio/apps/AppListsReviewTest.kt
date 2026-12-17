package sh.cappyt.atrio.apps

import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import sh.cappyt.atrio.store.HubState

class AppListsReviewTest {
    private val a = AppEntry("com.a/com.a.Main", "Alpha")
    private val b = AppEntry("com.b/com.b.Main", "beta")
    private val c = AppEntry("com.c/com.c.Main", "Gamma")

    @Test
    fun anAppIsInExactlyOneList() {
        val state = HubState(pinned = listOf(c.component, "gone/gone.Main"), hidden = setOf(a.component, c.component))
        val lists = joinLevels(listOf(a, b, c), state)
        assertEquals(listOf(c), lists.pinned)
        assertEquals(listOf(b), lists.library)
        assertEquals(listOf(a), lists.hidden)
    }

    @Test
    fun emptyAppListGivesEmptyLists() {
        assertEquals(AppLists(), joinLevels(emptyList(), HubState(pinned = listOf(a.component), hidden = setOf(b.component))))
    }

    @Test
    fun libraryIgnoresTheCaseOfTheName() {
        assertEquals(listOf(a, b, c), joinLevels(listOf(c, b, a), HubState()).library)
    }

    // LauncherApps reports the apps of a storage that is not ready as unavailable, and Apps.refresh treats them as
    // gone. When the storage is ready again, each app is back, but in the Library.
    @Ignore("review finding 2")
    @Test
    fun levelsSurviveAnAppThatIsUnavailableForAMoment() {
        var state = HubState(pinned = listOf(a.component, b.component), hidden = setOf(c.component))
        state = cleanStore(state, listOf(b))
        state = cleanStore(state, listOf(a, b, c))
        assertEquals(listOf(a.component, b.component), state.pinned)
        assertEquals(setOf(c.component), state.hidden)
    }

    @Ignore("review finding 9")
    @Test
    fun libraryPutsAnAccentedNameInItsPlace() {
        val emulator = AppEntry("com.e/com.e.Main", "Émulateur")
        val zelda = AppEntry("com.z/com.z.Main", "Zelda")
        assertEquals(listOf("Émulateur", "Zelda"), joinLevels(listOf(zelda, emulator), HubState()).library.map { it.label })
    }
}
