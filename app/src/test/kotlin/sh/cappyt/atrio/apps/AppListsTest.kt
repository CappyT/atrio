package sh.cappyt.atrio.apps

import sh.cappyt.atrio.store.HubState
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class AppListsTest {
    private fun app(pkg: String, label: String, cls: String = "$pkg.Main") = AppEntry("$pkg/$cls", label)

    private val a = app("com.a", "Alpha")
    private val b = app("com.b", "beta")
    private val c = app("com.c", "Charlie")
    private val d = app("com.d", "Delta")

    @Test
    fun newAppStartsInTheLibrary() {
        val lists = joinLevels(listOf(c, a), HubState())
        assertEquals(listOf(a, c), lists.library)
        assertEquals(emptyList(), lists.pinned)
        assertEquals(emptyList(), lists.hidden)
    }

    @Test
    fun pinnedKeepTheStoredOrder() {
        val state = HubState(pinned = listOf(c.component, a.component))
        assertEquals(listOf(c, a), joinLevels(listOf(a, b, c), state).pinned)
    }

    @Test
    fun libraryAndHiddenSortByLabelIgnoringCase() {
        val state = HubState(hidden = setOf(d.component, b.component))
        val lists = joinLevels(listOf(d, c, b, a), state)
        assertEquals(listOf(a, c), lists.library)
        assertEquals(listOf(b, d), lists.hidden)
    }

    @Test
    fun eachAppIsInExactlyOneList() {
        val state = HubState(pinned = listOf(a.component), hidden = setOf(b.component, a.component))
        val lists = joinLevels(listOf(a, b, c, d), state)
        assertEquals(listOf(a), lists.pinned)
        assertEquals(listOf(b), lists.hidden)
        assertEquals(listOf(c, d), lists.library)
    }

    @Test
    fun storedComponentWithNoAppIsIgnored() {
        val state = HubState(pinned = listOf("com.gone/com.gone.Main", a.component), hidden = setOf("com.gone2/x"))
        val lists = joinLevels(listOf(a, b), state)
        assertEquals(listOf(a), lists.pinned)
        assertEquals(listOf(b), lists.library)
        assertEquals(emptyList(), lists.hidden)
    }

    @Test
    fun equalLabelsFallBackToTheComponent() {
        val x = app("com.x", "Same")
        val y = app("com.y", "same")
        assertEquals(listOf(x, y), joinLevels(listOf(y, x), HubState()).library)
    }

    @Test
    fun cleanupKeepsTheEntriesOfAppsThatAreMissing() {
        val state = HubState(
            pinned = listOf(a.component, b.component),
            hidden = setOf(c.component),
            opened = mapOf(a.component to 1L, b.component to 2L, c.component to 3L),
        )
        assertEquals(state, cleanStore(state, listOf(a, d)))
        // The lists show only the apps that are there.
        assertEquals(listOf(a), joinLevels(listOf(a, d), state).pinned)
    }

    @Test
    fun cleanupAfterARenamedLaunchActivity() {
        val old = app("com.a", "Alpha", "com.a.OldMain")
        val renamed = app("com.a", "Alpha", "com.a.NewMain")
        val state = HubState(
            pinned = listOf(b.component, old.component, c.component),
            opened = mapOf(old.component to 5L),
        )
        val cleaned = cleanStore(state, listOf(renamed, b, c))
        assertEquals(listOf(b.component, renamed.component, c.component), cleaned.pinned)
        assertEquals(mapOf(renamed.component to 5L), cleaned.opened)
        assertEquals(
            listOf(b, renamed, c),
            joinLevels(listOf(renamed, b, c), cleaned).pinned,
        )
    }

    @Test
    fun renamedEntryOfAPackageWithTwoLaunchersStaysAndShowsNothing() {
        val old = app("com.a", "Alpha", "com.a.OldMain")
        val one = app("com.a", "Alpha", "com.a.One")
        val two = app("com.a", "Alpha two", "com.a.Two")
        val state = HubState(pinned = listOf(old.component))
        assertEquals(state, cleanStore(state, listOf(one, two)))
        assertEquals(emptyList(), joinLevels(listOf(one, two), state).pinned)
    }

    @Test
    fun listRenamesNamesAPackageWithOneLauncherBeforeAndAfter() {
        val old = app("com.a", "Alpha", "com.a.Old")
        val new = app("com.a", "Alpha", "com.a.New")
        assertEquals(mapOf(old.component to new.component), listRenames(listOf(old, b), listOf(b, new)))
        assertEquals(emptyMap(), listRenames(listOf(old, b), listOf(old, b)))
    }

    @Test
    fun listRenamesIgnoresAnInstallARemovalAndSeveralLaunchers() {
        val old = app("com.a", "Alpha", "com.a.Old")
        val one = app("com.a", "Alpha", "com.a.One")
        val two = app("com.a", "Alpha two", "com.a.Two")
        assertEquals(emptyMap(), listRenames(listOf(b), listOf(b, old)))
        assertEquals(emptyMap(), listRenames(listOf(old, b), listOf(b)))
        assertEquals(emptyMap(), listRenames(listOf(old), listOf(one, two)))
        assertEquals(emptyMap(), listRenames(listOf(one, two), listOf(old)))
    }

    @Test
    fun anAccentedNameSitsAtItsLetter() {
        val emulator = app("com.e", "Émulateur")
        val zelda = app("com.z", "Zelda")
        val ember = app("com.m", "Ember")
        for (locale in listOf(Locale.ENGLISH, Locale.ITALIAN, Locale.FRENCH)) {
            assertEquals(
                listOf(ember, emulator, zelda),
                joinLevels(listOf(zelda, emulator, ember), HubState(), locale).library,
                "$locale",
            )
        }
    }

    @Test
    fun theLocaleDecidesTheOrderOfALetterWithAMark() {
        val aring = app("com.a", "Åland")
        val zebra = app("com.z", "Zebra")
        // In Swedish, å sorts after z. In English it sits with a.
        assertEquals(listOf(aring, zebra), joinLevels(listOf(zebra, aring), HubState(), Locale.ENGLISH).library)
        assertEquals(listOf(zebra, aring), joinLevels(listOf(zebra, aring), HubState(), Locale.forLanguageTag("sv")).library)
    }
}
